package at.koopro.wizardsandbeasts.creature.spawn;

import at.koopro.wizardsandbeasts.creature.spawn.WildHabits.Habit;
import at.koopro.wizardsandbeasts.creature.spawn.WildHabits.Place;
import at.koopro.wizardsandbeasts.creature.spawn.WildHabits.Rarity;
import at.koopro.wizardsandbeasts.entity.creature.AcromantulaEntity;
import at.koopro.wizardsandbeasts.registry.ModCreatures;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The table of wild habits held against the shipped biome data: neither may know a beast the other has forgotten. */
class WildHabitsTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path MODIFIERS = RESOURCES.resolve(
            Path.of("data", "wizards_and_beasts", "neoforge", "biome_modifier"));
    private static final Path LANG = RESOURCES.resolve(Path.of("assets", "wizards_and_beasts", "lang", "en_us.json"));

    /** A teller is a goblin and not a beast; its cave spawn is registered on its own. */
    private static final Set<String> NOT_A_BEAST = Set.of("goblin_teller");

    private static final Set<String> WATER_BIOMES = Set.of("river", "ocean", "swamp");

    private static Map<String, JsonObject> spawnFiles() throws IOException {
        Map<String, JsonObject> out = new TreeMap<>();
        try (Stream<Path> files = Files.list(MODIFIERS)) {
            for (Path file : files.filter(p -> p.getFileName().toString().startsWith("spawn_")).toList()) {
                String name = file.getFileName().toString();
                out.put(name.substring("spawn_".length(), name.length() - ".json".length()),
                        JsonParser.parseString(Files.readString(file)).getAsJsonObject());
            }
        }
        return out;
    }

    private static List<String> biomes(JsonObject modifier) {
        JsonElement biomes = modifier.get("biomes");
        List<String> out = new ArrayList<>();
        if (biomes.isJsonArray()) {
            biomes.getAsJsonArray().forEach(b -> out.add(b.getAsString()));
        } else {
            out.add(biomes.getAsString());
        }
        return out;
    }

    @Test
    void everyCreatureIsWildOrSaysWhyNot() {
        List<String> problems = new ArrayList<>();
        for (String id : new TreeSet<>(ModCreatures.ROSTER)) {
            int homes = (WildHabits.of(id).isPresent() ? 1 : 0) + (WildHabits.NEVER_WILD.containsKey(id) ? 1 : 0)
                    + (WildHabits.OWN_RULE.containsKey(id) ? 1 : 0);
            if (homes != 1) {
                problems.add(id + " is in " + homes + " of the three lists");
            }
        }
        for (Habit habit : WildHabits.all()) {
            if (!ModCreatures.ROSTER.contains(habit.id())) {
                problems.add(habit.id() + " has a habit but is no creature");
            }
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void habitsAndSpawnFilesNameTheSameBeasts() throws IOException {
        Set<String> wild = new TreeSet<>(WildHabits.OWN_RULE.keySet());
        WildHabits.all().forEach(habit -> wild.add(habit.id()));
        Set<String> filed = new TreeSet<>(spawnFiles().keySet());
        filed.removeAll(NOT_A_BEAST);
        assertEquals(wild, filed, "a habit without a spawn file never comes; a spawn file without a habit comes anywhere");
    }

    /** A water place in a dry biome, or the other way round, is a beast that is drawn and always turned away. */
    @Test
    void waterBeastsLiveWhereThereIsWater() throws IOException {
        Map<String, JsonObject> files = spawnFiles();
        List<String> problems = new ArrayList<>();
        for (Habit habit : WildHabits.all()) {
            for (String biome : biomes(files.get(habit.id()))) {
                boolean wet = WATER_BIOMES.stream().anyMatch(biome::contains);
                boolean sea = biome.contains("ocean");
                if (habit.place().inWater() && !wet || !habit.place().inWater() && sea) {
                    problems.add(habit.id() + " (" + habit.place() + ") in " + biome);
                }
            }
        }
        assertEquals(List.of(), problems);
    }

    @Test
    void aGroupFitsIntoTheRoomItsKindIsGiven() throws IOException {
        Map<String, JsonObject> files = spawnFiles();
        List<String> problems = new ArrayList<>();
        for (Habit habit : WildHabits.all()) {
            JsonObject spawner = files.get(habit.id()).getAsJsonObject("spawners");
            int max = spawner.get("maxCount").getAsInt();
            if (max > habit.together() || spawner.get("minCount").getAsInt() > max) {
                problems.add(habit.id() + ": groups to " + max + " but room for " + habit.together());
            }
        }
        assertEquals(List.of(), problems);
        assertEquals(AcromantulaEntity.COLONY_CAP, WildHabits.of("acromantula").orElseThrow().together(),
                "the wild rule and the colony itself must agree on how many make a colony");
    }

    @Test
    void everyConditionHasWords() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        Set<String> keys = new TreeSet<>(Set.of("room_for_its_kind", "far_from_spawn"));
        for (Place place : Place.values()) {
            keys.addAll(place.conditions());
        }
        for (Rarity rarity : Rarity.values()) {
            keys.add(rarity.condition());
            String words = lang.get("admin.wizards_and_beasts.spawn_condition." + rarity.condition()).getAsString();
            assertTrue(words.contains(" in " + rarity.oneIn() + " "), rarity + " is one in " + rarity.oneIn() + ", but the text says: " + words);
        }
        keys.removeIf(key -> lang.has("admin.wizards_and_beasts.spawn_condition." + key));
        assertEquals(Set.of(), keys, "spawn conditions without a text");
    }

    @Test
    void aRarityComesAsOftenAsItSays() {
        for (Rarity rarity : Rarity.values()) {
            int tries = 40_000;
            int came = 0;
            for (int i = 0; i < tries; i++) {
                if (rarity.comes(12345L, i * 400L, "troll", 100, -900)) {
                    came++;
                }
            }
            double expected = (double) tries / rarity.oneIn();
            assertEquals(expected, came, expected * 0.1, rarity + " came " + came + " times in " + tries);
        }
    }

    /** The game asks once per member of a group; the answer must not change between them. */
    @Test
    void aHerdGetsOneAnswer() {
        for (int time = 0; time < 500; time++) {
            boolean first = Rarity.COMMON.comes(7L, time, "mooncalf", 0, 0);
            assertEquals(first, Rarity.COMMON.comes(7L, time, "mooncalf", 63, 63));
            assertEquals(first, Rarity.COMMON.comes(7L, time, "mooncalf", 31, 5));
        }
    }
}
