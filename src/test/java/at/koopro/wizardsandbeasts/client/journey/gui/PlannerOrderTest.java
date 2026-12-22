package at.koopro.wizardsandbeasts.client.journey.gui;

import at.koopro.wizardsandbeasts.client.journey.gui.PlannerOrder.Mood;
import at.koopro.wizardsandbeasts.client.journey.gui.PlannerOrder.Rank;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlannerOrderTest {

    private static final Path LANG = Path.of("src", "main", "resources", "assets", "wizards_and_beasts", "lang",
            "en_us.json");

    @Test
    void thePathLeadsThenDatesThenTheUndatedThenOffers() {
        long[] keys = {
                PlannerOrder.key(Rank.PATH, false, PlannerOrder.NO_DATE),
                PlannerOrder.key(Rank.HELD, true, 4),
                PlannerOrder.key(Rank.HELD, false, 0),
                PlannerOrder.key(Rank.HELD, false, 2),
                PlannerOrder.key(Rank.HELD, false, PlannerOrder.NO_DATE),
                PlannerOrder.key(Rank.OFFER, false, 1)};
        for (int i = 1; i < keys.length; i++) {
            assertTrue(keys[i - 1] < keys[i], "line " + i + " is out of order");
        }
        assertEquals(PlannerOrder.key(Rank.OFFER, false, 1), PlannerOrder.key(Rank.OFFER, false, 5),
                "an offer's length is no due date");
    }

    @Test
    void theMoodFollowsTheDates() {
        assertEquals(Mood.CONTENT, PlannerOrder.mood(List.of()));
        assertEquals(Mood.URGENT, PlannerOrder.mood(List.of(PlannerOrder.NO_DATE, 0)));
        assertEquals(Mood.NAGGING, PlannerOrder.mood(List.of(PlannerOrder.NO_DATE, 1)));
    }

    @Test
    void everyRhymeIsWritten() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (Mood mood : Mood.values()) {
            for (int day = 0; day < mood.rhymes(); day++) {
                String key = "gui.wizards_and_beasts.journal.rhyme." + mood.name().toLowerCase(java.util.Locale.ROOT)
                        + "." + PlannerOrder.rhyme(mood, day);
                assertTrue(lang.has(key), key + " is missing");
            }
        }
    }
}
