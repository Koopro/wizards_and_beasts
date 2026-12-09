package at.koopro.wizardsandbeasts.animagus.ritual;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import org.jspecify.annotations.NullMarked;

import java.util.Locale;
import java.util.Optional;

/**
 * One witch's or wizard's way through the Animagus ritual (CANON_ANIMAGUS.md §1). The player's own record is the
 * truth; the phial block only shows it.
 *
 * @param stage     where they are
 * @param leafDay   the full-moon day the Mandrake leaf went under the tongue
 * @param phial     the ritual phial, once the leaf is in it
 * @param sealedDay the full-moon day the leaf went into the phial
 * @param hair      their own hair is in
 * @param dew       the silver teaspoon of dew is in
 * @param chrysalis the Death's-head Hawk-moth chrysalis is in
 * @param tainted   the phial was disturbed after sealing; it brews murky at the storm instead of red
 * @param recitals  sunrise and sundown recitals since the phial was full
 * @param lastWindow the recital window last counted, so one window counts once
 * @param dewSpot   where they are waiting for dew (any stage)
 * @param dewSince  when that wait began
 * @param restarts  how many times the rite went back to nothing
 */
@NullMarked
public record AnimagusRitual(Stage stage, long leafDay, Optional<GlobalPos> phial, long sealedDay,
                             boolean hair, boolean dew, boolean chrysalis, boolean tainted,
                             int recitals, long lastWindow,
                             Optional<GlobalPos> dewSpot, long dewSince, int restarts) {

    public enum Stage {
        /** Not attempting it. */
        NONE,
        /** The leaf is in the mouth. */
        LEAF,
        /** The leaf is in the phial; hair, dew and chrysalis still to add. */
        BREWING,
        /** The phial is full and stored in the dark; recitals until the storm. */
        STORED,
        /** The storm came: a mouthful waits in the phial, blood-red or (if {@link #tainted}) murky. */
        BREWED,
        /** The mouthful is out of the phial and in the drinker's hands. */
        DRAUGHT;

        public static final Codec<Stage> CODEC = Codec.STRING.xmap(
                s -> valueOf(s.toUpperCase(Locale.ROOT)), s -> s.name().toLowerCase(Locale.ROOT));
    }

    public static final AnimagusRitual NONE = new AnimagusRitual(Stage.NONE, 0L, Optional.empty(), 0L,
            false, false, false, false, 0, -1L, Optional.empty(), 0L, 0);

    public static final Codec<AnimagusRitual> CODEC = RecordCodecBuilder.create(i -> i.group(
            Stage.CODEC.optionalFieldOf("stage", Stage.NONE).forGetter(AnimagusRitual::stage),
            Codec.LONG.optionalFieldOf("leaf_day", 0L).forGetter(AnimagusRitual::leafDay),
            GlobalPos.CODEC.optionalFieldOf("phial").forGetter(AnimagusRitual::phial),
            Codec.LONG.optionalFieldOf("sealed_day", 0L).forGetter(AnimagusRitual::sealedDay),
            Codec.BOOL.optionalFieldOf("hair", false).forGetter(AnimagusRitual::hair),
            Codec.BOOL.optionalFieldOf("dew", false).forGetter(AnimagusRitual::dew),
            Codec.BOOL.optionalFieldOf("chrysalis", false).forGetter(AnimagusRitual::chrysalis),
            Codec.BOOL.optionalFieldOf("tainted", false).forGetter(AnimagusRitual::tainted),
            Codec.INT.optionalFieldOf("recitals", 0).forGetter(AnimagusRitual::recitals),
            Codec.LONG.optionalFieldOf("last_window", -1L).forGetter(AnimagusRitual::lastWindow),
            GlobalPos.CODEC.optionalFieldOf("dew_spot").forGetter(AnimagusRitual::dewSpot),
            Codec.LONG.optionalFieldOf("dew_since", 0L).forGetter(AnimagusRitual::dewSince),
            Codec.INT.optionalFieldOf("restarts", 0).forGetter(AnimagusRitual::restarts)
    ).apply(i, AnimagusRitual::new));

    /** The leaf goes under the tongue tonight. Keeps the dew wait and the restart count. */
    public AnimagusRitual withLeaf(long day) {
        return new AnimagusRitual(Stage.LEAF, day, Optional.empty(), 0L, false, false, false, false, 0, -1L,
                dewSpot, dewSince, restarts);
    }

    public AnimagusRitual sealed(GlobalPos at, long day) {
        return new AnimagusRitual(Stage.BREWING, leafDay, Optional.of(at), day, false, false, false, false, 0, -1L,
                dewSpot, dewSince, restarts);
    }

    public AnimagusRitual withHair() {
        return fill(true, dew, chrysalis);
    }

    public AnimagusRitual withDew() {
        return fill(hair, true, chrysalis);
    }

    public AnimagusRitual withChrysalis() {
        return fill(hair, dew, true);
    }

    private AnimagusRitual fill(boolean h, boolean d, boolean c) {
        Stage next = h && d && c ? Stage.STORED : Stage.BREWING;
        return new AnimagusRitual(next, leafDay, phial, sealedDay, h, d, c, tainted, recitals, lastWindow,
                dewSpot, dewSince, restarts);
    }

    public boolean full() {
        return hair && dew && chrysalis;
    }

    public AnimagusRitual taint() {
        return new AnimagusRitual(stage, leafDay, phial, sealedDay, hair, dew, chrysalis, true, recitals, lastWindow,
                dewSpot, dewSince, restarts);
    }

    public AnimagusRitual recited(long window) {
        return new AnimagusRitual(stage, leafDay, phial, sealedDay, hair, dew, chrysalis, tainted, recitals + 1,
                window, dewSpot, dewSince, restarts);
    }

    public AnimagusRitual at(Stage next) {
        return new AnimagusRitual(next, leafDay, phial, sealedDay, hair, dew, chrysalis, tainted, recitals,
                lastWindow, dewSpot, dewSince, restarts);
    }

    /** Taken out of the phial: the phial is free again, the mouthful keeps its colour. */
    public AnimagusRitual poured() {
        return new AnimagusRitual(Stage.DRAUGHT, leafDay, Optional.empty(), sealedDay, hair, dew, chrysalis, tainted,
                recitals, lastWindow, dewSpot, dewSince, restarts);
    }

    /** Back to nothing; the dew wait is a separate errand and survives. */
    public AnimagusRitual restart() {
        return new AnimagusRitual(Stage.NONE, 0L, Optional.empty(), 0L, false, false, false, false, 0, -1L,
                dewSpot, dewSince, restarts + 1);
    }

    /** Done: the draught was drunk. Not a failure, so the restart count stays. */
    public AnimagusRitual finished() {
        return new AnimagusRitual(Stage.NONE, 0L, Optional.empty(), 0L, false, false, false, false, 0, -1L,
                dewSpot, dewSince, restarts);
    }

    public AnimagusRitual withDewSpot(Optional<GlobalPos> spot, long since) {
        return new AnimagusRitual(stage, leafDay, phial, sealedDay, hair, dew, chrysalis, tainted, recitals,
                lastWindow, spot, since, restarts);
    }
}
