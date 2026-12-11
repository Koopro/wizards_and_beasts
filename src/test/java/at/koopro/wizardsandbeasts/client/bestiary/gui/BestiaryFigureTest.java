package at.koopro.wizardsandbeasts.client.bestiary.gui;

import at.koopro.wizardsandbeasts.bestiary.DiscoveryTier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A creature stays an inked shape until the reader has watched it; colour comes with the Observed tier. */
class BestiaryFigureTest {

    @Test
    void creatureIsInkedUntilObserved() {
        assertTrue(BestiaryFigure.silhouette(DiscoveryTier.UNKNOWN));
        assertTrue(BestiaryFigure.silhouette(DiscoveryTier.ENCOUNTERED));
        assertFalse(BestiaryFigure.silhouette(DiscoveryTier.OBSERVED));
        assertFalse(BestiaryFigure.silhouette(DiscoveryTier.STUDIED));
        assertFalse(BestiaryFigure.silhouette(DiscoveryTier.KNOWN));
    }
}
