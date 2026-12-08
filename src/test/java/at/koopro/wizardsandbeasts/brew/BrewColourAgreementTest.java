package at.koopro.wizardsandbeasts.brew;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A brew is one colour from the pot to the bottle: the bottle's {@code color} (what the tint paints in the hand, on
 * the ground and in a frame) is the colour the pot shows when the brew is done, the last cue of its procedure on
 * the textbook way.
 *
 * <p>Before this the two were authored years apart and disagreed for 20 of 21 brews: a Strengthening Solution
 * finished turquoise in the pot (WW, OP17) and came out of it as a red bottle, a Draught of Living Death went lilac
 * in the pot and near-black in the hand. Only Polyjuice had been aligned (Release A).
 */
class BrewColourAgreementTest {

    private static final Path DATA = Path.of("src/main/resources/data/wizards_and_beasts");
    /** Owner brief 2026-12-08: Amortentia stays as it was (pearl-pink pot, pink bottle, its own sprite). */
    private static final Set<String> LEFT_ALONE = Set.of("amortentia");

    private static JsonObject read(Path path) throws IOException {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static int rgb(String hex) {
        return Integer.parseInt(hex.substring(1), 16);
    }

    /** The colour the pot shows when the brew is done the textbook way: the last step that names one. */
    static int finishedCue(JsonObject procedure) {
        Integer last = null;
        for (JsonElement step : procedure.getAsJsonArray("steps")) {
            JsonObject s = step.getAsJsonObject();
            if (s.has("colour")) last = rgb(s.get("colour").getAsString());
        }
        if (last == null) throw new IllegalStateException("procedure without a colour cue");
        return last;
    }

    private static int bottle(String brew) throws IOException {
        return read(DATA.resolve("brews/" + brew + ".json")).get("color").getAsInt() & 0xFFFFFF;
    }

    @Test
    void everyBottleIsTheColourItsPotFinishes() throws IOException {
        List<String> disagree = new ArrayList<>();
        int checked = 0;
        try (Stream<Path> files = Files.list(DATA.resolve("brew_procedures"))) {
            for (Path file : files.sorted().toList()) {
                JsonObject procedure = read(file);
                String brew = procedure.get("brew").getAsString().replace("wizards_and_beasts:", "");
                if (LEFT_ALONE.contains(brew)) continue;
                checked++;
                int pot = finishedCue(procedure);
                int bottle = bottle(brew);
                if (pot != bottle) disagree.add(String.format("%s pot #%06X bottle #%06X", brew, pot, bottle));
            }
        }
        assertTrue(checked >= 20, "procedures checked: " + checked);
        assertEquals(List.of(), disagree);
    }

    @Test
    void canonColoursHold() throws IOException {
        // Strengthening Solution is turquoise when right (WW; OP17): blue-green, not red.
        int strengthening = bottle("strengthening_solution");
        assertTrue(g(strengthening) > r(strengthening) && b(strengthening) > r(strengthening),
                String.format("strengthening #%06X", strengthening));
        // Shrinking Solution: bright acid green (PA7).
        int shrinking = bottle("shrinking_solution");
        assertTrue(g(shrinking) > r(shrinking) && g(shrinking) > b(shrinking) && g(shrinking) > 0xA0,
                String.format("shrinking #%06X", shrinking));
        // Felix Felicis: molten gold (HBP9).
        int felix = bottle("felix_felicis");
        assertTrue(r(felix) > 0xD0 && g(felix) > 0x90 && b(felix) < 0x80, String.format("felix #%06X", felix));
        // Draught of Living Death: pale by the end (lilac, then clear as water; HBP9), never near-black.
        int death = bottle("draught_of_living_death");
        assertTrue(r(death) + g(death) + b(death) > 3 * 0x90, String.format("living death #%06X", death));
        // Veritaserum: clear as water (HBP9).
        int veritaserum = bottle("veritaserum");
        assertTrue(Math.min(r(veritaserum), Math.min(g(veritaserum), b(veritaserum))) > 0xD0,
                String.format("veritaserum #%06X", veritaserum));
    }

    @Test
    void amortentiaIsUntouched() throws IOException {
        assertEquals(0xE4A7C7, bottle("amortentia"));
    }

    private static int r(int c) {
        return c >> 16 & 0xFF;
    }

    private static int g(int c) {
        return c >> 8 & 0xFF;
    }

    private static int b(int c) {
        return c & 0xFF;
    }
}
