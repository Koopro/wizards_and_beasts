package at.koopro.wizardsandbeasts.settlement;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.diagon.DiagonAlleyEvents;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;
import java.util.Set;

/**
 * The hearth of the Three Broomsticks, which puts Hogsmeade on the Floo Network. The village can lie thousands of blocks
 * from the Leaky Cauldron: the first way there is a journey, every later one a pinch of powder.
 *
 * <p>The address is registered when the landlady's post is first looked at, so only once somebody has come near. A
 * village from before 2027-01 has a fireplace one block wide, which is no hearth to step into. It is rebuilt as the
 * template has it now, but only while nothing stands there that the village was not built of.
 */
@NullMarked
public final class VillageHearth {

    /** The Floo address of the inn's hearth. */
    public static final String ADDRESS = "Hogsmeade";
    /** The role whose post finds the hearth. */
    public static final String LANDLADY = WizardsAndBeastsMod.MODID + ":three_broomsticks";

    public static final Identifier STREET = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "hogsmeade/high_street/a");
    private static final ResourceKey<Structure> VILLAGE = ResourceKey.create(Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "hogsmeade"));

    /** In the street's template: the grate, the old campfire, and the corners of everything the wider hearth takes up. */
    public static final BlockPos GRATE = new BlockPos(20, 2, 2);
    public static final BlockPos CAMPFIRE = new BlockPos(21, 2, 2);
    private static final BlockPos FROM = new BlockPos(18, 1, 1);
    private static final BlockPos TO = new BlockPos(22, 11, 3);

    /** What stood in that space when the village was generated. */
    private static final Set<String> AS_BUILT = Set.of("hogsmeade_chimney_brick", "hogsmeade_worn_stone", "hogsmeade_stone_bricks",
            "three_broomsticks_planks", "heraldic_shield");

    private VillageHearth() {}

    /** Finds the inn round its landlady's {@code post} and sees to its hearth; true once there is nothing left to do. */
    public static boolean look(ServerLevel level, BlockPos post) {
        Optional<Structure> village = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOptional(VILLAGE);
        if (village.isEmpty()) {
            return true;
        }
        StructureStart start = level.structureManager().getStructureWithPieceAt(post, village.get());
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof PoolElementStructurePiece element && piece.getBoundingBox().isInside(post)
                    && post.equals(at(element.getPosition(), element.getRotation(), new BlockPos(19, 1, 4)))) {
                return settle(level, element.getPosition(), element.getRotation());
            }
        }
        return true; // a post set down by hand, in no village
    }

    /** Rebuilds an old fireplace and registers the hearth; false while part of it is not loaded. */
    public static boolean settle(ServerLevel level, BlockPos origin, Rotation rotation) {
        BoundingBox space = BoundingBox.fromCorners(at(origin, rotation, FROM), at(origin, rotation, TO));
        if (!level.hasChunksAt(space.minX(), space.minZ(), space.maxX(), space.maxZ())) {
            return false;
        }
        BlockPos grate = at(origin, rotation, GRATE);
        if (level.getBlockState(at(origin, rotation, CAMPFIRE)).is(Blocks.CAMPFIRE) && untouched(level, space)) {
            StructureTemplate street = level.getStructureManager().get(STREET).orElse(null);
            if (street != null) {
                street.placeInWorld(level, origin, origin, new StructurePlaceSettings().setRotation(rotation)
                        .setBoundingBox(space).setIgnoreEntities(true), level.getRandom(), Block.UPDATE_CLIENTS);
            }
        }
        if (level.getBlockState(grate).is(ModBlocks.FLOO_GRATE.get())) {
            DiagonAlleyEvents.syncHearth(level, grate, ADDRESS);
        }
        return true;
    }

    private static boolean untouched(ServerLevel level, BoundingBox space) {
        return BlockPos.betweenClosedStream(space).allMatch(pos -> {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.CAMPFIRE) || state.is(Blocks.SPRUCE_PLANKS)
                    || state.is(Blocks.DARK_OAK_TRAPDOOR) || state.is(Blocks.RED_CARPET)) {
                return true;
            }
            Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
            return id.getNamespace().equals(WizardsAndBeastsMod.MODID) && AS_BUILT.contains(id.getPath());
        });
    }

    private static BlockPos at(BlockPos origin, Rotation rotation, BlockPos inTemplate) {
        return origin.offset(StructureTemplate.transform(inTemplate, Mirror.NONE, rotation, BlockPos.ZERO));
    }
}
