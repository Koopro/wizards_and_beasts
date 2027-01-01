package at.koopro.wizardsandbeasts.registry;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.artefact.cabinet.VanishingCabinetBlockEntity;
import at.koopro.wizardsandbeasts.block.ExpansionFocusBlockEntity;
import at.koopro.wizardsandbeasts.block.HouseBannerBlockEntity;
import at.koopro.wizardsandbeasts.block.brew.CauldronBlockEntity;
import at.koopro.wizardsandbeasts.block.trunk.TentBlockEntity;
import at.koopro.wizardsandbeasts.block.trunk.TrunkBlockEntity;
import at.koopro.wizardsandbeasts.wand.bench.WandmakersBenchBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Set;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, WizardsAndBeastsMod.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WandmakersBenchBlockEntity>> WANDMAKERS_BENCH =
            BLOCK_ENTITY_TYPES.register("wandmakers_bench", () ->
                    new BlockEntityType<>(WandmakersBenchBlockEntity::new, Set.of(ModBlocks.WANDMAKERS_BENCH.get())));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ExpansionFocusBlockEntity>> POCKET_CONFIGURATOR =
            BLOCK_ENTITY_TYPES.register("pocket_configurator", () ->
                    new BlockEntityType<>(ExpansionFocusBlockEntity::new, Set.of(ModBlocks.POCKET_CONFIGURATOR.get())));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<at.koopro.wizardsandbeasts.block.floo.FlooGrateBlockEntity>> FLOO_GRATE =
            BLOCK_ENTITY_TYPES.register("floo_grate", () ->
                    new BlockEntityType<>(at.koopro.wizardsandbeasts.block.floo.FlooGrateBlockEntity::new, Set.of(ModBlocks.FLOO_GRATE.get())));

    /**
     * Every cauldron metal shares one block entity type.
     *
     * <p>The tier lives on the block, not on the block entity, so there is nothing per-metal for the
     * state to hold — and one type means a recipe or a tooltip can ask "is this a cauldron" without
     * enumerating metals.
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CauldronBlockEntity>> CAULDRON =
            BLOCK_ENTITY_TYPES.register("cauldron", () ->
                    new BlockEntityType<>(CauldronBlockEntity::new, Set.of(
                            ModBlocks.PEWTER_CAULDRON.get(),
                            ModBlocks.BRASS_CAULDRON.get(),
                            ModBlocks.WIZARDING_COPPER_CAULDRON.get(),
                            ModBlocks.SILVER_CAULDRON.get(),
                            ModBlocks.GOLD_CAULDRON.get(),
                            ModBlocks.IMPORTED_CAULDRON.get(),
                            ModBlocks.SELF_STIRRING_CAULDRON.get(),
                            ModBlocks.COLLAPSIBLE_CAULDRON.get())));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrunkBlockEntity>> TRUNK =
            BLOCK_ENTITY_TYPES.register("trunk", () ->
                    new BlockEntityType<>(TrunkBlockEntity::new, Set.of(
                            ModBlocks.ENCHANTED_TRUNK.get(),
                            ModBlocks.EXPANDED_TRUNK.get(),
                            ModBlocks.MASTERS_TRUNK.get(),
                            ModBlocks.MOODYS_TRUNK.get(),
                            ModBlocks.NEWTS_CASE.get())));

    /**
     * All four house banners share one type, carried by the lower half only — it holds no data and
     * exists so {@code HouseBannerRenderer} can draw the cloth moving.
     */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HouseBannerBlockEntity>> HOUSE_BANNER =
            BLOCK_ENTITY_TYPES.register("house_banner", () ->
                    new BlockEntityType<>(HouseBannerBlockEntity::new, Set.of(
                            ModBlocks.GRYFFINDOR_BANNER.get(),
                            ModBlocks.SLYTHERIN_BANNER.get(),
                            ModBlocks.RAVENCLAW_BANNER.get(),
                            ModBlocks.HUFFLEPUFF_BANNER.get())));

    /** The archway into Diagon Alley: each brick remembers its part in the opening, for its renderer. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<at.koopro.wizardsandbeasts.diagon.DiagonArchwayBlockEntity>> DIAGON_ARCHWAY =
            BLOCK_ENTITY_TYPES.register("diagon_archway", () ->
                    new BlockEntityType<>(at.koopro.wizardsandbeasts.diagon.DiagonArchwayBlockEntity::new,
                            Set.of(ModBlocks.DIAGON_ARCHWAY_MOVING.get())));

    /** What a block behind an open portrait was before. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<at.koopro.wizardsandbeasts.artefact.portrait.PortraitHoleBlockEntity>> PORTRAIT_HOLE =
            BLOCK_ENTITY_TYPES.register("portrait_hole", () ->
                    new BlockEntityType<>(at.koopro.wizardsandbeasts.artefact.portrait.PortraitHoleBlockEntity::new,
                            Set.of(ModBlocks.PORTRAIT_HOLE.get())));

    /** What is hidden or remembered at a place with a past. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<at.koopro.wizardsandbeasts.world.story.StoryMarkBlockEntity>> STORY_MARK =
            BLOCK_ENTITY_TYPES.register("story_mark", () ->
                    new BlockEntityType<>(at.koopro.wizardsandbeasts.world.story.StoryMarkBlockEntity::new,
                            Set.of(ModBlocks.STORY_MARK.get())));

    /** When a moving staircase moves. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<at.koopro.wizardsandbeasts.artefact.staircase.StaircasePivotBlockEntity>> STAIRCASE_PIVOT =
            BLOCK_ENTITY_TYPES.register("staircase_pivot", () ->
                    new BlockEntityType<>(at.koopro.wizardsandbeasts.artefact.staircase.StaircasePivotBlockEntity::new,
                            Set.of(ModBlocks.STAIRCASE_PIVOT.get())));

    /** The veil of the Death Chamber, on the block that draws the whole cloth. */
    public static final DeferredHolder<BlockEntityType<?>,
            BlockEntityType<at.koopro.wizardsandbeasts.ministry.building.veil.DeathVeilBlockEntity>> DEATH_VEIL =
            BLOCK_ENTITY_TYPES.register("death_veil", () -> new BlockEntityType<>(
                    at.koopro.wizardsandbeasts.ministry.building.veil.DeathVeilBlockEntity::new,
                    Set.of(ModBlocks.DEATH_VEIL.get())));

    // Tent preview harness — one type per block (model choice lives at the renderer factory, see
    // GeoRendererHelper.simpleBlock), not one shared type across both like TRUNK above.
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TentBlockEntity>> TENT_CANVAS =
            BLOCK_ENTITY_TYPES.register("tent_canvas", () ->
                    new BlockEntityType<>((pos, state) -> new TentBlockEntity(ModBlockEntities.TENT_CANVAS.get(), pos, state),
                            Set.of(ModBlocks.TENT_CANVAS.get())));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TentBlockEntity>> TENT_GRAND =
            BLOCK_ENTITY_TYPES.register("tent_grand", () ->
                    new BlockEntityType<>((pos, state) -> new TentBlockEntity(ModBlockEntities.TENT_GRAND.get(), pos, state),
                            Set.of(ModBlocks.TENT_GRAND.get())));

    /** Lower half only; holds who placed it. The link itself lives in {@code CabinetPairs}. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VanishingCabinetBlockEntity>> VANISHING_CABINET =
            BLOCK_ENTITY_TYPES.register("vanishing_cabinet", () ->
                    new BlockEntityType<>(VanishingCabinetBlockEntity::new, Set.of(ModBlocks.VANISHING_CABINET.get())));

    /** The Chamber of Secrets' heart: its basilisk encounter, saved with the block. */
    public static final DeferredHolder<BlockEntityType<?>,
            BlockEntityType<at.koopro.wizardsandbeasts.chamber.ChamberHeartBlockEntity>> CHAMBER_HEART =
            BLOCK_ENTITY_TYPES.register("chamber_heart", () -> new BlockEntityType<>(
                    at.koopro.wizardsandbeasts.chamber.ChamberHeartBlockEntity::new,
                    Set.of(ModBlocks.CHAMBER_HEART.get())));

    public static final DeferredHolder<BlockEntityType<?>,
            BlockEntityType<at.koopro.wizardsandbeasts.settlement.post.SettlementPostBlockEntity>> SETTLEMENT_POST =
            BLOCK_ENTITY_TYPES.register("settlement_post", () -> new BlockEntityType<>(
                    at.koopro.wizardsandbeasts.settlement.post.SettlementPostBlockEntity::new,
                    Set.of(ModBlocks.SETTLEMENT_POST.get())));

    private ModBlockEntities() {
    }
}
