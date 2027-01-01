package at.koopro.wizardsandbeasts.spell.control;

import org.jspecify.annotations.NullMarked;

/**
 * How long the next stun, bind or hex holds a wizard who has only just come out of the last one, as pure rules.
 *
 * <p>ORIGINAL DESIGN, for fairness. Canon gives no number: a Stunner fells once and wears off by itself. In the game
 * three Snatchers kept a wizard on the ground for seventy per cent of a fight, and a wizard with one spell did the
 * same to any of them. So the first spell holds for its full time, the next one inside {@link #FORGET_TICKS} for half,
 * and every later one for a quarter. A pause forgets all of it.
 */
@NullMarked
public final class ControlFatigueRules {

    /** This long after the last one has worn off, the next holds for its full time again: twelve seconds. */
    public static final long FORGET_TICKS = 240L;
    private static final float SHORTEST = 0.25f;
    /** Never so short that the spell seems not to have landed. */
    private static final int LEAST_TICKS = 10;

    private ControlFatigueRules() {}

    /** Spells of one sort that held somebody lately, and the tick from which they are forgotten. */
    public record Track(int spells, long forgottenAt) {
        public static final Track NONE = new Track(0, 0L);

        public int recent(long now) {
            return now >= forgottenAt ? 0 : spells;
        }

        /** After one more, which holds for {@code ticks} from {@code now}. */
        public Track after(long now, int ticks) {
            return new Track(recent(now) + 1, now + ticks + FORGET_TICKS);
        }
    }

    /**
     * What one wizard has been through.
     *
     * @param falls stuns and binds: nothing can be done while they last
     * @param hexes hexes that slow or silence
     */
    public record Fatigue(Track falls, Track hexes) {
        public static final Fatigue NONE = new Fatigue(Track.NONE, Track.NONE);
    }

    /** Ticks a spell of {@code ticks} holds somebody held by {@code recent} others lately. Endless stays endless. */
    public static int held(int ticks, int recent) {
        if (ticks < 0 || recent <= 0) {
            return ticks;
        }
        float share = Math.max(SHORTEST, (float) Math.pow(0.5, recent));
        return Math.min(ticks, Math.max(LEAST_TICKS, Math.round(ticks * share)));
    }
}
