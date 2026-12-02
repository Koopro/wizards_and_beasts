package at.koopro.wizardsandbeasts.heritage.werewolf;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wolfsbane as a course (PA18): a dose on each of the days before, as well as the night. */
class WolfsbaneCourseTest {

    @Test
    void theNightAloneIsNotACourse() {
        assertFalse(WolfsbaneCourse.kept(List.of(10L), 10L, 2));
    }

    @Test
    void eachOfTheDaysBeforeIsACourse() {
        assertTrue(WolfsbaneCourse.kept(List.of(8L, 9L, 10L), 10L, 2));
    }

    @Test
    void aMissedDayBreaksIt() {
        assertFalse(WolfsbaneCourse.kept(List.of(7L, 8L, 10L), 10L, 2));
        assertEquals(1, WolfsbaneCourse.taken(List.of(7L, 8L, 10L), 10L, 2));
    }

    @Test
    void noCourseNeededWhenSwitchedOff() {
        assertTrue(WolfsbaneCourse.kept(List.of(), 10L, 0));
    }

    @Test
    void theRecordKeepsEightDaysInOrder() {
        WolfsbaneCourse c = WolfsbaneCourse.EMPTY;
        for (long d = 12; d >= 1; d--) c = c.with(d);
        c = c.with(12L);
        assertEquals(List.of(5L, 6L, 7L, 8L, 9L, 10L, 11L, 12L), c.days());
    }
}
