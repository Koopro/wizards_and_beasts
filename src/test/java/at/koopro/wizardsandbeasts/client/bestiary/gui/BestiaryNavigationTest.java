package at.koopro.wizardsandbeasts.client.bestiary.gui;

import at.koopro.wizardsandbeasts.bestiary.DiscoveryTier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BestiaryNavigationTest {

    private static final List<String> ORDER = List.of("encountered", "unknown-one", "observed", "unknown-two");
    private static final Map<String, DiscoveryTier> TIERS = Map.of(
            "encountered", DiscoveryTier.ENCOUNTERED,
            "unknown-one", DiscoveryTier.UNKNOWN,
            "observed", DiscoveryTier.OBSERVED,
            "unknown-two", DiscoveryTier.UNKNOWN);

    private static DiscoveryTier tierOf(String entry) {
        return TIERS.get(entry);
    }

    @Test
    void onlyDiscoveredEntriesAreVisible() {
        assertFalse(BestiaryNavigation.isVisible(DiscoveryTier.UNKNOWN));
        assertTrue(BestiaryNavigation.isVisible(DiscoveryTier.ENCOUNTERED));
        assertEquals(List.of("encountered", "observed"), BestiaryNavigation.visible(ORDER, BestiaryNavigationTest::tierOf));
    }

    @Test
    void adjacentNavigationSkipsUnknownEntriesInEitherDirection() {
        assertEquals(Optional.of("observed"), BestiaryNavigation.adjacent(ORDER, "encountered", 1, BestiaryNavigationTest::tierOf));
        assertEquals(Optional.of("encountered"), BestiaryNavigation.adjacent(ORDER, "observed", -1, BestiaryNavigationTest::tierOf));
        assertEquals(Optional.empty(), BestiaryNavigation.adjacent(ORDER, "observed", 1, BestiaryNavigationTest::tierOf));
    }
}