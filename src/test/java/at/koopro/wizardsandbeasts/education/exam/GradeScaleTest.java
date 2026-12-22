package at.koopro.wizardsandbeasts.education.exam;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GradeScaleTest {

    /** T, D, P, A, E, O from the left. */
    private static int step(OWLGrade grade) {
        return grade.value - 1;
    }

    @Test
    void theStepIsAlwaysTheExaminersGrade() {
        for (Qualification level : Qualification.values()) {
            for (OWLSubject subject : OWLSubject.values()) {
                OWLGradeRules.Ladder ladder = OWLGradeRules.ladder(level, subject);
                if (ladder == null) {
                    continue;
                }
                int[] marks = {ladder.a(), ladder.e(), ladder.o()};
                float before = -1f;
                for (int score = 0; score <= ladder.o() + 2; score++) {
                    float at = GradeScale.position(score, marks);
                    OWLGrade grade = OWLGradeRules.grade(score, ladder);
                    assertEquals(step(grade), Math.min(5, (int) at), subject + " " + level + " " + score);
                    assertEquals(grade.passing, at >= GradeScale.PASS, subject + " " + level + " " + score);
                    assertTrue(at >= before, "never falls as the score rises: " + subject);
                    before = at;
                }
            }
        }
    }

    @Test
    void nothingDoneIsEmptyAndTheTopIsFull() {
        int[] marks = {3, 9, 16};
        assertEquals(0f, GradeScale.position(0, marks));
        assertEquals(3f, GradeScale.position(3, marks));
        assertEquals(3.5f, GradeScale.position(6, marks));
        assertEquals(GradeScale.STEPS, GradeScale.position(40, marks));
    }

    @Test
    void theNextMarkIsTheNextRungNotReached() {
        int[] marks = {1, 1, 2};
        assertEquals(1, GradeScale.nextMark(0, marks));
        assertEquals(2, GradeScale.nextMark(1, marks));
        assertEquals(0, GradeScale.nextMark(2, marks));
    }
}
