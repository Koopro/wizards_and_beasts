package at.koopro.wizardsandbeasts.azkaban.structure;

import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.AzkabanBlueprint;
import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Azkaban is drawn from a seed, so its promises are checked on the drawing: it can be walked, and nothing floats. */
class AzkabanBlueprintTest {

    private static final Path MAIN = Path.of("src", "main", "resources");
    private static final Path GENERATED = Path.of("src", "generated", "resources");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** The warden walks from his chair to the gate: both must be floor with air above, and nothing in between at the gate. */
    @ParameterizedTest
    @ValueSource(longs = {0, 1, 2, 3, 1007})
    void theWardenHasRoomForHisRounds(long seed) {
        Canvas canvas = AzkabanBlueprint.draw(seed).canvas();
        int[][] way = {AzkabanBlueprint.WARDEN, {32, AzkabanBlueprint.WARDEN[1], 21}, {28, AzkabanBlueprint.WARDEN[1], 24},
                AzkabanBlueprint.GATE_POST};
        for (int[] at : way) {
            assertTrue(canvas.state(at[0], at[1], at[2]).endsWith("air") && canvas.state(at[0], at[1] + 1, at[2]).endsWith("air")
                    && !canvas.state(at[0], at[1] - 1, at[2]).endsWith("air"), "no footing at " + java.util.Arrays.toString(at));
        }
    }

