package at.koopro.wizardsandbeasts.client.gui.util;

import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/**
 * Word wrap that remembers where every line came from, so a cursor can be placed in wrapped text. The game's own
 * splitter hands back the lines without their offsets.
 */
@NullMarked
public final class LineWrap {

    /** Characters {@code start} (inclusive) to {@code end} (exclusive) of the text. The space a line broke at is in neither line. */
    public record Line(int start, int end) {}

    private LineWrap() {}

    /** {@code text} broken at spaces to {@code width}; a word too long for a line of its own is cut. Always at least one line. */
    public static List<Line> wrap(String text, int width, ToIntFunction<String> measure) {
        List<Line> lines = new ArrayList<>();
        int start = 0;
        while (true) {
            if (start >= text.length() || measure.applyAsInt(text.substring(start)) <= width) {
                lines.add(new Line(start, text.length()));
                return lines;
            }
            int end = start + 1;
            while (end < text.length() && measure.applyAsInt(text.substring(start, end + 1)) <= width) {
                end++;
            }
            if (end < text.length() && text.charAt(end) == ' ') {
                lines.add(new Line(start, end));
                start = end + 1;
                continue;
            }
            int space = text.lastIndexOf(' ', end - 1);
            if (space > start) {
                lines.add(new Line(start, space));
                start = space + 1;
            } else {
                lines.add(new Line(start, end));
                start = end;
            }
        }
    }

    /** The line a cursor position falls on. */
    public static int lineOf(List<Line> lines, int cursor) {
        for (int i = lines.size() - 1; i > 0; i--) {
            if (cursor >= lines.get(i).start()) {
                return i;
            }
        }
        return 0;
    }

    /** The position in {@code line} nearest to {@code x} pixels from its start. */
    public static int positionAt(String text, Line line, int x, ToIntFunction<String> measure) {
        int before = 0;
        for (int i = line.start(); i < line.end(); i++) {
            int after = measure.applyAsInt(text.substring(line.start(), i + 1));
            if (x < (before + after) / 2) {
                return i;
            }
            before = after;
        }
        return line.end();
    }
}
