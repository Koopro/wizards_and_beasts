package at.koopro.wizardsandbeasts.wand.visual;

import org.jspecify.annotations.NullMarked;

/**
 * The wand's armour-trim-style colouring, as plain arithmetic (no client classes, so tests and the server can use it).
 *
 * <p>Every recolourable wand sheet is painted in eight <b>key greys</b> ({@link #KEYS}); a palette is eight colours,
 * dark to light, and a texel of key {@code i} becomes colour {@code i}. Metals and crystals ship their palettes as
 * 8&times;1 strips; a wood's palette is built here from its one colour ({@link #wood}), so every wood, stain and
 * datapack wood gets hand-style shading without a strip of its own. {@code tools/wand_kit.py} mirrors this.
 */
@NullMarked
public final class WandPalettes {

    /** The key greys, dark to light. A grey between two keys reads as the nearer one. */
    public static final int[] KEYS = {0x1C, 0x38, 0x54, 0x70, 0x8C, 0xA8, 0xC4, 0xE0};

    /** Which palette entry is the wood's own colour; below it the shadows, above it the lights. */
    public static final int WOOD_BASE_INDEX = 5;

    private WandPalettes() {}

    /** The palette index a key grey (its red channel) stands for. */
    public static int index(int grey) {
        int i = Math.round((grey - KEYS[0]) / (float) (KEYS[1] - KEYS[0]));
        return Math.max(0, Math.min(KEYS.length - 1, i));
    }

    /** Maps one ARGB texel of a key sheet through {@code palette} (RGB entries); transparent texels stay. */
    public static int map(int argb, int[] palette) {
        int alpha = argb >>> 24;
        if (alpha == 0) {
            return argb;
        }
        return alpha << 24 | (palette[index((argb >> 16) & 0xFF)] & 0xFFFFFF);
    }

    /**
     * Rounds a wood colour to 16 steps a channel. Hand-turned wands vary their colour a little
     * ({@link WandLookResolver}); the palette follows the rounded colour so those wands share a few sheets instead of
     * each building its own.
     */
    public static int snap(int rgb) {
        return (rgb & 0xF0F0F0) | 0x080808;
    }

    /**
     * Eight tones from one wood colour. Entry {@value #WOOD_BASE_INDEX} is the colour itself; the shadows turn a little
     * redder and more saturated, the lights yellower and paler -- the hue shift of hand shading rather than a flat
     * multiply, which only ever darkens.
     */
    public static int[] wood(int rgb) {
        float[] hsv = hsv(rgb);
        int[] out = new int[KEYS.length];
        for (int i = 0; i < out.length; i++) {
            float t = i / (float) (out.length - 1);
            float h = hsv[0] + (t - WOOD_BASE_INDEX / 7.0f) * 0.05f;
            h -= (float) Math.floor(h);
            float s = clamp(hsv[1] * (1.25f - 0.5f * t));
            float v = clamp(hsv[2] * (0.30f + 0.98f * t));
            out[i] = rgb(h, s, v);
        }
        return out;
    }

    private static float clamp(float v) {
        return Math.max(0.0f, Math.min(1.0f, v));
    }

    /** RGB to hue, saturation and value, each in [0, 1] (hue as a fraction of a turn), as Python's colorsys does. */
    static float[] hsv(int rgb) {
        float r = ((rgb >> 16) & 0xFF) / 255.0f;
        float g = ((rgb >> 8) & 0xFF) / 255.0f;
        float b = (rgb & 0xFF) / 255.0f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float v = max;
        if (max == min) {
            return new float[] {0.0f, 0.0f, v};
        }
        float s = (max - min) / max;
        float rc = (max - r) / (max - min);
        float gc = (max - g) / (max - min);
        float bc = (max - b) / (max - min);
        float h;
        if (r == max) {
            h = bc - gc;
        } else if (g == max) {
            h = 2.0f + rc - bc;
        } else {
            h = 4.0f + gc - rc;
        }
        h = (h / 6.0f) % 1.0f;
        if (h < 0) {
            h += 1.0f;
        }
        return new float[] {h, s, v};
    }

    static int rgb(float h, float s, float v) {
        float r;
        float g;
        float b;
        if (s == 0.0f) {
            r = g = b = v;
        } else {
            int i = (int) (h * 6.0f);
            float f = h * 6.0f - i;
            float p = v * (1.0f - s);
            float q = v * (1.0f - s * f);
            float t = v * (1.0f - s * (1.0f - f));
            switch (Math.floorMod(i, 6)) {
                case 0 -> { r = v; g = t; b = p; }
                case 1 -> { r = q; g = v; b = p; }
                case 2 -> { r = p; g = v; b = t; }
                case 3 -> { r = p; g = q; b = v; }
                case 4 -> { r = t; g = p; b = v; }
                default -> { r = v; g = p; b = q; }
            }
        }
        return Math.round(r * 255.0f) << 16 | Math.round(g * 255.0f) << 8 | Math.round(b * 255.0f);
    }
}
