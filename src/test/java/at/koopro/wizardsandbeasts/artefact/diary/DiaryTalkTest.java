package at.koopro.wizardsandbeasts.artefact.diary;

import at.koopro.wizardsandbeasts.artefact.diary.DiaryTalk.Topic;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Riddle hears what a line is about, and has an answer for everything he hears. */
class DiaryTalkTest {

    private static final String KEY = "diary.wizards_and_beasts.";

    private static Topic topic(String text) {
        return DiaryTalk.read(text, Topic.OTHER, List.of("Koopro")).topic();
    }

    @Test
    void heCatchesNames() {
        assertEquals(new DiaryTalk.Reading(Topic.NAME, "AlphaOne"),
                DiaryTalk.read("My name is AlphaOne.", Topic.OTHER, List.of()));
        assertEquals("Ginny", DiaryTalk.read("my name is ginny", Topic.OTHER, List.of()).name());
        assertEquals("Harry", DiaryTalk.read("Hello, I am Harry!", Topic.OTHER, List.of()).name());
        assertEquals("Lena", DiaryTalk.read("Ich heiße Lena", Topic.OTHER, List.of()).name());
        assertEquals(new DiaryTalk.Reading(Topic.PERSON, "Koopro"),
                DiaryTalk.read("koopro gave it to me", Topic.OTHER, List.of("Koopro")));
    }

    @Test
    void aMoodIsNotAName() {
        assertEquals(Topic.FEAR, topic("I am tired"));
        assertEquals(Topic.FEAR, topic("I'm so scared"));
    }

    @Test
    void heKnowsWhatALineIsAbout() {
        assertEquals(Topic.WHO, topic("Who are you?"));
        assertEquals(Topic.WHO, topic("Wie ist dein Name?"));
        assertEquals(Topic.CHAMBER, topic("What do you know about the Chamber?"));
        assertEquals(Topic.CHAMBER_WHERE, topic("Where is the Chamber of Secrets?"));
        assertEquals(Topic.CHAMBER_WHERE, topic("Wo ist die Kammer?"));
        assertEquals(Topic.BASILISK, topic("Is there a monster?"));
        assertEquals(Topic.VOLDEMORT, topic("Are you Lord Voldemort?"));
        assertEquals(Topic.HAGRID, topic("Did Hagrid do it?"));
        assertEquals(Topic.DESTROY, topic("I will burn this book"));
        assertEquals(Topic.QUESTION, topic("What did you eat today?"));
        assertEquals(Topic.OTHER, topic("It rained."));
        assertEquals(Topic.OTHER, topic("..."));
    }

    @Test
    void whereMeansTheChamberOnlyAfterTheChamber() {
        assertEquals(Topic.CHAMBER_WHERE, DiaryTalk.read("Where is it?", Topic.CHAMBER, List.of()).topic());
        assertEquals(Topic.QUESTION, DiaryTalk.read("Where is it?", Topic.OTHER, List.of()).topic());
    }

    @Test
    void theCompassPointsTheMinecraftWay() {
        assertEquals("n", DiaryTalk.compass(0, -100));
        assertEquals("e", DiaryTalk.compass(100, 0));
        assertEquals("s", DiaryTalk.compass(5, 100));
        assertEquals("nw", DiaryTalk.compass(-100, -100));
    }

    @Test
    void everythingHeCanSayIsWritten() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/wizards_and_beasts/lang/en_us.json"))).getAsJsonObject();
        List<String> keys = new ArrayList<>(List.of("name", "name.later", "person.0", "person.1", "you", "back", "ruined",
                "chamber_where.early", "chamber_where.below", "chamber_where.near", "chamber_where.far",
                "chamber_where.none", "basilisk", "basilisk.early", "voldemort.early"));
        for (int tier = 0; tier < 4; tier++) {
            keys.add("question." + tier);
            for (int i = 0; i < 3; i++) {
                keys.add("other." + tier + "." + i);
            }
        }
        for (String way : List.of("n", "ne", "e", "se", "s", "sw", "w", "nw")) {
            keys.add("way." + way);
        }
        Set<Topic> special = EnumSet.of(Topic.NAME, Topic.PERSON, Topic.CHAMBER_WHERE, Topic.BASILISK, Topic.QUESTION,
                Topic.OTHER);
        for (Topic topic : Topic.values()) {
            if (!special.contains(topic)) {
                keys.add(topic.id());
                if (topic.remembered()) {
                    keys.add(topic.id() + ".again");
                }
            }
        }
        List<String> missing = keys.stream().filter(key -> !lang.has(KEY + key)).toList();
        assertTrue(missing.isEmpty(), "lines he has no words for: " + missing);
    }
}