    @Test
    void sameSeedDrawsTheSamePrison() {
        AzkabanBlueprint one = AzkabanBlueprint.draw(42L);
        AzkabanBlueprint two = AzkabanBlueprint.draw(42L);
        assertEquals(one.levels(), two.levels());
        assertEquals(one.below(), two.below());
        for (int x = Canvas.MIN; x <= Canvas.MAX; x += 3) {
            for (int z = Canvas.MIN; z <= Canvas.MAX; z += 3) {
                for (int y = Canvas.MIN_Y; y <= Canvas.MAX_Y; y++) {
                    assertEquals(one.canvas().state(x, y, z), two.canvas().state(x, y, z));
                }
            }
        }
        assertTrue(!one.levels().equals(AzkabanBlueprint.draw(43L).levels()), "another seed rolled the same rooms");
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 1, 2, 3, -7_345_120_991L, 88_172_645_463_325_252L})
    void everyStateExists(long seed) {
        for (String state : AzkabanBlueprint.draw(seed).canvas().palette()) {
            if (state.startsWith("minecraft:")) {
                assertDoesNotThrow(() -> BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, state, false), state);
            } else if (!state.isEmpty()) {
                String name = state.replaceAll("\\[.*", "").substring("wizards_and_beasts:".length());
                Path file = Path.of("assets", "wizards_and_beasts", "blockstates", name + ".json");
                assertTrue(Files.exists(MAIN.resolve(file)) || Files.exists(GENERATED.resolve(file)), "no such block: " + state);
            }
        }
    }

    @Test
    void everyChestHasItsLootTable() throws Exception {
        for (long seed = 0; seed < 6; seed++) {
            Canvas canvas = AzkabanBlueprint.draw(seed).canvas();
            int chests = 0;
            for (int x = Canvas.MIN; x <= Canvas.MAX; x++) {
                for (int z = Canvas.MIN; z <= Canvas.MAX; z++) {
                    for (int y = Canvas.MIN_Y; y <= Canvas.MAX_Y; y++) {
                        if (!canvas.state(x, y, z).startsWith("minecraft:chest")) {
                            continue;
                        }
                        chests++;
                        String table = canvas.lootAt(x, y, z);
                        Path file = MAIN.resolve(Path.of("data", "wizards_and_beasts", "loot_table",
                                table.substring(table.indexOf(':') + 1) + ".json"));
                        assertTrue(Files.exists(file), table);
                        JsonParser.parseString(Files.readString(file));
                    }
                }
            }
            assertEquals(canvas.chests(), chests, "a chest was drawn over");
        }
    }

    /** From the end of the pier, without jumping: all eleven levels and all ten chambers of the old fortress. */
    @ParameterizedTest
    @ValueSource(longs = {0, 1, 2, 3, 4, 5, 6, 7, 1234567, -99})
    void everyLevelCanBeWalkedTo(long seed) {
        Canvas canvas = AzkabanBlueprint.draw(seed).canvas();
        Walk walk = new Walk(canvas);
        Set<Integer> levels = new TreeSet<>();
        Set<String> chambers = new TreeSet<>();
        for (int[] at : walk.from(AzkabanBlueprint.PIER_X, AzkabanBlueprint.PIER_Y, AzkabanBlueprint.PIER_Z)) {
            int x = at[0];
            int y = at[1];
            int z = at[2];
            if (y > Canvas.FLOOR && (y - Canvas.FLOOR - 1) % 8 == 0 && Math.min(x, z) >= 11 && x + z < 54) {
                levels.add((y - Canvas.FLOOR - 1) / 8);
            }
            if (y == Canvas.FLOOR - 10 && x > 4 && z > 4 && x + z <= 52 && (x - 4) % 9 != 0 && (z - 4) % 9 != 0) {
                int gx = (x - 4) / 9;
                int gz = (z - 4) / 9;
                if (gx + gz < 4) {                        // beyond lies the sailors' passage
                    chambers.add(gx + "," + gz);
                }
            }
        }
        assertEquals(11, levels.size(), "levels reached: " + levels);
        assertEquals(10, chambers.size(), "chambers reached: " + chambers);
    }

    /** A sentence needs a door to shut, a floor to stand on, and cells both high up and low down. */
    @ParameterizedTest
    @ValueSource(longs = {0, 1, 2, 3, 4, 5, 6, 7, 1234567, -99})
    void cellsCanBeLocked(long seed) {
        AzkabanBlueprint drawn = AzkabanBlueprint.draw(seed);
        Canvas canvas = drawn.canvas();
        for (AzkabanBlueprint.Cell cell : drawn.cells()) {
            int[] door = cell.door();
            assertTrue(canvas.state(door[0], door[1], door[2]).contains("iron_door[half=lower"), "no door: " + cell);
            assertTrue(canvas.state(door[0], door[1] + 1, door[2]).contains("iron_door[half=upper"), "half a door: " + cell);
            for (int[] at : new int[][] {cell.feet(), cell.outside()}) {
                assertTrue(Canvas.full(canvas.state(at[0], at[1] - 1, at[2])), "no floor: " + cell);
                assertTrue(canvas.state(at[0], at[1], at[2]).endsWith(":air")
                        && canvas.state(at[0], at[1] + 1, at[2]).endsWith(":air"), "no room: " + cell);
            }
        }
        assertTrue(drawn.cells().stream().filter(cell -> cell.level() >= 6).count() >= 4, "too few cells high up");
        assertTrue(drawn.cells().stream().filter(cell -> cell.level() <= 4).count() >= 4, "too few cells low down");
    }

    /** The way out nobody watches: from the pier through the old fortress to a cave that opens on the sea. */
    @ParameterizedTest
    @ValueSource(longs = {0, 1, 2, 3, 4, 5, 6, 7, 1234567, -99})
    void theSailorsPassageLeadsToTheSea(long seed) {
        AzkabanBlueprint drawn = AzkabanBlueprint.draw(seed);
        Canvas canvas = drawn.canvas();
        int[] mouth = drawn.caveMouth();
        assertTrue(canvas.state(mouth[0], mouth[1] - 1, mouth[2]).contains("water")
                || canvas.state(mouth[0], mouth[1] - 1, mouth[2]).isEmpty(), "no water at the mouth of the cave");
        boolean near = new Walk(canvas).from(AzkabanBlueprint.PIER_X, AzkabanBlueprint.PIER_Y, AzkabanBlueprint.PIER_Z)
                .stream().anyMatch(at -> Math.abs(at[0] - mouth[0]) + Math.abs(at[2] - mouth[2]) <= 24
                        && at[1] < Canvas.FLOOR - 10 && Math.abs(at[1] - mouth[1]) <= 4);
        assertTrue(near, "the passage cannot be walked down to the water");
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 5, 11, 1234567, -99})
    void nothingHangsOrStandsOnAir(long seed) {
        Canvas canvas = AzkabanBlueprint.draw(seed).canvas();
        List<String> loose = new ArrayList<>();
        for (int x = Canvas.MIN; x <= Canvas.MAX; x++) {
            for (int z = Canvas.MIN; z <= Canvas.MAX; z++) {
                for (int y = Canvas.MIN_Y + 1; y < Canvas.MAX_Y; y++) {
                    String state = canvas.state(x, y, z);
                    if (state.contains("hanging=true") || state.contains("chain[")) {
                        String above = canvas.state(x, y + 1, z);
                        if (!Canvas.full(above) && !above.contains("chain") && !above.contains("type=top")) {
                            loose.add(state + " at " + x + " " + y + " " + z);
                        }
                    } else if (state.contains("hanging=false") || state.contains("skull") || state.contains("candle")
                            || state.contains("campfire") || state.contains("half=lower") || state.contains("statue")) {
                        String under = canvas.state(x, y - 1, z);
                        if (Walk.height(under) < 1) {
                            loose.add(state + " at " + x + " " + y + " " + z);
                        }
                    }
                }
            }
        }
        assertEquals(List.of(), loose);
    }

    /** Icebergs bury the pier, so the frozen sea is no place for it. */
    @Test
    void keepsOutOfTheFrozenSea() throws Exception {
        Path data = MAIN.resolve(Path.of("data", "wizards_and_beasts"));
        String site = JsonParser.parseString(Files.readString(data.resolve(Path.of("worldgen", "structure_set",
                "azkaban_fortress.json")))).getAsJsonObject().getAsJsonObject("placement").get("target_biomes").getAsString();
        assertEquals("#wizards_and_beasts:azkaban_site", site);
        String biomes = Files.readString(data.resolve(Path.of("tags", "worldgen", "biome", "azkaban_site.json")));
        assertTrue(!biomes.contains("frozen") && !biomes.contains("#"), biomes);
    }

    /** An ocean monument beside it is placed over the island and floods the rooms. */
    @Test
    void keepsClearOfOceanMonuments() throws Exception {
        var zone = JsonParser.parseString(Files.readString(MAIN.resolve(Path.of("data", "wizards_and_beasts", "worldgen",
                "structure_set", "azkaban_fortress.json")))).getAsJsonObject().getAsJsonObject("placement")
                .getAsJsonObject("exclusion_zone");
        assertEquals("minecraft:ocean_monuments", zone.get("other_set").getAsString());
        int reach = Canvas.MAX - AzkabanBlueprint.CENTER_X + 29;     // the far end of the island, half a monument
        assertTrue(zone.get("chunk_count").getAsInt() * 16 >= reach, "a monument could still touch the island");
    }

    /** Behind the desk: floor below, room to stand, and the counter to the west. */
    @ParameterizedTest
    @ValueSource(longs = {0, 5, 1234567})
    void theWardenHasRoomBehindTheDesk(long seed) {
        Canvas canvas = AzkabanBlueprint.draw(seed).canvas();
        int x = AzkabanBlueprint.WARDEN[0];
        int y = AzkabanBlueprint.WARDEN[1];
        int z = AzkabanBlueprint.WARDEN[2];
        assertTrue(Canvas.full(canvas.state(x, y - 1, z)), "no floor");
        assertTrue(canvas.clear(x, y, z, 0, 2), "no room");
        assertTrue(Canvas.full(canvas.state(x - 1, y, z)), "no counter");
    }

    /** Past the last room the galleries end at a wall, not at an unrailed drop down the whole tower. */
    @ParameterizedTest
    @ValueSource(longs = {0, 5, 1234567})
    void theGalleriesEndAtAWall(long seed) {
        Canvas canvas = AzkabanBlueprint.draw(seed).canvas();
        for (int y = Canvas.FLOOR + 1; y < Canvas.FLOOR + 88; y++) {
            for (int along = 41; along + 10 <= 54; along++) {
                assertTrue(Canvas.full(canvas.state(along, y, 10)), "open at " + along + " " + y + " 10");
                assertTrue(Canvas.full(canvas.state(10, y, along)), "open at 10 " + y + " " + along);
            }
        }
    }

    /** A person's walk over the drawing: half steps, stairs, two blocks of headroom; doors count as open. */
    private static final class Walk {
        private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        private final Canvas canvas;
        private final Map<String, Double> heights = new HashMap<>();

        Walk(Canvas canvas) {
            this.canvas = canvas;
        }

        static double height(String state) {
            String name = state.replaceAll("\\[.*", "");
            if (name.endsWith("stairs") || name.endsWith("water")) {
                return 1;                        // the one flooded chamber is a block deep: wading, not swimming
            }
            for (String soft : new String[] {"torch", "candle", "carpet", "cobweb", "chain", "bush", ":air", "door", "campfire"}) {
                if (name.contains(soft)) {
                    return 0;
                }
            }
            if (name.isEmpty()) {
                return 0;
            }
            if (name.endsWith("slab")) {
                return state.contains("bottom") ? 0.5 : 1;
            }
            return name.endsWith("_wall") || name.endsWith("bars") ? 1.5 : 1;
        }

        private double at(int x, int y, int z) {
            return heights.computeIfAbsent(canvas.state(x, y, z), Walk::height);
        }

        private boolean stair(int x, int y, int z) {
            return canvas.state(x, y, z).contains("_stairs[");
        }

        /** Height of the feet with this block at foot level, or NaN. */
        private double feet(int x, int y, int z) {
            double own = at(x, y, z);
            double feet;
            if (stair(x, y, z) || own == 0.5) {
                feet = y + 0.5;
            } else if (own == 0 && at(x, y - 1, z) == 1) {
                feet = y;
            } else {
                return Double.NaN;
            }
            boolean head = at(x, y + 1, z) > 0 || feet > y && at(x, y + 2, z) > 0;
            return head ? Double.NaN : feet;
        }

        List<int[]> from(int x, int y, int z) {
            Map<Long, Double> seen = new HashMap<>();
            List<int[]> reached = new ArrayList<>();
            Deque<int[]> queue = new ArrayDeque<>();
            seen.put(key(x, y, z), feet(x, y, z));
            queue.add(new int[] {x, y, z});
            assertTrue(!Double.isNaN(feet(x, y, z)), "nobody can stand at the end of the pier");
            while (!queue.isEmpty()) {
                int[] at = queue.poll();
                reached.add(at);
                double feet = seen.get(key(at[0], at[1], at[2]));
                for (int[] side : SIDES) {
                    for (int dy = 1; dy >= -1; dy--) {
                        int nx = at[0] + side[0];
                        int ny = at[1] + dy;
                        int nz = at[2] + side[1];
                        double next = feet(nx, ny, nz);
                        if (Double.isNaN(next) || seen.containsKey(key(nx, ny, nz))) {
                            continue;
                        }
                        double rise = next - feet;
                        if (rise <= 0.6 || stair(nx, ny, nz) && rise <= 1.0) {
                            seen.put(key(nx, ny, nz), next);
                            queue.add(new int[] {nx, ny, nz});
                        }
                    }
                }
            }
            return reached;
        }

        private static long key(int x, int y, int z) {
            return ((long) (x + 200) << 40) | ((long) (z + 200) << 20) | (y + 200);
        }
    }
}
