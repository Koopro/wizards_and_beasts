package at.koopro.wizardsandbeasts.diagon;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import at.koopro.wizardsandbeasts.knockturn.KnockturnPeople;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The alley's template keeps its promises: every shop's name is written out in the language file, every post names a
 * role that exists and has room for its person, and the doors of the shops with a keeper can be walked to from the yard.
 */
class DiagonAlleyTemplateTest {

    private static final Path DATA = Path.of("src", "main", "resources", "data", "wizards_and_beasts");
    private static final Path LANG = Path.of("src", "main", "resources", "assets", "wizards_and_beasts", "lang", "en_us.json");
    /** Bits of a block's name that a walker passes through or by. */
    private static final List<String> OPEN = List.of("door", "pressure_plate", "carpet", "sign", "button", "cobweb",
            "short_grass", "flower_pot", "potted", "archway", "lantern", "candle", "chain");

    private record Cell(int x, int y, int z) {
        Cell plus(int dx, int dy, int dz) {
            return new Cell(x + dx, y + dy, z + dz);
        }
    }

    private static final Map<Cell, String> BLOCKS = new HashMap<>();
    private static final Map<Cell, CompoundTag> ENTITIES = new HashMap<>();

    @BeforeAll
    static void read() throws IOException {
        CompoundTag root = NbtIo.readCompressed(DATA.resolve("structure/diagon_alley/alley/a.nbt"), NbtAccounter.unlimitedHeap());
        ListTag palette = root.getListOrEmpty("palette");
        for (Tag tag : root.getListOrEmpty("blocks")) {
            CompoundTag block = (CompoundTag) tag;
            List<Integer> pos = block.getListOrEmpty("pos").stream().map(t -> t.asInt().orElseThrow()).toList();
            Cell cell = new Cell(pos.get(0), pos.get(1), pos.get(2));
            BLOCKS.put(cell, palette.getCompoundOrEmpty(block.getIntOr("state", -1)).getStringOr("Name", ""));
            if (block.contains("nbt")) {
                ENTITIES.put(cell, block.getCompoundOrEmpty("nbt"));
            }
        }
    }

    private static boolean open(Cell cell) {
        String name = BLOCKS.getOrDefault(cell, "minecraft:air");
        return name.equals("minecraft:air") || !name.contains("trapdoor") && !name.contains("jack_o") && OPEN.stream().anyMatch(name::contains);
    }

    private static Map<Cell, String> posts() {
        Map<Cell, String> found = new HashMap<>();
        ENTITIES.forEach((cell, nbt) -> {
            if (nbt.getStringOr("id", "").equals("wizards_and_beasts:settlement_post")) {
                found.put(cell, nbt.getStringOr("role", "").replace("wizards_and_beasts:", ""));
            }
        });
        return found;
    }

    @Test
    void everyPostNamesARoleAndHasRoomForItsPerson() {
        assertEquals(23, posts().size());   // seventeen shopkeepers and six tellers
        assertEquals(2, posts().values().stream().filter("weasleys"::equals).count(), "Fred and George");
        assertEquals(2, posts().values().stream().filter("jokeshop"::equals).count(), "Gambol and Japes");
        posts().forEach((cell, role) -> {
            assertTrue(Files.exists(DATA.resolve("npc_roles").resolve(role + ".json")), role);
            assertTrue(open(cell.plus(0, 1, 0)) && open(cell.plus(0, 2, 0)), role + " has no room at " + cell);
        });
    }

    /** A goblin stands a block and a half tall: set back from a two-high counter, or lower than its top, none is seen. */
    @Test
    void everyTellerSitsOverTheCounterInFrontOfIt() {
        posts().forEach((cell, role) -> {
            if (role.equals("teller")) {
                int front = BLOCKS.getOrDefault(cell.plus(0, 0, 1), "").endsWith("gringotts_gold_trim") ? 1 : -1;
                assertTrue(BLOCKS.getOrDefault(cell.plus(0, 0, front), "").endsWith("gringotts_gold_trim"),
                        "no counter right before the teller at " + cell);
                String on = BLOCKS.getOrDefault(cell.plus(0, 1, front), "minecraft:air");
                assertTrue(!on.endsWith("lectern") && !on.endsWith("lantern"), on + " hides the teller at " + cell);
                assertTrue(open(cell.plus(0, 2, front)), "the teller at " + cell + " is walled in");
            }
        });
    }

