package at.koopro.wizardsandbeasts.brew;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The collapsible pot is carried folded: its item shows the flat folded pot (ModModelProvider.foldedCauldronModel),
 * and only the placed block is the open pot. Before this the item pointed at the open block model, so a pot that
 * can only be picked up empty and folded showed up in the hand as a small open one.
 */
class CollapsibleFoldedModelTest {

    private static final Path GEN = Path.of("src/generated/resources/assets/wizards_and_beasts");
    private static final Path MAIN = Path.of("src/main/resources/assets/wizards_and_beasts");
    private static final String FOLDED = "wizards_and_beasts:block/collapsible_cauldron_folded";

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static String itemModel(String item) throws IOException {
        return read(GEN.resolve("items/" + item + ".json")).getAsJsonObject("model").get("model").getAsString();
    }

    private static Path modelFile(String id) {
        return GEN.resolve("models/" + id.substring(id.indexOf(':') + 1) + ".json");
    }

    private static double top(JsonObject model) {
        double top = 0;
        for (JsonElement e : model.getAsJsonArray("elements")) {
            top = Math.max(top, e.getAsJsonObject().getAsJsonArray("to").get(1).getAsDouble());
        }
        return top;
    }

    @Test
    void theItemIsTheFoldedPot() throws IOException {
        assertEquals(FOLDED, itemModel("collapsible_cauldron"));
    }

    @Test
    void thePlacedPotStaysOpen() throws IOException {
        JsonObject state = read(GEN.resolve("blockstates/collapsible_cauldron.json"));
        String model = state.getAsJsonObject("variants").getAsJsonObject("").get("model").getAsString();
        assertEquals("wizards_and_beasts:block/collapsible_cauldron", model);
        assertTrue(top(read(modelFile(model))) >= 12, "the placed pot's model is the full open pot");
    }

    @Test
    void theOtherPotsStillCarryTheirOpenModel() throws IOException {
        for (String pot : List.of("brass_cauldron", "wizarding_copper_cauldron", "pewter_cauldron", "silver_cauldron",
                "gold_cauldron", "imported_cauldron", "self_stirring_cauldron")) {
            assertEquals("wizards_and_beasts:block/" + pot, itemModel(pot), pot);
        }
    }

    @Test
    void theFoldedPotIsFlatAndStepped() throws IOException {
        JsonObject model = read(modelFile(FOLDED));
        assertTrue(top(model) <= 3, "folded pot is at most three pixels tall, was " + top(model));
        Set<Double> floors = new TreeSet<>();
        for (JsonElement e : model.getAsJsonArray("elements")) {
            JsonArray from = e.getAsJsonObject().getAsJsonArray("from");
            JsonArray to = e.getAsJsonObject().getAsJsonArray("to");
            for (int axis = 0; axis < 3; axis++) {
                assertTrue(from.get(axis).getAsDouble() >= 0 && to.get(axis).getAsDouble() <= 16,
                        "element inside the block: " + e);
            }
            floors.add(from.get(1).getAsDouble());
        }
        assertEquals(Set.of(0.0, 1.0, 2.0), floors, "three nested rings, each a step higher");
    }

    @Test
    void theFoldedPotShowsItsFaceInAFrame() throws IOException {
        // Lying flat, a three-pixel disc in a frame is a strip seen edge on; tipped the wrong way it shows its
        // underside, and left at the frame's depth it sits behind the backing (all three seen in a client).
        JsonObject fixed = read(modelFile(FOLDED)).getAsJsonObject("display").getAsJsonObject("fixed");
        assertEquals(-90.0, fixed.getAsJsonArray("rotation").get(0).getAsDouble(), "top turned toward the viewer");
        assertTrue(fixed.getAsJsonArray("translation").get(2).getAsDouble() < 0, "brought forward of the backing");
        JsonObject display = read(modelFile(FOLDED)).getAsJsonObject("display");
        for (String context : List.of("gui", "ground", "on_shelf", "firstperson_righthand", "thirdperson_righthand")) {
            assertTrue(display.has(context), "display context " + context);
        }
    }

    @Test
    void itsTexturesShip() throws IOException {
        JsonObject textures = read(modelFile(FOLDED)).getAsJsonObject("textures");
        for (var entry : textures.entrySet()) {
            String id = entry.getValue().getAsString();
            Path png = MAIN.resolve("textures/" + id.substring(id.indexOf(':') + 1) + ".png");
            assertTrue(Files.isRegularFile(png), entry.getKey() + " -> " + png);
        }
    }
}
