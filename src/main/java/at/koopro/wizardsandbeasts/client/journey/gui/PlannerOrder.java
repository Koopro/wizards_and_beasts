package at.koopro.wizardsandbeasts.client.journey.gui;

import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * How the Homework Planner orders its one list, and which rhyme it nags with. Pure, so it is tested without a game.
 */
@NullMarked
public final class PlannerOrder {

    /** A task with no date to keep. */
    public static final int NO_DATE = Integer.MAX_VALUE;

    /** What sort of task a line is; the order here is the order of the list where dates do not decide. */
    public enum Rank {
        /** The next step of the path: what a new wizard should do before anything else. */
        PATH,
        /** Something taken on, with or without a date. */
        HELD,
        /** Something a keeper said would be worth doing; nobody waits for it. */
        LEAD,
        /** Offered, not taken up. */
        OFFER
    }

    /** One rhyme per mood of the planner and how many of each are written ({@code journal.rhyme.<mood>.<n>}). */
    public enum Mood {
        /** Something is due today. */
        URGENT(3),
        /** There is work, none of it today. */
        NAGGING(5),
        /** Nothing is left to do. */
        CONTENT(2);

        private final int rhymes;

        Mood(int rhymes) {
            this.rhymes = rhymes;
        }

        public int rhymes() {
            return rhymes;
        }
    }

    private PlannerOrder() {
    }

    /** Sort key: the path first, then what is ready to hand in, then by date, undated after dated, offers last. */
    public static long key(Rank rank, boolean ready, int days) {
        long date = rank == Rank.OFFER ? NO_DATE : ready ? -1 : days;
        return ((long) rank.ordinal() << 33) + date + 1;
    }

    /** The planner's mood for a list with these dates. */
    public static Mood mood(List<Integer> days) {
        if (days.isEmpty()) {
            return Mood.CONTENT;
        }
        return days.stream().anyMatch(d -> d <= 0) ? Mood.URGENT : Mood.NAGGING;
    }

    /** Which of the mood's rhymes (from 1) it says on {@code day}: the same one all day. */
    public static int rhyme(Mood mood, long day) {
        return 1 + (int) Math.floorMod(day, (long) mood.rhymes());
    }
}
