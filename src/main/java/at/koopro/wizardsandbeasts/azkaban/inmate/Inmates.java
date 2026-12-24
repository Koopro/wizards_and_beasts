package at.koopro.wizardsandbeasts.azkaban.inmate;

import at.koopro.wizardsandbeasts.azkaban.prison.SentenceRules;
import at.koopro.wizardsandbeasts.settlement.street.Shifts;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * Who sits in Azkaban's cells and what is true of them, as rules: worked out from the prison's seed, never kept. Newer
 * prisoners scheme and older ones have gone quiet (Wizards Unite); what any of them says to get out is suspect, and now and
 * then right (Karkaroff, Goblet of Fire ch. 30). These three are this mod's own.
 */
@NullMarked
public final class Inmates {

    public static final String NEW = "azkaban_new_inmate";
    public static final String OLD = "azkaban_old_inmate";
    public static final String MAD = "azkaban_mad_death_eater";
    public static final List<String> EVERYBODY = List.of(NEW, OLD, MAD);

    /** What a new prisoner is said to have done, one of these. */
    public static final int STORIES = 5;
    /** What an old prisoner knows. */
    public enum Truth { HINGE, PASSAGE, GATE, CHEST }

    /** One in this many of the lower cells has somebody in it. */
    private static final int ONE_IN = 3;
    private static final long SHIFTS_A_WEEK = 14L;

    private Inmates() {}

    /**
     * Who is in which cell for good: the new and the old on the lower galleries, turn about, and one Death Eater high up.
     *
     * @param levels the gallery of every cell, by the cell's number
     * @return role by cell
     */
    public static Map<Integer, String> draw(long seed, List<Integer> levels) {
        Random random = Shifts.random(seed, 0L, 50);
        List<Integer> low = new ArrayList<>();
        List<Integer> high = new ArrayList<>();
        for (int cell = 0; cell < levels.size(); cell++) {
            if (SentenceRules.suits(true, levels.get(cell))) {
                high.add(cell);
            } else if (SentenceRules.suits(false, levels.get(cell))) {
                low.add(cell);
            }
        }
        Collections.shuffle(low, random);
        Map<Integer, String> who = new TreeMap<>();
        for (int i = 0; i < Math.ceilDiv(low.size(), ONE_IN); i++) {
            who.put(low.get(i), i % 2 == 0 ? NEW : OLD);
        }
        if (!high.isEmpty()) {
            who.put(high.get(random.nextInt(high.size())), MAD);
        }
        return who;
    }

    public static long week(long shift) {
        return Math.floorDiv(shift, SHIFTS_A_WEEK);
    }

    private static Random dice(long seed, int cell, long week, int use) {
        return Shifts.random(seed ^ cell * 0x632BE59BD9B4E019L, week, use);
    }

    /** Which story the new prisoner in {@code cell} tells this week. */
    public static int story(long seed, int cell, long week) {
        return dice(seed, cell, week, 51).nextInt(STORIES);
    }

    /** Whether it is so. About one in three is innocent. */
    public static boolean innocent(long seed, int cell, long week) {
        return dice(seed, cell, week, 52).nextInt(3) == 0;
    }

    /** What the old prisoner in {@code cell} remembers on {@code day}, out of what there is to know. */
    public static Truth truth(long seed, int cell, long day, List<Truth> known) {
        return known.get(dice(seed, cell, day, 53).nextInt(known.size()));
    }
}
