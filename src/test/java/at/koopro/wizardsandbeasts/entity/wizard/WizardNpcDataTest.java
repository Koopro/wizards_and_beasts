package at.koopro.wizardsandbeasts.entity.wizard;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every kind of duelling wizard ({@code wizard_npcs/}) names wearables, liveries, spells and faces that exist, has a
 * name, and every case that names a kind names a real one. The faces are 64x64 player skins with a whole base layer.
 */
class WizardNpcDataTest {

    private static final Path DATA = Path.of("src/main/resources/data/wizards_and_beasts");
    private static final Path ASSETS = Path.of("src/main/resources/assets/wizards_and_beasts");
    private static final Path FACES = ASSETS.resolve("textures/entity/wizard");
    private static final String MARKER = "Generator\0wizards_and_beasts/tools/gen_wizard_faces.py";
    private static final String NS = "wizards_and_beasts:";
    /** The base layer's boxes, (u, v, w, h, d): head, body, right arm, right leg, left arm, left leg. */
    private static final int[][] BASE = {
            {0, 0, 8, 8, 8}, {16, 16, 8, 12, 4}, {40, 16, 4, 12, 4}, {0, 16, 4, 12, 4}, {32, 48, 4, 12, 4}, {16, 48, 4, 12, 4}};

    @Test
    void everyKindIsDressedNamedAndArmedWithThingsThatExist() throws IOException {
        JsonObject lang = json(ASSETS.resolve("lang/en_us.json"));
        JsonObject wearables = json(DATA.resolve("data_maps/item/wearables.json")).getAsJsonObject("values");
        List<String> wrong = new ArrayList<>();
        Map<String, Integer> drawn = new TreeMap<>();
        for (Map.Entry<String, JsonObject> entry : kinds().entrySet()) {
            String id = entry.getKey();
            JsonObject kind = entry.getValue();
            if (!lang.has("wizard_npc.wizards_and_beasts." + id)) {
                wrong.add(id + " has no name");
            }
            var outfit = kind.getAsJsonArray("outfit");
            if (outfit.size() > DuellingWizardEntity.MAX_PIECES) {
                wrong.add(id + " wears more than can be drawn");
            }
            for (JsonElement element : outfit) {
                JsonObject piece = element.getAsJsonObject();
                String item = piece.get("item").getAsString();
                if (!wearables.has(item)) {
                    wrong.add(id + " wears " + item + ", which is no wearable");
                }
                if (piece.has("livery") && !Files.exists(DATA.resolve("wizards_and_beasts/livery/"
                        + piece.get("livery").getAsString().substring(NS.length()) + ".json"))) {
                    wrong.add(id + " wears the unknown livery " + piece.get("livery"));
                }
            }
            for (JsonElement element : kind.getAsJsonArray("spells")) {
                String spell = element.getAsJsonObject().get("spell").getAsString().substring(NS.length());
                Path file = DATA.resolve("spells/" + spell + ".json");
                if (!Files.exists(file)) {
                    wrong.add(id + " casts the unknown spell " + spell);
                    continue;
                }
                JsonObject definition = json(file);
                String type = definition.has("castType") ? definition.get("castType").getAsString() : "projectile";
                if (!type.equals("projectile") && !type.equals("beam_channel") || definition.has("implementationState")
                        && !definition.get("implementationState").getAsString().equals("implemented")) {
                    wrong.add(id + " casts " + spell + ", which WizardCasting cannot send");
                }
            }
            if (kind.has("faces")) {
                for (JsonElement face : kind.getAsJsonArray("faces")) {
                    if (!Files.exists(FACES.resolve(face.getAsString() + ".png"))) {
                        wrong.add(id + " has the missing face " + face);
                    }
                }
            }
            if (!kind.has("min_wanted") && (!kind.has("weight") || kind.get("weight").getAsInt() > 0)) {
                drawn.merge(kind.get("side").getAsString(), 1, Integer::sum);
            }
        }
        for (int i = 0; i < WizardNpcTypes.COMMON_FACES; i++) {
            if (!Files.exists(FACES.resolve(String.format("face_%02d.png", i)))) {
                wrong.add("the common pool lacks face " + i);
            }
        }
        assertTrue(wrong.isEmpty(), () -> String.join("\n", wrong));
        assertTrue(drawn.getOrDefault("auror", 0) >= 5 && drawn.getOrDefault("dark", 0) >= 5,
                () -> "too few kinds to draw from: " + drawn);
    }

