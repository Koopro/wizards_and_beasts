package at.koopro.wizardsandbeasts.form.def;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;
import java.util.function.Function;

/**
 * How the change into and out of a form plays.
 *
 * <p>A shift is a crossfade between two bodies: the human model plays {@code humanClip} through the pose layer,
 * and at {@link #CROSSFADE} of the way through the form rig takes over playing {@code formClip}. Leaving runs the
 * other way round. A forced change (death, admin, module switched off) skips the shift entirely.
 *
 * @param in     entering the form
 * @param out    leaving it
 * @param screen screen effect the owner sees while shifting, if any
 */
@NullMarked
public record FormShift(Leg in, Leg out, Optional<String> screen) {

    /** Share of the shift after which the form rig is drawn instead of the human model. */
    public static final float CROSSFADE = 0.6f;

    public static final Codec<FormShift> CODEC = RecordCodecBuilder.create(i -> i.group(
            Leg.CODEC.fieldOf("in").forGetter(FormShift::in),
            Leg.CODEC.fieldOf("out").forGetter(FormShift::out),
            Codec.STRING.optionalFieldOf("screen").forGetter(FormShift::screen)
    ).apply(i, FormShift::new));

    /**
     * One direction of the shift.
     *
     * @param humanClip pose-layer clip the human model plays (doubling over, rising)
     * @param formClip  rig clip the form plays (emerging, collapsing)
     * @param seconds   how long the whole leg takes
     * @param freeze    whether the player is held still while it plays
     * @param sound     played once at the start
     */
    public record Leg(Optional<String> humanClip, Optional<String> formClip, float seconds, boolean freeze,
                      Optional<Identifier> sound) {

        private static final Codec<Leg> RAW = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.optionalFieldOf("human_clip").forGetter(Leg::humanClip),
                Codec.STRING.optionalFieldOf("form_clip").forGetter(Leg::formClip),
                Codec.FLOAT.fieldOf("seconds").forGetter(Leg::seconds),
                Codec.BOOL.optionalFieldOf("freeze", false).forGetter(Leg::freeze),
                Identifier.CODEC.optionalFieldOf("sound").forGetter(Leg::sound)
        ).apply(i, Leg::new));

        public static final Codec<Leg> CODEC = RAW.comapFlatMap(Leg::validate, Function.identity());

        private static DataResult<Leg> validate(Leg leg) {
            if (leg.seconds <= 0 || leg.seconds > 30) {
                return DataResult.error(() -> "a shift leg must last between 0 and 30 seconds: " + leg.seconds);
            }
            return DataResult.success(leg);
        }

        /** Length in ticks, at least one. */
        public int ticks() {
            return Math.max(1, Math.round(seconds * 20));
        }
    }
}
