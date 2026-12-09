package at.koopro.wizardsandbeasts.world;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.material.FluidState;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Grows every wandwood tree from its shipped configuration and measures the result against the
 * real species' growth form, so a tuning slip that turns the ash back into a lollipop or lifts the
 * willow's curtain off the ground fails here instead of in a screenshot review.
 *
 * <p>The trees grow into an in-memory world (flat grass, open sky) through the real
 * {@code minecraft:tree} feature, decorators included. Each check takes the median over a dozen
 * seeds, so one odd tree does not fail the build but a drifted average does.
 *
 * <p>With {@code WB_TREE_DUMP} set, each grown tree is written as a voxel list under
 * {@code build/tree-voxels} for offline rendering.
 */
class WandwoodGrowthFormTest {

    private static final Path CONFIGURED = Path.of("src", "main", "resources", "data",
            "wizards_and_beasts", "worldgen", "configured_feature");
    private static final List<String> SPECIES = List.of("ash", "willow", "yew", "yew_young", "walnut",
            "rowan", "holly", "hawthorn", "blackthorn", "elder");
    private static final int SEEDS = 12;
    private static final BlockPos ORIGIN = new BlockPos(0, 1, 0);

    /** One grown tree, measured in blocks above the grass it stands on. */
    record Grown(Map<BlockPos, BlockState> blocks) {

        List<BlockPos> logs() {
            // Tags are not bound in the unit-test world, so "log" means "every tree block that is not a leaf".
            return blocks.entrySet().stream().filter(e -> !(e.getValue().getBlock() instanceof LeavesBlock))
                    .map(Map.Entry::getKey).toList();
        }

        List<BlockPos> leaves() {
            return blocks.entrySet().stream().filter(e -> e.getValue().getBlock() instanceof LeavesBlock)
                    .map(Map.Entry::getKey).toList();
        }

        int height() {
            return blocks.keySet().stream().mapToInt(BlockPos::getY).max().orElse(0);
        }

        /** The crown's spread along its wider horizontal axis. */
        int width() {
            List<BlockPos> leaves = leaves();
            int x = leaves.stream().mapToInt(BlockPos::getX).max().orElse(0) - leaves.stream().mapToInt(BlockPos::getX).min().orElse(0) + 1;
            int z = leaves.stream().mapToInt(BlockPos::getZ).max().orElse(0) - leaves.stream().mapToInt(BlockPos::getZ).min().orElse(0) + 1;
            return Math.max(x, z);
        }

        /** Height of the lowest leaf above the grass: how much bare bole shows below the crown. */
        int lowestLeaf() {
            return leaves().stream().mapToInt(BlockPos::getY).min().orElse(0) - 1;
        }

        /** Logs standing on the grass: one for a single bole, several for a shrub. */
        int stems() {
            return (int) logs().stream().filter(p -> p.getY() == ORIGIN.getY()).count();
        }

        /** Leaves the game would let decay at once: more than six steps through leaves from any log. */
        int doomedLeaves() {
            Map<BlockPos, Integer> distance = new HashMap<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            for (BlockPos log : logs()) {
                distance.put(log, 0);
                queue.add(log);
            }
            while (!queue.isEmpty()) {
                BlockPos at = queue.poll();
                for (Direction side : Direction.values()) {
                    BlockPos next = at.relative(side);
                    BlockState state = blocks.get(next);
                    if (state != null && state.getBlock() instanceof LeavesBlock && !distance.containsKey(next)) {
                        distance.put(next, distance.get(at) + 1);
                        queue.add(next);
                    }
                }
            }
            return (int) leaves().stream().filter(p -> !blocks.get(p).getValue(LeavesBlock.PERSISTENT))
                    .filter(p -> distance.getOrDefault(p, 99) >= LeavesBlock.DECAY_DISTANCE).count();
        }

