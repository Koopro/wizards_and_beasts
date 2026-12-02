package at.koopro.wizardsandbeasts.brew.prep;

import at.koopro.wizardsandbeasts.brew.process.BrewProcedure;
import at.koopro.wizardsandbeasts.brew.process.BrewStep;
import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The canon ingredients (brewing remake P2): each is named, drawn and modelled, can be had somewhere, and every
 * preparation a recipe asks for can actually be made.
 */
class ShippedIngredientTest {

    private static final Path RES = Path.of("src", "main", "resources");
    private static final Path DATA = RES.resolve("data/wizards_and_beasts");
    private static final Path ASSETS = RES.resolve("assets/wizards_and_beasts");
    private static final Path REGISTRY = Path.of("src", "main", "java", "at", "koopro", "wizardsandbeasts", "registry",
            "BrewIngredientRegistry.java");
    private static final String NS = "wizards_and_beasts:";

    /** The ingredient ids, read from the registry's source: a unit test has no item registry. */
    static List<String> ingredients() throws IOException {
        String src = Files.readString(REGISTRY);
        List<String> out = new ArrayList<>();
        for (String list : List.of("PLANTS", "ANIMAL", "MINERALS")) {
            Matcher m = Pattern.compile(list + " = List\\.of\\((.*?)\\);", Pattern.DOTALL).matcher(src);
            assertTrue(m.find(), list);
            Matcher s = Pattern.compile("\"([a-z_]+)\"").matcher(m.group(1));
            while (s.find()) out.add(s.group(1));
        }
        return out;
    }

    private static JsonElement read(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p));
    }

    private static Map<String, PrepRule> rules() throws IOException {
        Map<String, PrepRule> out = new HashMap<>();
        try (Stream<Path> files = Files.list(DATA.resolve("brew_prep"))) {
            for (Path f : files.toList()) {
                PrepRule r = PrepRule.CODEC.parse(JsonOps.INSTANCE, read(f)).getOrThrow(e -> new AssertionError(f + ": " + e));
                out.put(r.item().toString(), r);
            }
        }
        return out;
    }

    private static JsonArray sells() throws IOException {
        return read(DATA.resolve("locations/apothecary.json")).getAsJsonObject()
                .getAsJsonObject("market").getAsJsonArray("sells");
    }

    @Test
    void thirtySevenIngredientsEachNamedDescribedDrawnAndModelled() throws IOException {
        List<String> ids = ingredients();
        assertEquals(37, ids.size(), ids.toString());
        JsonObject lang = read(ASSETS.resolve("lang/en_us.json")).getAsJsonObject();
        List<String> missing = new ArrayList<>();
        for (String id : ids) {
            if (!lang.has("item.wizards_and_beasts." + id)) missing.add(id + " name");
            if (!lang.has("item.wizards_and_beasts." + id + ".desc")) missing.add(id + " desc");
            if (!Files.exists(ASSETS.resolve("textures/item/" + id + ".png"))) missing.add(id + " texture");
            if (!Files.exists(ASSETS.resolve("items/" + id + ".json"))) missing.add(id + " items json");
            if (!Files.exists(ASSETS.resolve("models/item/" + id + ".json"))) missing.add(id + " model");
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void everyIngredientCanBeHadSomewhere() throws IOException {
        Set<String> sources = new HashSet<>();
        for (JsonElement g : sells()) sources.add(g.getAsJsonObject().get("item").getAsString());
        try (Stream<Path> files = Files.list(DATA.resolve("bestiary/harvest"))) {
            for (Path f : files.toList()) sources.add(read(f).getAsJsonObject().get("item").getAsString());
        }
        try (Stream<Path> files = Files.list(DATA.resolve("loot_modifiers"))) {
            for (Path f : files.toList()) {
                JsonObject o = read(f).getAsJsonObject();
                if (o.has("pool")) {
                    for (JsonElement e : o.getAsJsonArray("pool")) sources.add(e.getAsJsonObject().get("item").getAsString());
                }
                if (o.has("item")) sources.add(o.get("item").getAsString());
            }
        }
        List<String> nowhere = new ArrayList<>();
        for (String id : ingredients()) if (!sources.contains(NS + id)) nowhere.add(id);
        assertEquals(List.of(), nowhere, "no shop, harvest or chest gives these");
    }

    @Test
    void everyPreparationARecipeAsksForCanBeMade() throws IOException {
        Map<String, PrepRule> rules = rules();
        Set<String> moonpickedForSale = new HashSet<>();
        for (JsonElement g : sells()) {
            JsonObject o = g.getAsJsonObject();
            if (o.has("prep") && o.get("prep").getAsString().equals("moonpicked")) moonpickedForSale.add(o.get("item").getAsString());
        }
        List<String> impossible = new ArrayList<>();
        try (Stream<Path> files = Files.list(DATA.resolve("brew_procedures"))) {
            for (Path f : files.toList()) {
                BrewProcedure p = BrewProcedure.CODEC.parse(JsonOps.INSTANCE, read(f)).getOrThrow();
                for (BrewStep s : p.steps()) {
                    if (s.kind() != BrewStep.Kind.ADD) continue;
                    List<PrepForm> asked = new ArrayList<>(List.of(s.prep()));
                    s.prince().flatMap(BrewStep.Prince::prep).ifPresent(asked::add);
                    for (PrepForm form : asked) {
                        String item = s.item().orElseThrow();
                        if (form == PrepForm.RAW) continue;
                        if (form == PrepForm.MOONPICKED) {
                            if (!moonpickedForSale.contains(item)) impossible.add(f.getFileName() + ": " + item + " moonpicked");
                            continue;
                        }
                        PrepRule r = rules.get(item);
                        boolean ok = r != null && r.all().values().stream().anyMatch(l -> l.contains(form));
                        if (!ok) impossible.add(f.getFileName() + ": " + item + " " + form.getSerializedName());
                    }
                }
            }
        }
        assertEquals(List.of(), impossible, "no tool makes these");
    }

    @Test
    void preparedIconsExistForEveryFormOfOurOwnIngredients() throws IOException {
        Set<String> ours = new HashSet<>(ingredients());
        List<String> missing = new ArrayList<>();
        for (PrepRule r : rules().values()) {
            String id = r.item().getPath();
            if (!r.item().getNamespace().equals("wizards_and_beasts") || !ours.contains(id)) continue;
            String items = Files.readString(ASSETS.resolve("items/" + id + ".json"));
            for (List<PrepForm> forms : r.all().values()) {
                for (PrepForm form : forms) {
                    String name = id + "_" + form.getSerializedName();
                    if (!Files.exists(ASSETS.resolve("textures/item/prep/" + name + ".png"))) missing.add(name + " texture");
                    if (!items.contains("\"" + form.getSerializedName() + "\"")) missing.add(name + " select case");
                }
            }
        }
        assertEquals(List.of(), missing);
    }
}
