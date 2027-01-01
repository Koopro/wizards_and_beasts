package at.koopro.wizardsandbeasts.client.beam;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Pure look of a beam — colour, thickness, bloom. No shape and no rendering state; a
 * {@link BeamShape} decides <em>where</em> the beam goes, a {@code BeamStyle} decides how it
 * looks. Keeping the two apart means a new shape is a record plus a registry line and never
 * has to re-declare colour/bloom fields.
 *
 * <p>All sizes are in <strong>pixels</strong> (1px = 1/16 block) so they line up with
 * Blockbench model dimensions. {@link BeamGeometry} converts to blocks.
 *
 * <p>Data-safe: this record has no client-only imports, so it loads on a dedicated server even
 * though only the client ever renders with it.
 */
public record BeamStyle(
        float width,
        float height,
        int coreColor,
        int glowColor,
        float coreOpacity,
        float glowOpacity,
        int bloomLayers,
        float spin,
        boolean additive,
        float sparkDensity,
        boolean coreAdditive,
        float pulse,
        int pulseTicks,
        int flareSize,
        float endSparks) {

    /** The spark share the renderer shipped with: 96 of every 256 candidates lit. */
    public static final float DEFAULT_SPARK_DENSITY = 0.375f;
    /** The most glow shells {@link BeamGeometry} draws around a beam's rod. */
    public static final int MAX_SHELLS = 6;
    /** The pulse period a style gets when it names none. */
    public static final int DEFAULT_PULSE_TICKS = 20;

    /**
     * The look every caller had before the shells-to-six pass (2026-12-22): the core blends like the glow, nothing
     * pulses, no flare at the wand, no sparks at the end.
     */
    public BeamStyle(float width, float height, int coreColor, int glowColor, float coreOpacity, float glowOpacity,
                     int bloomLayers, float spin, boolean additive, float sparkDensity) {
        this(width, height, coreColor, glowColor, coreOpacity, glowOpacity, bloomLayers, spin, additive, sparkDensity,
                additive, 0f, DEFAULT_PULSE_TICKS, 0, 0f);
    }

    /** The shape every caller used before sparks became a style value. */
    public BeamStyle(float width, float height, int coreColor, int glowColor, float coreOpacity, float glowOpacity,
                     int bloomLayers, float spin, boolean additive) {
        this(width, height, coreColor, glowColor, coreOpacity, glowOpacity, bloomLayers, spin, additive,
                DEFAULT_SPARK_DENSITY);
    }

    public static final Codec<BeamStyle> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.optionalFieldOf("width", 2.0f).forGetter(BeamStyle::width),
            Codec.FLOAT.optionalFieldOf("height", 2.0f).forGetter(BeamStyle::height),
            Codec.INT.optionalFieldOf("core_color", 0xFFFFFF).forGetter(BeamStyle::coreColor),
            Codec.INT.optionalFieldOf("glow_color", 0x44CCFF).forGetter(BeamStyle::glowColor),
            Codec.floatRange(0f, 1f).optionalFieldOf("core_opacity", 1.0f).forGetter(BeamStyle::coreOpacity),
            Codec.floatRange(0f, 1f).optionalFieldOf("glow_opacity", 0.55f).forGetter(BeamStyle::glowOpacity),
            Codec.intRange(0, 8).optionalFieldOf("bloom_layers", 3).forGetter(BeamStyle::bloomLayers),
            Codec.FLOAT.optionalFieldOf("spin", 0.0f).forGetter(BeamStyle::spin),
            Codec.BOOL.optionalFieldOf("additive", true).forGetter(BeamStyle::additive),
            Codec.floatRange(0f, 1f).optionalFieldOf("spark_density", DEFAULT_SPARK_DENSITY)
                    .forGetter(BeamStyle::sparkDensity),
            Codec.BOOL.optionalFieldOf("core_additive", true).forGetter(BeamStyle::coreAdditive),
            Codec.floatRange(0f, 1f).optionalFieldOf("pulse", 0f).forGetter(BeamStyle::pulse),
            Codec.intRange(2, 80).optionalFieldOf("pulse_ticks", DEFAULT_PULSE_TICKS).forGetter(BeamStyle::pulseTicks),
            Codec.intRange(0, 8).optionalFieldOf("flare_size", 0).forGetter(BeamStyle::flareSize),
            Codec.floatRange(0f, 1f).optionalFieldOf("end_sparks", 0f).forGetter(BeamStyle::endSparks)
    ).apply(instance, BeamStyle::new));

    /**
     * Whether the core and the glow need separate draws. Only a solid core inside an additive glow does: the glow
     * adds light whatever order the two land in. An alpha glow always takes its core along in its own pass, since a
     * shell composited over an additive core would wash it out (see {@link BeamRenderTypes#BEAM_TRANSLUCENT}).
     */
    public boolean splitPasses() {
        return additive && !coreAdditive;
    }

    /** This style with at most {@code shells} glow shells and the given spark densities (the quality budget). */
    public BeamStyle capped(int shells, float sparks, float ends) {
        return new BeamStyle(width, height, coreColor, glowColor, coreOpacity, glowOpacity,
                Math.min(shells, bloomLayers), spin, additive, Math.min(sparks, sparkDensity), coreAdditive, pulse,
                pulseTicks, flareSize, Math.min(ends, endSparks));
    }

    /**
     * This style with both opacities scaled by {@code factor} (0..1) — how a beam fades in and out. Under additive
     * blending opacity is brightness, so a fade dims the light rather than thinning the rod.
     */
    public BeamStyle withOpacityScale(float factor) {
        if (factor >= 1f) {
            return this;
        }
        float f = Math.max(0f, factor);
        return new BeamStyle(width, height, coreColor, glowColor, coreOpacity * f, glowOpacity * f, bloomLayers, spin,
                additive, sparkDensity, coreAdditive, pulse, pulseTicks, flareSize, endSparks);
    }

    /** This style with another colour for the rod. */
    public BeamStyle withCoreColor(int color) {
        return new BeamStyle(width, height, color, glowColor, coreOpacity, glowOpacity, bloomLayers, spin, additive,
                sparkDensity, coreAdditive, pulse, pulseTicks, flareSize, endSparks);
    }

    /** Bright, wide, well-bloomed additive beam. White core, coloured glow. */
    public static BeamStyle laser(int glowColor) {
        return new BeamStyle(2.0f, 2.0f, 0xFFFFFF, glowColor, 1.0f, 0.55f, 2, 0.0f, true);
    }

    /**
     * A duelling stream as the clash draws it: a white-hot core three pixels thick in five shells of the spell's own
     * colour, alpha-blended so a red or a green stays red or green against a day sky, breathing slowly, flaring at the
     * wand. The films' Priori-Incantatem-like locks (Goblet of Fire, Deathly Hallows Part 2) draw the two streams as
     * thick lit rods, not threads.
     */
    public static BeamStyle duel(int glowColor) {
        return new BeamStyle(3.0f, 3.0f, 0xFFFFFF, glowColor, 1.0f, 0.9f, 5, 0.0f, false, 0.25f, false, 0.3f, 14, 4,
                0f);
    }

    /**
     * Thinner beam with fewer bloom layers — a fat, heavily-bloomed core smears a zig-zag back
     * into a solid bar, so lightning wants less of both.
     */
    public static BeamStyle lightning(int glowColor) {
        return new BeamStyle(1.0f, 1.0f, 0xFFFFFF, glowColor, 1.0f, 0.5f, 2, 0.0f, true);
    }

    /**
     * Dark-magic beam: {@code additive = false}. Additive blending can only ever brighten the
     * background, so a dark beam has to use normal alpha blending to read against a bright sky.
     */
    public static BeamStyle dark(int coreColor, int glowColor) {
        return new BeamStyle(2.0f, 2.0f, coreColor, glowColor, 1.0f, 0.55f, 2, 0.0f, false);
    }
}
