package at.koopro.wizardsandbeasts.form.state;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * Which body a player is in right now, and whether they are changing. The one truth about a player's form.
 *
 * <p>Replaces {@code PlayerHeritageData} {@code ActiveForm} + {@code TransformState}, the werewolf's pending
 * clock in custom flags, {@code PlayerAbilityData.currentlyTransformed} and {@code TransitionManager}'s volatile
 * map. Condition-own data (moon exposure, Wolfsbane course, Obscurus stability, Animagus ritual) stays with its
 * condition: this record only says what the body is.
 *
 * @param form        the form being entered, worn or left; empty in {@link Phase#HUMAN}
 * @param variant     skin variant of that form
 * @param phase       where in the change the player is
 * @param phaseStart  game time the phase began
 * @param phaseTicks  length of a shifting phase; 0 for the two resting phases
 * @param cause       why the current phase began
 */
@NullMarked
public record FormState(Optional<Identifier> form, String variant, Phase phase, long phaseStart, int phaseTicks,
                        Cause cause) {

    public static final FormState HUMAN = new FormState(Optional.empty(), "", Phase.HUMAN, 0L, 0, Cause.ADMIN);

    public static final Codec<FormState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Identifier.CODEC.optionalFieldOf("form").forGetter(FormState::form),
            Codec.STRING.optionalFieldOf("variant", "").forGetter(FormState::variant),
            Phase.CODEC.optionalFieldOf("phase", Phase.HUMAN).forGetter(FormState::phase),
            Codec.LONG.optionalFieldOf("phase_start", 0L).forGetter(FormState::phaseStart),
            Codec.INT.optionalFieldOf("phase_ticks", 0).forGetter(FormState::phaseTicks),
            Cause.CODEC.optionalFieldOf("cause", Cause.ADMIN).forGetter(FormState::cause)
    ).apply(i, FormState::new));

    public static final StreamCodec<ByteBuf, FormState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(Identifier.STREAM_CODEC), FormState::form,
            ByteBufCodecs.STRING_UTF8, FormState::variant,
            Phase.STREAM_CODEC, FormState::phase,
            ByteBufCodecs.VAR_LONG, FormState::phaseStart,
            ByteBufCodecs.VAR_INT, FormState::phaseTicks,
            Cause.STREAM_CODEC, FormState::cause,
            FormState::new);

    public FormState {
        if (phase == Phase.HUMAN) {
            form = Optional.empty();
            variant = "";
            phaseTicks = 0;
        } else if (form.isEmpty()) {
            throw new IllegalArgumentException("a " + phase + " state needs a form");
        }
        if (!phase.shifting()) {
            phaseTicks = 0;
        } else if (phaseTicks < 1) {
            throw new IllegalArgumentException("a shifting phase needs a length: " + phaseTicks);
        }
    }

    /** Fully in a form, no change running. */
    public static FormState inForm(Identifier form, String variant, long now, Cause cause) {
        return new FormState(Optional.of(form), variant, Phase.IN_FORM, now, 0, cause);
    }

    /** Starting to change into, or out of, {@code form}. */
    public static FormState shifting(Phase phase, Identifier form, String variant, long now, int ticks,
                                     Cause cause) {
        return new FormState(Optional.of(form), variant, phase, now, ticks, cause);
    }

    /** Back in the human body. */
    public static FormState human(long now, Cause cause) {
        return new FormState(Optional.empty(), "", Phase.HUMAN, now, 0, cause);
    }

    /** Whether the body is anything but the plain human one, including mid-change. */
    public boolean transformed() {
        return phase != Phase.HUMAN;
    }

    /** Share of a shifting phase done at {@code now}, clamped to [0, 1]; 1 for a resting phase. */
    public float progress(long now) {
        if (!phase.shifting()) {
            return 1.0f;
        }
        return Math.clamp((now - phaseStart) / (float) phaseTicks, 0.0f, 1.0f);
    }

    /** Whether a shifting phase has run its length at {@code now}. */
    public boolean shiftDone(long now) {
        return phase.shifting() && now - phaseStart >= phaseTicks;
    }

    public enum Phase implements StringRepresentable {
        HUMAN("human", false),
        SHIFTING_IN("shifting_in", true),
        IN_FORM("in_form", false),
        SHIFTING_OUT("shifting_out", true);

        public static final Codec<Phase> CODEC = StringRepresentable.fromEnum(Phase::values);
        public static final StreamCodec<ByteBuf, Phase> STREAM_CODEC =
                ByteBufCodecs.idMapper(i -> values()[i], Phase::ordinal);

        private final String serialized;
        private final boolean shifting;

        Phase(String serialized, boolean shifting) {
            this.serialized = serialized;
            this.shifting = shifting;
        }

        public boolean shifting() {
            return shifting;
        }

        @Override
        public String getSerializedName() {
            return serialized;
        }
    }

    /** Why a change happened. Decides whether it may be refused and whether it plays a shift. */
    public enum Cause implements StringRepresentable {
        /** The player chose it (Animagus, a full Veela calming down). */
        WILL("will"),
        /** The full moon (werewolf). */
        MOON("moon"),
        /** Fury or grave hurt (full Veela). */
        RAGE("rage"),
        /** An emotional break (Obscurus) or its calming. */
        EMOTION("emotion"),
        /** Forced reversal by spell or potion; plays a short shift. */
        SPELL("spell"),
        /** An operator; no shift. */
        ADMIN("admin"),
        /** Death; no shift. */
        DEATH("death"),
        /** The owning module was switched off; no shift. */
        MODULE_OFF("module_off");

        public static final Codec<Cause> CODEC = StringRepresentable.fromEnum(Cause::values);
        public static final StreamCodec<ByteBuf, Cause> STREAM_CODEC =
                ByteBufCodecs.idMapper(i -> values()[i], Cause::ordinal);

        private final String serialized;

        Cause(String serialized) {
            this.serialized = serialized;
        }

        /** Whether a change for this cause is immediate, without a shift. */
        public boolean instant() {
            return this == ADMIN || this == DEATH || this == MODULE_OFF;
        }

        @Override
        public String getSerializedName() {
            return serialized;
        }
    }
}
