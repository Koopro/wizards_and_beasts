package at.koopro.wizardsandbeasts.education;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** D2: the exam-week calendar. Notice first, then the window, every cycle. */
class ExamWeekTest {

    private static final ExamWeek.Rules WEEK = ExamWeek.Rules.DEFAULT;

    @Test
    void theWindowFollowsTheNotice() {
        assertEquals(7, WEEK.cycleDays());
        for (long day = 0; day < 14; day++) {
            long inWeek = day % 7;
            assertEquals(inWeek >= 2 && inWeek < 5, ExamWeek.isOpen(WEEK, day), "day " + day);
        }
    }

    @Test
    void theNextOpeningIsAlwaysAhead() {
        assertEquals(2, ExamWeek.nextOpening(WEEK, 0));
        assertEquals(9, ExamWeek.nextOpening(WEEK, 2), "on the first open day, the next is a cycle on");
        assertEquals(9, ExamWeek.nextOpening(WEEK, 6));
    }

    @Test
    void aWizardSitsOncePerExamWeek() {
        assertEquals(2, ExamWeek.nextSittingDay(WEEK, -1, 0));
        assertEquals(3, ExamWeek.nextSittingDay(WEEK, -1, 3), "open and never sat: today");
        assertEquals(9, ExamWeek.nextSittingDay(WEEK, 3, 3), "sat today: the next week");
        assertEquals(9, ExamWeek.nextSittingDay(WEEK, 4, 7), "however late it was sat, the next week is open");
        assertEquals(9, ExamWeek.nextSittingDay(WEEK, 4, 9));
        assertEquals(9, ExamWeek.nextSittingDay(WEEK, 1, 1), "an operator's early sitting is this week's");
        // Sleeping moves the day on; a clock set back to before the last sitting must not lock anyone out.
        assertEquals(2, ExamWeek.nextSittingDay(WEEK, 30, 1));
    }

    @Test
    void theOwlFliesOnceFromTheDayBefore() {
        assertFalse(ExamWeek.reminderDue(WEEK, 0, -1));
        assertTrue(ExamWeek.reminderDue(WEEK, 1, -1));
        assertTrue(ExamWeek.reminderDue(WEEK, 4, -1), "a wizard who joins late still hears of it");
        assertFalse(ExamWeek.reminderDue(WEEK, 5, -1), "the examiners have left");
        assertFalse(ExamWeek.reminderDue(WEEK, 3, 1));
        assertTrue(ExamWeek.reminderDue(WEEK, 8, 1));
    }

    @Test
    void aPackThatAsksTooMuchIsTrimmed() {
        ExamWeek.Rules odd = new ExamWeek.Rules(5, 9, 9);
        assertEquals(5, odd.windowDays());
        assertEquals(0, odd.noticeDays());
        assertTrue(ExamWeek.isOpen(ExamWeek.Rules.ALWAYS, 12345));
    }
}
