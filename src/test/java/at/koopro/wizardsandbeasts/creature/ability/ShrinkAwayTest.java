package at.koopro.wizardsandbeasts.creature.ability;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShrinkAwayTest {

    @Test
    void itShrinksInAMomentAndTakesItsTimeGrowing() {
        float size = 1.0f;
        int down = 0;
        while (size > 0.2f) {
            size = ShrinkAway.step(size, true, 0.2f);
            down++;
        }
        assertEquals(0.2f, size, 1.0e-6f, "never smaller than its smallest");
        int up = 0;
        while (size < 1.0f) {
            size = ShrinkAway.step(size, false, 0.2f);
            up++;
        }
        assertEquals(1.0f, size, 1.0e-6f, "and never larger than itself");
        assertTrue(up > down * 5, "gone in a moment (" + down + " steps), back slowly (" + up + ")");
    }
}
