package at.koopro.wizardsandbeasts.datagen;

import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeBuilder;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.data.recipes.SingleItemRecipeBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.block.location.DiagonAlleyBlocks;
import at.koopro.wizardsandbeasts.block.location.GringottsBlocks;
import at.koopro.wizardsandbeasts.block.location.HogsmeadeBlocks;
import at.koopro.wizardsandbeasts.block.location.HogwartsBlocks;
import at.koopro.wizardsandbeasts.block.location.LocationBlockHelper.SlabSet;
import at.koopro.wizardsandbeasts.block.location.LocationBlockHelper.StairSet;
import at.koopro.wizardsandbeasts.block.location.LocationBlockHelper.VariantSet;
import at.koopro.wizardsandbeasts.block.location.MinistryBlocks;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.condition.ModuleEnabledCondition;
import at.koopro.wizardsandbeasts.registry.ArchitectureBlocks;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.registry.WoodBoats;
import at.koopro.wizardsandbeasts.registry.WoodFittings;
import at.koopro.wizardsandbeasts.registry.WoodSet;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import at.koopro.wizardsandbeasts.registry.ConsumableItemRegistry;
import at.koopro.wizardsandbeasts.registry.CurrencyItemRegistry;
import at.koopro.wizardsandbeasts.registry.MiscItemRegistry;
import at.koopro.wizardsandbeasts.registry.TrinketItemRegistry;

public class ModRecipeProvider extends RecipeProvider {

    /**
     * Conditional output for location-block recipes — gated behind {@link Module#STRUCTURES}.
     * Set before {@link #generateLocationBlockRecipes()} runs; the location-only helpers below
     * save through this so the whole decorative set toggles with the module.
     */
    private RecipeOutput structureSink;

    /**
     * One conditional {@link RecipeOutput} per module, built on demand. A recipe saved through
     * {@code sink(module)} carries a {@link ModuleEnabledCondition}, so switching the module off removes
     * the recipe from the book instead of leaving a craft that produces unreachable content.
     */
    private final Map<Module, RecipeOutput> sinks = new EnumMap<>(Module.class);

    public ModRecipeProvider(HolderLookup.Provider registries, RecipeOutput output) {
        super(registries, output);
    }

    private RecipeOutput sink(Module module) {
        return sinks.computeIfAbsent(module, m -> output.withConditions(new ModuleEnabledCondition(m)));
    }

    @Override
    protected void buildRecipes() {
        for (WoodSet woodSet : ModBlocks.ALL_WOOD_SETS) {
            generateWoodRecipes(woodSet);
        }
        WoodFittings.WOODS.forEach(this::generateFittingRecipes);
        for (WoodBoats.Boats boats : WoodBoats.ALL) {
            generateBoatRecipes(boats);
        }
        generateConsumableRecipes();
        structureSink = output.withConditions(new ModuleEnabledCondition(Module.STRUCTURES));
        generateLocationBlockRecipes();
        generateArchitectureRecipes();
    }

    private void generateWoodRecipes(WoodSet woodSet) {
        Block log = woodSet.log().get();
        Block strippedLog = woodSet.strippedLog().get();
        Block woodBlock = woodSet.wood().get();
        Block strippedWood = woodSet.strippedWood().get();
        Block planks = woodSet.planks().get();
        Block slab = woodSet.slab().get();
        Block stairs = woodSet.stairs().get();
        RecipeOutput sink = sink(Module.WANDWOOD);

        planksFromLog(planks, log);
        planksFromLog(planks, strippedLog);
        planksFromLog(planks, woodBlock);
        planksFromLog(planks, strippedWood);

        // Inlined rather than calling the inherited woodFromLogs/slab helpers: those save straight to
        // this.output, which is the ungated sink. Bodies match vanilla exactly so the recipes are unchanged
        // apart from carrying the condition.
        woodFromLogs(woodBlock, log, sink);
        woodFromLogs(strippedWood, strippedLog, sink);

        slabBuilder(RecipeCategory.BUILDING_BLOCKS, slab, Ingredient.of(planks))
                .unlockedBy(getHasName(planks), has(planks))
                .save(sink);
        stairBuilder(stairs, Ingredient.of(planks))
                .unlockedBy("has_planks", has(planks))
                .save(sink);
    }

    /** The shaped pieces of a wood, with vanilla's patterns, counts and recipe-book groups. */
    private void generateFittingRecipes(WoodFittings.Fittings f) {
        Block planks = f.wood().planks().get();
        Ingredient wood = Ingredient.of(planks);
        saveWooden(doorBuilder(f.door().get(), wood).group("wooden_door"), planks);
        saveWooden(trapdoorBuilder(f.trapdoor().get(), wood).group("wooden_trapdoor"), planks);
        saveWooden(fenceBuilder(f.fence().get(), wood).group("wooden_fence"), planks);
        saveWooden(fenceGateBuilder(f.gate().get(), wood).group("wooden_fence_gate"), planks);
        saveWooden(buttonBuilder(f.button().get(), wood).group("wooden_button"), planks);
        saveWooden(pressurePlateBuilder(RecipeCategory.REDSTONE, f.plate().get(), wood).group("wooden_pressure_plate"),
                planks);
        saveWooden(signBuilder(f.signItem().get(), wood).group("wooden_sign"), planks);
        Block strippedLog = f.wood().strippedLog().get();
        shaped(RecipeCategory.DECORATIONS, f.hangingSignItem().get(), 6)
                .group("hanging_sign")
                .define('#', strippedLog)
                .define('X', Items.IRON_CHAIN)
                .pattern("X X")
                .pattern("###")
                .pattern("###")
                .unlockedBy("has_stripped_logs", has(strippedLog))
                .save(sink(Module.WANDWOOD));
        shaped(RecipeCategory.DECORATIONS, f.shelf().get(), 6)
                .group("shelf")
                .define('#', strippedLog)
                .pattern("###")
                .pattern("   ")
                .pattern("###")
                .unlockedBy("has_stripped_logs", has(strippedLog))
                .save(sink(Module.WANDWOOD));
    }

