package at.koopro.wizardsandbeasts.brew.process;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * What a pot looks like once a step is done: the liquid's colour and what rises off it. Reading the pot is the
 * game (owner 2026-12-01): Living Death goes blue steam, blackcurrant, lilac, clear (HBP9); a correct Draught of
 * Peace gives off a light silver vapour (OP12); a Shrinking Solution is acid green, orange when wrong (PA7).
 *
 * @param colour 0xRRGGBB
 */
public record Cue(int colour, Vapour vapour) {

    /** Plain water in a fresh pot. */
    public static final Cue WATER = new Cue(0x3A78AA, Vapour.NONE);

    /** {@code "#RRGGBB"} in JSON. */
    public static final Codec<Integer> HEX = Codec.STRING.comapFlatMap(Cue::parseHex,
            c -> String.format(Locale.ROOT, "#%06X", c & 0xFFFFFF));

    static DataResult<Integer> parseHex(String s) {
        String t = s.startsWith("#") ? s.substring(1) : s;
        if (t.length() != 6) return DataResult.error(() -> "colour must be #RRGGBB: " + s);
        try {
            return DataResult.success(Integer.parseInt(t, 16));
        } catch (NumberFormatException e) {
            return DataResult.error(() -> "colour must be #RRGGBB: " + s);
        }
    }

    /** Linear blend towards {@code other}, {@code t} in 0..1. */
    public static int blend(int from, int to, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * k);
        int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * k);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * k);
        return (r << 16) | (g << 8) | b;
    }

    /** What rises off the pot. Particles in game (owner 2026-12-01). */
    public enum Vapour implements StringRepresentable {
        NONE, STEAM, RISE, SILVER, SPIRAL, LEAP, SMOKE;

        public static final Codec<Vapour> CODEC = StringRepresentable.fromEnum(Vapour::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
