package at.koopro.wizardsandbeasts.client.gui.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DialScaleTest {

    private static final DialScale TIMES = new DialScale(0.1, 10, 1, false);

    @Test
    void theShippedValueIsTheMiddle() {
        assertEquals(0.5, TIMES.toDial(1), 1e-9);
        assertEquals(1, TIMES.fromDial(0.5), 1e-9);
        assertEquals(1, TIMES.fromDial(0.501), 1e-9, "a hair past the middle is still the middle");
    }

    @Test
    void bothEndsAreReached() {
        assertEquals(0.1, TIMES.fromDial(0));
        assertEquals(10, TIMES.fromDial(1));
        assertEquals(0, TIMES.toDial(0.1), 1e-9);
        assertEquals(1, TIMES.toDial(10), 1e-9);
    }

    @Test
    void itMovesInRoundSteps() {
        for (int i = 0; i <= 200; i++) {
            double v = TIMES.fromDial(i / 200.0);
            assertEquals(v, Math.round(v * 100) / 100.0, 1e-9, "not a round number: " + v);
        }
    }

    @Test
    void itNeverTurnsBack() {
        for (DialScale scale : new DialScale[] {TIMES, new DialScale(1, 5, 1, true), new DialScale(0, 30, 3, true),
                new DialScale(0, 1, 0.035, false), new DialScale(0, 1, 1, false), new DialScale(1, 20, 2, true)}) {
            double last = scale.min();
            for (int i = 0; i <= 500; i++) {
                double v = scale.fromDial(i / 500.0);
                assertTrue(v >= last && v <= scale.max(), scale + " at " + i + ": " + v + " after " + last);
                last = v;
            }
            assertEquals(scale.max(), last, scale.toString());
            assertEquals(scale.shipped(), scale.fromDial(scale.toDial(scale.shipped())), 1e-9, scale.toString());
        }
    }

    @Test
    void wholeNumbersStayWhole() {
        DialScale days = new DialScale(0, 7, 2, true);
        for (int day = 0; day <= 7; day++) {
            assertEquals(day, days.fromDial(days.toDial(day)));
        }
    }
}
