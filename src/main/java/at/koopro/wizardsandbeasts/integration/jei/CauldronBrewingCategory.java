package at.koopro.wizardsandbeasts.integration.jei;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.brew.Brew;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedure;
import at.koopro.wizardsandbeasts.brew.process.BrewStep;
import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import at.koopro.wizardsandbeasts.client.brew.ClientBrewData;
import at.koopro.wizardsandbeasts.item.brew.BrewItem;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;

/**
 * Shows what goes into a cauldron and which brew comes out: one slot per add step, prepared as the step asks
 * (powdered moonstone shows powdered), then the brew, then the board step by step as the brewing page writes it
 * (BrewStepText: one writer, so the two never disagree), and the school year.
 *
 * <p>The output is named by brew id and resolved here through the client's synced brew table, the same way
 * consumption resolves it, because brews reload independently of procedures.
 */
@NullMarked
public class CauldronBrewingCategory implements IRecipeCategory<BrewProcedure> {
    public static final IRecipeType<BrewProcedure> TYPE = IRecipeType.create(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "cauldron_brewing"),
            BrewProcedure.class);
    private static final int SLOTS_PER_ROW = 6;
    /** Steps drawn under the slots; the longest shipped board (Polyjuice) fits. */
    private static final int MAX_STEPS = 14;
    private static final int STEPS_TOP = 40;
    private static final int STEP_H = 9;
    private final IDrawable icon;

    public CauldronBrewingCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.BRASS_CAULDRON_ITEM.get()));
    }

    @Override
    public IRecipeType<BrewProcedure> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("gui.wizards_and_beasts.jei.cauldron_brewing");
    }

    @Override
    public int getWidth() {
        return 176;
    }

    @Override
    public int getHeight() {
        return STEPS_TOP + MAX_STEPS * STEP_H + 12;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, BrewProcedure recipe, IFocusGroup focuses) {
        List<ItemStack> inputs = inputs(recipe);
        for (int i = 0; i < inputs.size(); i++) {
            int x = 1 + (i % SLOTS_PER_ROW) * 18;
            int y = 1 + (i / SLOTS_PER_ROW) * 18;
            builder.addSlot(RecipeIngredientRole.INPUT, x, y).add(inputs.get(i));
        }
        builder.addSlot(RecipeIngredientRole.OUTPUT, 156, 10).add(outputFor(recipe));
    }

    @Override
    public void draw(BrewProcedure recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView slots,
                     GuiGraphics graphics, double mouseX, double mouseY) {
        net.minecraft.client.gui.Font font = net.minecraft.client.Minecraft.getInstance().font;
        List<BrewStep> steps = recipe.steps();
        for (int i = 0; i < steps.size() && i < MAX_STEPS; i++) {
            BrewStep step = steps.get(i);
            String line = (i + 1) + ". " + at.koopro.wizardsandbeasts.brew.page.BrewStepText.line(step).getString();
            graphics.drawString(font, at.koopro.wizardsandbeasts.client.gui.ui.UiText.fit(font, line, getWidth() - 4),
                    1, STEPS_TOP + i * STEP_H, step.critical() ? 0xFF8E2320 : 0xFF404040, false);
        }
        graphics.drawString(font, at.koopro.wizardsandbeasts.client.gui.ui.UiText.fit(font,
                at.koopro.wizardsandbeasts.brew.page.BrewStepText.grade(recipe.grade(), recipe.strictness()).getString(),
                getWidth() - 4), 1, getHeight() - 10, 0xFF606060, false);
    }

    /** One stack per add step, carrying the step's preparation. Tag-named steps (a donor's hair) are skipped. */
    static List<ItemStack> inputs(BrewProcedure recipe) {
        List<ItemStack> out = new ArrayList<>();
        for (BrewStep step : recipe.steps()) {
            if (step.kind() != BrewStep.Kind.ADD) continue;
            String id = step.item().orElse("");
            Identifier key = id.startsWith("#") ? null : Identifier.tryParse(id);
            if (key == null || !BuiltInRegistries.ITEM.containsKey(key)) continue;
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(key), step.count());
            if (step.prep() != PrepForm.RAW) stack.set(ModDataComponents.PREP_FORM.get(), step.prep());
            out.add(stack);
        }
        return out;
    }

    private static ItemStack outputFor(BrewProcedure recipe) {
        Brew brew = ClientBrewData.brew(recipe.brew());
        return brew == null ? ItemStack.EMPTY : BrewItem.of(brew);
    }

    /** The stacks this recipe names, for the hiding pass. */
    static List<ItemStack> displayedStacks(BrewProcedure recipe) {
        List<ItemStack> stacks = new ArrayList<>(inputs(recipe));
        stacks.add(outputFor(recipe));
        return stacks;
    }
}
