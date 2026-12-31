package at.koopro.wizardsandbeasts.azkaban.prison;

import at.koopro.wizardsandbeasts.ministry.law.MagicalOffence;
import org.jspecify.annotations.NullMarked;

/**
 * How long a sentence is, what shortens it and what a Dementor notices. Pure rules; {@link AzkabanSentences} applies
 * them.
 *
 * <p>Canon knows life for an Unforgivable and months for less (Marvolo Gaunt had six, his son three years). A game
 * cannot lock anybody up for life, so by default the worst costs one Minecraft day of time spent playing, and work halves it.
 */
@NullMarked
public final class SentenceRules {

    public static final int TICKS_PER_MINUTE = 1200;
    /** What a sentence short of an Unforgivable takes of the full term. */
    static final int LESSER_PERCENT = 60;
    /** Each earlier conviction of the same offence adds a quarter; twice the term is the most. */
    static final int PRIOR_PERCENT = 25;
    static final int LONGEST_PERCENT = 200;

    /** Levels of the tower: Unforgivables are held from here up, where the Dementors gather. */
    static final int HIGH_LEVEL = 6;
    /** Everybody else is held no higher than this. */
    static final int LOW_LEVEL = 4;

    /** Strokes to finish a chore, what it takes off the sentence, and the rest before the next one. */
    public static final int CHORE_STROKES = 8;
    public static final int CHORE_WORTH = 900;
    public static final int CHORE_REST = 800;

    /** Strokes until the door's hinge pin is out. */
    public static final int DOOR_STROKES = 75;
    /** A Dementor this close to the door hears the scraping. */
    public static final double HEARING = 8.0;
    /** Being heard loses half the work and costs this much time. */
    public static final int HEARD_PENALTY = 600;
    /** Fastest pace of either work, in ticks per stroke. */
    public static final int STROKE_TICKS = 8;
    /** Ticks after the warning that a Dementor is near in which scraping on is not heard yet. */
    public static final int WARNING_GRACE = 25;
    /** Ticks after which a warning is stale and the next stroke warns anew. */
    public static final int WARNING_LASTS = 200;

    /** Brought back by a Dementor before getting out. */
    public static final int CAUGHT_PENALTY = 3 * TICKS_PER_MINUTE;
    /** Brought back by Aurors after getting out. */
    public static final int BREAKOUT_PENALTY = 6 * TICKS_PER_MINUTE;
    /** How long the gate stays sealed after an alarm. */
    public static final int ALARM_TICKS = 5 * TICKS_PER_MINUTE;

    /** How near a Dementor feels somebody on the run: walking, creeping, and as an animal. */
    static final double FELT_WALKING = 14.0;
    static final double FELT_CREEPING = 5.0;
    static final double FELT_ANIMAL = 3.0;

    /** How far the warden sees somebody walking, and somebody creeping, in the light of the hall. */
    static final double WARDEN_SEES_WALKING = 14.0;
    static final double WARDEN_SEES_CREEPING = 7.0;
    /** Steps this near he hears without looking. */
    static final double WARDEN_HEARS = 4.0;
    /** Ticks from his call to his Stunner: the time to get out of sight. */
    public static final int WARDEN_GRACE = 40;
    /** What his Stunner takes out of a Shield Charm. */
    static final float WARDEN_STUNNER = 6.0f;
    /** His watch at the desk, and how long he looks out of the gate, in ticks; the way between is not counted. */
    static final int WARDEN_AT_DESK = 25 * 20;
    static final int WARDEN_AT_GATE = 60 * 20;

    private SentenceRules() {}

    /**
     * Whether the warden sees a prisoner with nothing between them.
     *
     * @param ahead cosine of the angle between where he looks and where they are
     */
    static boolean wardenSees(double distance, boolean creeping, boolean invisible, double ahead) {
        return !invisible && ahead >= 0.25 && distance <= (creeping ? WARDEN_SEES_CREEPING : WARDEN_SEES_WALKING);
    }

    /**
     * The term for an offence in ticks of time played, or 0 when the server has switched sentences off.
     *
     * @param minutes the full term, from the config
     * @param priors  earlier convictions of the same offence
     */
    public static int term(MagicalOffence offence, int priors, int minutes) {
        if (minutes <= 0) {
            return 0;
        }
        int percent = Math.min(LONGEST_PERCENT, 100 + PRIOR_PERCENT * Math.max(0, priors));
        if (!unforgivable(offence)) {
            percent = percent * LESSER_PERCENT / 100;
        }
        return Math.max(TICKS_PER_MINUTE, (int) ((long) minutes * TICKS_PER_MINUTE * percent / 100L));
    }

    static boolean unforgivable(MagicalOffence offence) {
        return offence == MagicalOffence.AVADA_KEDAVRA || offence == MagicalOffence.CRUCIO
                || offence == MagicalOffence.IMPERIO;
    }

    /** Whether a cell on this level suits the prisoner: the worst high up, the rest low down. */
    public static boolean suits(boolean worst, int level) {
        return worst ? level >= HIGH_LEVEL : level <= LOW_LEVEL;
    }

    /** From how far a Dementor feels a prisoner on the run. Dementors do not see; an animal's mind is dim to them. */
    public static double feltFrom(boolean animal, boolean creeping) {
        return animal ? FELT_ANIMAL : creeping ? FELT_CREEPING : FELT_WALKING;
    }

    /** {@code m:ss}, rounded up to the second. */
    public static String clock(int ticks) {
        int seconds = Math.max(0, (ticks + 19) / 20);
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }
}
