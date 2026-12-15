package at.koopro.wizardsandbeasts.spell.lib;

import at.koopro.wizardsandbeasts.spell.proficiency.ProficiencyScaler;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ElementalReactionsTest {
    @Test
    void soakWindowUsesTheSameDurationCurveAsOtherSpells() {
        assertEquals(90, ElementalReactions.soakTicks(ProficiencyScaler.computeProfile(0).durationMult()));
        assertEquals(120, ElementalReactions.soakTicks(1));
        assertEquals(168, ElementalReactions.soakTicks(ProficiencyScaler.computeProfile(1).durationMult()));
    }
}
