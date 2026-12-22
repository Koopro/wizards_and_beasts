package at.koopro.wizardsandbeasts.skill.vocation;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import at.koopro.wizardsandbeasts.career.Profession;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every gift on a path's card has words, and every career it names can be chosen. */
class VocationCardTextTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");

    @Test
    void everyGiftIsWrittenAndEveryCareerIsOffered() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(
                RESOURCES.resolve("assets/wizards_and_beasts/lang/en_us.json"))).getAsJsonObject();
        List<String> wrong = new ArrayList<>();
        try (Stream<Path> files = Files.list(RESOURCES.resolve("data/wizards_and_beasts/vocations"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                JsonObject vocation = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                for (JsonElement gift : vocation.getAsJsonArray("grantedAbilities")) {
                    if (!lang.has("vocation.wizards_and_beasts.gift." + gift.getAsString())) {
                        wrong.add(file.getFileName() + ": no text for " + gift.getAsString());
                    }
                }
                if (vocation.has("careers")) {
                    for (JsonElement career : vocation.getAsJsonArray("careers")) {
                        if (!Profession.valueOf(career.getAsString().toUpperCase(Locale.ROOT)).offered()) {
                            wrong.add(file.getFileName() + ": " + career.getAsString() + " is not offered");
                        }
                    }
                }
            }
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }
}
