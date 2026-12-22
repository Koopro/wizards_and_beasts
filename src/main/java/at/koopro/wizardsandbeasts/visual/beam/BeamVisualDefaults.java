package at.koopro.wizardsandbeasts.visual.beam;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The authored look of every beam spell — the "default" that a reset returns to and no administrator can overwrite,
 * because it lives in code, not in world data.
 *
 * <p>Two kinds of beam share the table. The held channels ({@link #CHANNELS}: Crucio, Avada Kedavra, Aguamenti,
 * Wingardium Leviosa) draw for as long as the wand holds them. The flashes ({@link #FLASHES}: Accio, Expecto Patronum)
 * draw for a moment when the spell is cast, from the client's own cue; nothing about them is gameplay.
 *
 * <p>The look since 2026-12-22 follows the owner's ask for beams "like the Palladium mod": a thick rod in a stack of
 * up to six whole-pixel glow shells, a breathing pulse, a flare at the wand and sparks where the beam ends. Only the
 * look is taken: Palladium is GPL-3.0, so no code and no values of it are here. Colours stay the spells' own: Avada
 * green and Crucio red are alpha-blended, because an additive red or green over a day sky turns pink or cyan
 * (spell showcase, 2026-11-12 and 2026-12-22).
 *
 * <p>Nothing about appearance lives in spell data except {@code color}, so the glow is derived from it where a
 * datapack recolour should reach the beam. One table to extend when a new beam spell lands; it must list exactly the
 * spells the beam channel accepts plus the flashes ({@code BeamSpellCoverageTest}).
 */
@NullMarked
public final class BeamVisualDefaults {

    public static final String CRUCIO = "crucio";
    public static final String AVADA = "avada_kedavra";
    public static final String AGUAMENTI = "aguamenti";
    public static final String LEVIOSA = "wingardium_leviosa";
    public static final String ACCIO = "accio";
    public static final String PATRONUS = "expecto_patronum";

    /** The held-channel beams, by bare id. */
    public static final List<String> CHANNELS = List.of(CRUCIO, AVADA, AGUAMENTI, LEVIOSA);
    /** The beams drawn for a moment at the cast, by bare id. */
    public static final List<String> FLASHES = List.of(ACCIO, PATRONUS);
    /** Every beam spell, by bare id, in browser order. */
    public static final List<String> SPELLS = List.of(CRUCIO, AVADA, AGUAMENTI, LEVIOSA, ACCIO, PATRONUS);

    /** How long a flash beam holds before it fades, in ticks. */
    public static final int ACCIO_FLASH_TICKS = 12;
    public static final int PATRONUS_FLASH_TICKS = 24;

    private BeamVisualDefaults() {}

    /** The bare id of a beam spell ({@code crucio} for {@code crucio} or {@code wizards_and_beasts:crucio}), or null. */
    public static @Nullable String key(@Nullable String spellId) {
        if (spellId == null) {
            return null;
        }
        String bare = spellId.startsWith(WizardsAndBeastsMod.MODID + ":")
                ? spellId.substring(WizardsAndBeastsMod.MODID.length() + 1) : spellId;
        return SPELLS.contains(bare) ? bare : null;
    }

    public static boolean isBeamSpell(@Nullable String spellId) {
        return key(spellId) != null;
    }

    /** Whether {@code spellId} draws a flash at its cast rather than a held beam. */
    public static boolean isFlash(@Nullable String spellId) {
        String key = key(spellId);
        return key != null && FLASHES.contains(key);
    }

    /**
     * The authored look of {@code spellId} with its current colour {@code color}, or null when it is not a beam spell.
     */
    public static @Nullable BeamVisual forSpell(@Nullable String spellId, int color) {
        String key = key(spellId);
        if (key == null) {
            return null;
        }
        int rgb = color & 0xFFFFFF;
        return switch (key) {
            // Film (Order of the Phoenix, Deathly Hallows): a crackling red stream that holds its victim. A jagged
            // bolt with a three-pixel rod in five crimson shells, re-rolling every two ticks, a hot flare at the wand.
            // The glow is the spell's own red, alpha-blended: the additive glow it had read pink against the sky.
            case CRUCIO -> new Look(BeamShapeKind.LIGHTNING, mix(0xFFFFFF, rgb, 0.12f), rgb, 3)
                    .light(1.0, 0.95, 5, 0.3).bolt(7, 5.0, 2).breath(0.2, 8).ends(3, 0.6).build();
            // "A jet of green light" (GoF 1, 32), as the films draw it held: a white-hot core (owner, 2026-11-17)
            // four pixels thick in six green shells, breathing slowly. Alpha-blended so it stays green by day.
            case AVADA -> new Look(BeamShapeKind.LASER, 0xEEFFF2, 0x2EE85C, 4)
                    .light(1.0, 1.0, 6, 0.3).breath(0.25, 16).ends(4, 0.5).build();
            // A jet of water (HBP 26-27): a pale-blue core in four water-blue shells, alpha-blended so it reads as
            // water and not as light. The splash and the wet mark where it lands come from the channel cue.
            case AGUAMENTI -> new Look(BeamShapeKind.LASER, 0xD6F1FF, 0x2F86FF, 4)
                    .light(0.95, 0.95, 4, 0.25).breath(0.15, 10).ends(3, 0.7).build();
            // Canon gives the charm no light (PS 10); Hogwarts Legacy draws a line to the floating thing. A one-pixel
            // tether, faint and additive, sagging between the wand and the load, so a lift never reads as an attack.
            case LEVIOSA -> new Look(BeamShapeKind.TETHER, 0xF2FAFF, glowFor(rgb), 1)
                    .light(0.9, 0.55, 2, 0.1).additive(true).bolt(10, 8.0, 40).breath(0.2, 30).ends(0, 0.25)
                    .build();
            // As Leviosa: a short taut line to what is being summoned, held while it flies in.
            case ACCIO -> new Look(BeamShapeKind.TETHER, mix(0xFFFFFF, rgb, 0.1f), glowFor(rgb), 1)
                    .light(0.9, 0.6, 2, 0.15).additive(true).bolt(8, 4.0, 20).ends(0, 0.3).fade(0, 6).build();
            // PoA 12 and 21: silver vapour from the wand before the shape comes; the films draw a bright stream. A
            // solid white rod inside an additive silver glow, five shells, a big flare and a spray at its end.
            case PATRONUS -> new Look(BeamShapeKind.LASER, 0xFFFFFF, 0xCFE6FF, 2)
                    .light(1.0, 0.8, 5, 0.4).additive(true).coreAdditive(false).breath(0.3, 10).ends(4, 1.0)
                    .fade(3, 10).build();
            default -> throw new IllegalStateException("No look for beam spell " + key);
        };
    }

    /** An authored look, built up in the order a reader thinks of it: shape and colour, light, motion, ends. */
    private static final class Look {
        private final BeamShapeKind shape;
        private final int core;
        private final int glow;
        private final int size;
        private double coreBrightness = 1.0;
        private double glowBrightness = 0.55;
        private int shells = 2;
        private double sparks = BeamVisual.DEFAULT_SPARK_DENSITY;
        private boolean additive;
        private boolean coreAdditive;
        private int segments = 6;
        private double jitter = 4.0;
        private int crackle = 2;
        private double pulse;
        private int pulseTicks = 20;
        private int flare;
        private double endSparks;
        private int fadeIn;
        private int fadeOut;

        Look(BeamShapeKind shape, int core, int glow, int size) {
            this.shape = shape;
            this.core = core;
            this.glow = glow;
            this.size = size;
        }

        Look light(double coreBrightness, double glowBrightness, int shells, double sparks) {
            this.coreBrightness = coreBrightness;
            this.glowBrightness = glowBrightness;
            this.shells = shells;
            this.sparks = sparks;
            return this;
        }

        /** Additive glow; the rod adds light with it unless {@link #coreAdditive} says otherwise. */
        Look additive(boolean additive) {
            this.additive = additive;
            this.coreAdditive = additive;
            return this;
        }

        Look coreAdditive(boolean coreAdditive) {
            this.coreAdditive = coreAdditive;
            return this;
        }

        /** Lightning: segments, jitter, crackle. Tether: segments, sag, sway. */
        Look bolt(int segments, double jitter, int crackle) {
            this.segments = segments;
            this.jitter = jitter;
            this.crackle = crackle;
            return this;
        }

        Look breath(double pulse, int pulseTicks) {
            this.pulse = pulse;
            this.pulseTicks = pulseTicks;
            return this;
        }

        Look ends(int flare, double endSparks) {
            this.flare = flare;
            this.endSparks = endSparks;
            return this;
        }

        Look fade(int in, int out) {
            this.fadeIn = in;
            this.fadeOut = out;
            return this;
        }

        BeamVisual build() {
            return new BeamVisual(true, shape, core, glow, size, size, coreBrightness, glowBrightness, shells, sparks,
                    0.0, additive, segments, jitter, crackle, fadeIn, fadeOut, 1.0, coreAdditive, pulse, pulseTicks,
                    flare, endSparks);
        }
    }

    /** {@code a} moved {@code t} of the way to {@code b}, per channel. */
    static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /**
     * Lifts a spell colour into a glow colour without dragging it toward grey (the curve {@code BeamAppearance}
     * shipped with).
     */
    static int glowFor(int color) {
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;
        return ((int) (brighten(r) * 255f) << 16) | ((int) (brighten(g) * 255f) << 8) | (int) (brighten(b) * 255f);
    }

    private static float brighten(float channel) {
        final float amount = 0.32f;
        return Math.min(1f, channel + (1f - channel) * amount * channel + amount * 0.15f);
    }
}
