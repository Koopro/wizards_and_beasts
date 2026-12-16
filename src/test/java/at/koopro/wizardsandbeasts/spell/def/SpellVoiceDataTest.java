package at.koopro.wizardsandbeasts.spell.def;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Every spell's voice resolves to a sound the mod ships, and no castable spell borrows a vanilla cast sound.
 *
 * <p>Until 2026-12 forty-seven spells named vanilla events (Stupefy played the Wither's shot) and those overrode the
 * mod's own cast sounds. A spell's {@code sound.id} and {@code vfx.impactSound} are free-form ids, so a typo or a
 * missing {@code sounds.json} entry is silent in game (an unknown cast sound even falls back to the Blaze); this
 * catches both at build time.
 */
class SpellVoiceDataTest {

    private static final Path SPELLS = Path.of("src/main/resources/data/wizards_and_beasts/spells");
    private static final Path ASSETS = Path.of("src/main/resources/assets/wizards_and_beasts");
    private static final String MOD = "wizards_and_beasts:";

    /** Element spells whose vanilla sound is the element itself; replacing them is still open. */
    private static final Set<String> VANILLA_ALLOWED = Set.of("aguamenti");

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static List<Path> spells() throws IOException {
        try (Stream<Path> files = Files.list(SPELLS)) {
            return files.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
    }

    private static String name(Path spell) {
        String file = spell.getFileName().toString();
        return file.substring(0, file.length() - ".json".length());
    }

    private static boolean castable(JsonObject spell) {
        return !spell.has("implementationState")
                || !"coming_soon".equals(spell.get("implementationState").getAsString());
    }

    @Test
    void everyModVoiceASpellNamesIsDeclaredAndShipped() throws IOException {
        JsonObject sounds = read(ASSETS.resolve("sounds.json"));
        List<String> problems = new ArrayList<>();
        for (Path file : spells()) {
            JsonObject spell = read(file);
            List<String> ids = new ArrayList<>();
            if (spell.has("sound")) {
                ids.add(spell.getAsJsonObject("sound").get("id").getAsString());
            }
            if (spell.has("vfx") && spell.getAsJsonObject("vfx").has("impactSound")) {
                ids.add(spell.getAsJsonObject("vfx").get("impactSound").getAsString());
            }
            for (String id : ids) {
                if (!id.startsWith(MOD)) {
                    continue;
                }
                String event = id.substring(MOD.length());
                if (!sounds.has(event)) {
                    problems.add(name(file) + ": " + id + " has no sounds.json entry");
                    continue;
                }
                for (JsonElement entry : sounds.getAsJsonObject(event).getAsJsonArray("sounds")) {
                    String clip = entry.isJsonObject() ? entry.getAsJsonObject().get("name").getAsString()
                            : entry.getAsString();
                    Path ogg = ASSETS.resolve("sounds").resolve(clip.substring(MOD.length()) + ".ogg");
                    if (!Files.isRegularFile(ogg)) {
                        problems.add(name(file) + ": " + id + " plays missing " + ogg);
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void impactVoicesAreModVoices() throws IOException {
        for (Path file : spells()) {
            JsonObject spell = read(file);
            if (spell.has("vfx") && spell.getAsJsonObject("vfx").has("impactSound")) {
                String id = spell.getAsJsonObject("vfx").get("impactSound").getAsString();
                assertTrue(id.startsWith(MOD + "spell_impact_"), name(file) + " impact voice " + id);
            }
        }
    }

    @Test
    void noCastableSpellBorrowsAVanillaCastSound() throws IOException {
        List<String> vanilla = new ArrayList<>();
        for (Path file : spells()) {
            JsonObject spell = read(file);
            if (!castable(spell) || !spell.has("sound") || VANILLA_ALLOWED.contains(name(file))) {
                continue;
            }
            String id = spell.getAsJsonObject("sound").get("id").getAsString();
            if (!id.startsWith(MOD)) {
                vanilla.add(name(file) + " -> " + id);
            }
        }
        assertTrue(vanilla.isEmpty(), "castable spells on vanilla sounds:\n" + String.join("\n", vanilla));
    }
}
