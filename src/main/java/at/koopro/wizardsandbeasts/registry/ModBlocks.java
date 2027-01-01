package at.koopro.wizardsandbeasts.registry;

import at.koopro.wizardsandbeasts.block.OccamyEggshellBlock;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.artefact.cabinet.VanishingCabinetBlock;
import at.koopro.wizardsandbeasts.block.ExaminationDeskBlock;
import at.koopro.wizardsandbeasts.block.MandrakeCropBlock;
import at.koopro.wizardsandbeasts.block.trunk.PocketConfiguratorBlock;
import at.koopro.wizardsandbeasts.block.trunk.TentCanvasBlock;
import at.koopro.wizardsandbeasts.block.trunk.TentGrandBlock;
import at.koopro.wizardsandbeasts.block.trunk.TrunkBlock;
import at.koopro.wizardsandbeasts.trunk.PocketArchetype;
import at.koopro.wizardsandbeasts.trunk.TrunkTier;
import at.koopro.wizardsandbeasts.block.WardingStoneBlock;
import at.koopro.wizardsandbeasts.block.location.DiagonAlleyBlocks;
import at.koopro.wizardsandbeasts.block.location.GringottsBlocks;
import at.koopro.wizardsandbeasts.block.location.HogwartsBlocks;
import at.koopro.wizardsandbeasts.block.location.HogsmeadeBlocks;
import at.koopro.wizardsandbeasts.block.location.MinistryBlocks;
import at.koopro.wizardsandbeasts.world.ModConfiguredFeatures;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Optional;

