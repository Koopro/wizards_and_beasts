package at.koopro.wizardsandbeasts.creature;

import at.koopro.wizardsandbeasts.creature.ecology.EcologyCapability;
import at.koopro.wizardsandbeasts.creature.ecology.EcologyProfile;
import at.koopro.wizardsandbeasts.creature.ecology.EcologyProfileFiles;
import at.koopro.wizardsandbeasts.creature.spawn.WildHabits;
import at.koopro.wizardsandbeasts.creature.spawn.WildHabits.Habit;
import at.koopro.wizardsandbeasts.creature.spawn.WildHabits.Place;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What the shipped creature data says about lore that is easy to break by copying an ability from one beast to the
 * next. Sources and the canon/interpretation split: documentation/design/creatures/BEAST_RENAISSANCE.md §3.
 */
class CreatureLoreDataTest {

    private static final Path DATA = Path.of("src/main/resources/data/wizards_and_beasts");
    private static final Path CLIPS = Path.of("src/main/resources/assets/wizards_and_beasts/geckolib/animations/entity");

    /**
     * The ones a source lets vanish: the Diricawl (it is the dodo that never died out), the Pukwudgie, the Zouwu, and,
     * by the mod's own reading, the Qilin and the unicorn. Everyone else that is struck has to run.
     */
    private static final Set<String> MAY_VANISH = Set.of("diricawl", "pukwudgie", "zouwu", "qilin", "unicorn");

    private static Set<String> having(String ability) throws IOException {
        Set<String> out = new TreeSet<>();
        try (Stream<Path> files = Files.list(DATA.resolve("creatures"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                JsonObject creature = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                if (creature.has("abilities") && creature.getAsJsonArray("abilities").asList().stream()
                        .anyMatch(a -> a.getAsJsonObject().get("type").getAsString().equals(ability))) {
                    out.add(file.getFileName().toString().replace(".json", ""));
                }
            }
        }
        return out;
    }

    /** Every ecology profile, archetypes merged in, as the game loads them. */
    private static Map<String, EcologyProfile> ecologies() throws IOException {
        Path root = DATA.resolve("creature_ecology");
        Map<String, JsonElement> raw = new HashMap<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                raw.put(root.relativize(file).toString().replace('\\', '/').replace(".json", ""),
                        JsonParser.parseString(Files.readString(file)));
            }
        }
        Map<String, EcologyProfile> out = new HashMap<>();
        EcologyProfileFiles.resolve(raw).forEach((id, profile) -> profile.ifSuccess(p -> out.put(id, p)));
        return out;
    }

    @Test
    void onlyThoseASourceLetsVanishDoSo() throws IOException {
        assertEquals(new TreeSet<>(MAY_VANISH), having("blink_away"));
    }

    @Test
    void theirOwnWaysOfGettingAwayBelongToThem() throws IOException {
        assertEquals(Set.of("moke"), having("shrink_away"), "the Moke shrinks at will");
        assertEquals(Set.of("nogtail", "yeti"), having("repelled_by"), "a white dog, and fire");
        assertEquals(Set.of("erkling"), having("luring_cackle"), "the Erkling's cackle entrances children");
        assertEquals(Set.of("murtlap"), having("heal_aura").stream()
                .filter(id -> !id.equals("unicorn")).collect(java.util.stream.Collectors.toSet()),
                "nothing else is said to heal those around it");
    }

    /** A creature that spawns at an hour it sleeps through is only ever met asleep. */
    @Test
    void nobodySpawnsAtItsBedtime() throws IOException {
        List<String> problems = new ArrayList<>();
        Map<String, EcologyProfile> profiles = ecologies();
        for (Habit habit : WildHabits.all()) {
            EcologyProfile profile = profiles.get(habit.id());
            if (profile == null) {
                continue;
            }
            if (habit.place() == Place.DAY && profile.has(EcologyCapability.NOCTURNAL)
                    || habit.place() == Place.NIGHT && profile.has(EcologyCapability.DIURNAL)) {
                problems.add(habit.id() + " comes by " + habit.place() + " and sleeps then");
            }
        }
        assertEquals(List.of(), problems);
    }

    /** What the bespoke creatures' code plays, and what their day needs, is in their rigs. */
    @Test
    void theBespokeRigsHaveTheClipsTheirDayNeeds() throws IOException {
        Map<String, List<String>> needed = Map.of(
                "runespoor", List.of("sleep", "rest", "threaten", "alert", "eat", "attack_planner", "attack_dreamer",
                        "attack_critic", "hit", "death"),
                "hidebehind", List.of("sleep", "rest", "sneak", "run", "attack", "hit", "death", "lie_down", "wake"),
                "augurey", List.of("walk", "fly", "sleep", "rest", "eat", "groom", "alert", "call", "hit", "death"),
                "streeler", List.of("sleep", "lie_down", "wake", "hit", "death"),
                "mooncalf", List.of("run", "alert", "dance", "emerge", "burrow", "hit", "death"),
                "cornish_pixie", List.of("fly", "snatch", "laugh", "hit", "death"),
                "thestral", List.of("sleep", "rest", "drink", "groom", "alert", "threaten", "lie_down", "wake"),
                "phoenix", List.of("groom"),
                "bowtruckle", List.of("eat"));
        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, List<String>> rig : needed.entrySet()) {
            JsonObject clips = JsonParser.parseString(Files.readString(CLIPS.resolve(rig.getKey() + ".animation.json")))
                    .getAsJsonObject().getAsJsonObject("animations");
            for (String clip : rig.getValue()) {
                if (!clips.has("animation." + rig.getKey() + "." + clip)) {
                    missing.add(rig.getKey() + "." + clip);
                }
            }
        }
        assertEquals(List.of(), missing);
    }
}
