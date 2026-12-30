package at.koopro.wizardsandbeasts.integration.jei;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedure;
import at.koopro.wizardsandbeasts.client.brew.ClientBrewData;
import at.koopro.wizardsandbeasts.client.module.ClientModuleState;
import at.koopro.wizardsandbeasts.integration.viewer.ViewerContentFilter;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.wand.making.WandmakingRules;
import at.koopro.wizardsandbeasts.wand.making.WandmakingSpec;
import com.mojang.logging.LogUtils;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.List;

/**
 * Exposes this mod's two bespoke crafting pipelines to JEI, and keeps JEI's view in step with module state.
 *
 * <p>Both pipelines were fully implemented and completely undiscoverable: nothing told a player that the
 * Wandmaker's Bench or cauldron brewing existed, let alone what went into them. That is the reason this
 * integration exists; the hiding below is the second reason.
 *
 * <p>This class is only ever loaded when JEI is present — JEI finds it by annotation — so referencing JEI
 * types here is safe. Nothing outside this package refers to it, which is what keeps the mod loading with
 * JEI absent. The decision about <em>what</em> to hide lives in {@link ViewerContentFilter}, which has no
 * JEI imports; this class only performs it.
 */
@NullMarked
@JeiPlugin
public class WizardsAndBeastsJeiPlugin implements IModPlugin {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final Identifier UID =
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "jei_plugin");

    private @Nullable IJeiRuntime runtime;

    @Override
    public Identifier getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var guiHelper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new WandmakingCategory(guiHelper),
                new CauldronBrewingCategory(guiHelper));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(WandmakingCategory.TYPE, wandmakingRecipes());
        registration.addRecipes(CauldronBrewingCategory.TYPE, ClientBrewData.recipes());
        registration.addIngredientInfo(at.koopro.wizardsandbeasts.registry.WandItemRegistry.WAND_BLANK.get(),
                net.minecraft.network.chat.Component.translatable("jei.wizards_and_beasts.wand_blank"));
    }

    /** A wand trial is a scene, not a workbench: no item list beside it. */
    @Override
    public void registerGuiHandlers(mezz.jei.api.registration.IGuiHandlerRegistration registration) {
        registration.addGuiScreenHandler(at.koopro.wizardsandbeasts.client.wand.gui.OllivanderTrialScreen.class,
                screen -> new WholeScreen(screen.getClass(), screen.width, screen.height));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(WandmakingCategory.TYPE, WandmakingCategory.benchItem());
        // Every pot brews; a recipe that needs one metal (Silver Solution) says so on the recipe itself.
        registration.addCraftingStation(CauldronBrewingCategory.TYPE,
                ModBlocks.BRASS_CAULDRON_ITEM.get(),
                ModBlocks.WIZARDING_COPPER_CAULDRON_ITEM.get(),
                ModBlocks.PEWTER_CAULDRON_ITEM.get(),
                ModBlocks.SILVER_CAULDRON_ITEM.get(),
                ModBlocks.GOLD_CAULDRON_ITEM.get(),
                ModBlocks.IMPORTED_CAULDRON_ITEM.get(),
                ModBlocks.SELF_STIRRING_CAULDRON_ITEM.get(),
                ModBlocks.COLLAPSIBLE_CAULDRON_ITEM.get());
    }

    /** The live runtime, for development captures that open a recipe view (client/debug). */
    private static volatile @Nullable IJeiRuntime current;

    /** Development captures only: opens JEI's cauldron brewing recipes, if JEI is running. */
    public static void showCauldronRecipes() {
        IJeiRuntime jei = current;
        if (jei == null) return;
        jei.getRecipesGui().showTypes(java.util.List.of(CauldronBrewingCategory.TYPE));
    }

    private Runnable removeModuleListener = () -> {};
    private Runnable removeBrewListener = () -> {};
    private final java.util.Set<net.minecraft.world.item.Item> hiddenByUs = new java.util.HashSet<>();

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        removeModuleListener.run();
        removeBrewListener.run();
        if (runtime != jeiRuntime) hiddenByUs.clear();
        this.runtime = jeiRuntime;
        current = jeiRuntime;
        // Both triggers matter. A module flip is the case this exists for; a brew sync changes which
        // recipes exist at all, and arrives on join and on every /reload.
        removeModuleListener = ClientModuleState.whenApplied(this::applyHiding);
        removeBrewListener = ClientBrewData.whenApplied(this::applyHiding);
        applyHiding();
    }

    @Override
    public void onRuntimeUnavailable() {
        removeModuleListener.run();
        removeBrewListener.run();
        hiddenByUs.clear();
        this.runtime = null;
        current = null;
    }

    /**
     * Brings JEI's ingredient list, its search index and its recipes back in line with module state.
     *
     * <p>Two calls are needed, not one. Removing an ingredient takes it out of the list and out of search,
     * but JEI's visibility check is purely ingredient-level: recipes mentioning a hidden ingredient stay
     * visible until hidden separately. Hiding only the ingredient would leave a player able to look up a
     * recipe for an item the game says does not exist.
     *
     * Restore only items that this runtime previously hid. Unrelated ingredients belong to their plugins.
     */
    private void applyHiding() {
        IJeiRuntime jei = this.runtime;
        if (jei == null) {
            return;
        }
        // JEI's runtime is client-side and not thread-safe; module syncs and brew syncs already arrive
        // through enqueueWork, but a stray caller would corrupt the ingredient list rather than throw.
        if (!Minecraft.getInstance().isSameThread()) {
            Minecraft.getInstance().execute(this::applyHiding);
            return;
        }

        var ingredients = jei.getIngredientManager();
        var next = java.util.Set.copyOf(ViewerContentFilter.hiddenItems());
        List<ItemStack> hidden = next.stream().filter(item -> !hiddenByUs.contains(item))
                .map(ItemStack::new).filter(stack -> !stack.isEmpty()).toList();
        List<ItemStack> visible = hiddenByUs.stream().filter(item -> !next.contains(item))
                .map(ItemStack::new).filter(stack -> !stack.isEmpty()).toList();
        // Both JEI calls reject an empty list (ErrorUtil.checkNotEmpty). With every module on nothing is hidden, and
        // the throw skipped hideRecipes and escaped into the module-sync handler (ALPHA_RELEASE_GATE B-4).
        if (!visible.isEmpty()) {
            ingredients.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, visible);
        }
        if (!hidden.isEmpty()) {
            ingredients.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, hidden);
        }

        hiddenByUs.clear();
        hiddenByUs.addAll(next);
        hideRecipes(jei);
        LOGGER.debug("JEI hiding applied: {} items hidden, {} visible", hidden.size(), visible.size());
    }

    private void hideRecipes(IJeiRuntime jei) {
        var recipes = jei.getRecipeManager();

        // includeHidden() is essential: without it, a recipe hidden by a previous pass is not returned and
        // so can never be unhidden when its module comes back.
        List<WandmakingSpec> allWandmaking = recipes.createRecipeLookup(WandmakingCategory.TYPE)
                .includeHidden().get().toList();
        recipes.unhideRecipes(WandmakingCategory.TYPE, allWandmaking);
        recipes.hideRecipes(WandmakingCategory.TYPE, allWandmaking.stream()
                .filter(r -> ViewerContentFilter.hidesRecipe(WandmakingCategory.displayedStacks(r)))
                .toList());

        List<BrewProcedure> allBrewing = recipes.createRecipeLookup(CauldronBrewingCategory.TYPE)
                .includeHidden().get().toList();
        recipes.unhideRecipes(CauldronBrewingCategory.TYPE, allBrewing);
        recipes.hideRecipes(CauldronBrewingCategory.TYPE, allBrewing.stream()
                .filter(r -> ViewerContentFilter.hidesRecipe(CauldronBrewingCategory.displayedStacks(r)))
                .toList());
    }

    /**
     * Every wood with every core, from the client's copy of the synced wood and core registries
     * ({@link WandmakingRules#all}). Empty before a server is joined.
     */
    private static List<WandmakingSpec> wandmakingRecipes() {
        // The connection's registries, not the level's: JEI can start before the client level exists.
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        return connection == null ? List.of() : WandmakingRules.all(connection.registryAccess());
    }

    /**
     * Leaves JEI no room beside a screen. Answering {@code null} instead does not hide it: JEI then asks its own
     * handler for container screens.
     */
    private record WholeScreen(Class<? extends net.minecraft.client.gui.screens.Screen> screenClass, int screenWidth,
                               int screenHeight) implements mezz.jei.api.gui.handlers.IGuiProperties {
        @Override
        public int guiLeft() {
            return 0;
        }

        @Override
        public int guiTop() {
            return 0;
        }

        @Override
        public int guiXSize() {
            return screenWidth;
        }

        @Override
        public int guiYSize() {
            return screenHeight;
        }
    }
}
