package at.koopro.wizardsandbeasts.client.gui.util;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wrapped handwriting loses no letter, and a cursor position always finds its line. */
class LineWrapTest {

    /** Ten pixels a letter. */
    private static final ToIntFunction<String> FONT = s -> s.length() * 10;

    private static String shown(String text, int width) {
        return LineWrap.wrap(text, width, FONT).stream()
                .map(l -> text.substring(l.start(), l.end())).collect(Collectors.joining("|"));
    }

    @Test
    void breaksAtSpacesAndCutsOnlyWhatFitsNoLine() {
        assertEquals("", shown("", 50));
        assertEquals("YOU|LEFT|THE", shown("YOU LEFT THE", 50));
        assertEquals("AB CD|EF", shown("AB CD EF", 50));
        assertEquals("ABCDE|FGH", shown("ABCDEFGH", 50));
        assertEquals("A|BCDEF|G", shown("A BCDEFG", 50));
    }

    @Test
    void everyLineFitsAndEveryPositionHasALine() {
        String text = "YOU LEFT THE DRAGON IN MY GARDEN!  IT ATE THE SHED!   ";
        List<LineWrap.Line> lines = LineWrap.wrap(text, 80, FONT);
        for (LineWrap.Line line : lines) {
            assertTrue(FONT.applyAsInt(text.substring(line.start(), line.end())) <= 80);
        }
        for (int cursor = 0; cursor <= text.length(); cursor++) {
            LineWrap.Line line = lines.get(LineWrap.lineOf(lines, cursor));
            assertTrue(cursor >= line.start() && cursor <= line.end(), "cursor " + cursor + " outside its line");
        }
    }

    @Test
    void aClickLandsBetweenTheNearestLetters() {
        LineWrap.Line line = new LineWrap.Line(4, 8);
        assertEquals(4, LineWrap.positionAt("YOU LEFT", line, 4, FONT));
        assertEquals(5, LineWrap.positionAt("YOU LEFT", line, 6, FONT));
        assertEquals(8, LineWrap.positionAt("YOU LEFT", line, 500, FONT));
    }
}
