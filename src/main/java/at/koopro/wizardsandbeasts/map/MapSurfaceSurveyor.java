package at.koopro.wizardsandbeasts.map;

import at.koopro.wizardsandbeasts.map.chart.MapGlyph;
import at.koopro.wizardsandbeasts.map.chart.MapSheet;
import at.koopro.wizardsandbeasts.map.chart.MapSheetBook;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Arrays;
import java.util.UUID;

/**
 * Draws the country around the holder block by block: water, single trees, paths, fences, roofs and how the ground
 * rises.
 *
 * <p>Looks down from the heightmap and stops at the first ground it meets, so nothing under a roof or a hill is ever
 * read. Rooms come from {@link MapRoomSurveyor}, and only for somebody who is in them.
 */
public final class MapSurfaceSurveyor {

    /** Chunks from the holder that are drawn close. The country view reaches further with its one tile a chunk. */
    static final int RADIUS_CHUNKS = 8;
    /** New sheets a pass. Two hundred and fifty-six columns each, so this is the whole cost of walking. */
    private static final int BUDGET_PER_PASS = 4;
    /** Blocks looked down through leaves and grass before a column is given up. */
    private static final int MAX_LOOK_DOWN = 48;
    /** A built block this far over the ground around it is a roof, not paving. */
    private static final int ROOF_HEIGHT = 3;
    private static final int TREE_SPACING_SQ = 7;

    private MapSurfaceSurveyor() {
    }

