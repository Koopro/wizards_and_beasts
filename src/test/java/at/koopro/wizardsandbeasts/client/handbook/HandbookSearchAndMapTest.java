package at.koopro.wizardsandbeasts.client.handbook;

import at.koopro.wizardsandbeasts.handbook.HandbookEntry;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Search order and the chart's placement, both pure. */
class HandbookSearchAndMapTest {

    private static HandbookEntry entry(String path, Optional<HandbookEntry.MapCell> cell) {
        Identifier id = Identifier.fromNamespaceAndPath("wizards_and_beasts", path);
        return new HandbookEntry(id, Identifier.fromNamespaceAndPath("wizards_and_beasts", "spells"), path, id, 0,
                Optional.empty(), Optional.empty(), cell, List.of(), List.of());
    }

    private static final HandbookEntry PROTEGO = entry("spells/protego", Optional.empty());
    private static final HandbookEntry DUELS = entry("spells/duels", Optional.empty());
    private static final HandbookEntry SECRET = entry("spells/restricted", Optional.empty());

    private static final Map<HandbookEntry, String> TITLES = Map.of(
            PROTEGO, "Protego", DUELS, "Duelling", SECRET, "Restricted Protego");
    private static final Map<HandbookEntry, String> TEXTS = Map.of(
            PROTEGO, "A shield charm.", DUELS, "Bow, then cast Protego.", SECRET, "Shield charms of the darker sort.");

    private static List<HandbookEntry> find(String query) {
        return HandbookSearch.find(List.of(DUELS, PROTEGO, SECRET), query, TITLES::get, TEXTS::get, e -> e != SECRET);
    }

    @Test
    void titleMatchesComeBeforeTextMatches() {
        assertEquals(List.of(PROTEGO, DUELS), find("protego"));
    }

    @Test
    void everyWordMustMatchAndCaseDoesNotMatter() {
        assertEquals(List.of(PROTEGO), find("SHIELD protego"));
        assertEquals(List.of(), find("shield duel"));
    }

    @Test
    void lockedEntriesNeverShowAndBlankQueriesFindNothing() {
        assertTrue(find("darker").isEmpty(), "a search must not leak a redacted entry");
        assertEquals(List.of(), find("   "));
    }

    @Test
    void chartHonoursCellsAndFillsTheRestWithoutCollisions() {
        HandbookEntry fixed = entry("spells/a", Optional.of(new HandbookEntry.MapCell(0, 0)));
        HandbookEntry loose = entry("spells/b", Optional.empty());
        HandbookEntry far = entry("spells/c", Optional.of(new HandbookEntry.MapCell(40, -3)));
        Map<Identifier, int[]> placed = HandbookMapLayout.place(List.of(loose, fixed, far));
        assertArrayEquals(new int[]{HandbookMapLayout.LEFT, HandbookMapLayout.TOP}, placed.get(fixed.id()));
        assertArrayEquals(new int[]{HandbookMapLayout.LEFT + (HandbookMapLayout.COLS - 1) * HandbookMapLayout.CELL,
                HandbookMapLayout.TOP}, placed.get(far.id()), "off-chart cells are clamped onto it");
        Set<String> corners = new HashSet<>();
        placed.values().forEach(c -> assertTrue(corners.add(c[0] + "," + c[1]), "two nodes on one cell"));
    }
}
