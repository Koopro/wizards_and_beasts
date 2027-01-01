package at.koopro.wizardsandbeasts.datagen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every masonry block can be made in survival. For a year the ruins, Knockturn and two of the three roofs sat in the
 * creative tab only, and nothing noticed; and a recipe whose inputs another recipe already takes is as good as none.
 */
class BuildingBlockRecipeTest {

    private static final Path GENERATED = Path.of("src", "generated", "resources");
    private static final Path REGISTRY =
            Path.of("src", "main", "java", "at", "koopro", "wizardsandbeasts", "registry", "ArchitectureBlocks.java");
    private static final Pattern DECLARED =
            Pattern.compile("\\b(cube|woodCube|pillar|variants|floor|roof|woodRoof|wallOf|stairsOf|window)\\(\"([a-z_]+)\"");

    @Test
    void everyArchitectureBlockHasARecipe() throws IOException {
        Map<String, JsonObject> recipes = recipes();
        List<String> made = recipes.values().stream().map(BuildingBlockRecipeTest::result).toList();
        List<String> missing = new ArrayList<>();
        int declared = 0;
        Matcher m = DECLARED.matcher(Files.readString(REGISTRY));
        while (m.find()) {
            List<String> ids = switch (m.group(1)) {
                case "variants" -> List.of("", "_slab", "_stairs", "_wall");
                case "floor" -> List.of("", "_slab");
                case "roof", "woodRoof" -> List.of("", "_slab", "_stairs");
                default -> List.of("");
            };
            for (String suffix : ids) {
                declared++;
                String id = "wizards_and_beasts:" + m.group(2) + suffix;
                if (!made.contains(id)) {
                    missing.add(id);
                }
            }
        }
        for (String family : List.of("hogwarts_stone", "ministry_marble", "gringotts_marble", "diagon_brick",
                "hogsmeade_stone", "ancient_runestone", "knockturn_slate")) {
            for (String piece : List.of("_gothic_arch", "_column", "_balustrade")) {
                String id = "wizards_and_beasts:" + (piece.equals("_gothic_arch") && family.equals("hogwarts_stone")
                        ? "hogwarts" : family) + piece;
                if (!made.contains(id)) {
                    missing.add(id);
                }
            }
        }
        assertTrue(declared > 60, "the registry pattern stopped matching: " + declared);
        assertEquals(List.of(), missing);
    }

    /** A new piece either gets a recipe or is named, with its reason, among those that have none. */
    @Test
    void everyPieceOfFurnitureIsMadeOrDeliberatelyNot() throws IOException {
        Path blockLoot = GENERATED.resolve(Path.of("data", "wizards_and_beasts", "loot_table", "blocks"));
        List<String> made = recipes().values().stream().map(BuildingBlockRecipeTest::result).toList();
        List<String> wrong = new ArrayList<>();
        int pieces = 0;
        for (String registry : List.of("FurnitureBlocks.java", "DecoBlocks.java")) {
            Matcher m = Pattern.compile("= (\\w+)\\(\\s*\"([a-z_]+)\"").matcher(
                    Files.readString(REGISTRY.resolveSibling(registry)));
            while (m.find()) {
                String id = m.group(1).equals("wandRack") ? "wand_rack_" + m.group(2) : m.group(2);
                if (!Files.exists(blockLoot.resolve(id + ".json"))) {
                    continue;   // a part of a model, not a block
                }
                pieces++;
                if (made.contains("wizards_and_beasts:" + id) == FurnitureRecipes.NOT_CRAFTED.contains(id)) {
                    wrong.add(id);
                }
            }
        }
        assertTrue(pieces > 110, "the registry pattern stopped matching: " + pieces);
        assertEquals(List.of(), wrong);
    }

    @Test
    void noTwoCraftingRecipesTakeTheSameInputs() throws IOException {
        Map<String, String> seen = new TreeMap<>();
        List<String> clashes = new ArrayList<>();
        recipes().forEach((name, recipe) -> {
            String key = inputs(recipe);
            if (key != null) {
                String other = seen.putIfAbsent(key, name);
                if (other != null) {
                    clashes.add(other + " and " + name + " both take " + key);
                }
            }
        });
        assertFalse(seen.isEmpty());
        assertEquals(List.of(), clashes);
    }

    /** The grid as the game compares it: a shaped recipe equals its mirror image, a shapeless one any order. */
    private static String inputs(JsonObject recipe) {
        String type = recipe.get("type").getAsString();
        if (type.equals("minecraft:crafting_shapeless")) {
            List<String> in = new ArrayList<>();
            for (JsonElement e : recipe.getAsJsonArray("ingredients")) {
                in.add(e.toString());
            }
            Collections.sort(in);
            return "shapeless " + in;
        }
        if (!type.equals("minecraft:crafting_shaped")) {
            return null;
        }
        JsonObject key = recipe.getAsJsonObject("key");
        JsonArray pattern = recipe.getAsJsonArray("pattern");
        StringBuilder plain = new StringBuilder();
        StringBuilder mirrored = new StringBuilder();
        for (JsonElement row : pattern) {
            String line = row.getAsString();
            List<String> cells = new ArrayList<>();
            for (char c : line.toCharArray()) {
                cells.add(c == ' ' ? "-" : key.get(String.valueOf(c)).toString());
            }
            plain.append(cells).append('/');
            Collections.reverse(cells);
            mirrored.append(cells).append('/');
        }
        return plain.compareTo(mirrored) <= 0 ? plain.toString() : mirrored.toString();
    }

    private static String result(JsonObject recipe) {
        JsonElement result = recipe.get("result");
        if (result == null) {
            return "";
        }
        return result.isJsonObject() ? result.getAsJsonObject().get("id").getAsString() : result.getAsString();
    }

    private static Map<String, JsonObject> recipes() throws IOException {
        Map<String, JsonObject> out = new TreeMap<>();
        for (Path data : List.of(GENERATED.resolve("data"), Path.of("src", "main", "resources", "data"))) {
            try (Stream<Path> files = Files.walk(data)) {
                for (Path file : files.filter(f -> f.toString().endsWith(".json")
                        && f.toString().replace('\\', '/').contains("/recipe/")).toList()) {
                    JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                    if (json.has("type") && json.get("type").getAsString().startsWith("minecraft:")) {
                        out.put(data.relativize(file).toString().replace('\\', '/'), json);
                    }
                }
            }
        }
        return out;
    }
}