    public static boolean survey(ServerPlayer player, ServerLevel level, MapAtlas atlas, UUID mapId, Identifier dimension,
                          int[] ringOffsets) {
        if (level.dimensionType().hasCeiling()) {
            return false; // from above there is only the roof of the world
        }
        int centreX = player.getBlockX() >> 4;
        int centreZ = player.getBlockZ() >> 4;
        MapSheetBook book = atlas.sheets(dimension);
        int budget = BUDGET_PER_PASS;
        boolean changed = false;
        for (int packed : ringOffsets) {
            int dx = (short) (packed >> 16);
            int dz = (short) packed;
            if (budget <= 0 || dx * dx + dz * dz > RADIUS_CHUNKS * RADIUS_CHUNKS) {
                break;
            }
            long key = MapSheetBook.key(centreX + dx, centreZ + dz);
            if (book.hasSurface(key)) {
                continue;
            }
            LevelChunk chunk = level.getChunkSource().getChunkNow(centreX + dx, centreZ + dz);
            if (chunk == null) {
                continue;
            }
            budget--;
            changed |= draw(chunk, level, book, key, mapId, dimension);
        }
        if (budget == BUDGET_PER_PASS) {
            // Nothing new to draw: look again at one sheet nearby, so a felled wood and a new house find their way in.
            int reach = 4;
            int cx = centreX + level.getRandom().nextInt(2 * reach + 1) - reach;
            int cz = centreZ + level.getRandom().nextInt(2 * reach + 1) - reach;
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk != null) {
                changed |= draw(chunk, level, book, MapSheetBook.key(cx, cz), mapId, dimension);
            }
        }
        return changed;
    }

    private static boolean draw(LevelChunk chunk, ServerLevel level, MapSheetBook book, long key, UUID mapId,
                                Identifier dimension) {
        byte[] glyphs = new byte[MapSheet.CELLS];
        short[] heights = new short[MapSheet.HEIGHT_SIDE * MapSheet.HEIGHT_SIDE];
        look(chunk, level, glyphs, heights);
        MapSheet sheet = book.open(key);
        if (!sheet.setSurface(glyphs, heights)) {
            return false;
        }
        book.put(key, sheet);
        MapSessions.invalidateSheet(mapId, dimension, key);
        return true;
    }

    /** Fills in one chunk's glyphs and ground heights. */
    static void look(LevelChunk chunk, ServerLevel level, byte[] glyphs, short[] heights) {
        int baseX = chunk.getPos().getMinBlockX();
        int baseZ = chunk.getPos().getMinBlockZ();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int[] ground = new int[MapSheet.CELLS];
        // Built blocks wait until the ground around them is known, which tells a terrace from a roof.
        boolean[] built = new boolean[MapSheet.CELLS];

        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int i = z * 16 + x;
                int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                int floor = Math.max(level.getMinY(), y - MAX_LOOK_DOWN);
                boolean leaves = false;
                BlockState trunk = null;
                BlockState state = chunk.getBlockState(at.set(baseX + x, y, baseZ + z));
                while (y > floor) {
                    if (state.getBlock() instanceof LeavesBlock || state.is(BlockTags.LEAVES)) {
                        leaves = true;
                    } else if (state.is(BlockTags.LOGS)) {
                        trunk = state;
                        if (!leaves) {
                            break; // the top of a wall of logs, or a post
                        }
                    } else if (!state.isAir() && (!state.getFluidState().isEmpty()
                            || !state.getCollisionShape(level, at).isEmpty() && !state.is(Blocks.SNOW))) {
                        break;
                    }
                    y--;
                    state = chunk.getBlockState(at.set(baseX + x, y, baseZ + z));
                }
                ground[i] = y;
                if (trunk != null && leaves) {
                    glyphs[i] = trunk.is(BlockTags.SPRUCE_LOGS) ? MapGlyph.PINE : MapGlyph.TREE;
                } else if (!state.getFluidState().isEmpty() || state.is(BlockTags.ICE)) {
                    glyphs[i] = MapGlyph.WATER;
                } else if (state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS) || state.is(BlockTags.FENCE_GATES)) {
                    glyphs[i] = MapGlyph.FENCE;
                } else if (state.is(Blocks.DIRT_PATH)) {
                    glyphs[i] = MapGlyph.PATH;
                } else if (state.is(MapReach.NATURAL_GROUND) || state.isAir()) {
                    glyphs[i] = MapGlyph.GROUND;
                } else {
                    built[i] = true;
                    glyphs[i] = overWater(chunk, at, baseX + x, y, baseZ + z) ? MapGlyph.BRIDGE : MapGlyph.PATH;
                }
            }
        }
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int i = z * 16 + x;
                if (built[i] && glyphs[i] != MapGlyph.BRIDGE
                        && (ground[i] - around(ground, built, x, z) >= ROOF_HEIGHT
                        || hollow(chunk, at, baseX + x, ground[i], baseZ + z))) {
                    glyphs[i] = MapGlyph.BUILDING;
                }
            }
        }
        thinTrees(glyphs);
        patchHeights(glyphs, ground, heights);
    }

    private static boolean overWater(LevelChunk chunk, BlockPos.MutableBlockPos at, int x, int y, int z) {
        for (int down = 1; down <= 5; down++) {
            BlockState state = chunk.getBlockState(at.set(x, y - down, z));
            if (!state.getFluidState().isEmpty()) {
                return true;
            }
            if (down > 1 && !state.isAir()) {
                return false;
            }
        }
        return false;
    }

    /** Whether there is room for a person under this block, which makes it a roof. */
    private static boolean hollow(LevelChunk chunk, BlockPos.MutableBlockPos at, int x, int y, int z) {
        int air = 0;
        for (int down = 1; down <= 8; down++) {
            air = chunk.getBlockState(at.set(x, y - down, z)).isAir() ? air + 1 : 0;
            if (air >= 2) {
                return true;
            }
        }
        return false;
    }

    /** Height of the lowest open ground within four blocks, or of the lowest column when none of it is open. */
    private static int around(int[] ground, boolean[] built, int x, int z) {
        int open = Integer.MAX_VALUE;
        int any = Integer.MAX_VALUE;
        for (int dz = Math.max(0, z - 4); dz <= Math.min(15, z + 4); dz++) {
            for (int dx = Math.max(0, x - 4); dx <= Math.min(15, x + 4); dx++) {
                int i = dz * 16 + dx;
                any = Math.min(any, ground[i]);
                if (!built[i]) {
                    open = Math.min(open, ground[i]);
                }
            }
        }
        return open != Integer.MAX_VALUE ? open : any;
    }

    /** One mark for one trunk: a trunk two blocks thick, or its neighbour a step away, is not drawn twice. */
    static void thinTrees(byte[] glyphs) {
        int[] kept = new int[MapSheet.CELLS];
        int count = 0;
        for (int i = 0; i < glyphs.length; i++) {
            if (glyphs[i] != MapGlyph.TREE && glyphs[i] != MapGlyph.PINE) {
                continue;
            }
            boolean crowded = false;
            for (int k = 0; k < count && !crowded; k++) {
                int dx = (kept[k] & 15) - (i & 15);
                int dz = (kept[k] >> 4) - (i >> 4);
                crowded = dx * dx + dz * dz < TREE_SPACING_SQ;
            }
            if (crowded) {
                glyphs[i] = MapGlyph.GROUND;
            } else {
                kept[count++] = i;
            }
        }
    }

    private static void patchHeights(byte[] glyphs, int[] ground, short[] heights) {
        Arrays.fill(heights, MapSheet.NO_HEIGHT);
        for (int i = 0; i < glyphs.length; i++) {
            if (glyphs[i] == MapGlyph.BUILDING || glyphs[i] == MapGlyph.BRIDGE) {
                continue;
            }
            int patch = (i >> 6) * MapSheet.HEIGHT_SIDE + ((i & 15) >> 2);
            if (heights[patch] == MapSheet.NO_HEIGHT || ground[i] < heights[patch]) {
                heights[patch] = (short) ground[i];
            }
        }
    }
}
