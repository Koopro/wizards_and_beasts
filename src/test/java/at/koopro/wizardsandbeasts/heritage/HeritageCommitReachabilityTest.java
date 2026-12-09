package at.koopro.wizardsandbeasts.heritage;

import at.koopro.wizardsandbeasts.heritage.body.PeopleBody;

import at.koopro.wizardsandbeasts.stats.PowerBandTable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the lookups {@code HeritageAPI.commit} makes on the way through: the Power band, and the everyday body
 * ({@link PeopleBody}, which replaced the form bridge, the form registry and the size profiles in the heritage remake
 * P7). A body that resolved to nothing would leave a Giant human-sized with no error anywhere.
 */
class HeritageCommitReachabilityTest {

    @Test
    void everyHeritageAndLineageHasABody() {
        for (Heritage heritage : Heritage.values()) {
            for (HeritageVariant variant : heritage.getSubtypes()) {
                PeopleBody body = PeopleBody.of(heritage, variant);
                assertTrue(body.height() > 0.3f && body.height() < 8f,
                        heritage.getId() + "/" + variant.getId() + " has an impossible height " + body.height());
                assertFalse(body.bodyId().isEmpty(), heritage.getId() + "/" + variant.getId() + " has no body id");
            }
        }
    }

    @Test
    void theHalfGiantStandsAtHagridsFilmHeightAndTheFullGiantAbove() {
        assertEquals(2.6f, PeopleBody.of(Heritage.GIANT, HeritageVariant.GIANT_HALF).height(), 0.01f);
        assertTrue(PeopleBody.of(Heritage.GIANT, HeritageVariant.GIANT_FULL).height() > 2.6f);
        assertEquals(PeopleBody.HUMAN, PeopleBody.of(Heritage.WIZARDKIND, null));
    }

    /**
     * A commit rolls into {@code [bandMin, bandMax]} and the character sheet draws the cap tick at
     * {@code bandMax}; a band whose ends crossed would make {@code nextIntBetweenInclusive} throw at the
     * one moment a new player cannot retry.
     */
    @Test
    void everyLineageHasAUsablePowerBand() {
        for (Heritage heritage : Heritage.values()) {
            for (HeritageVariant variant : heritage.getSubtypes()) {
                int min = PowerBandTable.getBandMin(variant);
                int max = PowerBandTable.getBandMax(variant);
                assertTrue(min <= max, variant.getId() + " has an inverted Power band " + min + "–" + max);
                assertTrue(min >= 0 && max <= 100,
                        variant.getId() + " Power band " + min + "–" + max + " leaves the 0–100 stat range");
                assertTrue(PowerBandTable.getGrowthCap(variant) >= 0,
                        variant.getId() + " has a negative growth cap");
            }
        }
    }
}
