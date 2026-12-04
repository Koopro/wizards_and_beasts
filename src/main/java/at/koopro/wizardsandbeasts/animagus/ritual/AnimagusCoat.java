package at.koopro.wizardsandbeasts.animagus.ritual;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * The coat follows the person (CANON_ANIMAGUS.md §7): Sirius jet-black like his hair, Pettigrew grey and balding like
 * his, McGonagall a strict tabby. The hair colour is read from the top of the head of the person's own skin
 * ({@link #hairOf}), and the coat is the form's variant nearest to it.
 *
 * <p>Pure: pixels in, a variant name out.
 */
@NullMarked
public final class AnimagusCoat {

    /** What each coat variant name looks like, across every form that uses it (ARGB, alpha ignored). */
    static final Map<String, Integer> COLOURS = Map.ofEntries(
            Map.entry("silver_tabby", 0x9A9A96), Map.entry("brown_tabby", 0x7A5A3A),
            Map.entry("ginger", 0xC8763A), Map.entry("black", 0x26242A),
            Map.entry("grey", 0x7E7E80), Map.entry("gray", 0x8A8A8A),
            Map.entry("brown", 0x6A4A30), Map.entry("pale", 0xD8CBB0),
            Map.entry("white", 0xEEEEEA), Map.entry("snow", 0xE8E8E6), Map.entry("snowy", 0xE4E6EA),
            Map.entry("red", 0x8C4A2A), Map.entry("fallow", 0xB08A5A), Map.entry("dark", 0x3A2A22),
            Map.entry("chestnut", 0x7E3E22), Map.entry("woods", 0x6A5038), Map.entry("ashen", 0xA2A2A0),
            Map.entry("gold", 0xC8A050), Map.entry("salt", 0xA89A8A), Map.entry("splotched", 0xC8C8C4),
            Map.entry("emerald", 0x2E7A4A), Map.entry("bronze", 0x8A6A2A), Map.entry("blue", 0x2A4A8A),
            // Mojang's cats and wolves (owner 2026-12-04: the cat and dog Animagus on vanilla models)
            Map.entry("calico", 0xB08A68), Map.entry("tuxedo", 0x34323A), Map.entry("cream", 0xE4D4B2),
            Map.entry("siamese", 0xD2C2A2), Map.entry("rusty", 0x9A5A30), Map.entry("spotted", 0xC4B49C),
            Map.entry("striped", 0x8A7A64));

    /** Markings a coat variant can carry, as name suffixes ({@code silver_tabby_spectacles}). */
    public static final List<String> MARKINGS = List.of("spectacles");

    private AnimagusCoat() {}

    /** The colour of a coat variant (marking ignored), RGB, or -1 when the table does not know it. */
    public static int colourOf(String variant) {
        String plain = variant;
        for (String m : MARKINGS) {
            if (plain.endsWith("_" + m)) {
                plain = plain.substring(0, plain.length() - m.length() - 1);
            }
        }
        Integer colour = COLOURS.get(plain);
        return colour == null ? -1 : colour;
    }

    public static boolean marked(String variant) {
        return MARKINGS.stream().anyMatch(m -> variant.endsWith("_" + m));
    }

    /** The plain coats of a form, without the marked ones. */
    public static List<String> plain(List<String> variants) {
        List<String> out = variants.stream().filter(v -> !marked(v)).toList();
        return out.isEmpty() ? variants : out;
    }

    /**
     * The coat for a person: the plain coat nearest their hair (or {@code fallback} when the hair is unknown), then
     * the marking if they carry one and the form draws it.
     */
    public static String choose(List<String> variants, int hairRgb, @Nullable String marking, String fallback) {
        List<String> plain = plain(variants);
        String coat = nearest(plain, hairRgb);
        if (coat == null) {
            coat = plain.contains(fallback) ? fallback : plain.getFirst();
        }
        if (marking != null && variants.contains(coat + "_" + marking)) {
            return coat + "_" + marking;
        }
        return coat;
    }

    /**
     * The variant nearest the hair colour, or null when there is no colour to go by (no skin read) or no variant the
     * table knows.
     */
    public static @Nullable String nearest(List<String> variants, int hairRgb) {
        if (hairRgb < 0) {
            return null;
        }
        String best = null;
        double bestDistance = Double.MAX_VALUE;
        for (String variant : variants) {
            Integer colour = COLOURS.get(variant);
            if (colour == null) {
                continue;
            }
            double d = distance(colour, hairRgb);
            if (d < bestDistance) {
                bestDistance = d;
                best = variant;
            }
        }
        return best;
    }

    /** "Redmean" colour distance: cheap, and much closer to the eye than plain RGB. */
    static double distance(int a, int b) {
        int r1 = (a >> 16) & 0xFF, g1 = (a >> 8) & 0xFF, b1 = a & 0xFF;
        int r2 = (b >> 16) & 0xFF, g2 = (b >> 8) & 0xFF, b2 = b & 0xFF;
        double rm = (r1 + r2) / 2.0;
        int dr = r1 - r2, dg = g1 - g2, db = b1 - b2;
        return Math.sqrt((2 + rm / 256) * dr * dr + 4 * dg * dg + (2 + (255 - rm) / 256) * db * db);
    }

    /**
     * The hair colour of a 64-pixel-wide player skin, as RGB, or -1. The top of the head (8..15, 0..7) is hair on
     * nearly every skin; the hat layer's top (40..47, 0..7) wins where it is drawn, since that is what shows.
     *
     * @param argb pixel lookup (x, y) to ARGB
     */
    public static int hairOf(java.util.function.IntBinaryOperator argb, int width) {
        if (width < 64) {
            return -1;
        }
        int hat = average(argb, 40, 0);
        return hat >= 0 ? hat : average(argb, 8, 0);
    }

    private static int average(java.util.function.IntBinaryOperator argb, int x0, int y0) {
        long r = 0, g = 0, b = 0;
        int n = 0;
        for (int y = y0; y < y0 + 8; y++) {
            for (int x = x0; x < x0 + 8; x++) {
                int p = argb.applyAsInt(x, y);
                if ((p >>> 24) < 128) {
                    continue;
                }
                r += (p >> 16) & 0xFF;
                g += (p >> 8) & 0xFF;
                b += p & 0xFF;
                n++;
            }
        }
        if (n < 32) {   // less than half the face drawn: not a hat, not hair
            return -1;
        }
        return (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
    }
}