    @Test
    void outlawsWearTheirMarkAndTakePeopleAlive() throws IOException {
        List<String> alive = List.of("stupefy", "impedimenta", "petrificus_totalus", "expelliarmus", "langlock");
        List<String> wrong = new ArrayList<>();
        for (Map.Entry<String, JsonObject> entry : kinds().entrySet()) {
            String side = entry.getValue().get("side").getAsString();
            String mark = side.equals("snatcher") ? "snatcher_armband" : side.equals("poacher") ? "poacher_pack" : null;
            if (mark == null) {
                continue;
            }
            if (!entry.getValue().getAsJsonArray("outfit").toString().contains(NS + mark)) {
                wrong.add(entry.getKey() + " wears no " + mark);
            }
            for (JsonElement choice : entry.getValue().getAsJsonArray("spells")) {
                String spell = choice.getAsJsonObject().get("spell").getAsString().substring(NS.length());
                if (side.equals("snatcher") && !alive.contains(spell) && !entry.getKey().equals("snatcher_chief")) {
                    wrong.add(entry.getKey() + " casts " + spell);
                }
            }
        }
        assertTrue(wrong.isEmpty(), () -> String.join("\n", wrong));
    }

    @Test
    void sidesAreAtPeaceBothWaysOrNotAtAll() {
        for (WizardNpcType.Side one : WizardNpcType.Side.values()) {
            for (WizardNpcType.Side other : WizardNpcType.Side.values()) {
                assertTrue(one.atPeaceWith(other) == other.atPeaceWith(one), one + " and " + other);
                assertTrue(one == other || !one.atPeaceWith(other) || one != WizardNpcType.Side.AUROR,
                        "Aurors are at peace with " + other);
            }
        }
        assertTrue(WizardNpcType.Side.SNATCHER.atPeaceWith(WizardNpcType.Side.DARK)
                && WizardNpcType.Side.SNATCHER.atPeaceWith(WizardNpcType.Side.POACHER));
    }

    @Test
    void casesNameRealKinds() throws IOException {
        Map<String, JsonObject> kinds = kinds();
        List<String> wrong = new ArrayList<>();
        for (Path file : files(DATA.resolve("ministry_cases"), ".json")) {
            JsonObject template = json(file);
            List<String> named = new ArrayList<>();
            if (template.has("variant")) {
                named.add(template.get("variant").getAsString());
            }
            if (template.has("escort")) {
                template.getAsJsonArray("escort").forEach(escort -> named.add(escort.getAsString()));
            }
            for (String id : named) {
                JsonObject kind = kinds.get(id.substring(NS.length()));
                if (kind == null || !kind.get("side").getAsString().equals("dark")
                        || !template.get("culprit").getAsString().equals(NS + "dark_wizard")) {
                    wrong.add(file.getFileName() + " names " + id);
                }
            }
        }
        assertTrue(wrong.isEmpty(), () -> String.join("\n", wrong));
    }

    @Test
    void facesArePlayerSkinsFromTheirGenerator() throws IOException {
        List<String> bad = new ArrayList<>();
        Map<String, String> seen = new HashMap<>();
        for (Path png : files(FACES, ".png")) {
            String name = png.getFileName().toString();
            BufferedImage img = ImageIO.read(png.toFile());
            if (img.getWidth() != 64 || img.getHeight() != 64) {
                bad.add(name + " is " + img.getWidth() + "x" + img.getHeight());
                continue;
            }
            if (!new String(Files.readAllBytes(png), StandardCharsets.ISO_8859_1).contains(MARKER)) {
                bad.add(name + " was not made by gen_wizard_faces.py");
            }
            for (int[] box : BASE) {
                int u = box[0], v = box[1], w = box[2], h = box[3], d = box[4];
                if (!opaque(img, u + d, v, 2 * w, d) || !opaque(img, u, v + d, 2 * d + 2 * w, h)) {
                    bad.add(name + " has a see-through base layer at " + u + "," + v);
                }
            }
            String other = seen.put(Arrays.toString(img.getRGB(0, 0, 64, 64, null, 0, 64)), name);
            if (other != null) {
                bad.add(name + " is the same skin as " + other);
            }
        }
        assertTrue(seen.size() >= WizardNpcTypes.COMMON_FACES, "too few faces: " + seen.size());
        assertTrue(bad.isEmpty(), () -> String.join("\n", bad));
    }

    private static boolean opaque(BufferedImage img, int x0, int y0, int w, int h) {
        for (int x = x0; x < x0 + w; x++) {
            for (int y = y0; y < y0 + h; y++) {
                if (img.getRGB(x, y) >>> 24 != 255) {
                    return false;
                }
            }
        }
        return true;
    }

    private static Map<String, JsonObject> kinds() throws IOException {
        Map<String, JsonObject> kinds = new TreeMap<>();
        for (Path file : files(DATA.resolve("wizard_npcs"), ".json")) {
            kinds.put(file.getFileName().toString().replace(".json", ""), json(file));
        }
        assertTrue(!kinds.isEmpty(), "no wizard_npcs found");
        return kinds;
    }

    private static List<Path> files(Path dir, String ending) throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(p -> p.toString().endsWith(ending)).sorted().toList();
        }
    }

    private static JsonObject json(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }
}
