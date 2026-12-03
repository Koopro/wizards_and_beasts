package at.koopro.wizardsandbeasts.animagus.ritual;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

/**
 * How practised an Animagus is (CANON_ANIMAGUS.md §1.2 step 9, §1.3): "a beginner may not change back immediately";
 * with practice the change comes at will. A panicked first change lets the animal mind take hold.
 *
 * @param changes       changes into the animal so far
 * @param lockUntil     game time before which they cannot will themselves back
 * @param animalMind    the current lock is the animal mind's (panic), not a beginner's
 * @param coat          the animal's coat variant, fixed at the first change from the person (hair colour, markings);
 *                      empty for an Animagus made before it was recorded
 * @param mishap        the brew went wrong and they were drunk anyway: half-human, half-animal for good (P5e)
 */
@NullMarked
public record AnimagusMastery(int changes, long lockUntil, boolean animalMind, String coat, boolean mishap) {

    public static final AnimagusMastery NONE = new AnimagusMastery(0, 0L, false, "", false);

    /** Changes after which the way back is at will. */
    public static final int PRACTISED = 5;
    /** Lock per missing practice: five changes, 25, 20, 15, 10, 5 seconds. */
    public static final int LOCK_TICKS_PER_STEP = 100;

    public static final Codec<AnimagusMastery> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("changes", 0).forGetter(AnimagusMastery::changes),
            Codec.LONG.optionalFieldOf("lock_until", 0L).forGetter(AnimagusMastery::lockUntil),
            Codec.BOOL.optionalFieldOf("animal_mind", false).forGetter(AnimagusMastery::animalMind),
            Codec.STRING.optionalFieldOf("coat", "").forGetter(AnimagusMastery::coat),
            Codec.BOOL.optionalFieldOf("mishap", false).forGetter(AnimagusMastery::mishap)
    ).apply(i, AnimagusMastery::new));

    /** How long a beginner is held in the animal after their {@code done}-th change (0-based). */
    public static int beginnerLockTicks(int done) {
        return Math.max(0, PRACTISED - done) * LOCK_TICKS_PER_STEP;
    }

    /** Ticks from {@code dayTime} to the next sunrise (time of day 0). */
    public static long ticksUntilDawn(long dayTime) {
        long tod = Math.floorMod(dayTime, 24000L);
        return tod == 0 ? 24000L : 24000L - tod;
    }

    /** One more change, held for the beginner's time (keeping a longer animal-mind hold). */
    public AnimagusMastery changed(long gameTime) {
        long beginner = gameTime + beginnerLockTicks(changes);
        boolean keepMind = animalMind && lockUntil > beginner;
        return new AnimagusMastery(changes + 1, keepMind ? lockUntil : beginner, keepMind, coat, mishap);
    }

    public AnimagusMastery seized(long until) {
        return new AnimagusMastery(changes, until, true, coat, mishap);
    }

    public AnimagusMastery withCoat(String variant) {
        return new AnimagusMastery(changes, lockUntil, animalMind, variant, mishap);
    }

    public AnimagusMastery withMishap(boolean value) {
        return new AnimagusMastery(changes, lockUntil, animalMind, coat, value);
    }

    public boolean locked(long gameTime) {
        return gameTime < lockUntil;
    }
}
