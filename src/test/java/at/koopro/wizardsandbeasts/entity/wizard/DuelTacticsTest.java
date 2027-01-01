package at.koopro.wizardsandbeasts.entity.wizard;

import at.koopro.wizardsandbeasts.entity.wizard.DuelTactics.Opponent;
import at.koopro.wizardsandbeasts.entity.wizard.DuelTactics.Traits;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a duellist makes of a shield, a raised wand and somebody who has only just got up. */
class DuelTacticsTest {

    private static final Traits STUNNER = new Traits(0, false, true, false, false, false);
    private static final Traits DISARMING = new Traits(1, false, false, true, false, false);
    private static final Traits BLASTING = new Traits(7, false, false, false, false, false);
    private static final Traits SHOVE = new Traits(2, false, false, false, false, true);
    private static final Traits DARK = new Traits(0, true, false, false, false, false);

    private static final Opponent READY = new Opponent(false, false, false, 0, 1.0f, 12.0);

    @Test
    void anOrdinaryMomentLeavesTheKindsOwnWeights() {
        for (Traits spell : new Traits[] {STUNNER, DISARMING, BLASTING, SHOVE, DARK}) {
            assertEquals(1.0f, DuelTactics.worth(spell, READY));
        }
    }

    @Test
    void aShieldIsBeatenByForceAndNotByAHex() {
        Opponent shielded = new Opponent(true, false, false, 0, 1.0f, 12.0);
        assertTrue(DuelTactics.worth(BLASTING, shielded) > 1.0f);
        assertTrue(DuelTactics.worth(STUNNER, shielded) < 0.5f);
        assertTrue(DuelTactics.holdsBack(1.0f, shielded));
        assertFalse(DuelTactics.holdsBack(7.0f, shielded));
        assertFalse(DuelTactics.holdsBack(1.0f, READY));
    }

    @Test
    void aRaisedWandIsStruckDownAndACrowdingOneThrownBack() {
        assertTrue(DuelTactics.worth(DISARMING, new Opponent(false, true, false, 0, 1.0f, 12.0)) > 1.0f);
        assertTrue(DuelTactics.worth(SHOVE, new Opponent(false, false, false, 0, 1.0f, 3.0)) > 1.0f);
    }

    @Test
    void whoHasJustGotUpIsNotStunnedFirst() {
        assertTrue(DuelTactics.worth(STUNNER, new Opponent(false, false, false, 1, 1.0f, 12.0)) <= 0.5f);
    }

    @Test
    void theHeavierTheSpellTheLongerItIsSeenComing() {
        assertTrue(DuelTactics.windup(DISARMING) < DuelTactics.windup(STUNNER));
        assertTrue(DuelTactics.windup(STUNNER) < DuelTactics.windup(BLASTING));
        assertEquals(DuelTactics.windup(BLASTING), DuelTactics.windup(DARK));
    }
}