        /** Free height under the trunk's own column-neighbours: what a player sees of the bole through a curtain. */
        int openTrunkBand() {
            BlockPos base = logs().stream().filter(p -> p.getY() == ORIGIN.getY()).findFirst().orElse(ORIGIN);
            int band = 0;
            for (int y = ORIGIN.getY(); y < height(); y++) {
                boolean open = true;
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    BlockState s = blocks.get(new BlockPos(base.getX(), y, base.getZ()).relative(side));
                    if (s != null && s.getBlock() instanceof LeavesBlock) {
                        open = false;
                    }
                }
                if (!open) {
                    break;
                }
                band++;
            }
            return band;
        }
    }

    private static TreeConfiguration config(String species) throws IOException {
        JsonObject root = JsonParser.parseString(Files.readString(CONFIGURED.resolve(species + "_tree.json")))
                .getAsJsonObject();
        return TreeConfiguration.CODEC.parse(JsonOps.INSTANCE, root.get("config")).getOrThrow();
    }

    static Grown grow(TreeConfiguration config, long seed) {
        Map<BlockPos, BlockState> placed = new HashMap<>();
        WorldGenLevel level = flatWorld(placed);
        boolean ok = Feature.TREE.place(config, level, null, RandomSource.create(seed), ORIGIN);
        assertTrue(ok, "the tree refused to grow on open grass with seed " + seed);
        Map<BlockPos, BlockState> tree = new HashMap<>();
        placed.forEach((pos, state) -> {
            if (pos.getY() >= ORIGIN.getY() && !state.isAir()) {
                tree.put(pos, state);
            }
        });
        return new Grown(tree);
    }

    /** A world of grass at y 0 and air above, recording every block the feature sets. */
    private static WorldGenLevel flatWorld(Map<BlockPos, BlockState> placed) {
        RandomSource random = RandomSource.create(0);
        return (WorldGenLevel) Proxy.newProxyInstance(WandwoodGrowthFormTest.class.getClassLoader(),
                new Class<?>[]{WorldGenLevel.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getBlockState":
                            return stateAt(placed, (BlockPos) args[0]);
                        case "getFluidState":
                            return stateAt(placed, (BlockPos) args[0]).getFluidState();
                        case "isStateAtPosition":
                            return ((Predicate<BlockState>) args[1]).test(stateAt(placed, (BlockPos) args[0]));
                        case "isFluidAtPosition":
                            return ((Predicate<FluidState>) args[1]).test(stateAt(placed, (BlockPos) args[0]).getFluidState());
                        case "setBlock":
                            placed.put(((BlockPos) args[0]).immutable(), (BlockState) args[1]);
                            return true;
                        case "getMinY":
                            return -64;
                        case "getHeight":
                            return 384;
                        case "ensureCanWrite":
                            return true;
                        case "getRandom":
                            return random;
                        case "isClientSide":
                            return false;
                        case "scheduleTick":
                        case "neighborShapeChanged":
                        case "blockUpdated":
                            return null;
                        case "getBlockEntity":
                            return method.getReturnType() == Optional.class ? Optional.empty() : null;
                        default:
                            if (method.isDefault()) {
                                return java.lang.reflect.InvocationHandler.invokeDefault(proxy, method, args);
                            }
                            return defaultValue(method);
                    }
                });
    }

    private static BlockState stateAt(Map<BlockPos, BlockState> placed, BlockPos pos) {
        BlockState state = placed.get(pos);
        if (state != null) {
            return state;
        }
        return pos.getY() == 0 ? Blocks.GRASS_BLOCK.defaultBlockState()
                : pos.getY() < 0 ? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState();
    }

    private static Object defaultValue(Method method) {
        Class<?> type = method.getReturnType();
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class || type == long.class || type == float.class || type == double.class
                || type == short.class || type == byte.class) {
            return 0;
        }
        return null;
    }

    private static List<Grown> forest(String species) throws IOException {
        TreeConfiguration config = config(species);
        List<Grown> trees = new ArrayList<>();
        for (long seed = 1; seed <= SEEDS; seed++) {
            Grown tree = grow(config, seed);
            trees.add(tree);
            dump(species, seed, tree);
        }
        if (System.getenv("WB_TREE_DUMP") != null) {
            Files.writeString(Path.of("build", "tree-voxels", species + ".profile"), profile(trees)
                    + ", open trunk " + median(trees, Grown::openTrunkBand) + ", doomed " + trees.stream()
                    .mapToInt(Grown::doomedLeaves).sum() + "\n");
        }
        return trees;
    }

    private static void dump(String species, long seed, Grown tree) throws IOException {
        if (System.getenv("WB_TREE_DUMP") == null) {
            return;
        }
        Path dir = Path.of("build", "tree-voxels");
        Files.createDirectories(dir);
        StringBuilder out = new StringBuilder();
        tree.blocks().forEach((pos, state) -> out.append(pos.getX()).append(' ').append(pos.getY()).append(' ')
                .append(pos.getZ()).append(' ').append(state.getBlock() instanceof LeavesBlock ? 'F' : 'L').append('\n'));
        Files.writeString(dir.resolve(species + "_" + seed + ".txt"), out);
    }

    private static int median(List<Grown> trees, java.util.function.ToIntFunction<Grown> metric) {
        int[] values = trees.stream().mapToInt(metric).sorted().toArray();
        return values[values.length / 2];
    }

    private static String profile(List<Grown> trees) {
        return "height " + median(trees, Grown::height) + ", width " + median(trees, Grown::width)
                + ", lowest leaf " + median(trees, Grown::lowestLeaf) + ", stems " + median(trees, Grown::stems);
    }

    @Test
    void everyCrownSurvivesLeafDecay() throws IOException {
        List<String> doomed = new ArrayList<>();
        for (String species : SPECIES) {
            int count = forest(species).stream().mapToInt(Grown::doomedLeaves).sum();
            if (count > 0) {
                doomed.add(species + " (" + count + " over " + SEEDS + " trees)");
            }
        }
        assertEquals(List.of(), doomed,
                "these grow leaves more than six steps from a log, which decay the moment the tree is placed");
    }

    @Test
    void ashIsATallClearBoledTreeWithAHighDome() throws IOException {
        List<Grown> ash = forest("ash");
        String p = profile(ash);
        assertTrue(median(ash, Grown::height) >= 16, "ash too short: " + p);
        assertTrue(median(ash, Grown::height) <= 22, "ash too tall: " + p);
        assertTrue(median(ash, Grown::lowestLeaf) * 2 >= median(ash, Grown::height) - 2,
                "ash crown starts too low; the lower half of the bole should be clear: " + p);
        assertTrue(median(ash, Grown::width) >= 9, "ash crown too narrow for a dome: " + p);
    }

    @Test
    void willowCurtainFallsNearTheGroundAndShowsTheTrunk() throws IOException {
        List<Grown> willow = forest("willow");
        String p = profile(willow);
        assertTrue(median(willow, Grown::lowestLeaf) <= 3, "willow curtain hangs too high: " + p);
        assertTrue(median(willow, Grown::openTrunkBand) >= 2, "willow trunk is hidden by its own curtain: " + p);
        assertTrue(median(willow, Grown::width) >= median(willow, Grown::height), "willow should be broader than tall: " + p);
    }

    @Test
    void ancientYewIsLowAndBroad() throws IOException {
        List<Grown> yew = forest("yew");
        String p = profile(yew);
        assertTrue(median(yew, Grown::width) >= median(yew, Grown::height), "ancient yew should be broader than tall: " + p);
        assertTrue(median(yew, Grown::stems) >= 4, "ancient yew needs its massive 2x2 bole: " + p);
    }

    @Test
    void walnutSpreadsWiderThanItIsTall() throws IOException {
        List<Grown> walnut = forest("walnut");
        String p = profile(walnut);
        assertTrue(median(walnut, Grown::width) > median(walnut, Grown::height), "walnut must be wider than tall: " + p);
        assertTrue(median(walnut, Grown::lowestLeaf) >= 2, "walnut crown sits on the ground: " + p);
    }

    @Test
    void smallTreesAndShrubsKeepTheirSize() throws IOException {
        assertBetween("rowan", Grown::height, 7, 10);
        assertBetween("holly", Grown::height, 6, 9);
        assertBetween("hawthorn", Grown::height, 5, 7);
        assertBetween("blackthorn", Grown::height, 3, 4);
        assertBetween("elder", Grown::height, 5, 8);
        assertTrue(median(forest("blackthorn"), Grown::stems) >= 3, "blackthorn is a many-stemmed shrub");
        assertTrue(median(forest("elder"), Grown::stems) >= 2, "elder grows several stems from the base");
        assertTrue(median(forest("rowan"), Grown::stems) == 1, "rowan grows a single slender stem");
        assertTrue(median(forest("hawthorn"), Grown::stems) == 1, "hawthorn grows a single stem");
    }

    private static void assertBetween(String species, java.util.function.ToIntFunction<Grown> metric, int min, int max)
            throws IOException {
        List<Grown> trees = forest(species);
        int value = median(trees, metric);
        assertTrue(value >= min && value <= max, species + " out of range " + min + ".." + max + ": " + profile(trees));
    }
}
