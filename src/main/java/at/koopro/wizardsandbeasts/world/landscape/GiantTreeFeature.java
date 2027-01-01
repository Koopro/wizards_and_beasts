package at.koopro.wizardsandbeasts.world.landscape;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.at;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.random;

/**
 * The old trees of the ancient forest, each up to forty blocks high on roots one can walk under, and the fallen one in a
 * glade. Runs once a chunk and plants the trees of a loose grid whose middle lies in it, so they keep their distance
 * across chunk borders.
 */
public final class GiantTreeFeature extends Feature<NoneFeatureConfiguration> {

    private static final int CELL = 22;
    /** A chunk may write into its neighbours and no further. */
    private static final int REACH = 15;
    /** Logs that stand, logs that lie, and leaves from here on. */
    private static final int TRUNK = 1;
    private static final int LYING = 2;
    private static final int LEAF = 10;
    /** Leaves further than this from a log wither. */
    private static final int LEAF_REACH = 6;

    public GiantTreeFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        Landscape landscape = Landscape.of(level.getLevel().getChunkSource().randomState().router().finalDensity());
        if (landscape == null) {
            return false;
        }
        int minX = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(context.origin().getX()));
        int minZ = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(context.origin().getZ()));
        boolean placed = false;
        for (int i = Math.floorDiv(minX, CELL); i <= Math.floorDiv(minX + 15, CELL); i++) {
            for (int j = Math.floorDiv(minZ, CELL); j <= Math.floorDiv(minZ + 15, CELL); j++) {
                int seed = landscape.seedOf(i, j);
                int x = (int) ((i + 0.05 + 0.9 * random(seed, 1, 71)) * CELL);
                int z = (int) ((j + 0.05 + 0.9 * random(seed, 2, 71)) * CELL);
                if (x >= minX && x < minX + 16 && z >= minZ && z < minZ + 16) {
                    ForestColumn ground = landscape.forest(x, z);
                    if (ground.share() > 0.9 && ground.glade() > 7 && ground.brook() > 7) {
                        placed |= new Plan(level, x, (int) Math.floor(ground.top()), z, seed).tree();
                    }
                }
            }
        }
        AncientForest.Glade glade = landscape.glade(minX + 8, minZ + 8);
        if (glade != null && glade.x() >= minX && glade.x() < minX + 16 && glade.z() >= minZ && glade.z() < minZ + 16) {
            int x = (int) glade.x();
            int z = (int) glade.z();
            placed |= new Plan(level, x, (int) Math.floor(landscape.forest(x, z).top()), z, landscape.seedOf(x, z)).fallen();
        }
        return placed;
    }

    /** One tree, drawn in full before the first block is set. */
    private static final class Plan {
        private final WorldGenLevel level;
        private final int x;
        private final int y;
        private final int z;
        private final int seed;
        private final Long2IntOpenHashMap blocks = new Long2IntOpenHashMap();
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        Plan(WorldGenLevel level, int x, int y, int z, int seed) {
            this.level = level;
            this.x = x;
            this.y = y;
            this.z = z;
            this.seed = seed;
        }

        private double chance(int what) {
            return random(seed, what, 72);
        }

        boolean tree() {
            double size = chance(0);
            double radius = 2.3 + 1.6 * size;
            int height = 27 + (int) (14 * size);
            trunk(radius, height);
            int roots = 5 + (int) (3 * chance(1));
            for (int i = 0; i < roots; i++) {
                root(i, i * 2 * Math.PI / roots + 0.6 * chance(10 + i), radius);
            }
            for (int i = 0; i < 8; i++) {
                // Each branch turns on by the golden angle, so none shades the one below.
                branch(i, i * 2.4 + 0.6 * chance(50 + i), y + height * (0.5 + 0.06 * i));
            }
            leaves(x, y + height + 3, z, 6.5, 3.2);
            boolean dark = chance(2) > 0.35;
            return clear() && grow(dark ? Blocks.DARK_OAK_LOG : Blocks.OAK_LOG, dark ? Blocks.DARK_OAK_WOOD : Blocks.OAK_WOOD,
                    dark ? Blocks.DARK_OAK_LEAVES : Blocks.OAK_LEAVES);
        }

        /** An old trunk lying across the glade. */
        boolean fallen() {
            double turn = Math.PI * chance(3);
            for (double t = -10; t <= 10; t += 0.5) {
                ball(x + Math.cos(turn) * t, y + 1.2, z + Math.sin(turn) * t, 1.9 - 0.04 * (t + 10), LYING);
            }
            BlockState bark = Blocks.DARK_OAK_WOOD.defaultBlockState().setValue(RotatedPillarBlock.AXIS,
                    Math.abs(Math.cos(turn)) > 0.7 ? Direction.Axis.X : Direction.Axis.Z);
            if (!clear()) {
                return false;
            }
            for (long at : blocks.keySet().toLongArray()) {
                pos.set(at);
                if (gives(level.getBlockState(pos))) {
                    level.setBlock(pos, bark, Block.UPDATE_CLIENTS);
                    if (!blocks.containsKey(BlockPos.offset(at, Direction.UP)) && random(seed, pos.getX(), pos.getZ()) > 0.55
                            && level.isEmptyBlock(pos.move(Direction.UP))) {
                        level.setBlock(pos, Blocks.MOSS_CARPET.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            return true;
        }

        private void trunk(double radius, int height) {
            for (int up = 0; up < height; up++) {
                double wide = radius * (1 - 0.45 * up / height) + (up < 5 ? (5 - up) * 0.22 : 0);
                double midX = x + 1.5 * at(up / 11.0, seed % 997) - 1.5 * at(0, seed % 997);
                double midZ = z + 1.5 * at(up / 11.0, seed % 991 + 50) - 1.5 * at(0, seed % 991 + 50);
                for (int a = -6; a <= 6; a++) {
                    for (int b = -6; b <= 6; b++) {
                        if (Math.hypot(a, b) <= wide * (1 + 0.16 * Math.sin(5 * Math.atan2(b, a) + seed % 7))) {
                            put(midX + a, y + up, midZ + b, TRUNK);
                            // On a slope the foot goes down to the ground.
                            for (int down = 1; up == 0 && down < 10; down++) {
                                pos.set((int) Math.floor(midX + a), y - down, (int) Math.floor(midZ + b));
                                if (!level.getBlockState(pos).canBeReplaced() && !level.getBlockState(pos).is(BlockTags.LEAVES)) {
                                    break;
                                }
                                put(midX + a, y - down, midZ + b, TRUNK);
                            }
                        }
                    }
                }
            }
        }

        private void root(int i, double angle, double radius) {
            double length = 6 + 6 * chance(20 + i);
            double arch = 3 + 4.5 * chance(30 + i);
            double phase = 6 * chance(40 + i);
            double rootX = x + Math.cos(angle) * radius * 0.7;
            double rootZ = z + Math.sin(angle) * radius * 0.7;
            for (double t = 0; t <= 1; t += 0.02) {
                double way = angle + 0.55 * Math.sin(t * 4 + phase);
                rootX += Math.cos(way) * length * 0.02;
                rootZ += Math.sin(way) * length * 0.02;
                double rootY = y + (1 - t) * arch * (1 - 0.75 * t) + 3.2 * Math.sin(t * 7 + phase) * t * (1 - t) - t * 2.2;
                ball(rootX, rootY, rootZ, 1.25 * (1 - 0.62 * t), LYING);
            }
        }

        private void branch(int i, double angle, double from) {
            double length = 5 + 3.5 * chance(60 + i);
            double tipX = x;
            double tipY = from;
            double tipZ = z;
            for (double t = 0; t < length; t++) {
                tipX += Math.cos(angle + 0.3 * Math.sin(t));
                tipZ += Math.sin(angle + 0.3 * Math.sin(t));
                tipY += 0.5;
                ball(tipX, tipY, tipZ, t < length / 2 ? 1.1 : 0.6, LYING);
            }
            leaves(tipX, tipY + 1, tipZ, 6.2, 3);
            leaves(tipX - Math.cos(angle) * 4, tipY + 3, tipZ - Math.sin(angle) * 4, 5, 2.6);
        }

        private void ball(double midX, double midY, double midZ, double radius, int kind) {
            int wide = (int) Math.ceil(radius);
            for (int a = -wide; a <= wide; a++) {
                for (int b = -wide; b <= wide; b++) {
                    for (int c = -wide; c <= wide; c++) {
                        if (a * a + b * b + c * c <= radius * radius) {
                            put(midX + a, midY + b, midZ + c, kind);
                        }
                    }
                }
            }
        }

        private void leaves(double midX, double midY, double midZ, double wide, double high) {
            for (int a = -8; a <= 8; a++) {
                for (int b = -4; b <= 4; b++) {
                    for (int c = -8; c <= 8; c++) {
                        double inside = (a * a + c * c) / (wide * wide) + b * b / (high * high);
                        if (inside < 0.55 || inside < 1.45 && inside < 1 + 0.45 * at((midX + a) / 2.7, (midY + b) / 2.7, (midZ + c) / 2.7)) {
                            put(midX + a, midY + b, midZ + c, LEAF + LEAF_REACH + 1);
                        }
                    }
                }
            }
        }

        private void put(double atX, double atY, double atZ, int kind) {
            int blockX = (int) Math.floor(atX);
            int blockZ = (int) Math.floor(atZ);
            if (Math.abs(blockX - x) > REACH || Math.abs(blockZ - z) > REACH) {
                return;
            }
            long at = BlockPos.asLong(blockX, (int) Math.floor(atY), blockZ);
            int there = blocks.get(at);
            if (there == 0 || kind < there) {
                blocks.put(at, kind);
            }
        }

        /** Nothing built may stand where the tree wants to. */
        private boolean clear() {
            for (Long2IntMap.Entry entry : blocks.long2IntEntrySet()) {
                pos.set(entry.getLongKey());
                if (entry.getIntValue() == TRUNK && pos.getY() > y + 2 && !gives(level.getBlockState(pos))) {
                    return false;
                }
            }
            pos.set(x, y, z);
            return level.getBlockState(pos).is(BlockTags.DIRT) || level.getBlockState(pos).is(BlockTags.BASE_STONE_OVERWORLD);
        }

        private boolean grow(Block log, Block wood, Block leaf) {
            LongArrayFIFOQueue reached = new LongArrayFIFOQueue();
            for (Long2IntMap.Entry entry : blocks.long2IntEntrySet()) {
                pos.set(entry.getLongKey());
                if (entry.getIntValue() < LEAF) {
                    reached.enqueue(entry.getLongKey());
                    if (gives(level.getBlockState(pos))) {
                        level.setBlock(pos, (entry.getIntValue() == TRUNK ? log : wood).defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
            while (!reached.isEmpty()) {
                long at = reached.dequeueLong();
                int next = Math.max(LEAF, blocks.get(at)) + 1;
                for (Direction way : Direction.values()) {
                    long beside = BlockPos.offset(at, way);
                    if (blocks.get(beside) > next && next <= LEAF + LEAF_REACH) {
                        blocks.put(beside, next);
                        reached.enqueue(beside);
                    }
                }
            }
            BlockState leaves = leaf.defaultBlockState();
            for (Long2IntMap.Entry entry : blocks.long2IntEntrySet()) {
                int distance = entry.getIntValue() - LEAF;
                pos.set(entry.getLongKey());
                if (distance > 0 && distance <= LEAF_REACH && level.isEmptyBlock(pos)) {
                    level.setBlock(pos, leaves.setValue(LeavesBlock.DISTANCE, distance), Block.UPDATE_CLIENTS);
                }
            }
            return true;
        }

        private static boolean gives(BlockState state) {
            return state.isAir() || state.canBeReplaced() || state.is(BlockTags.DIRT) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                    || state.is(Blocks.MOSSY_COBBLESTONE) || state.is(BlockTags.LEAVES)
                    || state.is(BlockTags.LOGS) || state.is(BlockTags.FLOWERS);
        }
    }
}
