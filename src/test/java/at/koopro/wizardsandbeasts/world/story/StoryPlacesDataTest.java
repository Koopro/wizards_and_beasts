package at.koopro.wizardsandbeasts.world.story;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every story place is wired from its set to its template, and every line, trace and chest it names exists. */
class StoryPlacesDataTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path DATA = RESOURCES.resolve("data/wizards_and_beasts");
    private static final List<String> PLACES =
            List.of("full_moon_cottage", "shut_up_house", "hidden_room_farm", "zoologist_camp", "potter_cottage");
    private static final Pattern TEXT = Pattern.compile("translate:\"(story\\.[^\"]+)\"");

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static String path(String id) {
        return id.substring(id.indexOf(':') + 1);
    }

    private static CompoundTag template(String place) throws IOException {
        return NbtIo.readCompressed(DATA.resolve("structure/places/" + place + "/a.nbt"), NbtAccounter.unlimitedHeap());
    }

    @Test
    void everyPlaceIsWiredFromItsSetToItsTemplate() throws IOException {
        List<String> generated = new ArrayList<>();
        for (String set : List.of("forgotten_places", "potter_cottage")) {
            for (JsonElement entry : read(DATA.resolve("worldgen/structure_set/" + set + ".json")).getAsJsonArray("structures")) {
                generated.add(path(entry.getAsJsonObject().get("structure").getAsString()));
            }
        }
        assertEquals(PLACES, generated);
        for (String place : PLACES) {
            JsonObject structure = read(DATA.resolve("worldgen/structure/" + place + ".json"));
            String biomes = path(structure.get("biomes").getAsString());
            assertTrue(Files.exists(DATA.resolve("tags/worldgen/biome/" + biomes + ".json")), place + ": no biome tag " + biomes);
            JsonObject element = read(DATA.resolve("worldgen/template_pool/" + path(structure.get("start_pool").getAsString()) + ".json"))
                    .getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("element");
            assertEquals("wizards_and_beasts:places/" + place + "/a", element.get("location").getAsString());
            // The layer the land is levelled to must be the template's own ground: the one with grass on it.
            int ground = element.has("ground") ? element.get("ground").getAsInt() : 1;
            assertEquals(ground - 1, groundLayer(template(place)), place + ": ground");
        }
    }

    private static int groundLayer(CompoundTag template) {
        var palette = template.getListOrEmpty("palette");
        int[] count = new int[64];
        for (Tag tag : template.getListOrEmpty("blocks")) {
            CompoundTag block = (CompoundTag) tag;
            if (((CompoundTag) palette.get(block.getIntOr("state", 0))).getStringOr("Name", "").equals("minecraft:grass_block")) {
                count[block.getListOrEmpty("pos").getIntOr(1, 0)]++;
            }
        }
        int most = 0;
        for (int y = 0; y < count.length; y++) {
            most = count[y] > count[most] ? y : most;
        }
        return most;
    }

    @Test
    void everythingAPlaceNamesExists() throws IOException {
        JsonObject lang = read(RESOURCES.resolve("assets/wizards_and_beasts/lang/en_us.json"));
        List<String> missing = new ArrayList<>();
        for (String place : PLACES) {
            CompoundTag template = template(place);
            for (Tag tag : template.getListOrEmpty("blocks")) {
                CompoundTag nbt = ((CompoundTag) tag).getCompoundOrEmpty("nbt");
                String kind = nbt.getStringOr("kind", "");
                String story = nbt.getStringOr("story", "");
                switch (kind) {
                    case "writing", "carving", "memorial" -> {
                        if (!lang.has("story.wizards_and_beasts." + story + ".1")) {
                            missing.add(place + ": text " + story);
                        }
                    }
                    case "trace" -> {
                        if (!Files.exists(DATA.resolve("old_traces/" + path(story) + ".json"))) {
                            missing.add(place + ": trace " + story);
                        }
                    }
                    case "portrait" -> {
                        if (!Files.exists(DATA.resolve("painting_variant/" + path(story) + ".json"))) {
                            missing.add(place + ": painting " + story);
                        }
                    }
                    default -> { }
                }
                String table = nbt.getStringOr("LootTable", "");
                if (!table.isEmpty() && !Files.exists(DATA.resolve("loot_table/" + path(table) + ".json"))) {
                    missing.add(place + ": loot " + table);
                }
                Matcher text = TEXT.matcher(nbt.toString());
                while (text.find()) {
                    if (!lang.has(text.group(1))) {
                        missing.add(place + ": page " + text.group(1));
                    }
                }
            }
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void everyTraceShowsSomebodyWithinItsLimit() throws IOException {
        for (String place : PLACES) {
            JsonObject trace = read(DATA.resolve("old_traces/" + place + ".json"));
            JsonArray figures = trace.getAsJsonArray("figures");
            assertTrue(figures.size() >= 2, place + ": nobody was here");
            for (JsonElement one : figures) {
                JsonObject figure = one.getAsJsonObject();
                int from = figure.get("from").getAsInt();
                int to = figure.get("to").getAsInt();
                assertTrue(from < to && to <= OldTrace.LONGEST, place + ": " + figure);
            }
        }
    }
}
