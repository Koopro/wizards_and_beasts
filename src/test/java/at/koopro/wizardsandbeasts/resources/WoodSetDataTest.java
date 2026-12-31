package at.koopro.wizardsandbeasts.resources;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every wand wood is a whole building wood: each piece can be crafted, and each sits in the item tag vanilla looks
 * wooden things up by (fuel, bartering, other recipes). The fittings and boats once shipped without either, so a
 * door of holly could only be had in creative.
 */
class WoodSetDataTest {

    private static final Path DATA = Path.of("src/generated/resources/data");
    private static final List<String> WOODS = List.of("ash", "blackthorn", "elder", "hawthorn", "holly", "rowan",
            "walnut", "willow", "yew");
    private static final List<String> CRAFTED = List.of("wood", "slab", "stairs", "door", "trapdoor", "fence",
            "fence_gate", "button", "pressure_plate", "sign", "hanging_sign", "boat", "chest_boat", "shelf");
    /** Item tag to the piece it must hold. */
    private static final List<String[]> TAGS = List.of(
            new String[]{"wooden_doors", "door"}, new String[]{"wooden_trapdoors", "trapdoor"},
            new String[]{"wooden_fences", "fence"}, new String[]{"fence_gates", "fence_gate"},
            new String[]{"wooden_buttons", "button"}, new String[]{"wooden_pressure_plates", "pressure_plate"},
            new String[]{"signs", "sign"}, new String[]{"hanging_signs", "hanging_sign"},
            new String[]{"boats", "boat"}, new String[]{"chest_boats", "chest_boat"},
            new String[]{"wooden_shelves", "shelf"},
            new String[]{"planks", "planks"}, new String[]{"saplings", "sapling"}, new String[]{"leaves", "leaves"});

    @Test
    void everyPieceCanBeCrafted() {
        List<String> missing = new ArrayList<>();
        for (String wood : WOODS) {
            for (String piece : CRAFTED) {
                Path recipe = DATA.resolve("wizards_and_beasts/recipe/" + wood + "_" + piece + ".json");
                if (!Files.exists(recipe)) {
                    missing.add(recipe.getFileName().toString());
                }
            }
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void everyPieceIsInItsItemTag() throws IOException {
        List<String> missing = new ArrayList<>();
        for (String[] tag : TAGS) {
            Path file = DATA.resolve("minecraft/tags/item/" + tag[0] + ".json");
            String json = Files.exists(file) ? Files.readString(file) : "";
            for (String wood : WOODS) {
                if (!json.contains("\"wizards_and_beasts:" + wood + "_" + tag[1] + "\"")) {
                    missing.add(tag[0] + ": " + wood + "_" + tag[1]);
                }
            }
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void leavesAndSaplingsCanBeComposted() throws IOException {
        String json = Files.readString(Path.of("src/main/resources/data/neoforge/data_maps/item/compostables.json"));
        List<String> missing = new ArrayList<>();
        for (String wood : WOODS) {
            for (String piece : List.of("leaves", "sapling")) {
                if (!json.contains("\"wizards_and_beasts:" + wood + "_" + piece + "\"")) {
                    missing.add(wood + "_" + piece);
                }
            }
        }
        assertEquals(List.of(), missing);
    }
}
