package at.koopro.wizardsandbeasts.knockturn;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Knockturn Alley's files name the people the shifts are drawn from, and every good and service belongs to one of them. */
class KnockturnDataTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path DATA = RESOURCES.resolve("data/wizards_and_beasts");

    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    @Test
    void everybodyHasAFileAndNobodyElseDoes() throws IOException {
        Set<String> people = new HashSet<>(KnockturnShifts.TRADERS);
        people.addAll(KnockturnShifts.PASSERS);
        try (Stream<Path> files = Files.list(DATA.resolve("npc_roles"))) {
            assertEquals(people, new HashSet<>(files.map(file -> file.getFileName().toString().replace(".json", ""))
                    .filter(id -> id.startsWith("knockturn_")).toList()));
        }
        Set<String> admitted = new HashSet<>();
        read(DATA.resolve("locations/knockturn_alley.json")).getAsJsonObject("presence").getAsJsonObject("host_roles")
                .keySet().forEach(role -> admitted.add(role.replace("wizards_and_beasts:", "")));
        assertEquals(people, admitted);
    }

    @Test
    void passersByKeepNothingAndHaveFacesThatExist() throws IOException {
        for (String id : KnockturnShifts.PASSERS) {
            JsonObject role = read(DATA.resolve("npc_roles/" + id + ".json"));
            assertTrue(role.get("bystander").getAsBoolean() && !role.getAsJsonArray("faces").isEmpty(), id);
            for (JsonElement face : role.getAsJsonArray("faces")) {
                assertTrue(Files.exists(RESOURCES.resolve("assets/wizards_and_beasts/textures/entity/wizard/"
                        + face.getAsString() + ".png")), id + " has no face " + face);
            }
        }
    }

    @Test
    void everyGoodAndServiceHasADesk() throws IOException {
        JsonObject place = read(DATA.resolve("locations/knockturn_alley.json"));
        for (JsonElement offer : place.getAsJsonArray("services")) {
            assertFalse(offer.getAsJsonObject().getAsJsonArray("desks").isEmpty(), offer.toString());
        }
        for (String side : new String[]{"buys", "sells"}) {
            for (JsonElement good : place.getAsJsonObject("market").getAsJsonArray(side)) {
                assertTrue(good.getAsJsonObject().has("desks"), "everybody in the alley deals in " + good);
            }
        }
    }

    @Test
    void theStrangerSellsWhatHeDrawsFrom() throws IOException {
        Set<String> drawn = read(DATA.resolve("npc_roles/knockturn_stranger.json")).getAsJsonObject("shop")
                .getAsJsonObject("goods").keySet();
        Set<String> sold = new HashSet<>();
        for (JsonElement good : read(DATA.resolve("locations/knockturn_alley.json")).getAsJsonObject("market")
                .getAsJsonArray("sells")) {
            if (good.getAsJsonObject().getAsJsonArray("desks").get(0).getAsString().endsWith("knockturn_stranger")) {
                sold.add(good.getAsJsonObject().get("id").getAsString());
                assertTrue(good.getAsJsonObject().has("weekly_limit"), good.toString());
            }
        }
        assertEquals(sold, drawn);
    }
}
