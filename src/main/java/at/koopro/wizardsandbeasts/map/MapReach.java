package at.koopro.wizardsandbeasts.map;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Reads blocks for one survey pass without ever loading a chunk: outside the loaded ones there is nothing.
 *
 * <p>The surveyors look at hundreds of blocks in the same few chunks, so the last chunk is kept at hand.
 */
final class MapReach {

    /** Ground the world made: rock, soil, sand, snow. What lies on it under the open sky is country, not a room. */
    static final TagKey<Block> NATURAL_GROUND = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "map_natural_ground"));

    /** Carpets and thin snow are walked over, not into. */
    private static final double UNDERFOOT = 0.26;

    private final ServerLevel level;
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    private @Nullable LevelChunk chunk;
    private int chunkX = Integer.MIN_VALUE;
    private int chunkZ = Integer.MIN_VALUE;

    MapReach(ServerLevel level) {
        this.level = level;
    }

    @Nullable LevelChunk chunkAt(int blockX, int blockZ) {
        int cx = blockX >> 4;
        int cz = blockZ >> 4;
        if (cx != chunkX || cz != chunkZ) {
            chunkX = cx;
            chunkZ = cz;
            chunk = level.getChunkSource().getChunkNow(cx, cz);
        }
        return chunk;
    }

    boolean loaded(int x, int z) {
        return chunkAt(x, z) != null;
    }

    BlockState state(int x, int y, int z) {
        LevelChunk at = chunkAt(x, z);
        return at == null ? Blocks.AIR.defaultBlockState() : at.getBlockState(cursor.set(x, y, z));
    }

    /** Whether a person's legs or head fit into this block. */
    boolean free(int x, int y, int z) {
        BlockState state = state(x, y, z);
        if (state.isAir() || state.is(BlockTags.CLIMBABLE)) {
            return true;
        }
        VoxelShape shape = state.getCollisionShape(level, cursor.set(x, y, z));
        return shape.isEmpty() || shape.max(Direction.Axis.Y) <= UNDERFOOT;
    }

    boolean fullBlock(int x, int y, int z) {
        return state(x, y, z).isCollisionShapeFullBlock(level, cursor.set(x, y, z));
    }

    boolean natural(int x, int y, int z) {
        return state(x, y, z).is(NATURAL_GROUND);
    }

    /** Whether nothing but leaves is over this block. */
    boolean openSky(int x, int y, int z) {
        LevelChunk at = chunkAt(x, z);
        return at != null && !level.dimensionType().hasCeiling()
                && y > at.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /** Height of the ground or roof seen from above, or {@link Integer#MIN_VALUE} where nothing is loaded. */
    int top(int x, int z) {
        LevelChunk at = chunkAt(x, z);
        return at == null ? Integer.MIN_VALUE : at.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }
}
