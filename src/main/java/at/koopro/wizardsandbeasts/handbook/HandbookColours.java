package at.koopro.wizardsandbeasts.handbook;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import org.jspecify.annotations.NullMarked;

import java.util.Locale;

/** The {@code "#RRGGBB"} colour a handbook file writes, read as {@code 0xRRGGBB}. */
@NullMarked
public final class HandbookColours {

    public static final Codec<Integer> CODEC = Codec.STRING.comapFlatMap(HandbookColours::parse, HandbookColours::write);

    private HandbookColours() {}

    static DataResult<Integer> parse(String text) {
        if (text.length() != 7 || text.charAt(0) != '#') {
            return DataResult.error(() -> "colour must be written #RRGGBB, got \"" + text + "\"");
        }
        try {
            return DataResult.success(Integer.parseInt(text.substring(1), 16));
        } catch (NumberFormatException e) {
            return DataResult.error(() -> "colour is not hexadecimal: \"" + text + "\"");
        }
    }

    static String write(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
    }
}
