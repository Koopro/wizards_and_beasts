package at.koopro.wizardsandbeasts.brew;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which model each cauldron's item and placed block point at, and what the P0 item pots are.
 *
 * <p>The placed pots are drawn by one GeckoLib rig in the owner-approved P0 look; their items were left on the older
 * round model with pre-P0 textures, so in the hand all seven read as one pot in seven colours. Each now has its own
 * {@code block/<pot>_item}: the P0 pot carried empty, pewter plain (approved first) and every other pot with its own
 * mark (ModModelProvider.PotMark, cauldron visual consistency 2026-12-09). Block states and block models never moved
 * with them. {@link #ITEM_MODELS} is the one table of where each item is.
 */
class CauldronItemModelTest {

    private static final Path GEN = Path.of("src/generated/resources/assets/wizards_and_beasts");
    private static final Path MAIN = Path.of("src/main/resources/assets/wizards_and_beasts");
    private static final String NS = "wizards_and_beasts:block/";

    /** Every pot's item model. */
    private static final Map<String, String> ITEM_MODELS = new LinkedHashMap<>();

    /** The pots whose item is the P0 pot. */
    private static final List<String> P0_ITEMS = List.of("pewter_cauldron", "brass_cauldron",
            "wizarding_copper_cauldron", "silver_cauldron", "gold_cauldron", "imported_cauldron",
            "self_stirring_cauldron");

    static {
        for (String pot : P0_ITEMS) {
            ITEM_MODELS.put(pot, NS + pot + "_item");
        }
        ITEM_MODELS.put("collapsible_cauldron", NS + "collapsible_cauldron_folded");
    }

    /** tools/brew_cauldron_rig.py ramps, outline to highlight. */
    private static final List<Integer> PEWTER = List.of(0x1C1F24, 0x2C3036, 0x3D424A, 0x50565E, 0x666C74, 0x80868C);
    private static final List<Integer> IRON = List.of(0x121212, 0x1E1D1C, 0x2C2A28, 0x3C3936, 0x4E4A46, 0x625D58);
    private static final List<Integer> VERDIGRIS = List.of(0x1E3A34, 0x2A5046, 0x3A6A5C, 0x4E8472, 0x66A08A, 0x86BCA4);
    private static final List<Integer> OAK = List.of(0x1C130C, 0x2C1E12, 0x3E2B1A, 0x513924, 0x654830, 0x7C5A3C);
    private static final List<Integer> GLINT = List.of(0xB08A20, 0xD0A830, 0xF0C840, 0xFFE070, 0xFFF0A0, 0xFFFFE0);

    /**
     * Each pot's palette: its own metal's ramp (the placed pot's, so the item and the pot on the floor are one metal)
     * with iron feet, and only what its mark brings in. A pre-P0 or recoloured sheet brings other colours.
     */
    private static final Map<String, Set<Integer>> PALETTES = new HashMap<>();

    static {
        palette("pewter_cauldron", PEWTER);
        palette("brass_cauldron", List.of(0x2E1E0A, 0x4A3212, 0x66481C, 0x836028, 0xA07A36, 0xBE974C));
        palette("wizarding_copper_cauldron", List.of(0x2A120A, 0x4A2012, 0x6A311C, 0x8A4428, 0xA85A36, 0xC8784C),
                VERDIGRIS);
        palette("silver_cauldron", List.of(0x3A4048, 0x58606A, 0x78808A, 0x98A0AA, 0xB8C0C8, 0xDCE2E8));
        palette("gold_cauldron", List.of(0x3A2604, 0x6A4608, 0x9A6A10, 0xC8901C, 0xE8B434, 0xFFDC6A));
        palette("imported_cauldron", List.of(0x1E2024, 0x30333A, 0x42464D, 0x555A61, 0x6A6F75, 0x7E8388), PEWTER);
        palette("self_stirring_cauldron", PEWTER, OAK, GLINT);
    }

    @SafeVarargs
    private static void palette(String pot, List<Integer>... ramps) {
        Set<Integer> colours = new HashSet<>(IRON);
        for (List<Integer> ramp : ramps) {
            colours.addAll(ramp);
        }
        PALETTES.put(pot, colours);
    }

    /** Faces looking into the pot: one per belly wall, neck and lip piece; the imported pot's dented front is five. */
    private static final Map<String, Integer> INWARD_FACES = Map.of("pewter_cauldron", 12, "brass_cauldron", 12,
            "wizarding_copper_cauldron", 12, "silver_cauldron", 12, "gold_cauldron", 12, "imported_cauldron", 16,
            "self_stirring_cauldron", 12);

    private record Box(double[] from, double[] to, boolean rotated, Set<String> textures) {}

    /** Each pot's mark, as the shape it must have (ModModelProvider.PotMark). */
    private static final Map<String, Predicate<List<Box>>> MARKS = new LinkedHashMap<>();

    static {
        MARKS.put("pewter_cauldron", boxes -> boxes.stream().allMatch(b -> b.to()[1] <= 16)
                && boxes.stream().anyMatch(b -> b.from()[0] == 1 && b.from()[1] == 15 && b.to()[2] == 3));
        MARKS.put("brass_cauldron", boxes -> boxes.stream().anyMatch(b -> b.textures().contains("#detail")
                && b.from()[0] == 0 && b.to()[0] == 16 && b.from()[1] == 8 && b.to()[1] == 9));
        MARKS.put("wizarding_copper_cauldron", boxes -> boxes.stream().anyMatch(b -> b.from()[0] == 0
                && b.to()[0] == 16 && b.from()[1] == 15 && b.to()[1] == 16 && b.to()[2] == 3));
        MARKS.put("silver_cauldron", boxes -> boxes.stream().anyMatch(b -> b.from()[0] < 0 && b.to()[1] > 16));
        MARKS.put("gold_cauldron", boxes -> boxes.stream().anyMatch(b -> b.textures().contains("#detail")
                && b.from()[0] == 0 && b.to()[0] == 16 && b.from()[1] == 12)
                && boxes.stream().filter(b -> b.from()[1] == 0).allMatch(b -> b.to()[1] == 5));
        MARKS.put("imported_cauldron", boxes -> boxes.stream().anyMatch(b -> b.textures().contains("#detail")
                && b.from()[0] > 0 && b.from()[0] < 1 && b.to()[0] == 1)
                && boxes.stream().anyMatch(b -> b.from()[1] == 15 && b.from()[2] == 1 && b.to()[2] == 2)
                && boxes.stream().anyMatch(b -> b.from()[2] == 2 && b.to()[2] == 3 && b.from()[1] == 10));
        MARKS.put("self_stirring_cauldron", boxes -> boxes.stream().anyMatch(b -> b.rotated() && b.to()[1] > 16)
                && boxes.stream().filter(b -> b.from()[1] > 16).count() >= 3);
    }

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static String itemModel(String item) throws IOException {
        return read(GEN.resolve("items/" + item + ".json")).getAsJsonObject("model").get("model").getAsString();
    }

    private static String blockModel(String block) throws IOException {
        return read(GEN.resolve("blockstates/" + block + ".json")).getAsJsonObject("variants").getAsJsonObject("")
                .get("model").getAsString();
    }

    private static JsonObject model(String id) throws IOException {
        return read(GEN.resolve("models/" + id.substring(id.indexOf(':') + 1) + ".json"));
    }

    private static double[] vec(JsonObject element, String key) {
        JsonArray a = element.getAsJsonArray(key);
        return new double[] { a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble() };
    }

    private static List<Box> boxes(String pot) throws IOException {
        List<Box> boxes = new ArrayList<>();
        for (JsonElement e : model(NS + pot + "_item").getAsJsonArray("elements")) {
            JsonObject o = e.getAsJsonObject();
            Set<String> textures = new HashSet<>();
            for (var face : o.getAsJsonObject("faces").entrySet()) {
                textures.add(face.getValue().getAsJsonObject().get("texture").getAsString());
            }
            boxes.add(new Box(vec(o, "from"), vec(o, "to"), o.has("rotation"), textures));
        }
        return boxes;
    }

    @Test
    void everyPotsItemPointsAtTheModelTheTableSays() throws IOException {
        for (var pot : ITEM_MODELS.entrySet()) {
            assertEquals(pot.getValue(), itemModel(pot.getKey()), pot.getKey());
        }
    }

    @Test
    void everyPlacedPotKeepsItsOwnOpenBlockModel() throws IOException {
        for (String pot : ITEM_MODELS.keySet()) {
            assertEquals(NS + pot, blockModel(pot), pot + " block state");
            assertTrue(Files.isRegularFile(GEN.resolve("models/block/" + pot + ".json")), pot + " block model");
        }
    }

    @Test
    void aP0ItemIsNotItsBlockModel() throws IOException {
        for (String pot : P0_ITEMS) {
            assertEquals(NS + pot + "_item", itemModel(pot), pot);
            assertNotEquals(blockModel(pot), itemModel(pot), pot + ": item and placed block are separate models");
        }
    }

    /**
     * The P0 pot under every mark: three feet on the ground, a lip ending at the top of the block, an open mouth no
     * metal fills (a self-stirring pot's ladle, in DETAIL, stands in it), a ring handle out of each side.
     */
    @Test
    void aP0ItemIsTheOpenP0Pot() throws IOException {
        for (String pot : P0_ITEMS) {
            int feet = 0;
            boolean lip = false;
            boolean earWest = false;
            boolean earEast = false;
            for (Box b : boxes(pot)) {
                if (b.from()[1] == 0) {
                    feet++;
                }
                lip |= b.from()[1] == 15 && b.to()[1] == 16;
                earWest |= b.from()[0] < 0;
                earEast |= b.to()[0] > 16;
                boolean overMiddle = b.from()[0] < 9 && b.to()[0] > 7 && b.from()[2] < 9 && b.to()[2] > 7;
                boolean metal = b.textures().stream().anyMatch(t -> !t.equals("#detail"));
                assertTrue(!(overMiddle && b.to()[1] > 8 && metal), pot + ": metal in the open mouth " + b.textures()
                        + " " + java.util.Arrays.toString(b.from()) + "-" + java.util.Arrays.toString(b.to()));
            }
            assertEquals(3, feet, pot + ": three iron feet, as the placed pot");
            assertTrue(lip, pot + ": the lip at the top of the block");
            assertTrue(earWest && earEast, pot + ": a ring handle out of each side");
        }
    }

    /** Each pot carries its own mark, and no two pots are the same shape: a recoloured copy fails here. */
    @Test
    void everyPotHasItsOwnMarkAndShape() throws IOException {
        Map<String, String> shapes = new HashMap<>();
        for (String pot : P0_ITEMS) {
            List<Box> boxes = boxes(pot);
            assertTrue(MARKS.get(pot).test(boxes), pot + ": its mark is missing");
            StringBuilder shape = new StringBuilder();
            boxes.stream().map(b -> java.util.Arrays.toString(b.from()) + java.util.Arrays.toString(b.to()) + b.rotated())
                    .sorted().forEach(shape::append);
            String other = shapes.put(shape.toString(), pot);
            assertTrue(other == null, pot + " has the same shape as " + other);
        }
    }

    @Test
    void undersideUsesTheSpeckledFloorWithoutTheBrightRim() throws IOException {
        for (String pot : P0_ITEMS) {
            JsonObject item = model(NS + pot + "_item");
            int floors = 0;
            for (JsonElement element : item.getAsJsonArray("elements")) {
                JsonObject box = element.getAsJsonObject();
                if (box.getAsJsonArray("to").get(1).getAsDouble() != 8
                        || box.getAsJsonArray("from").get(0).getAsDouble() > 2
                        || box.getAsJsonArray("to").get(0).getAsDouble() < 14) {
                    continue;
                }
                floors++;
                JsonObject faces = box.getAsJsonObject("faces");
                assertEquals(faces.get("up"), faces.get("down"), pot);
                JsonObject down = faces.getAsJsonObject("down");
                assertEquals("#top", down.get("texture").getAsString(), pot);
                var uv = down.getAsJsonArray("uv");
                String id = item.getAsJsonObject("textures").get("top").getAsString();
                BufferedImage sheet = ImageIO.read(MAIN.resolve("textures/" + id.substring(id.indexOf(':') + 1)
                        + ".png").toFile());
                Set<Integer> colors = new HashSet<>();
                for (int y = uv.get(1).getAsInt(); y < uv.get(3).getAsInt(); y++) {
                    for (int x = uv.get(0).getAsInt(); x < uv.get(2).getAsInt(); x++) {
                        colors.add(sheet.getRGB(x, y));
                    }
                }
                assertEquals(2, colors.size(), pot);
            }
            assertEquals(1, floors, pot);
        }
    }

    /** Every face that looks into the pot is the dark inside, and each pot's inside is its own. */
    @Test
    void aP0ItemIsDarkInside() throws IOException {
        for (String pot : P0_ITEMS) {
            int inward = 0;
            for (JsonElement e : model(NS + pot + "_item").getAsJsonArray("elements")) {
                for (var face : e.getAsJsonObject().getAsJsonObject("faces").entrySet()) {
                    if (face.getValue().getAsJsonObject().get("texture").getAsString().equals("#inside")) {
                        inward++;
                    }
                }
            }
            assertEquals(INWARD_FACES.get(pot), inward, pot + ": the inner face of each wall, neck and lip piece");
            JsonObject textures = model(NS + pot + "_item").getAsJsonObject("textures");
            assertEquals(NS + pot + "_item_inside", textures.get("inside").getAsString());
        }
    }

    /**
     * The items' textures ship, are their own (the old 16 px faces stay the source tools/brew_pot_assets.py
     * recolours), and are painted in the placed pot's ramp and what the mark brings, nothing else.
     */
    @Test
    void everyItemIsPaintedInItsPlacedPotsRamp() throws IOException {
        for (String pot : P0_ITEMS) {
            JsonObject textures = model(NS + pot + "_item").getAsJsonObject("textures");
            Set<String> sheets = new HashSet<>();
            for (var entry : textures.entrySet()) {
                String id = entry.getValue().getAsString();
                assertTrue(id.startsWith(NS + pot + "_item_"), pot + " " + entry.getKey() + " is the item's own: " + id);
                sheets.add(id);
                Path png = MAIN.resolve("textures/" + id.substring(id.indexOf(':') + 1) + ".png");
                assertTrue(Files.isRegularFile(png), entry.getKey() + " -> " + png);
                BufferedImage image = ImageIO.read(png.toFile());
                assertEquals(16, image.getWidth(), png.toString());
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int rgb = image.getRGB(x, y) & 0xFFFFFF;
                        assertTrue(PALETTES.get(pot).contains(rgb),
                                png.getFileName() + " (" + x + ", " + y + ") is " + Integer.toHexString(rgb));
                    }
                }
            }
            assertTrue(sheets.size() == 3 || sheets.size() == 4, pot + ": side, top, inside (and detail): " + sheets);
        }
    }
}
