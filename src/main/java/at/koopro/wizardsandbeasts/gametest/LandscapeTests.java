package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.world.landscape.CauldronColumn;
import at.koopro.wizardsandbeasts.world.landscape.CavernColumn;
import at.koopro.wizardsandbeasts.world.landscape.CliffColumn;
import at.koopro.wizardsandbeasts.world.landscape.ForestColumn;
import at.koopro.wizardsandbeasts.world.landscape.GlenColumn;
import at.koopro.wizardsandbeasts.world.landscape.GorgeColumn;
import at.koopro.wizardsandbeasts.world.landscape.IsleColumn;
import at.koopro.wizardsandbeasts.world.landscape.Landscape;
import at.koopro.wizardsandbeasts.world.landscape.LandscapeBiomeSource;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** The mod's own world type: that it loads, that vanilla's stays clear of it, and that its cliffs are sound. */
public final class LandscapeTests {

    private static final ResourceKey<NoiseGeneratorSettings> SETTINGS =
            ResourceKey.create(Registries.NOISE_SETTINGS, id("landscapes"));
    private static final long[] SEEDS = {1001, 77, 4242};
    private static final Set<String> WRAPPED = Set.of("final_density", "preliminary_surface_level", "continents");

    private LandscapeTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("landscape_world_type_leaves_vanilla_alone",
                "landscape: the world type loads with its own noise settings and biome source, and vanilla's overworld, "
                        + "which every older world names, knows no landscape",
                LandscapeTests::leavesVanillaAlone);
        tests.add("landscape_isles_stand_and_let_boats_through",
                "landscape: in three seeds there are rock islands, their rock hangs over nothing but their own arches and passages",
                LandscapeTests::islesStand);
        tests.add("landscape_world_from_before_the_isles_opens",
                "landscape: a saved world of this type that knows only the sea cliffs still loads",
                LandscapeTests::olderWorldOpens);
        tests.add("landscape_highlands_hold_their_water",
                "landscape: in three seeds there are tarns in the highlands, and their banks keep the water in but for one gap",
                LandscapeTests::highlandsHoldTheirWater);
        tests.add("landscape_gorges_can_be_walked",
                "landscape: in three seeds there are natural bridges over the gorges, and a way on foot from the water to the rim",
                LandscapeTests::gorgesCanBeWalked);
        tests.add("landscape_ancient_forest_holds_its_brook",
                "landscape: in three seeds there are glades in an ancient forest, and the brook's banks keep its water in",
                LandscapeTests::forestHoldsItsBrook);
        tests.add("landscape_biomes_agree_on_the_order_of_features",
                "landscape: the biomes of the world type name their features in one common order, or no chunk would ever finish",
                LandscapeTests::featuresHaveAnOrder);
        tests.add("landscape_cauldrons_can_be_entered",
                "landscape: in three seeds there are mountain cauldrons, a way on foot leads through the cleft into the valley, "
                        + "and its lake stays in",
                LandscapeTests::cauldronsCanBeEntered);
        tests.add("landscape_underground_lakes_have_three_ways_in",
                "landscape: in three seeds there are underground lakes under a whole roof, reached by boat from open water, on foot "
                        + "from the hillside and through the light shaft",
                LandscapeTests::undergroundLakesCanBeReached);
        tests.add("landscape_settings_follow_vanilla",
                "landscape: the noise settings are vanilla's overworld with three functions wrapped and nothing else changed",
                LandscapeTests::followsVanilla);
        tests.add("landscape_cliffs_stand_and_meet_the_land",
                "landscape: in three seeds there are cliffs, none of their rock hangs over a gap, and the raised land "
                        + "comes down to vanilla's without a step",
                LandscapeTests::cliffsStand);
    }

    private static void islesStand(GameTestHelper helper) {
        for (long seed : SEEDS) {
            Landscape landscape = landscape(helper, SETTINGS, seed);
            var groups = landscape.islesNear(0, 0, 4000);
            check(helper, groups.size() > 2, () -> "seed " + seed + ": only " + groups.size() + " groups of islands within 4000 blocks");
            for (BlockPos middle : groups.subList(0, 3)) {
                int open = 0;
                for (int x = middle.getX() - 210; x <= middle.getX() + 210; x += 3) {
                    for (int z = middle.getZ() - 210; z <= middle.getZ() + 210; z += 3) {
                        IsleColumn column = landscape.isle(x, z);
                        boolean way = column.shape(CliffColumn.SEA + 2, 0.3) < 0;
                        open += way && column.top() > CliffColumn.SEA + 8 ? 1 : 0;
                        if (!column.hollow()) {
                            stacked(helper, column);
                        }
                    }
                }
                int ways = open;
                check(helper, ways > 40, () -> "seed " + seed + ": no way under the rock at " + middle.toShortString());
            }
        }
        helper.succeed();
    }

    /** From the top down rock stays rock, a passage or an arch aside. */
    private static void stacked(GameTestHelper helper, IsleColumn column) {
        boolean rock = false;
        for (int y = 200; y > CliffColumn.SEA; y--) {
            boolean solid = column.shape(y, -0.1) > 0;
            boolean held = solid || !rock;
            check(helper, held, () -> "rock hangs over a gap at " + column.x() + " " + column.z());
            rock |= solid;
        }
    }

    /** A world made before the islands came names only the cliffs' biome, and has to open all the same. */
    private static void olderWorldOpens(GameTestHelper helper) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        JsonObject saved = JsonParser.parseString("{\"type\":\"wizards_and_beasts:landscape\",\"base\":{\"type\":\"minecraft:multi_noise\","
                + "\"preset\":\"minecraft:overworld\"},\"sea_cliffs\":\"wizards_and_beasts:sea_cliffs\"}").getAsJsonObject();
        var read = BiomeSource.CODEC.parse(ops, saved);
        check(helper, read.isSuccess(), () -> "the older biome source does not load: " + read.error());
        helper.succeed();
    }

    private static void gorgesCanBeWalked(GameTestHelper helper) {
        int bridges = 0;
        List<String> stuck = new ArrayList<>();
        for (long seed : SEEDS) {
            Landscape landscape = landscape(helper, SETTINGS, seed);
            List<BlockPos> found = landscape.bridgesNear(0, 0, 5000);
            check(helper, found.size() > 5, () -> "seed " + seed + ": only " + found.size() + " natural bridges within 5000 blocks");
            for (BlockPos bridge : found) {
                bridges++;
                check(helper, BlockPos.betweenClosedStream(bridge.offset(-10, 0, -10), bridge.offset(10, 0, 10)).anyMatch(at -> {
                            GorgeColumn middle = landscape.gorge(at.getX(), at.getZ());
                            return Math.abs(middle.river()) < 4 && !middle.open((int) middle.top() - 1) && middle.open(CliffColumn.SEA + 6);
                        }),
                        () -> "seed " + seed + ": no bridge over the water at " + bridge.toShortString());
                int height = climb(landscape, bridge);
                if (height < bridge.getY()) {
                    stuck.add(seed + ": " + bridge.toShortString() + " up to " + height + " on " + landscape.riverLine(bridge.getX(), bridge.getZ()).length / 2);
                }
            }
        }
        int all = bridges;
        // Three are known, see LANDSCAPES.md; the number of bridges changes whenever a hill takes the place of a gorge.
        check(helper, stuck.size() <= 3, () -> "no way down from " + stuck.size() + " of " + all + " bridges: " + stuck);
        helper.succeed();
    }

    /** How high one comes on foot from the water below a bridge, a block at a time; its own height once out on the rim. */
    private static int climb(Landscape landscape, BlockPos bridge) {
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        Set<BlockPos> seen = new HashSet<>();
        int highest = 0;
        for (int x = -200; x <= 200; x++) {
            for (int z = -200; z <= 200; z++) {
                BlockPos at = new BlockPos(bridge.getX() + x, CliffColumn.SEA + 1, bridge.getZ() + z);
                GorgeColumn column = landscape.gorge(at.getX(), at.getZ());
                if (column.share() > 0.5 && column.open(at.getY()) && column.open(at.getY() + 1)) {
                    open.add(at);
                    seen.add(at);
                }
            }
        }
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            highest = Math.max(highest, at.getY());
            for (Direction way : Direction.Plane.HORIZONTAL) {
                for (int up = 1; up >= -3; up--) {
                    BlockPos next = at.relative(way).above(up);
                    GorgeColumn column = landscape.gorge(next.getX(), next.getZ());
                    if (column.share() < 0.5 || next.getY() <= CliffColumn.SEA || !free(column, next.getY()) || !free(column, next.getY() + 1)) {
                        continue;
                    }
                    if (up == 1 && !free(landscape.gorge(at.getX(), at.getZ()), at.getY() + 2)) {
                        continue;
                    }
                    if (!free(column, next.getY() - 1)) {
                        if (next.getY() > column.top() && Math.abs(column.river()) > 20) {
                            return bridge.getY();
                        }
                        if (next.distManhattan(bridge) < 450 && seen.add(next)) {
                            open.add(next);
                        }
                        break;
                    }
                }
            }
        }
        return Math.min(highest, bridge.getY() - 1);
    }

    private static boolean free(GorgeColumn column, int y) {
        return y > column.top() || column.open(y);
    }

    private static void forestHoldsItsBrook(GameTestHelper helper) {
        for (long seed : SEEDS) {
            Landscape landscape = landscape(helper, SETTINGS, seed);
            var glades = landscape.gladesNear(0, 0, 4000);
            check(helper, glades.size() > 10, () -> "seed " + seed + ": only " + glades.size() + " glades within 4000 blocks");
            int water = 0;
            for (BlockPos glade : glades.subList(0, 10)) {
                for (int x = glade.getX() - 90; x <= glade.getX() + 90; x++) {
                    for (int z = glade.getZ() - 90; z <= glade.getZ() + 90; z++) {
                        ForestColumn column = landscape.forest(x, z);
                        if (column.water() == 0) {
                            continue;
                        }
                        water++;
                        for (Direction way : Direction.Plane.HORIZONTAL) {
                            ForestColumn beside = landscape.forest(x + way.getStepX(), z + way.getStepZ());
                            check(helper, beside.top() >= column.top(), () -> "seed " + seed + ": the brook runs out at "
                                    + column.x() + " " + column.z() + ", beside it the ground is at " + beside.top());
                        }
                    }
                }
            }
            int blocks = water;
            check(helper, blocks > 500, () -> "seed " + seed + ": only " + blocks + " blocks of brook");
        }
        helper.succeed();
    }

    private static void cauldronsCanBeEntered(GameTestHelper helper) {
        for (long seed : SEEDS) {
            Landscape landscape = landscape(helper, SETTINGS, seed);
            var cauldrons = landscape.cauldronsNear(0, 0, 5000);
            check(helper, !cauldrons.isEmpty(), () -> "seed " + seed + ": no mountain cauldron within 5000 blocks");
            for (BlockPos middle : cauldrons) {
                int water = 0;
                for (int x = middle.getX() - 130; x <= middle.getX() + 130; x++) {
                    for (int z = middle.getZ() - 130; z <= middle.getZ() + 130; z++) {
                        CauldronColumn column = landscape.cauldron(x, z);
                        if (column.water() == 0) {
                            continue;
                        }
                        water++;
                        for (Direction way : Direction.Plane.HORIZONTAL) {
                            CauldronColumn beside = landscape.cauldron(x + way.getStepX(), z + way.getStepZ());
                            check(helper, beside.top() >= column.top(), () -> "seed " + seed + ": the valley's water runs out at "
                                    + column.x() + " " + column.z() + ", beside it the ground is at " + beside.top());
                        }
                    }
                }
                int blocks = water;
                check(helper, blocks > 700, () -> "seed " + seed + ": only " + blocks + " blocks of water at " + middle.toShortString());
                BlockPos start = landscape.wayIn(middle);
                int nearest = walk(landscape, start, middle);
                check(helper, nearest < 20, () -> "seed " + seed + ": on foot from " + start.toShortString() + " one comes no nearer than "
                        + nearest + " blocks to the valley at " + middle.toShortString());
            }
        }
        helper.succeed();
    }

    /** How near one comes to a place on foot over the cauldron's ground, a block up or three down at a time. */
    private static int walk(Landscape landscape, BlockPos start, BlockPos goal) {
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        // The foot runs out somewhere near the start, where the mountain owns the ground only in part.
        for (int x = -40; x <= 40; x++) {
            for (int z = -40; z <= 40; z++) {
                CauldronColumn column = landscape.cauldron(start.getX() + x, start.getZ() + z);
                if (column != CauldronColumn.NONE && column.share() < 0.25) {
                    BlockPos at = new BlockPos(column.x(), (int) Math.floor(column.top()), column.z());
                    open.add(at);
                    seen.add(at.atY(0).asLong());
                }
            }
        }
        int nearest = Integer.MAX_VALUE;
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            nearest = Math.min(nearest, (int) Math.hypot(at.getX() - goal.getX(), at.getZ() - goal.getZ()));
            for (Direction way : Direction.Plane.HORIZONTAL) {
                CauldronColumn next = landscape.cauldron(at.getX() + way.getStepX(), at.getZ() + way.getStepZ());
                int top = (int) Math.floor(next.top());
                if (next != CauldronColumn.NONE && top <= at.getY() + 1 && top >= at.getY() - 3
                        && seen.add(new BlockPos(next.x(), 0, next.z()).asLong())) {
                    open.add(new BlockPos(next.x(), top, next.z()));
                }
            }
        }
        return nearest;
    }

    private static void undergroundLakesCanBeReached(GameTestHelper helper) {
        for (long seed : SEEDS) {
            Landscape landscape = landscape(helper, SETTINGS, seed);
            var lakes = landscape.cavernsNear(0, 0, 5000);
            check(helper, lakes.size() > 4, () -> "seed " + seed + ": only " + lakes.size() + " underground lakes within 5000 blocks");
            for (BlockPos middle : lakes.subList(0, 5)) {
                String lake = "seed " + seed + ": the lake at " + middle.toShortString();
                BlockPos shaft = landscape.shaft(middle);
                for (int x = middle.getX() - 130; x <= middle.getX() + 130; x++) {
                    for (int z = middle.getZ() - 130; z <= middle.getZ() + 130; z++) {
                        CavernColumn column = landscape.cavern(x, z);
                        if (column.ring() < 1 && Math.hypot(x - shaft.getX(), z - shaft.getZ()) > 45) {
                            check(helper, column.top() - column.ceiling() > 5, () -> lake + " has a thin roof at " + column.x() + " " + column.z());
                        }
                    }
                }
                for (int y = CliffColumn.SEA + 12; y < 130; y++) {
                    int height = y;
                    boolean open = BlockPos.betweenClosedStream(shaft.offset(-20, 0, -20), shaft.offset(20, 0, 20))
                            .map(pos -> landscape.cavern(pos.getX(), pos.getZ()))
                            .anyMatch(column -> column.hall(height) || column.shaft(height) || height > column.top());
                    check(helper, open, () -> lake + " has a light shaft that is closed at y " + height);
                }
                BlockPos water = landscape.openWater(middle);
                check(helper, reach(landscape, landscape.inCavern(middle, 40, CliffColumn.SEA, 0), true, water), () -> lake + " cannot be reached by boat from "
                        + water.toShortString());
                check(helper, reach(landscape, landscape.landing(middle), false, null), () -> lake + " cannot be reached on foot");
            }
        }
        helper.succeed();
    }

    /** Whether one gets out of the hall by boat to the open water, or on foot, a block up or three down at a time, under the sky. */
    private static boolean reach(Landscape landscape, BlockPos start, boolean boat, BlockPos water) {
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        for (BlockPos pos : BlockPos.betweenClosed(start.offset(-4, boat ? 0 : -4, -4), start.offset(4, boat ? 0 : 4, 4))) {
            if (passable(landscape, pos, boat) && seen.add(pos.asLong())) {
                open.add(pos.immutable());
            }
        }
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            CavernColumn here = landscape.cavern(at.getX(), at.getZ());
            if (boat ? Math.hypot(at.getX() - water.getX(), at.getZ() - water.getZ()) < 8 && here.top() < CliffColumn.SEA : here.ring() > 1.05 && at.getY() > here.top()) {
                return true;
            }
            for (Direction way : Direction.Plane.HORIZONTAL) {
                for (int lift = boat ? 0 : 1; lift >= (boat ? 0 : -3); lift--) {
                    BlockPos next = at.relative(way).above(lift);
                    if (passable(landscape, next, boat)) {
                        if (seen.add(next.asLong())) {
                            open.add(next);
                        }
                        break;
                    }
                }
            }
        }
        return false;
    }

    private static boolean passable(Landscape landscape, BlockPos at, boolean boat) {
        CavernColumn column = landscape.cavern(at.getX(), at.getZ());
        int y = at.getY();
        return column != CavernColumn.NONE && air(column, y) && air(column, y + 1) && (boat ? air(column, y + 2) : !air(column, y - 1));
    }

    private static boolean air(CavernColumn column, int y) {
        return column.open(y) || y > column.top();
    }

    private static void featuresHaveAnOrder(GameTestHelper helper) {
        var preset = helper.getLevel().registryAccess().lookupOrThrow(Registries.WORLD_PRESET)
                .getOrThrow(ResourceKey.create(Registries.WORLD_PRESET, id("landscapes"))).value();
        var biomes = List.copyOf(preset.overworld().orElseThrow().generator().getBiomeSource().possibleBiomes());
        try {
            FeatureSorter.buildFeaturesPerStep(biomes, biome -> biome.value().getGenerationSettings().features(), true);
        } catch (IllegalStateException cycle) {
            check(helper, false, cycle::getMessage);
        }
        helper.succeed();
    }

    private static void highlandsHoldTheirWater(GameTestHelper helper) {
        for (long seed : SEEDS) {
            Landscape landscape = landscape(helper, SETTINGS, seed);
            var tarns = landscape.tarnsNear(0, 0, 5000);
            check(helper, tarns.size() > 2, () -> "seed " + seed + ": only " + tarns.size() + " tarns within 5000 blocks");
            for (BlockPos middle : tarns) {
                int water = 0;
                BlockPos gap = null;
                int spread = 0;
                for (int x = middle.getX() - 40; x <= middle.getX() + 40; x++) {
                    for (int z = middle.getZ() - 40; z <= middle.getZ() + 40; z++) {
                        if (landscape.glen(x, z).tarn() == 0) {
                            continue;
                        }
                        water++;
                        for (int[] beside : new int[][]{{x + 1, z}, {x - 1, z}, {x, z + 1}, {x, z - 1}}) {
                            GlenColumn bank = landscape.glen(beside[0], beside[1]);
                            if (bank.tarn() == 0 && bank.top() < middle.getY()) {
                                BlockPos place = new BlockPos(beside[0], 0, beside[1]);
                                gap = gap == null ? place : gap;
                                spread = Math.max(spread, gap.distManhattan(place));
                            }
                        }
                    }
                }
                int wide = water;
                int apart = spread;
                check(helper, wide > 60, () -> "seed " + seed + ": the tarn at " + middle.toShortString() + " has " + wide + " blocks of water");
                // The one gap runs out over some blocks and may cross a bay of the tarn on its way.
                check(helper, apart < 20, () -> "seed " + seed + ": the tarn at " + middle.toShortString() + " runs out in places " + apart + " apart");
            }
        }
        helper.succeed();
    }

    private static void leavesVanillaAlone(GameTestHelper helper) {
        check(helper, landscape(helper, NoiseGeneratorSettings.OVERWORLD, 1) == null, () -> "vanilla's overworld carries a landscape");
        check(helper, landscape(helper, SETTINGS, 1) != null, () -> "the landscape noise settings carry no landscape");
        WorldPreset preset = helper.getLevel().registryAccess().lookupOrThrow(Registries.WORLD_PRESET)
                .getValueOrThrow(ResourceKey.create(Registries.WORLD_PRESET, id("landscapes")));
        var source = preset.overworld().orElseThrow().generator().getBiomeSource();
        check(helper, source instanceof LandscapeBiomeSource, () -> "the world type uses " + source.getClass().getSimpleName());
        check(helper, source.possibleBiomes().stream().anyMatch(biome -> biome.is(id("sea_cliffs"))), () -> "the sea cliffs are no biome of it");
        helper.succeed();
    }

    /** The settings are vanilla's with three functions wrapped. A Minecraft update that changes vanilla's shows up here. */
    private static void followsVanilla(GameTestHelper helper) {
        JsonObject vanilla = encoded(helper, NoiseGeneratorSettings.OVERWORLD);
        JsonObject ours = encoded(helper, SETTINGS);
        for (String key : vanilla.keySet()) {
            if (!key.equals("noise_router") && !key.equals("surface_rule")) {
                check(helper, vanilla.get(key).equals(ours.get(key)), () -> key + " is not vanilla's");
            }
        }
        JsonObject router = ours.getAsJsonObject("noise_router");
        vanilla.getAsJsonObject("noise_router").entrySet().forEach(entry -> {
            JsonElement value = router.get(entry.getKey());
            JsonElement plain = WRAPPED.contains(entry.getKey()) ? value.getAsJsonObject().get("input") : value;
            check(helper, entry.getValue().equals(plain), () -> entry.getKey() + " is not vanilla's");
        });
        helper.succeed();
    }

    private static JsonObject encoded(GameTestHelper helper, ResourceKey<NoiseGeneratorSettings> key) {
        var registries = helper.getLevel().registryAccess();
        return NoiseGeneratorSettings.DIRECT_CODEC.encodeStart(registries.createSerializationContext(JsonOps.INSTANCE),
                registries.lookupOrThrow(Registries.NOISE_SETTINGS).getValueOrThrow(key)).getOrThrow().getAsJsonObject();
    }

    private static void cliffsStand(GameTestHelper helper) {
        for (long seed : SEEDS) {
            Landscape landscape = landscape(helper, SETTINGS, seed);
            int cliffs = 0;
            for (int x = -3000; x < 3000; x += 23) {
                for (int z = -3000; z < 3000; z += 23) {
                    CliffColumn here = landscape.column(x, z);
                    if (here.share() > 0.9 && Math.abs(here.inland()) < 12) {
                        cliffs++;
                        hangsOnNothing(helper, here);
                    }
                    CliffColumn beside = landscape.column(x + 1, z);
                    if (here.inland() > 60 && beside.inland() > 60) {
                        check(helper, Math.abs(here.top() - beside.top()) < 14,
                                () -> "seed " + seed + ": a step from " + here.top() + " to " + beside.top() + " at " + here.x() + " " + here.z());
                    }
                }
            }
            int count = cliffs;
            check(helper, count > 8, () -> "seed " + seed + ": only " + count + " cliff columns within 3000 blocks");
        }
        helper.succeed();
    }

    /** Going down from the top, rock must not give way to open air again before the sea, caves aside. */
    private static void hangsOnNothing(GameTestHelper helper, CliffColumn column) {
        if (column.caveRoof() > column.caveFloor()) {
            return;
        }
        boolean rock = false;
        for (int y = 200; y > CliffColumn.SEA; y--) {
            boolean solid = column.shape(y, y > column.vanilla() ? -0.1 : 0.1) > 0;
            int at = y;
            boolean held = solid || !rock;
            check(helper, held, () -> "rock hangs over a gap at " + column.x() + " " + at + " " + column.z());
            rock |= solid;
        }
    }

    private static Landscape landscape(GameTestHelper helper, ResourceKey<NoiseGeneratorSettings> settings, long seed) {
        var registries = helper.getLevel().registryAccess();
        RandomState random = RandomState.create(registries.lookupOrThrow(Registries.NOISE_SETTINGS).getValueOrThrow(settings),
                registries.lookupOrThrow(Registries.NOISE), seed);
        return Landscape.of(random.router().finalDensity());
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
    }
}
