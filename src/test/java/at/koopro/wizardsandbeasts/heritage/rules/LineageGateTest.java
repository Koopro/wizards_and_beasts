package at.koopro.wizardsandbeasts.heritage.rules;

import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Heritage remake P4a: Veela and Giant open at the gate, but only their wand-using lineages. */
class LineageGateTest {

    @Test
    void partVeelaAndHalfGiantArePickable() {
        HeritageRules.publishLocal(Map.of());
        assertTrue(HeritageRules.selectable(Heritage.VEELA));
        assertTrue(HeritageRules.selectable(Heritage.GIANT));
        assertTrue(HeritageRules.selectableVariant(HeritageVariant.VEELA_HALF));
        assertTrue(HeritageRules.selectableVariant(HeritageVariant.VEELA_QUARTER));
        assertTrue(HeritageRules.selectableVariant(HeritageVariant.GIANT_HALF));
    }

    @Test
    void wandlessLineagesStayWithTheAdmins() {
        HeritageRules.publishLocal(Map.of());
        for (HeritageVariant gated : HeritageRules.GATED) {
            assertFalse(HeritageRules.selectableVariant(gated), gated + " should not be pickable");
            assertTrue(gated.hasTag("no_wand"), gated + " is gated for having no wand, but has one");
        }
    }

    @Test
    void stillClosedPeoplesStayClosed() {
        HeritageRules.publishLocal(Map.of());
        assertFalse(HeritageRules.selectable(Heritage.GOBLIN));
        assertFalse(HeritageRules.selectable(Heritage.HOUSE_ELF));
        assertFalse(HeritageRules.selectable(Heritage.CENTAUR));
    }
}
