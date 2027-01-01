package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.world.landscape.CliffColumn;
import at.koopro.wizardsandbeasts.world.landscape.GlenColumn;
import at.koopro.wizardsandbeasts.world.landscape.IsleColumn;
import at.koopro.wizardsandbeasts.world.landscape.Landscape;
import at.koopro.wizardsandbeasts.world.landscape.LandscapeBiomeSource;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.presets.WorldPreset;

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
