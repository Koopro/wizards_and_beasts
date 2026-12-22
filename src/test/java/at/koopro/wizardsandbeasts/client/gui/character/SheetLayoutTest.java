package at.koopro.wizardsandbeasts.client.gui.character;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Character Sheet's board: every piece inside its double line, the page wide enough for its text, and every page
 * reachable by its medallion.
 */
class SheetLayoutTest {

    private static final int PAGES = SheetTab.values().length;
    private static final int BORDER = SheetLayout.BORDER;

    @Test
    void everyPieceStaysInsideTheBoard() {
        assertTrue(SheetLayout.WALL_X >= BORDER && SheetLayout.WALL_Y >= SheetLayout.BOARD_Y + BORDER);
        assertTrue(SheetLayout.WALL_X + SheetLayout.WALL_W <= SheetLayout.PAGE_X, "the wizard runs into the page");
        assertTrue(SheetLayout.PAGE_X + SheetLayout.PAGE_W <= SheetLayout.W - BORDER, "the page runs onto the line");
        assertTrue(SheetLayout.PAGE_Y + SheetLayout.PAGE_H <= SheetLayout.H - BORDER);
        assertTrue(SheetLayout.TAB_Y >= 0, "a medallion is cut off at the top");
        assertTrue(SheetLayout.tabX(0) >= BORDER + 4, "the first medallion sits on the cut corner");
        assertTrue(SheetLayout.tabX(PAGES - 1) + SheetLayout.TAB_SIZE <= SheetLayout.W - BORDER - 4,
                "the last medallion sits on the cut corner");
    }

    @Test
    void theWindowAndTheNameFitTheColumn() {
        int wallRight = SheetLayout.WALL_X + SheetLayout.WALL_W;
        int wallBottom = SheetLayout.WALL_Y + SheetLayout.WALL_H;
        int edge = SheetLayout.ARCH_EDGE;
        assertTrue(SheetLayout.CANVAS_X - edge >= SheetLayout.WALL_X
                && SheetLayout.CANVAS_X + SheetLayout.CANVAS_W + edge <= wallRight);
        assertTrue(SheetLayout.CANVAS_Y - edge >= SheetLayout.TAB_Y + SheetLayout.TAB_SIZE,
                "a medallion hangs into the window");
        // The name's capitals stand seven pixels above the y it is drawn at.
        assertTrue(SheetLayout.CANVAS_Y + SheetLayout.CANVAS_H + edge <= SheetLayout.NAME_Y - 6, "the frame overlaps the name");
        assertTrue(SheetLayout.NAME_Y + 10 <= SheetLayout.UNDER_NAME_Y);
        assertTrue(SheetLayout.UNDER_NAME_Y + 10 <= SheetLayout.VITALS_Y);
        // Two bars, each under a line of text, then the house and the Patronus.
        assertTrue(SheetLayout.VITALS_Y + SheetLayout.VITALS_STEP + 11 <= SheetLayout.FACTS_Y, "a fact sits on the level bar");
        assertTrue(SheetLayout.FACTS_Y + SheetLayout.FACTS_STEP + 9 <= wallBottom, "the Patronus runs off the board");
        // A standing player is 0.6 x 1.8 blocks: the window is a portrait, not a square.
        assertTrue(SheetLayout.CANVAS_H > SheetLayout.CANVAS_W);
    }

    @Test
    void thePageIsWiderThanTheColumnItReplaced() {
        // Beside register tabs the page had 234px of text.
        assertTrue(SheetLayout.CONTENT_W >= 270, "content width " + SheetLayout.CONTENT_W);
        assertTrue(SheetLayout.CONTENT_X + SheetLayout.CONTENT_W <= SheetLayout.PAGE_X + SheetLayout.PAGE_W);
        // The title's feet stand seven pixels under its y, the diamond's point three above the rule.
        assertTrue(SheetLayout.HEADING_Y + 7 <= SheetLayout.RULE_Y - 3, "the title stands on the diamond");
        assertTrue(SheetLayout.HEADING_Y - 7 >= SheetLayout.TAB_Y + SheetLayout.TAB_SIZE, "the title runs into a medallion");
        assertTrue(SheetLayout.CONTENT_Y > SheetLayout.RULE_Y + 3, "content starts on the diamond");
        assertTrue(SheetLayout.WINDOW_Y + SheetLayout.WINDOW_H <= SheetLayout.RULE_Y, "the button covers the rule");
        assertTrue(SheetLayout.WINDOW_Y >= SheetLayout.TAB_Y + SheetLayout.TAB_SIZE - 3, "a medallion covers the button");
        assertTrue(SheetLayout.CONTENT_Y + SheetLayout.CONTENT_H <= SheetLayout.PAGE_Y + SheetLayout.PAGE_H);
    }

    @Test
    void everyMedallionIsFoundWhereItIsDrawnAndNowhereElse() {
        int middle = SheetLayout.TAB_Y + SheetLayout.TAB_SIZE / 2;
        for (int i = 0; i < PAGES; i++) {
            int x = SheetLayout.tabX(i);
            assertEquals(i, SheetLayout.tabAt(x + 1, middle, PAGES));
            assertEquals(i, SheetLayout.tabAt(x + SheetLayout.TAB_SIZE - 1, middle, PAGES));
            assertEquals(-1, SheetLayout.tabAt(x, SheetLayout.TAB_Y, PAGES), "the corner outside the circle");
        }
        assertEquals(-1, SheetLayout.tabAt(SheetLayout.tabX(0) - 1, middle, PAGES));
        assertEquals(-1, SheetLayout.tabAt(SheetLayout.tabX(PAGES), middle, PAGES));
        assertEquals(-1, SheetLayout.tabAt(SheetLayout.tabX(0) + 14, SheetLayout.TAB_Y + SheetLayout.TAB_SIZE + 1, PAGES));
    }
}
