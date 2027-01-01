package at.koopro.wizardsandbeasts.spell.control;

import at.koopro.wizardsandbeasts.spell.control.ControlFatigueRules.Track;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The first stun holds for its whole time, the ones right after it for less, and a pause forgets them. */
class ControlFatigueRulesTest {

    @Test
    void everyNextOneHoldsForLess() {
        assertEquals(100, ControlFatigueRules.held(100, 0));
        assertEquals(50, ControlFatigueRules.held(100, 1));
        assertEquals(25, ControlFatigueRules.held(100, 2));
        assertEquals(25, ControlFatigueRules.held(100, 9));
    }

    @Test
    void aShortOneIsStillFeltAndNeverGrows() {
        assertEquals(10, ControlFatigueRules.held(20, 5));
        assertEquals(6, ControlFatigueRules.held(6, 5));
    }

    @Test
    void endlessStaysEndless() {
        assertEquals(-1, ControlFatigueRules.held(-1, 3));
    }

    @Test
    void aPauseForgetsAllOfThem() {
        Track track = Track.NONE.after(1000, 100).after(1150, 50);
        long over = 1150 + 50 + ControlFatigueRules.FORGET_TICKS;
        assertEquals(2, track.recent(over - 1));
        assertEquals(0, track.recent(over));
        assertEquals(1, track.after(over, 100).recent(over));
    }

    /** Somebody stunned again the moment they get up, for as long as it goes on, is on their feet most of the time. */
    @Test
    void nobodyIsHeldForGood() {
        Track track = Track.NONE;
        long now = 0;
        long down = 0;
        for (int i = 0; i < 20; i++) {
            int held = ControlFatigueRules.held(100, track.recent(now));
            track = track.after(now, held);
            down += held;
            now += held + 40; // the cooldown of Stupefy
        }
        assertEquals(0.41, (double) down / now, 0.03);
    }
}
