package at.koopro.wizardsandbeasts.education.exam;

import org.jspecify.annotations.NullMarked;

/**
 * Where a coursework score stands on the whole run of grades, Troll to Outstanding, as one number.
 *
 * <p>Each grade is one step: 0 is nothing done, {@link #PASS} is exactly an Acceptable, {@link #STEPS} an
 * Outstanding. The whole part is the grade {@link OWLGradeRules#grade} gives for the same score, the rest how far it
 * is to the next one, so a drawn scale can never show a pass the examiner would not mark.
 */
@NullMarked
public final class GradeScale {

    public static final int STEPS = 6;
    /** Where Acceptable begins. */
    public static final int PASS = 3;

    private GradeScale() {}

    /** @param ladder the scores that earn A, E and O */
    public static float position(int score, int[] ladder) {
        int a = ladder[0];
        int e = ladder[1];
        int o = ladder[2];
        if (score <= 0) return 0f;
        if (score >= o) return STEPS;
        if (score >= e) return PASS + 1 + part(score, e, o);
        if (score >= a) return PASS + part(score, a, e);
        // Below A the ladder has one mark of its own: Poor begins at a third of A.
        float third = a / 3f;
        return score < third ? 1f + score / third : 2f + (score - third) / (a - third);
    }

    private static float part(int score, int from, int to) {
        return to <= from ? 0f : (score - from) / (float) (to - from);
    }

    /** The score the next grade that has a mark of its own asks for, or 0 at the top. */
    public static int nextMark(int score, int[] ladder) {
        for (int mark : ladder) {
            if (score < mark) return mark;
        }
        return 0;
    }
}
