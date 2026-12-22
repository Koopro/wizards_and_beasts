package at.koopro.wizardsandbeasts.util;

import org.jspecify.annotations.NullMarked;

/** A name a player typed, made safe to keep on the server and to draw. */
@NullMarked
public final class TypedName {

    private TypedName() {}

    /** One line, no formatting codes, single spaces, at most {@code max} characters. */
    public static String clean(String raw, int max) {
        String cleaned = raw.replaceAll("\u00a7.?", "").replaceAll("\\p{Cntrl}", " ").trim().replaceAll("\\s+", " ");
        return cleaned.length() > max ? cleaned.substring(0, max).trim() : cleaned;
    }
}