    @Test
    void everySignIsInTheLanguageFile() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        List<String> keys = new ArrayList<>();
        for (CompoundTag nbt : ENTITIES.values()) {
            for (Tag line : nbt.getCompoundOrEmpty("front_text").getListOrEmpty("messages")) {
                if (line instanceof CompoundTag text) {
                    keys.add(text.getStringOr("translate", ""));
                }
            }
        }
        assertTrue(keys.size() >= 14 * 8, "every shop has a board and a hanging sign");
        keys.forEach(key -> assertTrue(lang.has(key), key));
    }

    /** Every cell somebody can stand in who starts at the yard's door, walks, climbs one block and goes around {@code taken}. */
    private static Set<Cell> walkFromTheYard(Set<Cell> taken) {
        Cell start = new Cell(DiagonAlley.YARD_DOOR.getX() + 1, DiagonAlley.YARD_DOOR.getY(), DiagonAlley.YARD_DOOR.getZ());
        Set<Cell> seen = new HashSet<>(Set.of(start));
        Deque<Cell> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            Cell at = queue.poll();
            for (int[] step : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                Stream.of(0, 1, -1).map(dy -> at.plus(step[0], dy, step[1]))
                        .filter(to -> !taken.contains(to) && open(to) && open(to.plus(0, 1, 0)) && !open(to.plus(0, -1, 0))
                                && (to.y() <= at.y() || open(at.plus(0, 2, 0)))
                                && (to.y() >= at.y() || open(to.plus(0, 2, 0))))
                        .findFirst().filter(seen::add).ifPresent(queue::add);
            }
        }
        return seen;
    }

    /** Knockturn Alley's traders stand on the floor, with room beside them, and leave every keeper's door open. */
    @Test
    void theTradersOfKnockturnAlleyBlockNobody() {
        Set<Cell> taken = new HashSet<>();
        for (KnockturnPeople.Place place : KnockturnPeople.PLACES) {
            Cell feet = new Cell(place.feet().getX(), place.feet().getY(), place.feet().getZ());
            assertTrue(open(feet) && open(feet.plus(0, 1, 0)) && !open(feet.plus(0, -1, 0)), "nobody can stand at " + feet);
            int beside = place.yaw() < 0 ? 1 : -1;
            assertTrue(open(feet.plus(beside, 0, 0)) && open(feet.plus(2 * beside, 0, 0)), "no way past " + feet);
            taken.add(feet);
        }
        Set<Cell> seen = walkFromTheYard(taken);
        posts().forEach((cell, role) -> {
            if (!role.equals("teller")) {
                assertTrue(seen.contains(cell.plus(0, 1, 0)), role + " cannot be reached at " + cell);
            }
        });
        for (Cell feet : taken) {
            assertTrue(seen.contains(feet.plus(0, 0, 1)) || seen.contains(feet.plus(0, 0, -1)), feet + " cannot be walked to");
        }
    }

    @Test
    void everyShopkeeperCanBeWalkedToFromTheYard() {
        Set<Cell> seen = walkFromTheYard(Set.of());
        posts().forEach((cell, role) -> {
            if (!role.equals("teller")) {   // the tellers stand behind closed counters
                assertTrue(seen.contains(cell.plus(0, 1, 0)), role + " cannot be reached at " + cell);
            }
        });
        assertTrue(seen.stream().anyMatch(cell -> cell.x() > 110), "Gringotts' hall cannot be reached");
    }

    /** Tom stands behind his bar: a counter in front of him, no gap to stroll out by, and room to stand. */
    @Test
    void theLandlordStandsBehindHisBar() throws IOException {
        Map<Cell, String> pub = pub();
        Cell post = pub.keySet().stream().filter(cell -> pub.get(cell).endsWith("settlement_post")).findFirst().orElse(null);
        assertTrue(post != null, "the pub has no landlord");
        Set<Cell> behind = new HashSet<>(Set.of(post.plus(0, 1, 0)));
        Deque<Cell> queue = new ArrayDeque<>(behind);
        while (!queue.isEmpty()) {
            Cell at = queue.poll();
            assertTrue(at.x() < 3, "the landlord can walk out from behind the bar at " + at);
            for (int[] step : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                Cell to = at.plus(step[0], 0, step[1]);
                if (pub.getOrDefault(to, "minecraft:air").equals("minecraft:air") && behind.add(to)) {
                    queue.add(to);
                }
            }
        }
        assertTrue(behind.size() >= 4, "no room behind the bar: " + behind);
        assertTrue(pub.get(post.plus(1, 1, 0)).endsWith("_planks"), "no counter in front of the landlord");
    }

    /** A guest gets from the street door to the beds upstairs on foot: no chair to climb over, no table in the way. */
    @Test
    void aGuestCanWalkUpToTheBeds() throws IOException {
        Map<Cell, String> pub = pub();
        Cell door = pub.keySet().stream().filter(cell -> cell.y() == 1 && cell.z() > 8 && pub.get(cell).endsWith("dark_oak_door"))
                .findFirst().orElseThrow();
        Set<Cell> seen = new HashSet<>(Set.of(door));
        Deque<Cell> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty()) {
            Cell at = queue.poll();
            for (int[] step : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                for (int dy = -1; dy <= 1; dy++) {
                    Cell to = at.plus(step[0], dy, step[1]);
                    String floor = pub.getOrDefault(to.plus(0, -1, 0), "minecraft:air");
                    boolean holds = floor.endsWith("_planks") || floor.endsWith("_log") || floor.endsWith("_stairs");
                    // one block up is a step only by a stair
                    boolean climbs = dy < 1 || floor.endsWith("_stairs");
                    if (holds && climbs && passes(pub, to) && passes(pub, to.plus(0, 1, 0)) && seen.add(to)) {
                        queue.add(to);
                    }
                }
            }
        }
        List<Cell> beds = pub.keySet().stream().filter(cell -> cell.y() == 5 && pub.get(cell).endsWith("_bed")).toList();
        assertTrue(!beds.isEmpty(), "no bed on the gallery");
        assertTrue(beds.stream().anyMatch(bed -> seen.contains(bed.plus(1, 0, 0)) || seen.contains(bed.plus(0, 0, 1))),
                "nobody can walk to the beds on the gallery");
    }

    private static boolean passes(Map<Cell, String> pub, Cell cell) {
        String name = pub.getOrDefault(cell, "minecraft:air");
        return name.equals("minecraft:air") || name.endsWith("_door") || name.endsWith("hanging_roots") || name.endsWith(":ladder");
    }

    private static Map<Cell, String> pub() throws IOException {
        CompoundTag root = NbtIo.readCompressed(DATA.resolve("structure/diagon_alley/leaky_cauldron/a.nbt"), NbtAccounter.unlimitedHeap());
        ListTag palette = root.getListOrEmpty("palette");
        Map<Cell, String> pub = new HashMap<>();
        for (Tag tag : root.getListOrEmpty("blocks")) {
            CompoundTag block = (CompoundTag) tag;
            List<Integer> pos = block.getListOrEmpty("pos").stream().map(t -> t.asInt().orElseThrow()).toList();
            pub.put(new Cell(pos.get(0), pos.get(1), pos.get(2)),
                    palette.getCompoundOrEmpty(block.getIntOr("state", -1)).getStringOr("Name", ""));
        }
        return pub;
    }
}