public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(WizardsAndBeastsMod.MODID);

    private ModBlocks() {
    }

    private static final TreeGrower ELDER_TREE_GROWER =
            new TreeGrower("elder", Optional.empty(), Optional.of(ModConfiguredFeatures.ELDER_TREE_KEY), Optional.empty());
    private static final TreeGrower YEW_TREE_GROWER =
            new TreeGrower("yew", Optional.of(ModConfiguredFeatures.YEW_TREE_KEY),
                    Optional.of(ModConfiguredFeatures.YEW_YOUNG_TREE_KEY), Optional.empty());
    private static final TreeGrower HOLLY_TREE_GROWER =
            new TreeGrower("holly", Optional.empty(), Optional.of(ModConfiguredFeatures.HOLLY_TREE_KEY), Optional.empty());
    private static final TreeGrower ROWAN_TREE_GROWER =
            new TreeGrower("rowan", Optional.empty(), Optional.of(ModConfiguredFeatures.ROWAN_TREE_KEY), Optional.empty());

    // The five species that had wand-wood definitions and recipes but no blocks in the world.
    private static final TreeGrower ASH_TREE_GROWER =
            new TreeGrower("ash", Optional.empty(), Optional.of(ModConfiguredFeatures.ASH_TREE_KEY), Optional.empty());
    private static final TreeGrower BLACKTHORN_TREE_GROWER =
            new TreeGrower("blackthorn", Optional.empty(), Optional.of(ModConfiguredFeatures.BLACKTHORN_TREE_KEY), Optional.empty());
    private static final TreeGrower HAWTHORN_TREE_GROWER =
            new TreeGrower("hawthorn", Optional.empty(), Optional.of(ModConfiguredFeatures.HAWTHORN_TREE_KEY), Optional.empty());
    private static final TreeGrower WALNUT_TREE_GROWER =
            new TreeGrower("walnut", Optional.empty(), Optional.of(ModConfiguredFeatures.WALNUT_TREE_KEY), Optional.empty());
    private static final TreeGrower WILLOW_TREE_GROWER =
            new TreeGrower("willow", Optional.empty(), Optional.of(ModConfiguredFeatures.WILLOW_TREE_KEY), Optional.empty());

    private static BlockBehaviour.Properties logProps() {
        return BlockBehaviour.Properties.of()
                .strength(2.0F)
                .sound(SoundType.WOOD);
    }

    private static BlockBehaviour.Properties planksProps() {
        return BlockBehaviour.Properties.of()
                .strength(2.0F, 3.0F)
                .sound(SoundType.WOOD);
    }

    private static BlockBehaviour.Properties leavesProps() {
        return BlockBehaviour.Properties.of()
                .strength(0.2F)
                .randomTicks()
                .sound(SoundType.GRASS)
                .noOcclusion()
                .isSuffocating((state, getter, pos) -> false)
                .isViewBlocking((state, getter, pos) -> false)
                .ignitedByLava()
                .pushReaction(PushReaction.DESTROY);
    }

    private static BlockBehaviour.Properties saplingProps() {
        return BlockBehaviour.Properties.of()
                .noCollision()
                .randomTicks()
                .instabreak()
                .sound(SoundType.GRASS)
                .pushReaction(PushReaction.DESTROY);
    }

    /**
     * Registered before wood sets so {@link ModItems} can reference it when {@link ModItems} is loaded
     * from {@link WoodSet#register}.
     */
    public static final DeferredBlock<MandrakeCropBlock> MANDRAKE_CROP =
            BLOCKS.registerBlock("mandrake_crop", MandrakeCropBlock::new,
                    () -> BlockBehaviour.Properties.of()
                            .noCollision()
                            .noOcclusion()
                            .randomTicks()
                            .instabreak()
                            .sound(SoundType.CROP)
                            .pushReaction(PushReaction.DESTROY));

    /** Registered here with {@link DeferredBlock} reference (no early {@code .get()}) to avoid init-order issues with wood sets. */
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MANDRAKE_SEEDS =
            ModItems.ITEMS.registerItem("mandrake_seeds",
                    properties -> new net.minecraft.world.item.BlockItem(MANDRAKE_CROP.get(), properties));

    // --- Wood sets ---

    public static final WoodSet ELDER = WoodSet.register(BLOCKS, ModItems.ITEMS,
            "elder", logProps(), planksProps(), leavesProps(), saplingProps(), ELDER_TREE_GROWER);
    public static final WoodSet YEW = WoodSet.register(BLOCKS, ModItems.ITEMS,
            "yew", logProps(), planksProps(), leavesProps(), saplingProps(), YEW_TREE_GROWER);
    public static final WoodSet HOLLY = WoodSet.register(BLOCKS, ModItems.ITEMS,
            "holly", logProps(), planksProps(), leavesProps(), saplingProps(), HOLLY_TREE_GROWER);
    public static final WoodSet ROWAN = WoodSet.register(BLOCKS, ModItems.ITEMS,
            "rowan", logProps(), planksProps(), leavesProps(), saplingProps(), ROWAN_TREE_GROWER);
    public static final WoodSet ASH = WoodSet.register(BLOCKS, ModItems.ITEMS,
            "ash", logProps(), planksProps(), leavesProps(), saplingProps(), ASH_TREE_GROWER);
    public static final WoodSet BLACKTHORN = WoodSet.register(BLOCKS, ModItems.ITEMS,
            "blackthorn", logProps(), planksProps(), leavesProps(), saplingProps(), BLACKTHORN_TREE_GROWER);
    public static final WoodSet HAWTHORN = WoodSet.register(BLOCKS, ModItems.ITEMS,
            "hawthorn", logProps(), planksProps(), leavesProps(), saplingProps(), HAWTHORN_TREE_GROWER);
    public static final WoodSet WALNUT = WoodSet.register(BLOCKS, ModItems.ITEMS,
            "walnut", logProps(), planksProps(), leavesProps(), saplingProps(), WALNUT_TREE_GROWER);
    public static final WoodSet WILLOW = WoodSet.register(BLOCKS, ModItems.ITEMS,
            "willow", logProps(), planksProps(), leavesProps(), saplingProps(), WILLOW_TREE_GROWER);

    // --- Wizarding world ---

    public static final DeferredBlock<Block> DEVILS_SNARE = WizardingWorldBlockRegistry.DEVILS_SNARE;
    public static final DeferredBlock<? extends Block> MALLOWSWEET = WizardingWorldBlockRegistry.MALLOWSWEET;
    public static final DeferredBlock<? extends Block> GRYFFINDOR_BANNER = WizardingWorldBlockRegistry.GRYFFINDOR_BANNER;
    public static final DeferredBlock<? extends Block> SLYTHERIN_BANNER = WizardingWorldBlockRegistry.SLYTHERIN_BANNER;
    public static final DeferredBlock<? extends Block> RAVENCLAW_BANNER = WizardingWorldBlockRegistry.RAVENCLAW_BANNER;
    public static final DeferredBlock<? extends Block> HUFFLEPUFF_BANNER = WizardingWorldBlockRegistry.HUFFLEPUFF_BANNER;
    public static final DeferredBlock<? extends Block> FLOATING_CANDLE = WizardingWorldBlockRegistry.FLOATING_CANDLE;
    public static final DeferredBlock<? extends Block> BRASS_CAULDRON = WizardingWorldBlockRegistry.BRASS_CAULDRON;
    public static final DeferredBlock<? extends Block> WIZARDING_COPPER_CAULDRON = WizardingWorldBlockRegistry.WIZARDING_COPPER_CAULDRON;
    public static final DeferredBlock<? extends Block> PEWTER_CAULDRON = WizardingWorldBlockRegistry.PEWTER_CAULDRON;
    public static final DeferredBlock<? extends Block> SILVER_CAULDRON = WizardingWorldBlockRegistry.SILVER_CAULDRON;
    public static final DeferredBlock<? extends Block> GOLD_CAULDRON = WizardingWorldBlockRegistry.GOLD_CAULDRON;
    public static final DeferredBlock<? extends Block> IMPORTED_CAULDRON = WizardingWorldBlockRegistry.IMPORTED_CAULDRON;
    public static final DeferredBlock<? extends Block> SELF_STIRRING_CAULDRON = WizardingWorldBlockRegistry.SELF_STIRRING_CAULDRON;
    public static final DeferredBlock<? extends Block> COLLAPSIBLE_CAULDRON = WizardingWorldBlockRegistry.COLLAPSIBLE_CAULDRON;
    public static final DeferredBlock<at.koopro.wizardsandbeasts.block.brew.PotionBurnerBlock> POTION_BURNER = WizardingWorldBlockRegistry.POTION_BURNER;
    public static final DeferredBlock<? extends Block> SPELL_TEACHER = WizardingWorldBlockRegistry.SPELL_TEACHER;
    public static final DeferredBlock<? extends Block> WANDMAKERS_BENCH = WizardingWorldBlockRegistry.WANDMAKERS_BENCH;

    public static final DeferredItem<BlockItem> DEVILS_SNARE_ITEM = WizardingWorldBlockRegistry.DEVILS_SNARE_ITEM;
    public static final DeferredItem<BlockItem> MALLOWSWEET_ITEM = WizardingWorldBlockRegistry.MALLOWSWEET_ITEM;
    public static final DeferredItem<BlockItem> GRYFFINDOR_BANNER_ITEM = WizardingWorldBlockRegistry.GRYFFINDOR_BANNER_ITEM;
    public static final DeferredItem<BlockItem> SLYTHERIN_BANNER_ITEM = WizardingWorldBlockRegistry.SLYTHERIN_BANNER_ITEM;
    public static final DeferredItem<BlockItem> RAVENCLAW_BANNER_ITEM = WizardingWorldBlockRegistry.RAVENCLAW_BANNER_ITEM;
    public static final DeferredItem<BlockItem> HUFFLEPUFF_BANNER_ITEM = WizardingWorldBlockRegistry.HUFFLEPUFF_BANNER_ITEM;
    public static final DeferredItem<BlockItem> FLOATING_CANDLE_ITEM = WizardingWorldBlockRegistry.FLOATING_CANDLE_ITEM;
    public static final DeferredItem<BlockItem> BRASS_CAULDRON_ITEM = WizardingWorldBlockRegistry.BRASS_CAULDRON_ITEM;
    public static final DeferredItem<BlockItem> WIZARDING_COPPER_CAULDRON_ITEM = WizardingWorldBlockRegistry.WIZARDING_COPPER_CAULDRON_ITEM;
    public static final DeferredItem<BlockItem> PEWTER_CAULDRON_ITEM = WizardingWorldBlockRegistry.PEWTER_CAULDRON_ITEM;
    public static final DeferredItem<BlockItem> SILVER_CAULDRON_ITEM = WizardingWorldBlockRegistry.SILVER_CAULDRON_ITEM;
    public static final DeferredItem<BlockItem> GOLD_CAULDRON_ITEM = WizardingWorldBlockRegistry.GOLD_CAULDRON_ITEM;
    public static final DeferredItem<BlockItem> IMPORTED_CAULDRON_ITEM = WizardingWorldBlockRegistry.IMPORTED_CAULDRON_ITEM;
    public static final DeferredItem<BlockItem> SELF_STIRRING_CAULDRON_ITEM = WizardingWorldBlockRegistry.SELF_STIRRING_CAULDRON_ITEM;
    public static final DeferredItem<BlockItem> COLLAPSIBLE_CAULDRON_ITEM = WizardingWorldBlockRegistry.COLLAPSIBLE_CAULDRON_ITEM;
    public static final DeferredItem<BlockItem> POTION_BURNER_ITEM = WizardingWorldBlockRegistry.POTION_BURNER_ITEM;
    public static final DeferredItem<BlockItem> SPELL_TEACHER_ITEM = WizardingWorldBlockRegistry.SPELL_TEACHER_ITEM;
    public static final DeferredItem<BlockItem> WANDMAKERS_BENCH_ITEM = WizardingWorldBlockRegistry.WANDMAKERS_BENCH_ITEM;

    // --- Deluminator blocks (no block items — placed/removed only by the Deluminator) ---

    public static final DeferredBlock<? extends Block> DELUMINATOR_LIGHT = DeluminatorBlockRegistry.DELUMINATOR_LIGHT;
    public static final DeferredBlock<? extends Block> UNLIT_TORCH = DeluminatorBlockRegistry.UNLIT_TORCH;
    public static final DeferredBlock<? extends Block> UNLIT_WALL_TORCH = DeluminatorBlockRegistry.UNLIT_WALL_TORCH;
    public static final DeferredBlock<? extends Block> UNLIT_SOUL_TORCH = DeluminatorBlockRegistry.UNLIT_SOUL_TORCH;
    public static final DeferredBlock<? extends Block> UNLIT_SOUL_WALL_TORCH = DeluminatorBlockRegistry.UNLIT_SOUL_WALL_TORCH;
    public static final DeferredBlock<? extends Block> UNLIT_COPPER_TORCH = DeluminatorBlockRegistry.UNLIT_COPPER_TORCH;
    public static final DeferredBlock<? extends Block> UNLIT_COPPER_WALL_TORCH = DeluminatorBlockRegistry.UNLIT_COPPER_WALL_TORCH;
    public static final DeferredBlock<? extends Block> UNLIT_LANTERN = DeluminatorBlockRegistry.UNLIT_LANTERN;
    public static final DeferredBlock<? extends Block> UNLIT_SOUL_LANTERN = DeluminatorBlockRegistry.UNLIT_SOUL_LANTERN;
    public static final DeferredBlock<? extends Block> UNLIT_COPPER_LANTERN = DeluminatorBlockRegistry.UNLIT_COPPER_LANTERN;
    public static final DeferredBlock<Block> UNLIT_GLOWSTONE = DeluminatorBlockRegistry.UNLIT_GLOWSTONE;

    /** Acromantula silk: placed only by the spiders, crumbles when none is near. No item — it is not the player's. */
    public static final DeferredBlock<at.koopro.wizardsandbeasts.block.AcromantulaWebBlock> ACROMANTULA_WEB =
            BLOCKS.registerBlock("acromantula_web", at.koopro.wizardsandbeasts.block.AcromantulaWebBlock::new,
                    () -> BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.COBWEB));

    /**
     * A Vanishing Cabinet, two blocks tall. Its item stays {@code CanonItemRegistry.VANISHING_CABINET} (the id
     * players already hold), now a BlockItem of this.
     */
    public static final DeferredBlock<VanishingCabinetBlock> VANISHING_CABINET =
            BLOCKS.registerBlock("vanishing_cabinet", VanishingCabinetBlock::new,
                    () -> BlockBehaviour.Properties.of().strength(2.5f, 6.0f).sound(SoundType.WOOD)
                            .noOcclusion().pushReaction(PushReaction.BLOCK));

    /**
     * The Mirror of Erised, two blocks tall. Its item stays {@code CanonItemRegistry.MIRROR_OF_ERISED} (same id), now
     * a BlockItem of this that keeps its animated hand model.
     */
    /**
     * The Chamber of Secrets' working parts, placed only by the structure (no items): the hidden seal (Revelio shows it,
     * Alohomora or its knocker opens it), the serpent's gate (held up by the basin's comparator) and the heart on the
     * dais that runs the basilisk encounter. All three unbreakable, so no puzzle is dug through its own door.
     */
    public static final DeferredBlock<at.koopro.wizardsandbeasts.chamber.ChamberSealBlock> CHAMBER_SEAL =
            BLOCKS.registerBlock("chamber_seal", at.koopro.wizardsandbeasts.chamber.ChamberSealBlock::new,
                    () -> BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS)
                            .strength(-1.0f, 3600000.0f).noLootTable().noOcclusion()
                            .pushReaction(PushReaction.BLOCK));
    /** The Leaky Cauldron's back door and the yard's door: they take you through, never open (Diagon Alley). */
    public static final DeferredBlock<at.koopro.wizardsandbeasts.diagon.PassageDoorBlock> LEAKY_CAULDRON_DOOR =
            BLOCKS.registerBlock("leaky_cauldron_door", at.koopro.wizardsandbeasts.diagon.PassageDoorBlock::new,
                    () -> BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.DARK_OAK_DOOR)
                            .strength(-1.0f, 3600000.0f).noLootTable().pushReaction(PushReaction.BLOCK));
    /** The bricks of the archway into Diagon Alley, at rest: a wand on the marked one folds them open. */
    public static final DeferredBlock<at.koopro.wizardsandbeasts.diagon.DiagonArchwayBlock> DIAGON_ARCHWAY =
            BLOCKS.registerBlock("diagon_archway", at.koopro.wizardsandbeasts.diagon.DiagonArchwayBlock::new,
                    () -> BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.BRICKS)
                            .strength(-1.0f, 3600000.0f).noLootTable()
                            .pushReaction(PushReaction.BLOCK));
    /** An archway brick while it folds away, stands open or comes back: drawn by its renderer, occluding nothing. */
    public static final DeferredBlock<at.koopro.wizardsandbeasts.diagon.DiagonArchwayMovingBlock> DIAGON_ARCHWAY_MOVING =
            BLOCKS.registerBlock("diagon_archway_moving", at.koopro.wizardsandbeasts.diagon.DiagonArchwayMovingBlock::new,
                    () -> BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.BRICKS)
                            .strength(-1.0f, 3600000.0f).noLootTable().noOcclusion()
                            .pushReaction(PushReaction.BLOCK));
    /** The wall behind a portrait while it stands open; remembers the block it was. */
    public static final DeferredBlock<at.koopro.wizardsandbeasts.artefact.portrait.PortraitHoleBlock> PORTRAIT_HOLE =
            BLOCKS.registerBlock("portrait_hole", at.koopro.wizardsandbeasts.artefact.portrait.PortraitHoleBlock::new,
                    () -> BlockBehaviour.Properties.of().strength(-1.0f, 3600000.0f).noLootTable().noOcclusion()
                            .noCollision().forceSolidOn().pushReaction(PushReaction.BLOCK));
    /** Hidden ink, old traces and the like at places with a past. No item: only templates place it. */
    public static final DeferredBlock<at.koopro.wizardsandbeasts.world.story.StoryMarkBlock> STORY_MARK =
            BLOCKS.registerBlock("story_mark", at.koopro.wizardsandbeasts.world.story.StoryMarkBlock::new,
                    () -> BlockBehaviour.Properties.of().strength(-1.0f, 3600000.0f).noLootTable().noOcclusion()
                            .noCollision().pushReaction(PushReaction.BLOCK));
    /** The stone a moving staircase turns about, in the middle of a landing. */
    public static final DeferredBlock<at.koopro.wizardsandbeasts.artefact.staircase.StaircasePivotBlock> STAIRCASE_PIVOT =
            BLOCKS.registerBlock("staircase_pivot", at.koopro.wizardsandbeasts.artefact.staircase.StaircasePivotBlock::new,
                    () -> BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS)
                            .pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> STAIRCASE_PIVOT_ITEM =
            ModItems.ITEMS.registerSimpleBlockItem("staircase_pivot", STAIRCASE_PIVOT);
    /** The veil in the arch of the Death Chamber: drawn by its renderer, stopping nobody. No item, nobody carries it off. */
    public static final DeferredBlock<at.koopro.wizardsandbeasts.ministry.building.veil.DeathVeilBlock> DEATH_VEIL =
            BLOCKS.registerBlock("death_veil", at.koopro.wizardsandbeasts.ministry.building.veil.DeathVeilBlock::new,
                    () -> BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.COLOR_BLACK)
                            .sound(net.minecraft.world.level.block.SoundType.WOOL).strength(-1.0f, 3600000.0f)
                            .noLootTable().noOcclusion().noCollision().lightLevel(state -> 4)
                            .pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<at.koopro.wizardsandbeasts.chamber.ChamberGateBlock> CHAMBER_GATE =
            BLOCKS.registerBlock("chamber_gate", at.koopro.wizardsandbeasts.chamber.ChamberGateBlock::new,
                    () -> BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.DARK_PRISMARINE)
                            .strength(-1.0f, 3600000.0f).noLootTable().noOcclusion()
                            .pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<at.koopro.wizardsandbeasts.chamber.ChamberHeartBlock> CHAMBER_HEART =
            BLOCKS.registerBlock("chamber_heart", at.koopro.wizardsandbeasts.chamber.ChamberHeartBlock::new,
                    () -> BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.GILDED_BLACKSTONE)
                            .strength(-1.0f, 3600000.0f).noLootTable().lightLevel(state -> 5)
                            .pushReaction(PushReaction.BLOCK));

    /** Where a settlement's person belongs. Placed only by a structure, so it has no item, and unbreakable. */
    public static final DeferredBlock<at.koopro.wizardsandbeasts.settlement.post.SettlementPostBlock> SETTLEMENT_POST =
            BLOCKS.registerBlock("settlement_post", at.koopro.wizardsandbeasts.settlement.post.SettlementPostBlock::new,
                    () -> BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.STONE_BRICKS)
                            .strength(-1.0f, 3600000.0f).noLootTable().pushReaction(PushReaction.BLOCK));

    public static final DeferredBlock<at.koopro.wizardsandbeasts.artefact.erised.MirrorOfErisedBlock> MIRROR_OF_ERISED =
            BLOCKS.registerBlock("mirror_of_erised", at.koopro.wizardsandbeasts.artefact.erised.MirrorOfErisedBlock::new,
                    () -> BlockBehaviour.Properties.of().strength(2.0f, 6.0f).sound(SoundType.GLASS)
                            .noOcclusion().pushReaction(PushReaction.BLOCK));

    // --- Pocket dimension blocks ---

    public static final DeferredBlock<WardingStoneBlock> WARDING_STONE =
            BLOCKS.registerBlock("warding_stone", WardingStoneBlock::new,
                    () -> BlockBehaviour.Properties.of().strength(1.5f, 6.0f).sound(SoundType.STONE).requiresCorrectToolForDrops());

    public static final DeferredItem<BlockItem> WARDING_STONE_ITEM =
            ModItems.ITEMS.registerSimpleBlockItem("warding_stone", WARDING_STONE);

    public static final DeferredBlock<PocketConfiguratorBlock> POCKET_CONFIGURATOR =
            BLOCKS.registerBlock("pocket_configurator", PocketConfiguratorBlock::new,
                    // noOcclusion: the armillary is drawn by its rig and fills little of its cube; a solid one would
                    // sit in darkness (light 0 inside an opaque block) and cull the floor beneath it.
                    () -> BlockBehaviour.Properties.of().strength(2.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()
                            .noOcclusion());

    public static final DeferredItem<BlockItem> POCKET_CONFIGURATOR_ITEM =
            ModItems.ITEMS.registerSimpleBlockItem("pocket_configurator", POCKET_CONFIGURATOR);

    /**
     * A set-down Occamy eggshell. Decorative only; the silver in it is worth something in a cauldron,
     * not on a shelf. Its BlockItem is registered in {@code ConsumableItemRegistry} beside the other
     * creature materials rather than here, because the item is what players actually handle and the
     * block is where it happens to end up.
     */
    public static final DeferredBlock<OccamyEggshellBlock> OCCAMY_EGGSHELL =
            BLOCKS.registerBlock("occamy_eggshell",
                    OccamyEggshellBlock::new,
                    OccamyEggshellBlock::defaultProperties);

    // --- Placed trunks (all tiers) ---
    // Lore: you set the trunk down and climb in. Right-click descends; sneak-click cycles the lock
    // (multi-lock) or toggles Muggle-Worthy (single-lock). Broken/picked, the BlockItem carries the
    // packed pocket reference (POCKET_CASE_ID) so re-placing re-links the same compartments.
    // Signature: TrunkBlock(radiusTier, lockCount, archetype). lockCount is independent of size.

    public static final DeferredBlock<TrunkBlock> ENCHANTED_TRUNK =
            BLOCKS.registerBlock("enchanted_trunk",
                    props -> new TrunkBlock(TrunkTier.TIER_1, 1, PocketArchetype.FIELD_CAMP, props),
                    () -> BlockBehaviour.Properties.of().strength(2.0f).sound(SoundType.WOOD).requiresCorrectToolForDrops().noOcclusion());

    public static final DeferredItem<BlockItem> ENCHANTED_TRUNK_ITEM =
            ModItems.ITEMS.registerItem("enchanted_trunk", props -> new BlockItem(ENCHANTED_TRUNK.get(), props.stacksTo(1)));

    public static final DeferredBlock<TrunkBlock> EXPANDED_TRUNK =
            BLOCKS.registerBlock("expanded_trunk",
                    props -> new TrunkBlock(TrunkTier.TIER_2, 3, PocketArchetype.MINISTRY_STANDARD, props),
                    () -> BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD).requiresCorrectToolForDrops().noOcclusion());

    public static final DeferredItem<BlockItem> EXPANDED_TRUNK_ITEM =
            ModItems.ITEMS.registerItem("expanded_trunk", props -> new BlockItem(EXPANDED_TRUNK.get(), props.stacksTo(1)));

    public static final DeferredBlock<TrunkBlock> MASTERS_TRUNK =
            BLOCKS.registerBlock("masters_trunk",
                    props -> new TrunkBlock(TrunkTier.TIER_3, 7, PocketArchetype.MINISTRY_STANDARD, props),
                    () -> BlockBehaviour.Properties.of().strength(3.0f).sound(SoundType.WOOD).requiresCorrectToolForDrops().noOcclusion());

    public static final DeferredItem<BlockItem> MASTERS_TRUNK_ITEM =
            ModItems.ITEMS.registerItem("masters_trunk", props -> new BlockItem(MASTERS_TRUNK.get(), props.stacksTo(1)));

    public static final DeferredBlock<TrunkBlock> MOODYS_TRUNK =
            BLOCKS.registerBlock("moodys_trunk",
                    props -> new TrunkBlock(TrunkTier.TIER_3, 7, PocketArchetype.SAFEHOUSE, props),
                    () -> BlockBehaviour.Properties.of().strength(3.0f).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion());

    public static final DeferredItem<BlockItem> MOODYS_TRUNK_ITEM =
            ModItems.ITEMS.registerItem("moodys_trunk", props -> new BlockItem(MOODYS_TRUNK.get(), props.stacksTo(1)));

    // Newt's Case — single large Scamander habitat, Muggle-Worthy toggle on the lock (single-lock).
    public static final DeferredBlock<TrunkBlock> NEWTS_CASE =
            BLOCKS.registerBlock("newts_case_item",
                    props -> new TrunkBlock(TrunkTier.TIER_3, 1, PocketArchetype.SCAMANDER_SANCTUARY, props),
                    () -> BlockBehaviour.Properties.of().strength(2.0f).sound(SoundType.WOOD).requiresCorrectToolForDrops().noOcclusion());

    public static final DeferredItem<BlockItem> NEWTS_CASE_ITEM =
            ModItems.ITEMS.registerItem("newts_case_item", props -> new BlockItem(NEWTS_CASE.get(), props.stacksTo(1)));

    // Perkins's tent (canvas): pitched from its item, walked into, packed up with its room. The grand tent is still
    // /setblock-only, an exterior without an inside.
    private static final SoundType PITCHED_CANVAS = new net.neoforged.neoforge.common.util.DeferredSoundType(1.0f, 1.0f,
            ModSounds.TENT_STRIKE, () -> net.minecraft.sounds.SoundEvents.WOOL_STEP, ModSounds.TENT_PITCH,
            () -> net.minecraft.sounds.SoundEvents.WOOL_HIT, () -> net.minecraft.sounds.SoundEvents.WOOL_FALL);

    public static final DeferredBlock<TentCanvasBlock> TENT_CANVAS =
            BLOCKS.registerBlock("tent_canvas", TentCanvasBlock::new,
                    () -> BlockBehaviour.Properties.of().strength(1.0f).sound(PITCHED_CANVAS).noOcclusion()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    /** The rest of the space the canvas tent takes up. */
    public static final DeferredBlock<at.koopro.wizardsandbeasts.block.trunk.TentPartBlock> TENT_PART =
            BLOCKS.registerBlock("tent_part", at.koopro.wizardsandbeasts.block.trunk.TentPartBlock::new,
                    () -> BlockBehaviour.Properties.of().strength(1.0f).sound(PITCHED_CANVAS).noOcclusion().noLootTable()
                            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final DeferredItem<BlockItem> TENT_CANVAS_ITEM =
            ModItems.ITEMS.registerItem("tent_canvas", props -> new at.koopro.wizardsandbeasts.block.trunk.TentItem(
                    TENT_CANVAS.get(), props.useBlockDescriptionPrefix().stacksTo(1)));

    public static final DeferredBlock<TentGrandBlock> TENT_GRAND =
            BLOCKS.registerBlock("tent_grand", TentGrandBlock::new,
                    () -> BlockBehaviour.Properties.of().strength(1.0f).sound(SoundType.WOOL).noOcclusion());

    // --- Floo Network ---

    /** The grate a player-built hearth burns on (Floo remake 2026-11-26); light follows the fire on it. */
    public static final DeferredBlock<at.koopro.wizardsandbeasts.block.floo.FlooGrateBlock> FLOO_GRATE =
            BLOCKS.registerBlock("floo_grate", at.koopro.wizardsandbeasts.block.floo.FlooGrateBlock::new,
                    () -> BlockBehaviour.Properties.of().strength(3.0f, 6.0f).sound(SoundType.CHAIN)
                            .requiresCorrectToolForDrops().noOcclusion()
                            .lightLevel(state -> state.getValue(at.koopro.wizardsandbeasts.block.floo.FlooGrateBlock.FIRE).light()));

    public static final DeferredItem<BlockItem> FLOO_GRATE_ITEM =
            ModItems.ITEMS.registerSimpleBlockItem("floo_grate", FLOO_GRATE);

    /** The pot of Floo Powder on the mantel (the Burrow's flowerpot). */
    public static final DeferredBlock<at.koopro.wizardsandbeasts.block.floo.FlooPowderPotBlock> FLOO_POWDER_POT =
            BLOCKS.registerBlock("floo_powder_pot", at.koopro.wizardsandbeasts.block.floo.FlooPowderPotBlock::new,
                    () -> BlockBehaviour.Properties.of().instabreak().sound(SoundType.DECORATED_POT).noOcclusion());

    public static final DeferredItem<BlockItem> FLOO_POWDER_POT_ITEM =
            ModItems.ITEMS.registerSimpleBlockItem("floo_powder_pot", FLOO_POWDER_POT);


    // --- Hogwarts structure blocks ---

    /** Placed inside Hogwarts worldgen structure template. Block tag: data/wizards_and_beasts/tags/block/hogwarts_structure_blocks.json */
    public static final DeferredBlock<ExaminationDeskBlock> EXAMINATION_DESK =
            BLOCKS.registerBlock("examination_desk", ExaminationDeskBlock::new,
                    () -> BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD).requiresCorrectToolForDrops().noOcclusion());

    public static final DeferredItem<BlockItem> EXAMINATION_DESK_ITEM =
            ModItems.ITEMS.registerSimpleBlockItem("examination_desk", EXAMINATION_DESK);

    /** A broom rack: the broommaker's job site (ModVillager.BROOMMAKER, location broom_shop). */
    public static final DeferredBlock<at.koopro.wizardsandbeasts.block.BroomRackBlock> BROOM_RACK =
            BLOCKS.registerBlock("broom_rack", at.koopro.wizardsandbeasts.block.BroomRackBlock::new,
                    at.koopro.wizardsandbeasts.block.BroomRackBlock::defaultProperties);

    public static final DeferredItem<BlockItem> BROOM_RACK_ITEM =
            ModItems.ITEMS.registerSimpleBlockItem("broom_rack", BROOM_RACK);

    public static final WoodSet[] ALL_WOOD_SETS =
            { ELDER, YEW, HOLLY, ROWAN, ASH, BLACKTHORN, HAWTHORN, WALNUT, WILLOW };

    // --- Location decorative blocks ---
    // Static initializer forces class loading of each location registry,
    // which triggers DeferredRegister entries before the register event fires.
    // Registration is intentionally unconditional ("gate, don't delete"); the STRUCTURES
    // module gates their crafting recipes via ModuleEnabledCondition in ModRecipeProvider.
    static {
        MinistryBlocks.init();
        HogwartsBlocks.init();
        DiagonAlleyBlocks.init();
        HogsmeadeBlocks.init();
        GringottsBlocks.init();
    }
}
