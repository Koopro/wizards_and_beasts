package at.koopro.wizardsandbeasts.registry;

import at.koopro.wizardsandbeasts.block.AmbientParticleBlock;
import at.koopro.wizardsandbeasts.block.brew.WizardingCauldronBlock;
import at.koopro.wizardsandbeasts.brew.process.CauldronMetal;
import at.koopro.wizardsandbeasts.block.FloatingCandleBlock;
import at.koopro.wizardsandbeasts.block.HouseBannerBlock;
import at.koopro.wizardsandbeasts.block.MallowsweetBlock;
import at.koopro.wizardsandbeasts.spell.study.SpellScriptoriumBlock;
import at.koopro.wizardsandbeasts.particle.SpellTintParticleOptions;
import at.koopro.wizardsandbeasts.wand.bench.WandmakersBenchBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

final class WizardingWorldBlockRegistry {
    static final DeferredBlock<Block> DEVILS_SNARE =
            // A cobweb's shape and push reaction, not its tool rule: a cobweb drops nothing to a bare hand, and
            // Devil's Snare is a plant a potioneer pulls up, so it must come away whole.
            ModBlocks.BLOCKS.registerBlock("devils_snare", Block::new,
                    () -> BlockBehaviour.Properties.of()
                            .mapColor(MapColor.PLANT)
                            .sound(SoundType.GRASS)
                            .forceSolidOn()
                            .noCollision()
                            .strength(1.0f)
                            .pushReaction(PushReaction.DESTROY));

    static final DeferredBlock<MallowsweetBlock> MALLOWSWEET =
            ModBlocks.BLOCKS.registerBlock("mallowsweet", MallowsweetBlock::new,
                    () -> BlockBehaviour.Properties.of()
                            .mapColor(MapColor.PLANT)
                            .noCollision()
                            .instabreak()
                            .sound(SoundType.GRASS)
                            .offsetType(BlockBehaviour.OffsetType.XZ)
                            .pushReaction(PushReaction.DESTROY));

    /**
     * Cloth, so nothing to walk into; and DESTROY rather than the default NORMAL because a
     * piston pushing a two-block banner one half at a time would otherwise tear the pair apart.
     */
    private static BlockBehaviour.Properties bannerProps(MapColor colour) {
        return BlockBehaviour.Properties.of()
                .mapColor(colour)
                .noCollision()
                .instabreak()
                .sound(SoundType.WOOL)
                .noOcclusion()
                .pushReaction(PushReaction.DESTROY);
    }

    static final DeferredBlock<HouseBannerBlock> GRYFFINDOR_BANNER =
            ModBlocks.BLOCKS.registerBlock("gryffindor_banner", HouseBannerBlock::new,
                    () -> bannerProps(MapColor.COLOR_RED));
    static final DeferredBlock<HouseBannerBlock> SLYTHERIN_BANNER =
            ModBlocks.BLOCKS.registerBlock("slytherin_banner", HouseBannerBlock::new,
                    () -> bannerProps(MapColor.COLOR_GREEN));
    static final DeferredBlock<HouseBannerBlock> RAVENCLAW_BANNER =
            ModBlocks.BLOCKS.registerBlock("ravenclaw_banner", HouseBannerBlock::new,
                    () -> bannerProps(MapColor.COLOR_BLUE));
    static final DeferredBlock<HouseBannerBlock> HUFFLEPUFF_BANNER =
            ModBlocks.BLOCKS.registerBlock("hufflepuff_banner", HouseBannerBlock::new,
                    () -> bannerProps(MapColor.COLOR_YELLOW));

    static final DeferredBlock<FloatingCandleBlock> FLOATING_CANDLE =
            ModBlocks.BLOCKS.registerBlock("floating_candle", FloatingCandleBlock::new,
                    () -> BlockBehaviour.Properties.of()
                            .mapColor(MapColor.WOOL)
                            .noCollision()
                            .instabreak()
                            .lightLevel(s -> 14)
                            .sound(SoundType.CANDLE)
                            .noOcclusion());

