package at.koopro.wizardsandbeasts.spell;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Every spell says in a sentence what it does. The spell menu leaves the line out when the language file has none, so
 * a missing one is silent: 147 of them were missing before this test.
 */
class SpellDescriptionTest {

    private static final Path RESOURCES = Path.of("src/main/resources");
    /** The spells written in Java, which have no file to be found by. */
    private static final List<String> JAVA_SPELLS = List.of("protego", "expecto_patronum", "imperio", "avada_kedavra",
            "fiendfyre", "obscurus_grasp", "obscurus_surge");

    @Test
    void everySpellHasADescription() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(
                RESOURCES.resolve("assets/wizards_and_beasts/lang/en_us.json"))).getAsJsonObject();
        List<String> ids;
        try (Stream<Path> files = Files.list(RESOURCES.resolve("data/wizards_and_beasts/spells"))) {
            ids = Stream.concat(JAVA_SPELLS.stream(), files.map(f -> f.getFileName().toString())
                    .filter(name -> name.endsWith(".json")).map(name -> name.substring(0, name.length() - 5))).toList();
        }
        assertFalse(ids.size() <= JAVA_SPELLS.size(), "no spell files found");
        List<String> silent = ids.stream()
                .filter(id -> !lang.has("spell.wizards_and_beasts." + id + ".description")).toList();
        assertEquals(List.of(), silent, "spells without a description");
    }
}
