package at.koopro.wizardsandbeasts.bestiary;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The journal's eight tabs: every creature lands behind one, and every tab has a creature on its spine and a name. */
class BestiaryGroupTest {

    private static final Path ENTRIES = Path.of("src", "main", "resources", "data", "wizards_and_beasts", "bestiary",
            "entries");
    private static final Path LANG = Path.of("src", "main", "resources", "assets", "wizards_and_beasts", "lang",
            "en_us.json");

    @Test
    void everyCategoryHasATab() {
        for (BestiaryCategory category : BestiaryCategory.values()) {
            assertNotNull(BestiaryGroup.of(category), category.name());
        }
    }

    @Test
    void everyTabHasCreaturesItsSpineCreatureAndATitle() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        Map<BestiaryGroup, Integer> counts = new EnumMap<>(BestiaryGroup.class);
        try (Stream<Path> files = Files.list(ENTRIES)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                BestiaryEntry entry = BestiaryEntry.CODEC.parse(JsonOps.INSTANCE,
                                JsonParser.parseString(Files.readString(file)))
                        .getOrThrow(message -> new AssertionError(file + ": " + message));
                counts.merge(BestiaryGroup.of(entry.category()), 1, Integer::sum);
            }
        }
        for (BestiaryGroup group : BestiaryGroup.values()) {
            assertTrue(counts.getOrDefault(group, 0) > 0, group + " has no creatures");
            assertTrue(Files.exists(ENTRIES.resolve(group.iconEntry() + ".json")),
                    group + " names a missing spine creature " + group.iconEntry());
            String key = "bestiary.wizards_and_beasts.group." + group.name().toLowerCase(java.util.Locale.ROOT);
            assertTrue(lang.has(key), "untranslated " + key);
            assertFalse(lang.get(key).getAsString().isBlank(), key);
        }
    }
}