    private void saveWooden(RecipeBuilder recipe, Block planks) {
        recipe.unlockedBy("has_planks", has(planks)).save(sink(Module.WANDWOOD));
    }

    private void generateBoatRecipes(WoodBoats.Boats boats) {
        Item boat = boats.boatItem().get();
        shaped(RecipeCategory.TRANSPORTATION, boat)
                .define('#', BuiltInRegistries.ITEM.getValue(
                        Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, boats.wood() + "_planks")))
                .pattern("# #")
                .pattern("###")
                .group("boat")
                .unlockedBy("in_water", insideOf(Blocks.WATER))
                .save(sink(Module.WANDWOOD));
        shapeless(RecipeCategory.TRANSPORTATION, boats.chestBoatItem().get())
                .requires(Blocks.CHEST)
                .requires(boat)
                .group("chest_boat")
                .unlockedBy("has_boat", has(ItemTags.BOATS))
                .save(sink(Module.WANDWOOD));
    }

    private void woodFromLogs(Block result, Block log, RecipeOutput sink) {
        shaped(RecipeCategory.BUILDING_BLOCKS, result, 3)
                .define('#', log)
                .pattern("##")
                .pattern("##")
                .group("bark")
                .unlockedBy("has_log", has(log))
                .save(sink);
    }

    private void planksFromLog(Block planks, Block log) {
        ShapelessRecipeBuilder.shapeless(registries.lookupOrThrow(Registries.ITEM), RecipeCategory.BUILDING_BLOCKS, planks, 4)
                .requires(log)
                .group("planks")
                .unlockedBy("has_log", has(log))
                .save(sink(Module.WANDWOOD), getConversionRecipeName(planks, log));
    }

    private void generateConsumableRecipes() {
        ShapelessRecipeBuilder.shapeless(registries.lookupOrThrow(Registries.ITEM), RecipeCategory.MISC, CurrencyItemRegistry.SICKLE.get(), CurrencyHelper.SICKLES_PER_GALLEON)
                .requires(CurrencyItemRegistry.GALLEON.get())
                .unlockedBy("has_galleon", has(CurrencyItemRegistry.GALLEON.get()))
                .save(sink(Module.GRINGOTTS), "wizards_and_beasts:currency/galleon_to_sickle");

        ShapelessRecipeBuilder.shapeless(registries.lookupOrThrow(Registries.ITEM), RecipeCategory.MISC, CurrencyItemRegistry.KNUT.get(), CurrencyHelper.KNUTS_PER_SICKLE)
                .requires(CurrencyItemRegistry.SICKLE.get())
                .unlockedBy("has_sickle", has(CurrencyItemRegistry.SICKLE.get()))
                .save(sink(Module.GRINGOTTS), "wizards_and_beasts:currency/sickle_to_knut");

        ShapelessRecipeBuilder.shapeless(registries.lookupOrThrow(Registries.ITEM), RecipeCategory.FOOD, ConsumableItemRegistry.TREACLE_TART.get())
                .requires(Items.WHEAT)
                .requires(Items.SUGAR)
                .requires(Items.EGG)
                .unlockedBy("has_sugar", has(Items.SUGAR))
                .save(sink(Module.WIZARDING_FOOD));

        ShapelessRecipeBuilder.shapeless(registries.lookupOrThrow(Registries.ITEM), RecipeCategory.FOOD, ConsumableItemRegistry.PUMPKIN_PASTY.get(), 2)
                .requires(Items.PUMPKIN)
                .requires(Items.WHEAT)
                .requires(Items.SUGAR)
                .unlockedBy("has_pumpkin", has(Items.PUMPKIN))
                .save(sink(Module.WIZARDING_FOOD));

        ShapelessRecipeBuilder.shapeless(registries.lookupOrThrow(Registries.ITEM), RecipeCategory.FOOD, ConsumableItemRegistry.FIZZING_WHIZZBEE.get(), 2)
                .requires(Items.HONEYCOMB)
                .requires(Items.SUGAR)
                .unlockedBy("has_honeycomb", has(Items.HONEYCOMB))
                .save(sink(Module.WIZARDING_FOOD));

        ShapelessRecipeBuilder.shapeless(registries.lookupOrThrow(Registries.ITEM), RecipeCategory.FOOD, ConsumableItemRegistry.PEPPERMINT_TOAD.get(), 2)
                .requires(Items.COCOA_BEANS)
                .requires(Items.SUGAR)
                .unlockedBy("has_cocoa_beans", has(Items.COCOA_BEANS))
                .save(sink(Module.WIZARDING_FOOD));

        ShapelessRecipeBuilder.shapeless(registries.lookupOrThrow(Registries.ITEM), RecipeCategory.MISC, MiscItemRegistry.FLOO_POWDER.get(), 8)
                .requires(Items.BLAZE_POWDER)
                .requires(Items.GRAY_DYE)
                .requires(Items.GLOWSTONE_DUST)
                .unlockedBy("has_blaze_powder", has(Items.BLAZE_POWDER))
                .save(sink(Module.FLOO_NETWORK));

        ShapedRecipeBuilder.shaped(registries.lookupOrThrow(Registries.ITEM), RecipeCategory.TOOLS, MiscItemRegistry.DELUMINATOR.get())
                .pattern(" IT")
                .pattern("IRI")
                .pattern(" II")
                .define('I', Items.IRON_INGOT)
                .define('T', Items.TORCH)
                .define('R', Items.REDSTONE)
                .unlockedBy("has_redstone", has(Items.REDSTONE))
                .save(sink(Module.ARTEFACTS));

        ShapedRecipeBuilder.shaped(registries.lookupOrThrow(Registries.ITEM), RecipeCategory.TOOLS, TrinketItemRegistry.REMEMBRALL.get())
                .pattern(" G ")
                .pattern("GRG")
                .pattern(" G ")
                .define('G', Items.GLASS)
                .define('R', Items.REDSTONE)
                .unlockedBy("has_redstone", has(Items.REDSTONE))
                .save(sink(Module.ARTEFACTS));

        ShapedRecipeBuilder.shaped(registries.lookupOrThrow(Registries.ITEM), RecipeCategory.TOOLS, TrinketItemRegistry.OMNI_OCULARS.get())
                .pattern("ALA")
                .pattern("ASA")
                .pattern("AAA")
                .define('A', Items.AMETHYST_SHARD)
                .define('L', Items.LEATHER)
                .define('S', Items.SPYGLASS)
                .unlockedBy("has_spyglass", has(Items.SPYGLASS))
                .save(sink(Module.ARTEFACTS));

        ShapedRecipeBuilder.shaped(registries.lookupOrThrow(Registries.ITEM), RecipeCategory.MISC, ConsumableItemRegistry.FAMOUS_WIZARD_CARD.get(), 2)
                .pattern("PI")
                .pattern("PG")
                .define('P', Items.PAPER)
                .define('I', MiscItemRegistry.INK_BOTTLE.get())
                .define('G', CurrencyItemRegistry.KNUT.get())
                .unlockedBy("has_paper", has(Items.PAPER))
                .save(sink(Module.WIZARDING_FOOD));

        // Duelling dummy. Ungated on purpose: it is a practice target for whatever the server has
        // switched on, so gating it behind one module would hide it from the very setups it helps.
        ShapedRecipeBuilder.shaped(registries.lookupOrThrow(Registries.ITEM), RecipeCategory.MISC,
                        MiscItemRegistry.DUELLING_DUMMY.get())
                .pattern(" W ")
                .pattern("SHS")
                .pattern(" S ")
                .define('W', Items.WHITE_WOOL)
                .define('H', Items.HAY_BLOCK)
                .define('S', Items.STICK)
                .unlockedBy("has_hay_block", has(Items.HAY_BLOCK))
                .save(output);
    }

    // ─── Location decorative blocks ─────────────────────────────────────────────
    // Base recipes follow the ingredient hints authored on each block field; every slab/stairs/wall
    // variant also gets crafting recipes plus stonecutter shortcuts from its own base.

    private void generateLocationBlockRecipes() {
        // ── Ministry of Magic ──
        tinted(MinistryBlocks.MINISTRY_BLACK_MARBLE.base().get(), 8, Items.BLACK_DYE, Items.BLACKSTONE);
        craftVariants(MinistryBlocks.MINISTRY_BLACK_MARBLE);
        boxFrom(MinistryBlocks.MINISTRY_BLACK_MARBLE_TILES.base().get(), MinistryBlocks.MINISTRY_BLACK_MARBLE.base().get());
        craftStairSet(MinistryBlocks.MINISTRY_BLACK_MARBLE_TILES);
        stonecut(MinistryBlocks.MINISTRY_BLACK_MARBLE_TILES.base().get(), 1, MinistryBlocks.MINISTRY_BLACK_MARBLE.base().get());
        pillarFrom(MinistryBlocks.MINISTRY_BLACK_MARBLE_PILLAR.block().get(), MinistryBlocks.MINISTRY_BLACK_MARBLE.base().get());
        stonecut(MinistryBlocks.MINISTRY_BLACK_MARBLE_PILLAR.block().get(), 1, MinistryBlocks.MINISTRY_BLACK_MARBLE.base().get());

        tinted(MinistryBlocks.MINISTRY_GILDED_BLACK_MARBLE.base().get(), 8, Items.GOLD_INGOT, Items.BLACKSTONE);
        craftVariants(MinistryBlocks.MINISTRY_GILDED_BLACK_MARBLE);
        combine(MinistryBlocks.MINISTRY_GILDED_TRIM.block().get(), 1, Items.GOLD_INGOT, MinistryBlocks.MINISTRY_BLACK_MARBLE.base().get());

        boxFrom(MinistryBlocks.MINISTRY_DARK_TILE.base().get(), Items.DEEPSLATE_TILES);
        craftStairSet(MinistryBlocks.MINISTRY_DARK_TILE);
        alt2x2(MinistryBlocks.MINISTRY_FLOOR_TILE.base().get(), 4, Items.QUARTZ_BLOCK, Items.DIORITE);
        craftSlabSet(MinistryBlocks.MINISTRY_FLOOR_TILE);
        tinted(MinistryBlocks.MINISTRY_WALL_PANEL.block().get(), 8, Items.GOLD_NUGGET, Items.POLISHED_DEEPSLATE);

        // ── Hogwarts Castle ──
        tinted(HogwartsBlocks.HOGWARTS_STONE.base().get(), 8, Items.COBBLESTONE, Items.STONE);
        craftVariants(HogwartsBlocks.HOGWARTS_STONE);
        boxFrom(HogwartsBlocks.HOGWARTS_STONE_BRICKS.base().get(), HogwartsBlocks.HOGWARTS_STONE.base().get());
        craftVariants(HogwartsBlocks.HOGWARTS_STONE_BRICKS);
        stonecut(HogwartsBlocks.HOGWARTS_STONE_BRICKS.base().get(), 1, HogwartsBlocks.HOGWARTS_STONE.base().get());
        smelt(HogwartsBlocks.HOGWARTS_CRACKED_STONE_BRICKS.block().get(), HogwartsBlocks.HOGWARTS_STONE_BRICKS.base().get());
        mossy(HogwartsBlocks.HOGWARTS_MOSSY_STONE_BRICKS.base().get(), HogwartsBlocks.HOGWARTS_STONE_BRICKS.base().get(), Items.VINE);
        craftVariants(HogwartsBlocks.HOGWARTS_MOSSY_STONE_BRICKS);
        pillarFrom(HogwartsBlocks.HOGWARTS_STONE_PILLAR.block().get(), HogwartsBlocks.HOGWARTS_STONE.base().get());
        stonecut(HogwartsBlocks.HOGWARTS_STONE_PILLAR.block().get(), 1, HogwartsBlocks.HOGWARTS_STONE.base().get());
        alt2x2(HogwartsBlocks.HOGWARTS_DARK_STONE.base().get(), 4, Items.DEEPSLATE, HogwartsBlocks.HOGWARTS_STONE.base().get());
        craftVariants(HogwartsBlocks.HOGWARTS_DARK_STONE);
        // Thin slabs laid in a square: the same square of full stone is already the stone bricks.
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.BUILDING_BLOCKS, HogwartsBlocks.HOGWARTS_FLAGSTONE.base().get(), 2)
                .pattern("##")
                .pattern("##")
                .define('#', HogwartsBlocks.HOGWARTS_STONE.slab().get())
                .unlockedBy("has_hogwarts_stone_slab", has(HogwartsBlocks.HOGWARTS_STONE.slab().get()))
                .save(structureSink);
        craftSlabSet(HogwartsBlocks.HOGWARTS_FLAGSTONE);
        alt2x2(HogwartsBlocks.HOGWARTS_FLOOR_TILE.base().get(), 4, Items.QUARTZ_BLOCK, HogwartsBlocks.HOGWARTS_STONE.base().get());
        craftSlabSet(HogwartsBlocks.HOGWARTS_FLOOR_TILE);
        alt2x2(HogwartsBlocks.ENCHANTED_CEILING_TILE.block().get(), 4, Items.LAPIS_LAZULI, Items.QUARTZ);

        // ── Diagon Alley ──
        alt2x2(DiagonAlleyBlocks.DIAGON_BRICK.base().get(), 4, Items.BRICKS, Items.TERRACOTTA);
        craftVariants(DiagonAlleyBlocks.DIAGON_BRICK);
        boxFrom(DiagonAlleyBlocks.DIAGON_BRICK_TILES.base().get(), DiagonAlleyBlocks.DIAGON_BRICK.base().get());
        craftStairSet(DiagonAlleyBlocks.DIAGON_BRICK_TILES);
        stonecut(DiagonAlleyBlocks.DIAGON_BRICK_TILES.base().get(), 1, DiagonAlleyBlocks.DIAGON_BRICK.base().get());
        smelt(DiagonAlleyBlocks.DIAGON_WORN_BRICK.base().get(), DiagonAlleyBlocks.DIAGON_BRICK.base().get());
        craftVariants(DiagonAlleyBlocks.DIAGON_WORN_BRICK);
        tinted(DiagonAlleyBlocks.DIAGON_COBBLESTONE.base().get(), 8, Items.FLINT, Items.COBBLESTONE);
        craftVariants(DiagonAlleyBlocks.DIAGON_COBBLESTONE);
        combine(DiagonAlleyBlocks.DIAGON_SHOPFRONT_WOOD.base().get(), 1, Items.DARK_OAK_LOG, Items.COPPER_INGOT);
        craftStairSet(DiagonAlleyBlocks.DIAGON_SHOPFRONT_WOOD);
        combine(DiagonAlleyBlocks.DIAGON_SHOPFRONT_PLANKS.base().get(), 1, Items.DARK_OAK_PLANKS, Items.COPPER_INGOT);
        craftStairSet(DiagonAlleyBlocks.DIAGON_SHOPFRONT_PLANKS);
        tinted(DiagonAlleyBlocks.DIAGON_PAINTED_WOOD_GREEN.base().get(), 8, Items.GREEN_DYE, Items.OAK_PLANKS);
        craftStairSet(DiagonAlleyBlocks.DIAGON_PAINTED_WOOD_GREEN);
        tinted(DiagonAlleyBlocks.DIAGON_PAINTED_WOOD_PURPLE.base().get(), 8, Items.PURPLE_DYE, Items.OAK_PLANKS);
        craftStairSet(DiagonAlleyBlocks.DIAGON_PAINTED_WOOD_PURPLE);
        alt2x2(DiagonAlleyBlocks.DIAGON_STREET_STONE.get(), 4, Items.STONE_BRICKS, Items.GRAVEL);
        slabFrom(DiagonAlleyBlocks.DIAGON_STREET_STONE_SLAB.get(), DiagonAlleyBlocks.DIAGON_STREET_STONE.get());
        stonecut(DiagonAlleyBlocks.DIAGON_STREET_STONE_SLAB.get(), 2, DiagonAlleyBlocks.DIAGON_STREET_STONE.get());
        pressurePlateFrom(DiagonAlleyBlocks.DIAGON_STREET_STONE_PRESSURE_PLATE.get(), DiagonAlleyBlocks.DIAGON_STREET_STONE.get());

        // ── Hogsmeade ──
        alt2x2(HogsmeadeBlocks.HOGSMEADE_STONE.base().get(), 4, Items.STONE, Items.ANDESITE);
        craftVariants(HogsmeadeBlocks.HOGSMEADE_STONE);
        boxFrom(HogsmeadeBlocks.HOGSMEADE_STONE_BRICKS.base().get(), HogsmeadeBlocks.HOGSMEADE_STONE.base().get());
        craftVariants(HogsmeadeBlocks.HOGSMEADE_STONE_BRICKS);
        stonecut(HogsmeadeBlocks.HOGSMEADE_STONE_BRICKS.base().get(), 1, HogsmeadeBlocks.HOGSMEADE_STONE.base().get());
        smelt(HogsmeadeBlocks.HOGSMEADE_WORN_STONE.base().get(), HogsmeadeBlocks.HOGSMEADE_STONE.base().get());
        craftVariants(HogsmeadeBlocks.HOGSMEADE_WORN_STONE);
        combine(HogsmeadeBlocks.THREE_BROOMSTICKS_TIMBER.base().get(), 1, Items.DARK_OAK_LOG, Items.IRON_NUGGET);
        craftStairSet(HogsmeadeBlocks.THREE_BROOMSTICKS_TIMBER);
        tinted(HogsmeadeBlocks.THREE_BROOMSTICKS_PLANKS.base().get(), 8, Items.CHARCOAL, Items.DARK_OAK_PLANKS);
        craftStairSet(HogsmeadeBlocks.THREE_BROOMSTICKS_PLANKS);
        tinted(HogsmeadeBlocks.HONEYDUKES_PASTEL_PINK.base().get(), 8, Items.PINK_DYE, Items.QUARTZ_BLOCK);
        craftStairSet(HogsmeadeBlocks.HONEYDUKES_PASTEL_PINK);
        tinted(HogsmeadeBlocks.HONEYDUKES_PASTEL_YELLOW.base().get(), 8, Items.YELLOW_DYE, Items.QUARTZ_BLOCK);
        craftStairSet(HogsmeadeBlocks.HONEYDUKES_PASTEL_YELLOW);
        combine(HogsmeadeBlocks.HOGSMEADE_ROOF_TILE.base().get(), 2, Items.STONE, Items.COBBLESTONE_SLAB);
        craftStairSet(HogsmeadeBlocks.HOGSMEADE_ROOF_TILE);
        alt2x2(HogsmeadeBlocks.HOGSMEADE_CHIMNEY_BRICK.base().get(), 4, Items.BRICKS, Items.RED_TERRACOTTA);
        craftVariants(HogsmeadeBlocks.HOGSMEADE_CHIMNEY_BRICK);

        // ── Gringotts Bank ──
        alt2x2(GringottsBlocks.GRINGOTTS_WHITE_MARBLE.base().get(), 4, Items.QUARTZ_BLOCK, Items.CALCITE);
        craftVariants(GringottsBlocks.GRINGOTTS_WHITE_MARBLE);
        pillarFrom(GringottsBlocks.GRINGOTTS_WHITE_MARBLE_PILLAR.block().get(), GringottsBlocks.GRINGOTTS_WHITE_MARBLE.base().get());
        stonecut(GringottsBlocks.GRINGOTTS_WHITE_MARBLE_PILLAR.block().get(), 1, GringottsBlocks.GRINGOTTS_WHITE_MARBLE.base().get());
        boxFrom(GringottsBlocks.GRINGOTTS_WHITE_MARBLE_TILES.base().get(), GringottsBlocks.GRINGOTTS_WHITE_MARBLE.base().get());
        craftStairSet(GringottsBlocks.GRINGOTTS_WHITE_MARBLE_TILES);
        stonecut(GringottsBlocks.GRINGOTTS_WHITE_MARBLE_TILES.base().get(), 1, GringottsBlocks.GRINGOTTS_WHITE_MARBLE.base().get());
        alt2x2(GringottsBlocks.GRINGOTTS_PALE_MARBLE.base().get(), 4, Items.CALCITE, Items.DIORITE);
        craftVariants(GringottsBlocks.GRINGOTTS_PALE_MARBLE);
        combine(GringottsBlocks.GRINGOTTS_GOLD_TRIM.block().get(), 1, Items.GOLD_INGOT, GringottsBlocks.GRINGOTTS_WHITE_MARBLE.base().get());
        tinted(GringottsBlocks.GRINGOTTS_IRON_VAULT_STONE.base().get(), 8, Items.IRON_INGOT, Items.STONE);
        craftVariants(GringottsBlocks.GRINGOTTS_IRON_VAULT_STONE);
        boxFrom(GringottsBlocks.GRINGOTTS_VAULT_BRICKS.base().get(), GringottsBlocks.GRINGOTTS_IRON_VAULT_STONE.base().get());
        craftVariants(GringottsBlocks.GRINGOTTS_VAULT_BRICKS);
        stonecut(GringottsBlocks.GRINGOTTS_VAULT_BRICKS.base().get(), 1, GringottsBlocks.GRINGOTTS_IRON_VAULT_STONE.base().get());
        tinted(GringottsBlocks.GRINGOTTS_GOBLIN_STONEWORK.base().get(), 8, Items.GOLD_NUGGET, Items.CHISELED_STONE_BRICKS);
        craftVariants(GringottsBlocks.GRINGOTTS_GOBLIN_STONEWORK);
        alt2x2(GringottsBlocks.GRINGOTTS_COUNTING_FLOOR.base().get(), 4, GringottsBlocks.GRINGOTTS_WHITE_MARBLE.base().get(), Items.GOLD_INGOT);
        craftSlabSet(GringottsBlocks.GRINGOTTS_COUNTING_FLOOR);
    }

    // ─── Architecture: the ruins, Knockturn, the fills, the floors and the roofs ────────────────
    // Cubes and pillars are named here; every slab, stairs and wall follows from its own base.

    private void generateArchitectureRecipes() {
        // ── Ancient ruins ──
        alt2x2(arch("ancient_runestone"), 4, Items.TUFF, Items.STONE);
        cutFrom("ancient_runestone_bricks", arch("ancient_runestone"));
        smelt(arch("ancient_cracked_runestone_bricks"), arch("ancient_runestone_bricks"));
        mossy(arch("ancient_mossy_runestone_bricks"), arch("ancient_runestone_bricks"), Items.VINE);
        carvedFrom("ancient_carved_runestone", arch("ancient_runestone_bricks_slab"), arch("ancient_runestone_bricks"));
        alt2x2(arch("ancient_runic_floor"), 4, arch("ancient_runestone_bricks"), Items.LAPIS_LAZULI);

        // ── Knockturn Alley ──
        tinted(arch("knockturn_slate"), 8, Items.COAL, Items.DEEPSLATE);
        cutFrom("knockturn_polished_slate", arch("knockturn_slate"));
        cutFrom("knockturn_slate_bricks", arch("knockturn_polished_slate"));
        cutFrom("knockturn_slate_tiles", arch("knockturn_slate_bricks"));
        carvedFrom("knockturn_carved_slate", arch("knockturn_slate_bricks_slab"), arch("knockturn_slate_bricks"));

        // ── The old families' carved blocks ──
        carvedFrom("hogwarts_chiseled_stone_bricks", arch("hogwarts_stone_bricks_slab"), arch("hogwarts_stone_bricks"));
        carvedFrom("hogsmeade_chiseled_stone_bricks", arch("hogsmeade_stone_bricks_slab"), arch("hogsmeade_stone_bricks"));
        carvedFrom("ministry_chiseled_black_marble", arch("ministry_black_marble_slab"), arch("ministry_black_marble"));
        carvedFrom("gringotts_chiseled_white_marble", arch("gringotts_white_marble_slab"), arch("gringotts_white_marble"));

        // ── Floors and roofs ──
        alt2x2(arch("ministry_checkered_marble"), 4, arch("ministry_black_marble"), Items.QUARTZ_BLOCK);
        alt2x2(arch("gilt_mosaic_floor"), 4, arch("gringotts_pale_marble"), Items.GOLD_NUGGET);
        tinted(arch("walnut_parquet"), 8, Items.HONEYCOMB, ModBlocks.WALNUT.planks().get());
        alt2x2(arch("slate_roof_tiles"), 4, Items.COBBLED_DEEPSLATE, Items.ANDESITE);
        alt2x2(arch("verdigris_roof_tiles"), 4, Items.COBBLED_DEEPSLATE, Items.COPPER_INGOT);

        // ── The Ministry underground ──
        tinted(arch("ministry_bottle_glaze"), 8, Items.GREEN_DYE, Items.BRICKS);
        tinted(arch("ministry_jade_glaze"), 8, Items.CYAN_DYE, Items.BRICKS);
        tinted(arch("ministry_oxblood_glaze"), 8, Items.RED_DYE, Items.BRICKS);
        cutFrom("ministry_court_paving", arch("ministry_dark_tile"));
        tinted(arch("ministry_peacock_ceiling"), 8, Items.GLOWSTONE_DUST, Items.CYAN_TERRACOTTA);
        tinted(arch("ministry_court_window"), 8, Items.COPPER_INGOT, Items.GLASS);
        tinted(arch("ministry_office_window"), 8, Items.GLOWSTONE_DUST, Items.GLASS);
        tinted(arch("ministry_sunny_window"), 8, Items.SUNFLOWER, Items.GLASS);
        tinted(arch("ministry_rainy_window"), 8, Items.PRISMARINE_SHARD, Items.GLASS);

        generateBuildingPaletteRecipes();
        generateFurnitureRecipes();

        for (ArchitectureBlocks.Piece piece : ArchitectureBlocks.PIECES) {
            shapeFromBase(piece);
        }

        familyPieces("hogwarts_gothic_arch", "hogwarts_stone", "hogwarts_stone");
        familyPillar("ministry_marble", "ministry_black_marble");
        familyPillar("gringotts_marble", "gringotts_white_marble");
        familyPillar("diagon_brick", "diagon_brick");
        familyPillar("hogsmeade_stone", "hogsmeade_stone");
        familyPillar("ancient_runestone", "ancient_runestone");
        familyPillar("knockturn_slate", "knockturn_slate");
        for (String id : List.of("hogsmeade_stone", "diagon_brick", "ancient_runestone", "knockturn_slate",
                "gringotts_pale_marble")) {
            pillarFrom(arch(id + "_pillar"), arch(id));
            stonecut(arch(id + "_pillar"), 1, arch(id));
        }
    }

    /** The three street-house palettes: cheap materials in eights, so a whole house is a day's gathering. */
    private void generateBuildingPaletteRecipes() {
        // ── Timber frame ──
        tinted(arch("lime_daub"), 8, Items.BONE_MEAL, Items.PACKED_MUD);
        tinted(arch("framed_daub"), 8, Items.DARK_OAK_LOG, arch("lime_daub"));
        for (String id : List.of("studded_daub", "braced_daub_left", "braced_daub_right", "cross_braced_daub")) {
            stonecut(arch(id), 1, arch("framed_daub"));
        }
        tinted(arch("oak_wainscot"), 8, Items.STICK, Items.DARK_OAK_PLANKS);
        alt2x2(arch("clay_roof_tiles"), 4, Items.BRICKS, Items.CLAY);
        alt2x2(arch("thatch"), 4, Items.HAY_BLOCK, Items.STRING);
        tinted(arch("thatch_ridge"), 8, Items.STICK, arch("thatch"));
        windowFrom("casement_window", Items.DARK_OAK_PLANKS);
        corbelFrom("oak_corbel", Items.DARK_OAK_PLANKS);

        // ── Scottish stone ──
        tinted(arch("harling"), 8, Items.BONE_MEAL, Items.GRAVEL);
        alt2x2(arch("granite_rubble"), 4, Items.COBBLESTONE, Items.ANDESITE);
        windowFrom("stone_framed_window", arch("granite_rubble"));
        corbelFrom("granite_corbel", arch("granite_rubble"));

        // ── London terrace ──
        alt2x2(arch("stock_brick"), 4, Items.BRICKS, Items.SAND);
        tinted(arch("green_shopfront_panel"), 8, Items.STICK, arch("diagon_painted_wood_green"));
        boxFrom(arch("green_shopfront_cornice"), arch("green_shopfront_panel"));
        alt2x2(arch("stucco_cornice"), 4, Items.SMOOTH_SANDSTONE, Items.BONE_MEAL);
        papered("crimson_damask_wallpaper", Items.RED_DYE);
        papered("bottle_damask_wallpaper", Items.GREEN_DYE);
        alt2x2(arch("encaustic_floor"), 4, Items.TERRACOTTA, Items.BLACK_TERRACOTTA);
        windowFrom("sash_window", Items.BIRCH_PLANKS);
        windowFrom("green_shop_window", arch("green_shopfront_panel"));
        corbelFrom("green_shopfront_corbel", arch("green_shopfront_panel"));
    }

    private void generateFurnitureRecipes() {
        for (FurnitureRecipes.Shaped recipe : FurnitureRecipes.ALL) {
            ShapedRecipeBuilder builder = ShapedRecipeBuilder.shaped(items(), RecipeCategory.DECORATIONS,
                    item("wb:" + recipe.id()), recipe.count());
            recipe.rows().forEach(builder::pattern);
            for (String key : recipe.keys()) {
                Item ingredient = item(key.substring(2));
                builder.define(key.charAt(0), ingredient).unlockedBy("has_" + path(ingredient), has(ingredient));
            }
            builder.save(structureSink);
        }
    }

    /** An item by id, {@code wb:} for ours; a misspelt id stops datagen. */
    private static Item item(String id) {
        Identifier key = id.startsWith("wb:")
                ? Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, id.substring(3))
                : Identifier.withDefaultNamespace(id);
        return BuiltInRegistries.ITEM.getOptional(key)
                .orElseThrow(() -> new IllegalArgumentException("No item " + key));
    }

    /** Six framed panes: four of the frame's material beside two glass. */
    private void windowFrom(String id, ItemLike frame) {
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.DECORATIONS, arch(id), 6)
                .pattern("FGF")
                .pattern("FGF")
                .define('F', frame)
                .define('G', Items.GLASS)
                .unlockedBy("has_glass", has(Items.GLASS))
                .save(structureSink);
    }

    /** Paper hung on boards, in one colour. */
    private void papered(String id, ItemLike dye) {
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.BUILDING_BLOCKS, arch(id), 6)
                .pattern("PPP")
                .pattern("#D#")
                .pattern("###")
                .define('P', Items.PAPER)
                .define('#', Items.OAK_PLANKS)
                .define('D', dye)
                .unlockedBy("has_paper", has(Items.PAPER))
                .save(structureSink);
    }

    /** A bracket's own outline, upside down stairs: wide at the top, narrow at the wall. */
    private void corbelFrom(String id, ItemLike from) {
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.DECORATIONS, arch(id), 4)
                .pattern("##")
                .pattern("# ")
                .define('#', from)
                .unlockedBy("has_" + path(from), has(from))
                .save(structureSink);
    }

    /** A registered block of ours by id; a misspelt id stops datagen instead of writing a recipe for air. */
    private static Block arch(String id) {
        return BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, id))
                .orElseThrow(() -> new IllegalArgumentException("No block " + id));
    }

    private void shapeFromBase(ArchitectureBlocks.Piece piece) {
        Block block = piece.block().get();
        Block base = piece.base().get();
        switch (piece.shape()) {
            case SLAB -> slabFrom(block, base);
            case STAIRS -> stairBuilder(block, Ingredient.of(base)).unlockedBy("has_" + path(base), has(base))
                    .save(structureSink);
            case WALL -> wallShaped(block, base);
            case CUBE, PILLAR -> {
                return;
            }
        }
        if (!piece.wood()) {
            stonecut(block, piece.shape() == ArchitectureBlocks.Shape.SLAB ? 2 : 1, base);
        }
    }

    /** The next cut of a stone: 2x2 at the table, one for one at the stonecutter. */
    private void cutFrom(String id, Block from) {
        boxFrom(arch(id), from);
        stonecut(arch(id), 1, from);
    }

    /** Vanilla's chiseled shape, two slabs stacked, or one block at the stonecutter. */
    private void carvedFrom(String id, Block slab, Block base) {
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.BUILDING_BLOCKS, arch(id))
                .pattern("#")
                .pattern("#")
                .define('#', slab)
                .unlockedBy("has_" + path(slab), has(slab))
                .save(structureSink);
        stonecut(arch(id), 1, base);
    }

    private void familyPillar(String family, String base) {
        familyPieces(family + "_gothic_arch", family, base);
    }

    /** A family's arch, column and balustrade, from its stone and its pillar. */
    private void familyPieces(String archId, String family, String baseId) {
        Block base = arch(baseId);
        Block pillar = arch(baseId + "_pillar");
        Block archBlock = arch(archId);
        Block column = arch(family + "_column");
        Block balustrade = arch(family + "_balustrade");
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.BUILDING_BLOCKS, archBlock, 5)
                .pattern("###")
                .pattern("# #")
                .define('#', base)
                .unlockedBy("has_" + path(base), has(base))
                .save(structureSink);
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.BUILDING_BLOCKS, column, 3)
                .pattern("#")
                .pattern("#")
                .pattern("#")
                .define('#', pillar)
                .unlockedBy("has_" + path(pillar), has(pillar))
                .save(structureSink);
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.BUILDING_BLOCKS, balustrade, 6)
                .pattern("#P#")
                .pattern("#P#")
                .define('#', base)
                .define('P', pillar)
                .unlockedBy("has_" + path(base), has(base))
                .save(structureSink);
        stonecut(archBlock, 1, base);
        stonecut(column, 1, base);
        stonecut(balustrade, 1, base);
    }

    // --- crafting/stonecutter helpers for the variant records ---

    private void craftVariants(VariantSet set) {
        Block base = set.base().get();
        Block slab = set.slab().get();
        Block stairs = set.stairs().get();
        Block wall = set.wall().get();
        slabFrom(slab, base);
        stairBuilder(stairs, Ingredient.of(base)).unlockedBy("has_" + path(base), has(base)).save(structureSink);
        wallShaped(wall, base);
        stonecut(slab, 2, base);
        stonecut(stairs, 1, base);
        stonecut(wall, 1, base);
    }

    private void craftStairSet(StairSet set) {
        Block base = set.base().get();
        Block slab = set.slab().get();
        Block stairs = set.stairs().get();
        slabFrom(slab, base);
        stairBuilder(stairs, Ingredient.of(base)).unlockedBy("has_" + path(base), has(base)).save(structureSink);
        stonecut(slab, 2, base);
        stonecut(stairs, 1, base);
    }

    private void craftSlabSet(SlabSet set) {
        Block base = set.base().get();
        Block slab = set.slab().get();
        slabFrom(slab, base);
        stonecut(slab, 2, base);
    }

    /** Gated slab recipe (3-wide → 6), replacing the builtin {@code slab()} so output routes through the module sink. */
    private void slabFrom(ItemLike slab, ItemLike base) {
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.BUILDING_BLOCKS, slab, 6)
                .pattern("###")
                .define('#', base)
                .unlockedBy("has_" + path(base), has(base))
                .save(structureSink);
    }

    /** Gated pressure-plate recipe (two-wide → 1), routed through the module sink. */
    private void pressurePlateFrom(ItemLike plate, ItemLike base) {
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.REDSTONE, plate, 1)
                .pattern("##")
                .define('#', base)
                .unlockedBy("has_" + path(base), has(base))
                .save(structureSink);
    }

    // --- primitive recipe builders ---

    /** 3x3: eight {@code surround} ringing one {@code accent} → {@code count} result. */
    private void tinted(ItemLike result, int count, ItemLike accent, ItemLike surround) {
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.BUILDING_BLOCKS, result, count)
                .pattern("###")
                .pattern("#X#")
                .pattern("###")
                .define('#', surround)
                .define('X', accent)
                .unlockedBy("has_" + path(surround), has(surround))
                .save(structureSink);
    }

    /** 2x2 checker of {@code a}/{@code b} → {@code count} result. */
    private void alt2x2(ItemLike result, int count, ItemLike a, ItemLike b) {
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.BUILDING_BLOCKS, result, count)
                .pattern("AB")
                .pattern("BA")
                .define('A', a)
                .define('B', b)
                .unlockedBy("has_" + path(a), has(a))
                .save(structureSink);
    }

    /** 2x2 of one ingredient → 4 result (the brick/tile densification pattern). */
    private void boxFrom(ItemLike result, ItemLike from) {
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.BUILDING_BLOCKS, result, 4)
                .pattern("##")
                .pattern("##")
                .define('#', from)
                .unlockedBy("has_" + path(from), has(from))
                .save(structureSink);
    }

    /** Two stacked ingredients → 2 pillar. */
    private void pillarFrom(ItemLike result, ItemLike from) {
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.BUILDING_BLOCKS, result, 2)
                .pattern("#")
                .pattern("#")
                .define('#', from)
                .unlockedBy("has_" + path(from), has(from))
                .save(structureSink);
    }

    /** Six-wall shaped recipe (two rows of three). */
    private void wallShaped(ItemLike wall, ItemLike from) {
        ShapedRecipeBuilder.shaped(items(), RecipeCategory.BUILDING_BLOCKS, wall, 6)
                .pattern("###")
                .pattern("###")
                .define('#', from)
                .unlockedBy("has_" + path(from), has(from))
                .save(structureSink);
    }

    private void combine(ItemLike result, int count, ItemLike a, ItemLike b) {
        ShapelessRecipeBuilder.shapeless(items(), RecipeCategory.BUILDING_BLOCKS, result, count)
                .requires(a)
                .requires(b)
                .unlockedBy("has_" + path(a), has(a))
                .save(structureSink);
    }

    private void mossy(ItemLike result, ItemLike base, ItemLike moss) {
        ShapelessRecipeBuilder.shapeless(items(), RecipeCategory.BUILDING_BLOCKS, result)
                .requires(base)
                .requires(moss)
                .unlockedBy("has_" + path(base), has(base))
                .save(structureSink);
    }

    private void smelt(ItemLike result, ItemLike from) {
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(from), RecipeCategory.BUILDING_BLOCKS, result, 0.1f, 200)
                .unlockedBy("has_" + path(from), has(from))
                .save(structureSink, recipeId(path(result) + "_from_smelting"));
    }

    private void stonecut(ItemLike result, int count, ItemLike from) {
        SingleItemRecipeBuilder.stonecutting(Ingredient.of(from), RecipeCategory.BUILDING_BLOCKS, result, count)
                .unlockedBy("has_" + path(from), has(from))
                .save(structureSink, recipeId("stonecutting/" + path(result) + "_from_" + path(from)));
    }

    private HolderGetter<Item> items() {
        return registries.lookupOrThrow(Registries.ITEM);
    }

    private static String path(ItemLike item) {
        return BuiltInRegistries.ITEM.getKey(item.asItem()).getPath();
    }

    private static String recipeId(String path) {
        return WizardsAndBeastsMod.MODID + ":" + path;
    }

    public static class Runner extends RecipeProvider.Runner {
        public Runner(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
            super(output, registries);
        }

        @Override
        protected RecipeProvider createRecipeProvider(HolderLookup.Provider registries, RecipeOutput output) {
            return new ModRecipeProvider(registries, output);
        }

        @Override
        public String getName() {
            return "WizardsAndBeastsMod Recipes";
        }
    }
}