    /** Brew tint drifting off a cauldron's mouth — one-in-eight so a potions room simmers rather than smokes. */
    /**
     * A brewing cauldron.
     *
     * <p>Was an {@code AmbientParticleBlock} — a decorative block that emitted a tinted mote and knew
     * nothing else. It is now a real station with a block entity, and it draws its own particles so
     * the bubble rate and colour can follow what is actually in the pot.
     *
     * <p>The tint passed here is the <em>idle</em> colour of the metal; once a brew is running the
     * block lerps from it towards the brew's own colour.
     */
    private static WizardingCauldronBlock cauldron(BlockBehaviour.Properties props,
                                                    CauldronMetal metal, int argb) {
        return new WizardingCauldronBlock(props, metal, argb);
    }

    static final DeferredBlock<WizardingCauldronBlock> BRASS_CAULDRON =
            ModBlocks.BLOCKS.registerBlock("brass_cauldron",
                    props -> cauldron(props, CauldronMetal.BRASS, 0xFF8FD6B0),
                    RegistryUtils::metalCauldronProps);
    static final DeferredBlock<WizardingCauldronBlock> WIZARDING_COPPER_CAULDRON =
            ModBlocks.BLOCKS.registerBlock("wizarding_copper_cauldron",
                    props -> cauldron(props, CauldronMetal.COPPER, 0xFFB08FD6),
                    RegistryUtils::metalCauldronProps);
    static final DeferredBlock<WizardingCauldronBlock> PEWTER_CAULDRON =
            ModBlocks.BLOCKS.registerBlock("pewter_cauldron",
                    props -> cauldron(props, CauldronMetal.PEWTER, 0xFF9AB5C2),
                    RegistryUtils::metalCauldronProps);
    // Brewing remake P3b-2: the rest of the Diagon Alley sign (PS5: copper, brass, pewter, silver, self-stirring,
    // collapsible), the gold pot Harry wanted (PS5) and Percy's thin-bottomed imports (GF5). CauldronMetal says how each brews.
    static final DeferredBlock<WizardingCauldronBlock> SILVER_CAULDRON =
            ModBlocks.BLOCKS.registerBlock("silver_cauldron",
                    props -> cauldron(props, CauldronMetal.SILVER, 0xFFD6DEE6),
                    RegistryUtils::metalCauldronProps);
    static final DeferredBlock<WizardingCauldronBlock> GOLD_CAULDRON =
            ModBlocks.BLOCKS.registerBlock("gold_cauldron",
                    props -> cauldron(props, CauldronMetal.GOLD, 0xFFE8C048),
                    RegistryUtils::metalCauldronProps);
    static final DeferredBlock<WizardingCauldronBlock> IMPORTED_CAULDRON =
            ModBlocks.BLOCKS.registerBlock("imported_cauldron",
                    props -> cauldron(props, CauldronMetal.THIN_IMPORT, 0xFF8A9AA4),
                    RegistryUtils::metalCauldronProps);
    static final DeferredBlock<WizardingCauldronBlock> SELF_STIRRING_CAULDRON =
            ModBlocks.BLOCKS.registerBlock("self_stirring_cauldron",
                    props -> cauldron(props, CauldronMetal.SELF_STIRRING, 0xFF9AB5C2),
                    RegistryUtils::metalCauldronProps);
    static final DeferredBlock<WizardingCauldronBlock> COLLAPSIBLE_CAULDRON =
            ModBlocks.BLOCKS.registerBlock("collapsible_cauldron",
                    props -> cauldron(props, CauldronMetal.COLLAPSIBLE, 0xFF9AB5C2),
                    RegistryUtils::metalCauldronProps);
    static final DeferredBlock<at.koopro.wizardsandbeasts.block.brew.PotionBurnerBlock> POTION_BURNER =
            ModBlocks.BLOCKS.registerBlock("potion_burner", at.koopro.wizardsandbeasts.block.brew.PotionBurnerBlock::new,
                    at.koopro.wizardsandbeasts.block.brew.PotionBurnerBlock::defaultProperties);
    static final DeferredBlock<SpellScriptoriumBlock> SPELL_TEACHER =
            ModBlocks.BLOCKS.registerBlock("spell_teacher", SpellScriptoriumBlock::new,
                    () -> BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD).noOcclusion());
    // noOcclusion is not cosmetic here: the bench renders through a GeckoLib rig and is therefore
    // RenderShape.INVISIBLE. An occluding block culls the faces of its neighbours, so a block that
    // occludes and draws nothing is a hole you can see the void through. Every other rig-drawn block
    // in the mod already sets this (tents, and metalCauldronProps); this one was missed.
    static final DeferredBlock<WandmakersBenchBlock> WANDMAKERS_BENCH =
            ModBlocks.BLOCKS.registerBlock("wandmakers_bench", WandmakersBenchBlock::new,
                    () -> BlockBehaviour.Properties.of().strength(2.5f).sound(SoundType.WOOD).noOcclusion());

    static final DeferredItem<BlockItem> DEVILS_SNARE_ITEM = RegistryUtils.registerSimpleBlockItem("devils_snare", DEVILS_SNARE);
    static final DeferredItem<BlockItem> MALLOWSWEET_ITEM = RegistryUtils.registerSimpleBlockItem("mallowsweet", MALLOWSWEET);
    static final DeferredItem<BlockItem> GRYFFINDOR_BANNER_ITEM = RegistryUtils.registerSimpleBlockItem("gryffindor_banner", GRYFFINDOR_BANNER);
    static final DeferredItem<BlockItem> SLYTHERIN_BANNER_ITEM = RegistryUtils.registerSimpleBlockItem("slytherin_banner", SLYTHERIN_BANNER);
    static final DeferredItem<BlockItem> RAVENCLAW_BANNER_ITEM = RegistryUtils.registerSimpleBlockItem("ravenclaw_banner", RAVENCLAW_BANNER);
    static final DeferredItem<BlockItem> HUFFLEPUFF_BANNER_ITEM = RegistryUtils.registerSimpleBlockItem("hufflepuff_banner", HUFFLEPUFF_BANNER);
    static final DeferredItem<BlockItem> FLOATING_CANDLE_ITEM = RegistryUtils.registerSimpleBlockItem("floating_candle", FLOATING_CANDLE);
    static final DeferredItem<BlockItem> BRASS_CAULDRON_ITEM = RegistryUtils.registerSimpleBlockItem("brass_cauldron", BRASS_CAULDRON);
    static final DeferredItem<BlockItem> WIZARDING_COPPER_CAULDRON_ITEM = RegistryUtils.registerSimpleBlockItem("wizarding_copper_cauldron", WIZARDING_COPPER_CAULDRON);
    static final DeferredItem<BlockItem> PEWTER_CAULDRON_ITEM = RegistryUtils.registerSimpleBlockItem("pewter_cauldron", PEWTER_CAULDRON);
    static final DeferredItem<BlockItem> SILVER_CAULDRON_ITEM = RegistryUtils.registerSimpleBlockItem("silver_cauldron", SILVER_CAULDRON);
    static final DeferredItem<BlockItem> GOLD_CAULDRON_ITEM = RegistryUtils.registerSimpleBlockItem("gold_cauldron", GOLD_CAULDRON);
    static final DeferredItem<BlockItem> IMPORTED_CAULDRON_ITEM = RegistryUtils.registerSimpleBlockItem("imported_cauldron", IMPORTED_CAULDRON);
    static final DeferredItem<BlockItem> SELF_STIRRING_CAULDRON_ITEM = RegistryUtils.registerSimpleBlockItem("self_stirring_cauldron", SELF_STIRRING_CAULDRON);
    static final DeferredItem<BlockItem> COLLAPSIBLE_CAULDRON_ITEM = RegistryUtils.registerSimpleBlockItem("collapsible_cauldron", COLLAPSIBLE_CAULDRON);
    static final DeferredItem<BlockItem> POTION_BURNER_ITEM = RegistryUtils.registerSimpleBlockItem("potion_burner", POTION_BURNER);
    static final DeferredItem<BlockItem> SPELL_TEACHER_ITEM = RegistryUtils.registerSimpleBlockItem("spell_teacher", SPELL_TEACHER);
    static final DeferredItem<BlockItem> WANDMAKERS_BENCH_ITEM = RegistryUtils.registerSimpleBlockItem("wandmakers_bench", WANDMAKERS_BENCH);

    private WizardingWorldBlockRegistry() {
    }
}
