package at.koopro.wizardsandbeasts.mandrake;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MandrakeCropModelTest {
    private static final Path GENERATED = Path.of("src/generated/resources/assets/wizards_and_beasts");

    @Test
    void onlyHarvestableMandrakesLookMature() throws IOException {
        JsonObject variants = read("blockstates/mandrake_crop.json").getAsJsonObject("variants");
        int[] stages = { 0, 1, 1, 2, 2, 2, 2, 3 };
        assertEquals(stages.length, variants.size());
        for (int age = 0; age < stages.length; age++) {
            String key = "age=" + age;
            String name = "block/mandrake_crop_stage" + stages[age];
            String id = "wizards_and_beasts:" + name;
            assertEquals(id, variants.getAsJsonObject(key).get("model").getAsString(), key);
            JsonObject model = read("models/" + name + ".json");
            assertEquals("minecraft:block/crop", model.get("parent").getAsString());
            assertEquals("minecraft:cutout", model.get("render_type").getAsString());
            assertEquals(id, model.getAsJsonObject("textures").get("crop").getAsString());
            Path texture = Path.of("src/main/resources/assets/wizards_and_beasts/textures", name + ".png");
            assertTrue(Files.size(texture) > 0, texture::toString);
        }
    }

    private static JsonObject read(String path) throws IOException {
        return JsonParser.parseString(Files.readString(GENERATED.resolve(path))).getAsJsonObject();
    }
}
