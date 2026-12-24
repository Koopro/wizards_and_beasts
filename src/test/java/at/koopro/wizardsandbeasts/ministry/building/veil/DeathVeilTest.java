package at.koopro.wizardsandbeasts.ministry.building.veil;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The veil's own files, and how it comes to rest again. */
class DeathVeilTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final String ID = "wizards_and_beasts:beyond_the_veil";

    @Test
    void itBlowsOnceAndFallsBack() {
        assertEquals(0f, DeathVeilBlockEntity.strength(-1f));
        assertEquals(0f, DeathVeilBlockEntity.strength(0f));
        assertEquals(1f, DeathVeilBlockEntity.strength(10f));
        assertEquals(0f, DeathVeilBlockEntity.strength(DeathVeilBlockEntity.FLUTTER_TICKS));
        float last = 1f;
        for (float age = 14f; age < DeathVeilBlockEntity.FLUTTER_TICKS; age += 0.5f) {
            float now = DeathVeilBlockEntity.strength(age);
            assertTrue(now <= last && now >= 0f && last - now < 0.05f, "the cloth jerks at " + age);
            last = now;
        }
        assertTrue(last < 0.02f, "it stops with a jerk: " + last);
    }

    @Test
    void nothingWornOrDrunkHoldsTheVeilOff() throws IOException {
        for (String tag : new String[] {"bypasses_armor", "bypasses_shield", "bypasses_invulnerability", "bypasses_effects",
                "bypasses_resistance", "bypasses_cooldown", "no_knockback"}) {
            assertTrue(json("data/minecraft/tags/damage_type/" + tag + ".json").getAsJsonArray("values").toString()
                    .contains('"' + ID + '"'), tag);
        }
    }

    @Test
    void itHasWordsAndSounds() throws IOException {
        JsonObject lang = json("assets/wizards_and_beasts/lang/en_us.json");
        String message = json("data/wizards_and_beasts/damage_type/beyond_the_veil.json").get("message_id").getAsString();
        assertTrue(lang.has("death.attack." + message) && lang.has("death.attack." + message + ".player"));
        assertTrue(lang.has("block.wizards_and_beasts.death_veil"));
        JsonObject sounds = json("assets/wizards_and_beasts/sounds.json");
        for (String id : new String[] {"block.death_veil.whisper", "block.death_veil.flutter"}) {
            JsonObject sound = sounds.getAsJsonObject(id);
            assertTrue(lang.has(sound.get("subtitle").getAsString()), id);
            assertFalse(sound.getAsJsonArray("sounds").isEmpty(), id);
        }
        for (String texture : new String[] {"death_veil", "death_veil_mist"}) {
            assertTrue(Files.exists(RESOURCES.resolve("assets/wizards_and_beasts/textures/entity/" + texture + ".png")));
        }
    }

    private static JsonObject json(String path) throws IOException {
        return JsonParser.parseString(Files.readString(RESOURCES.resolve(path))).getAsJsonObject();
    }
}
