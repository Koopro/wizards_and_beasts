package at.koopro.wizardsandbeasts.client.gui.config;

import at.koopro.wizardsandbeasts.Config;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The settings screen and the config spec name the same settings, and every one of them is explained. */
class SettingsChapterTest {

    private static final String VALUE = "wizards_and_beasts.configuration.";
    /** What two lines beside a control hold. */
    private static final int LONGEST_LINE = 84;

    private static JsonObject lang;

    @BeforeAll
    static void load() throws IOException {
        try (Reader reader = Files.newBufferedReader(Path.of("src/main/resources/assets/wizards_and_beasts/lang/en_us.json"))) {
            lang = JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    @Test
    void everySettingStandsInExactlyOneChapter() {
        Set<String> shown = new HashSet<>();
        for (SettingsChapter chapter : SettingsChapter.values()) {
            for (SettingsChapter.Entry entry : chapter.entries()) {
                assertTrue(shown.add(entry.key()), entry.key() + " stands twice");
            }
        }
        Set<String> spec = new HashSet<>();
        Config.SPEC.getValues().valueMap().forEach((key, value) -> {
            if (value instanceof ModConfigSpec.ConfigValue<?> && !SettingsChapter.keptOut(key)) {
                spec.add(key);
            }
        });
        assertEquals(spec, shown);
    }

    @Test
    void everySettingHasANameAndALine() {
        for (SettingsChapter chapter : SettingsChapter.values()) {
            assertTrue(lang.has(chapter.nameKey()), chapter.nameKey());
            Set<String> names = new HashSet<>();
            for (SettingsChapter.Entry entry : chapter.entries()) {
                String key = VALUE + entry.key();
                assertTrue(lang.has(key), key);
                assertTrue(names.add(lang.get(key).getAsString()), "two settings under " + chapter + " are called the same: " + key);
                assertTrue(lang.has(key + ".tooltip"), key + ".tooltip");
                String line = lang.get(key + ".tooltip").getAsString();
                assertTrue(line.length() <= LONGEST_LINE, key + ".tooltip has " + line.length() + " letters");
            }
        }
    }

    @Test
    void everyChoiceHasItsWord() {
        for (SettingsChapter chapter : SettingsChapter.values()) {
            for (SettingsChapter.Entry entry : chapter.entries()) {
                ModConfigSpec.ConfigValue<?> value = Config.SPEC.getValues().get(entry.key());
                if (value.getSpec().getDefault() instanceof Enum<?> shipped) {
                    for (Enum<?> choice : shipped.getDeclaringClass().getEnumConstants()) {
                        String key = VALUE + entry.key() + "." + choice.name().toLowerCase(Locale.ROOT);
                        assertTrue(lang.has(key), key);
                    }
                }
            }
        }
    }
}
