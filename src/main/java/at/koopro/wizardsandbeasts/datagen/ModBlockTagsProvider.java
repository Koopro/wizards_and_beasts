package at.koopro.wizardsandbeasts.datagen;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import at.koopro.wizardsandbeasts.registry.FurnitureBlocks;
import at.koopro.wizardsandbeasts.registry.ArchitectureBlocks;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.block.location.LocationBlockHelper;
import at.koopro.wizardsandbeasts.map.MapLandmarkTags;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleTags;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.registry.WoodSet;

import java.util.concurrent.CompletableFuture;

public class ModBlockTagsProvider extends BlockTagsProvider {

    public ModBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, lookupProvider, WizardsAndBeastsMod.MODID);
    }

    @Override
    protected void addTags(HolderLookup.Provider lookupProvider) {
        furnitureTags();
        for (WoodSet woodSet : ModBlocks.ALL_WOOD_SETS) {
            addWoodSetTags(woodSet);
        }
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(
                ModBlocks.BRASS_CAULDRON.get(),
                ModBlocks.WIZARDING_COPPER_CAULDRON.get(),
                ModBlocks.PEWTER_CAULDRON.get(),
                ModBlocks.SILVER_CAULDRON.get(),
                ModBlocks.GOLD_CAULDRON.get(),
                ModBlocks.IMPORTED_CAULDRON.get(),
                ModBlocks.SELF_STIRRING_CAULDRON.get(),
                ModBlocks.COLLAPSIBLE_CAULDRON.get(),
                ModBlocks.FLOO_GRATE.get(),
                ModBlocks.UNLIT_LANTERN.get(),
                ModBlocks.UNLIT_COPPER_LANTERN.get(),
                ModBlocks.UNLIT_SOUL_LANTERN.get(),
                ModBlocks.UNLIT_GLOWSTONE.get());
        tag(BlockTags.MINEABLE_WITH_AXE).add(
                ModBlocks.UNLIT_TORCH.get(),
                ModBlocks.UNLIT_WALL_TORCH.get(),
                ModBlocks.UNLIT_COPPER_TORCH.get(),
                ModBlocks.UNLIT_COPPER_WALL_TORCH.get(),
                ModBlocks.UNLIT_SOUL_TORCH.get(),
                ModBlocks.UNLIT_SOUL_WALL_TORCH.get());

        addModuleTags();
        addLandmarkTags();
        addShapeTags();
        addSharedTags();
    }

    /** What other mods ask by the common {@code c:} names. */
    private void addSharedTags() {
        for (var f : at.koopro.wizardsandbeasts.registry.WoodFittings.WOODS) {
            tag(Tags.Blocks.FENCES_WOODEN).add(f.fence().get());
            tag(Tags.Blocks.FENCE_GATES_WOODEN).add(f.gate().get());
        }
        // Each is tied to the spot it stands on: a pocket's way out, the other half of a pair, a staircase's turning
        // point, a room's seal. A mod that picks blocks up and carries them would leave the far side hanging.
        tag(Tags.Blocks.RELOCATION_NOT_SUPPORTED).add(
                ModBlocks.ENCHANTED_TRUNK.get(), ModBlocks.EXPANDED_TRUNK.get(), ModBlocks.MASTERS_TRUNK.get(),
                ModBlocks.MOODYS_TRUNK.get(), ModBlocks.NEWTS_CASE.get(), ModBlocks.TENT_CANVAS.get(),
                ModBlocks.TENT_PART.get(), ModBlocks.TENT_GRAND.get(), ModBlocks.VANISHING_CABINET.get(),
                ModBlocks.FLOO_GRATE.get(), ModBlocks.STAIRCASE_PIVOT.get(), ModBlocks.PORTRAIT_HOLE.get(),
                ModBlocks.WANDMAKERS_BENCH.get(), ModBlocks.SETTLEMENT_POST.get(), ModBlocks.CHAMBER_SEAL.get(),
                ModBlocks.CHAMBER_GATE.get(), ModBlocks.CHAMBER_HEART.get());
    }

    /** Two walls only join, and stairs and slabs are only known for what they are, by these vanilla tags. */
    private void addShapeTags() {
        for (var entry : LocationBlockHelper.allBlocks()) {
            Block block = entry.get();
            if (block instanceof net.minecraft.world.level.block.WallBlock) {
                tag(BlockTags.WALLS).add(block);
            } else if (block instanceof net.minecraft.world.level.block.StairBlock) {
                tag(BlockTags.STAIRS).add(block);
            } else if (block instanceof net.minecraft.world.level.block.SlabBlock) {
                tag(BlockTags.SLABS).add(block);
            }
        }
    }

    /**
     * The block palettes the Marauder's Map recognises as wizarding landmarks.
     *
     * <p>Filtered from {@link LocationBlockHelper#allBlocks()} by registry-name prefix rather than
     * hand-listed. Those build sets are already named after the place they belong to, so the naming
     * convention is the grouping; a hand-written list of forty ids is a list that stops being right
     * the next time someone adds a marble variant, and the failure would be silent — the castle
     * would simply take a few more blocks to register than the author intended.
     */
    private void addLandmarkTags() {
        for (MapLandmarkTags.Group group : MapLandmarkTags.GROUPS) {
            Block[] members = LocationBlockHelper.allBlocks().stream()
                    .map(entry -> (Block) entry.get())
                    .filter(block -> MapLandmarkTags.belongs(group,
                            net.minecraft.core.registries.BuiltInRegistries.BLOCK
                                    .getKey(block).getPath()))
                    .toArray(Block[]::new);
            if (members.length > 0) {
                tag(group.tag()).add(members);
            }
        }
    }

    /**
     * Declares which module owns each block, mirroring the item side.
     *
     * <p>This governs whether a block may be <em>interacted with</em>, never whether it drops: a placed
     * block of a switched-off module goes inert and stays in the world, and breaking it still returns it.
     */
    private void addModuleTags() {
        tag(ModuleTags.blocks(Module.STRUCTURES)).add(LocationBlockHelper.allBlocks().stream()
                .map(block -> (Block) block.get())
                .toArray(Block[]::new));
        // Diagon's street stone used to be named here too — it now goes through
        // LocationBlockHelper.withSlabAndStonePlate, so allBlocks() already covers it.

        tag(ModuleTags.blocks(Module.POCKET_DIMENSIONS)).add(
                ModBlocks.ENCHANTED_TRUNK.get(), ModBlocks.EXPANDED_TRUNK.get(),
                ModBlocks.MASTERS_TRUNK.get(), ModBlocks.MOODYS_TRUNK.get(),
                ModBlocks.NEWTS_CASE.get(), ModBlocks.POCKET_CONFIGURATOR.get(),
                ModBlocks.TENT_CANVAS.get(), ModBlocks.TENT_PART.get(), ModBlocks.TENT_GRAND.get());

        for (WoodSet woodSet : ModBlocks.ALL_WOOD_SETS) {
            tag(ModuleTags.blocks(Module.WANDWOOD)).add(
                    woodSet.log().get(), woodSet.strippedLog().get(),
                    woodSet.wood().get(), woodSet.strippedWood().get(),
                    woodSet.planks().get(), woodSet.slab().get(), woodSet.stairs().get(),
                    woodSet.leaves().get(), woodSet.sapling().get());
        }
        // Doors, fences, signs and the rest cut from the same woods belong to the same module;
        // the location families' doors are build-set decoration, like the marble.
        for (var f : at.koopro.wizardsandbeasts.registry.WoodFittings.WOODS) {
            tag(ModuleTags.blocks(Module.WANDWOOD)).add(f.door().get(), f.trapdoor().get(), f.fence().get(),
                    f.gate().get(), f.button().get(), f.plate().get(), f.sign().get(), f.wallSign().get(),
                    f.hangingSign().get(), f.wallHangingSign().get(),
                    f.shelf().get(), f.pottedSapling().get());
        }
        for (var d : at.koopro.wizardsandbeasts.registry.WoodFittings.DOORS) {
            tag(ModuleTags.blocks(Module.STRUCTURES)).add(d.door().get(), d.trapdoor().get());
        }

        tag(ModuleTags.blocks(Module.FURNISHINGS)).add(
                ModBlocks.WARDING_STONE.get(), ModBlocks.DEVILS_SNARE.get(), ModBlocks.MALLOWSWEET.get(),
                ModBlocks.GRYFFINDOR_BANNER.get(), ModBlocks.SLYTHERIN_BANNER.get(),
                ModBlocks.RAVENCLAW_BANNER.get(), ModBlocks.HUFFLEPUFF_BANNER.get(),
                ModBlocks.FLOATING_CANDLE.get(), ModBlocks.BRASS_CAULDRON.get(),
                ModBlocks.WIZARDING_COPPER_CAULDRON.get(), ModBlocks.PEWTER_CAULDRON.get(),
                ModBlocks.SILVER_CAULDRON.get(), ModBlocks.GOLD_CAULDRON.get(), ModBlocks.IMPORTED_CAULDRON.get(),
                ModBlocks.SELF_STIRRING_CAULDRON.get(), ModBlocks.COLLAPSIBLE_CAULDRON.get(),
                ModBlocks.POTION_BURNER.get(), ModBlocks.SPELL_TEACHER.get(), ModBlocks.STAIRCASE_PIVOT.get(),
                ModBlocks.PORTRAIT_HOLE.get(), ModBlocks.STORY_MARK.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.STAIRCASE_PIVOT.get());

        tag(ModuleTags.blocks(Module.FLOO_NETWORK)).add(
                ModBlocks.FLOO_GRATE.get(), ModBlocks.FLOO_POWDER_POT.get());

        tag(ModuleTags.blocks(Module.WANDS)).add(ModBlocks.WANDMAKERS_BENCH.get());
        tag(ModuleTags.blocks(Module.OWLS)).add(ModBlocks.EXAMINATION_DESK.get());
        tag(ModuleTags.blocks(Module.BROOM_FLIGHT)).add(ModBlocks.BROOM_RACK.get());
        tag(BlockTags.MINEABLE_WITH_AXE).add(ModBlocks.BROOM_RACK.get(), ModBlocks.POTION_BURNER.get());
        tag(BlockTags.MINEABLE_WITH_AXE).add(at.koopro.wizardsandbeasts.registry.WandDisplayBlocks.WAND_BOX.get(),
                at.koopro.wizardsandbeasts.registry.WandDisplayBlocks.WAND_STAND.get());
        tag(ModuleTags.blocks(Module.MAGIZOOLOGY)).add(ModBlocks.MANDRAKE_CROP.get(),
                ModBlocks.OCCAMY_EGGSHELL.get());
        // Acromantula silk only exists because a living spider spun it, and crumbles without one.
        tag(ModuleTags.blocks(Module.CREATURES)).add(ModBlocks.ACROMANTULA_WEB.get());

        // The Deluminator's paired light blocks: they only ever exist because a Deluminator made them.
        tag(ModuleTags.blocks(Module.ARTEFACTS)).add(
                ModBlocks.DELUMINATOR_LIGHT.get(), ModBlocks.UNLIT_TORCH.get(), ModBlocks.UNLIT_WALL_TORCH.get(),
                ModBlocks.UNLIT_SOUL_TORCH.get(), ModBlocks.UNLIT_SOUL_WALL_TORCH.get(),
                ModBlocks.UNLIT_COPPER_TORCH.get(), ModBlocks.UNLIT_COPPER_WALL_TORCH.get(),
                ModBlocks.UNLIT_LANTERN.get(), ModBlocks.UNLIT_SOUL_LANTERN.get(),
                ModBlocks.UNLIT_COPPER_LANTERN.get(), ModBlocks.UNLIT_GLOWSTONE.get());
        tag(ModuleTags.blocks(Module.ARTEFACTS)).add(ModBlocks.VANISHING_CABINET.get(), ModBlocks.MIRROR_OF_ERISED.get());
        tag(ModuleTags.blocks(Module.SETTLEMENTS)).add(ModBlocks.SETTLEMENT_POST.get());
        tag(ModuleTags.blocks(Module.CHAMBER_OF_SECRETS)).add(ModBlocks.CHAMBER_SEAL.get(), ModBlocks.CHAMBER_GATE.get(),
                ModBlocks.CHAMBER_HEART.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.MIRROR_OF_ERISED.get());
        tag(BlockTags.MINEABLE_WITH_AXE).add(ModBlocks.VANISHING_CABINET.get());
    }

    private void addWoodSetTags(WoodSet woodSet) {
        Block log = woodSet.log().get();
        Block strippedLog = woodSet.strippedLog().get();
        Block woodBlock = woodSet.wood().get();
        Block strippedWood = woodSet.strippedWood().get();
        Block planks = woodSet.planks().get();
        Block slab = woodSet.slab().get();
        Block stairs = woodSet.stairs().get();
        Block leaves = woodSet.leaves().get();
        Block sapling = woodSet.sapling().get();

        tag(BlockTags.LOGS).add(log, strippedLog, woodBlock, strippedWood);
        tag(BlockTags.LOGS_THAT_BURN).add(log, strippedLog, woodBlock, strippedWood);
        tag(TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
                "wand_wood/" + woodSet.name()))).add(log, strippedLog, woodBlock, strippedWood);

        tag(BlockTags.PLANKS).add(planks);
        tag(BlockTags.WOODEN_SLABS).add(slab);
        tag(BlockTags.WOODEN_STAIRS).add(stairs);
        tag(BlockTags.SLABS).add(slab);
        tag(BlockTags.STAIRS).add(stairs);

        tag(Tags.Blocks.OVERWORLD_NATURAL_LOGS).add(log);
        tag(Tags.Blocks.NATURAL_WOODS).add(woodBlock);
        tag(Tags.Blocks.STRIPPED_LOGS).add(strippedLog);
        tag(Tags.Blocks.STRIPPED_WOODS).add(strippedWood);

        tag(BlockTags.LEAVES).add(leaves);
        tag(BlockTags.SAPLINGS).add(sapling);

        tag(BlockTags.MINEABLE_WITH_AXE).add(log, strippedLog, woodBlock, strippedWood, planks, slab, stairs);
        tag(BlockTags.MINEABLE_WITH_HOE).add(leaves);
    }

    /** World-decoration collections: tools, climbing, fences and the enchanting table's shelves. */
    private void furnitureTags() {
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(
                FurnitureBlocks.HOGWARTS_GOTHIC_ARCH.get(),
                FurnitureBlocks.HOGWARTS_STONE_COLUMN.get(),
                FurnitureBlocks.HOGWARTS_STONE_BALUSTRADE.get(),
                FurnitureBlocks.IRON_WALL_SCONCE.get(),
                FurnitureBlocks.MAGICAL_LANTERN.get());
        tag(BlockTags.MINEABLE_WITH_AXE).add(
                FurnitureBlocks.ACADEMY_DESK.get(),
                FurnitureBlocks.ACADEMY_CHAIR.get(),
                FurnitureBlocks.REFECTORY_TABLE.get(),
                FurnitureBlocks.REFECTORY_BENCH.get(),
                FurnitureBlocks.MAGICAL_WALL_CLOCK.get(),
                FurnitureBlocks.LIBRARY_BOOKSHELF.get(),
                FurnitureBlocks.LIBRARY_BOOKSHELF_SPARSE.get(),
                FurnitureBlocks.WAND_RACK_OAK.get(),
                FurnitureBlocks.WAND_RACK_OXBLOOD.get(),
                FurnitureBlocks.WAND_RACK_INK.get(),
                FurnitureBlocks.WAND_RACK_LEATHER.get(),
                FurnitureBlocks.LIBRARY_LADDER.get(),
                FurnitureBlocks.READING_ARMCHAIR.get(),
                FurnitureBlocks.DESK_GLOBE.get(),
                FurnitureBlocks.FLOATING_BOOK.get());
        // Balustrades join like fences (FenceBlock only joins blocks in #fences); stone, so not #wooden_fences.
        tag(BlockTags.FENCES).add(FurnitureBlocks.HOGWARTS_STONE_BALUSTRADE.get());
        tag(BlockTags.CLIMBABLE).add(FurnitureBlocks.LIBRARY_LADDER.get());
        tag(BlockTags.ENCHANTMENT_POWER_PROVIDER).add(FurnitureBlocks.LIBRARY_BOOKSHELF.get(),
                FurnitureBlocks.LIBRARY_BOOKSHELF_SPARSE.get());
        tag(BlockTags.WOOL_CARPETS).add(FurnitureBlocks.ACADEMY_CARPET.get(), FurnitureBlocks.LIBRARY_CARPET.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(FurnitureBlocks.MINISTRY_GILT_PLAQUE.get(),
                FurnitureBlocks.SPIRE_FINIAL.get());
        tag(BlockTags.MINEABLE_WITH_AXE).add(FurnitureBlocks.ACADEMY_NOTICE_BOARD.get());
        FurnitureBlocks.BEDS.forEach(b -> tag(BlockTags.BEDS).add(b.get()));
        FurnitureBlocks.BEDS.forEach(b -> tag(BlockTags.MINEABLE_WITH_AXE).add(b.get()));
        tag(BlockTags.MINEABLE_WITH_AXE).add(FurnitureBlocks.WALNUT_WARDROBE.get(), FurnitureBlocks.CHEST_OF_DRAWERS.get(),
                FurnitureBlocks.DISPLAY_CASE_BLOCK.get(), FurnitureBlocks.ROUND_TABLE.get(), FurnitureBlocks.SIDE_TABLE.get(),
                FurnitureBlocks.WINGBACK_ARMCHAIR_CRIMSON.get(), FurnitureBlocks.WINGBACK_ARMCHAIR_AZURE.get(),
                FurnitureBlocks.WINGBACK_ARMCHAIR_PLUM.get(), FurnitureBlocks.POTION_WORKBENCH.get(),
                FurnitureBlocks.APOTHECARY_CABINET.get(), FurnitureBlocks.POTION_RACK.get(), FurnitureBlocks.STORAGE_CRATE.get(),
                FurnitureBlocks.MINISTRY_LEATHER_CHAIR.get(), FurnitureBlocks.KNOCKTURN_THRONE.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(FurnitureBlocks.MINISTRY_FILING_CABINET.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(FurnitureBlocks.WARM_LANTERN.get(),
                FurnitureBlocks.GLOBE_LAMP.get(), FurnitureBlocks.GREEN_FLAME_LANTERN.get(),
                FurnitureBlocks.CANDELABRA.get(), FurnitureBlocks.RUBY_CRYSTAL_CLUSTER.get(),
                FurnitureBlocks.EMERALD_CRYSTAL_CLUSTER.get(), FurnitureBlocks.SAPPHIRE_CRYSTAL_CLUSTER.get(),
                FurnitureBlocks.MOONSTONE_CRYSTAL_CLUSTER.get(), FurnitureBlocks.GOLDEN_TROPHY_CUP.get(),
                FurnitureBlocks.SILVER_TROPHY_CUP.get(), FurnitureBlocks.OWL_STATUE.get(), FurnitureBlocks.GARGOYLE_STATUE.get(),
                FurnitureBlocks.WIZARD_STATUE.get(),
                FurnitureBlocks.GLOWING_RUNESTONE.get());
        tag(BlockTags.MINEABLE_WITH_AXE).add(FurnitureBlocks.ENCHANTED_MIRROR.get(), FurnitureBlocks.DARK_MIRROR.get(),
                FurnitureBlocks.GRANDFATHER_CLOCK.get(), FurnitureBlocks.HERALDIC_SHIELD.get());
        tag(BlockTags.WOOL_CARPETS).add(FurnitureBlocks.DORMITORY_CARPET.get(), FurnitureBlocks.MINISTRY_CARPET.get(),
                FurnitureBlocks.GRINGOTTS_CARPET.get(), FurnitureBlocks.KNOCKTURN_CARPET.get());
        tag(BlockTags.MINEABLE_WITH_AXE).add(FurnitureBlocks.CHAINED_CHAIR.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(FurnitureBlocks.MINISTRY_GILT_BARS.get(), FurnitureBlocks.LIFT_PANEL.get(),
                FurnitureBlocks.TELEPHONE_BOX.get());
        FurnitureBlocks.FOUNTAIN.forEach(b -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(b.get()));
        ArchitectureBlocks.FAMILY_PIECES.forEach(b -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(b.get()));
        tag(BlockTags.MINEABLE_WITH_AXE).add(ArchitectureBlocks.OAK_CORBEL.get(), ArchitectureBlocks.GREEN_SHOPFRONT_CORBEL.get());
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ArchitectureBlocks.GRANITE_CORBEL.get());
        ArchitectureBlocks.BALUSTRADES.forEach(b -> tag(BlockTags.FENCES).add(b.get()));
        for (var f : at.koopro.wizardsandbeasts.registry.WoodFittings.WOODS) {
            tag(BlockTags.MINEABLE_WITH_AXE).add(f.door().get(), f.trapdoor().get(), f.fence().get(), f.gate().get(),
                    f.button().get(), f.plate().get(), f.sign().get(), f.wallSign().get(), f.hangingSign().get(),
                    f.wallHangingSign().get());
            tag(BlockTags.WOODEN_DOORS).add(f.door().get());
            tag(BlockTags.WOODEN_TRAPDOORS).add(f.trapdoor().get());
            tag(BlockTags.WOODEN_FENCES).add(f.fence().get());
            tag(BlockTags.FENCE_GATES).add(f.gate().get());
            tag(BlockTags.WOODEN_BUTTONS).add(f.button().get());
            tag(BlockTags.WOODEN_PRESSURE_PLATES).add(f.plate().get());
            tag(BlockTags.STANDING_SIGNS).add(f.sign().get());
            tag(BlockTags.WALL_SIGNS).add(f.wallSign().get());
            tag(BlockTags.CEILING_HANGING_SIGNS).add(f.hangingSign().get());
            tag(BlockTags.WALL_HANGING_SIGNS).add(f.wallHangingSign().get());
            tag(BlockTags.WOODEN_SHELVES).add(f.shelf().get());
            tag(BlockTags.MINEABLE_WITH_AXE).add(f.shelf().get());
            tag(BlockTags.FLOWER_POTS).add(f.pottedSapling().get());
        }
        for (var d : at.koopro.wizardsandbeasts.registry.WoodFittings.DOORS) {
            tag(d.metal() ? BlockTags.MINEABLE_WITH_PICKAXE : BlockTags.MINEABLE_WITH_AXE)
                    .add(d.door().get(), d.trapdoor().get());
            tag(BlockTags.DOORS).add(d.door().get());
            tag(BlockTags.TRAPDOORS).add(d.trapdoor().get());
        }
        for (var piece : ArchitectureBlocks.PIECES) {
            Block block = piece.block().get();
            tag(piece.wood() ? BlockTags.MINEABLE_WITH_AXE : BlockTags.MINEABLE_WITH_PICKAXE).add(block);
            switch (piece.shape()) {
                case WALL -> tag(BlockTags.WALLS).add(block);
                case STAIRS -> tag(BlockTags.STAIRS).add(block);
                case SLAB -> tag(BlockTags.SLABS).add(block);
                default -> { }
            }
        }
    }
}
