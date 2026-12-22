package at.koopro.wizardsandbeasts.client.gui.character;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Character Sheet's portrait portfolio: every piece inside the leather, the page wide enough for its text, and
 * every page reachable by its tab.
 */
class SheetLayoutTest {

    private static final int PAGES = SheetTab.values().length;
    /** The leather border and its gilt stitching, which nothing may sit on. */
    private static final int BORDER = 6;

    @Test
    void everyPieceStaysInsideTheLeather() {
        assertTrue(SheetLayout.WALL_X >= BORDER && SheetLayout.WALL_Y >= BORDER);
        assertTrue(SheetLayout.WALL_X + SheetLayout.WALL_W <= SheetLayout.PAGE_X, "the wall runs into the page");
        assertTrue(SheetLayout.PAGE_Y + SheetLayout.PAGE_H <= SheetLayout.H - BORDER);
        assertTrue(SheetLayout.TAB_X + SheetLayout.TAB_W <= SheetLayout.W - BORDER, "tabs run onto the stitching");
        assertTrue(SheetLayout.tabY(PAGES - 1) + SheetLayout.TAB_H <= SheetLayout.PAGE_Y + SheetLayout.PAGE_H,
                "the last tab hangs below the page");
    }

    @Test
    void thePortraitAndItsPlaqueHangOnTheWall() {
        int wallRight = SheetLayout.WALL_X + SheetLayout.WALL_W;
        int wallBottom = SheetLayout.WALL_Y + SheetLayout.WALL_H;
        assertTrue(SheetLayout.CANVAS_X - 5 >= SheetLayout.WALL_X && SheetLayout.CANVAS_X + SheetLayout.CANVAS_W + 5 <= wallRight);
        assertTrue(SheetLayout.CANVAS_Y + SheetLayout.CANVAS_H + 5 <= SheetLayout.PLAQUE_Y, "the frame overlaps the plaque");
        assertTrue(SheetLayout.PLAQUE_Y + SheetLayout.PLAQUE_H <= SheetLayout.VITALS_Y);
        // Two ribbons, each a line of text and a bar under it, then the house and the Patronus.
        assertTrue(SheetLayout.VITALS_Y + SheetLayout.VITALS_STEP + 12 <= SheetLayout.FACTS_Y, "a fact sits on the level bar");
        assertTrue(SheetLayout.FACTS_Y + SheetLayout.FACTS_STEP + 9 <= wallBottom, "the Patronus runs off the wall");
        // A standing player is 0.6 x 1.8 blocks: the canvas is a portrait, not a square.
        assertTrue(SheetLayout.CANVAS_H > SheetLayout.CANVAS_W);
    }

    @Test
    void thePageIsWiderThanTheColumnItReplaced() {
        // The page was a 184px column beside the figure and a rail of buttons.
        assertTrue(SheetLayout.CONTENT_W >= 230, "content width " + SheetLayout.CONTENT_W);
        assertTrue(SheetLayout.CONTENT_X + SheetLayout.CONTENT_W <= SheetLayout.PAGE_X + SheetLayout.PAGE_W);
        assertTrue(SheetLayout.CONTENT_Y > SheetLayout.HEADING_Y + 9, "content starts on the heading");
        assertTrue(SheetLayout.WINDOW_Y + SheetLayout.WINDOW_H <= SheetLayout.PAGE_Y + 17, "the button covers the rule");
        assertTrue(SheetLayout.CONTENT_Y + SheetLayout.CONTENT_H <= SheetLayout.PAGE_Y + SheetLayout.PAGE_H);
    }

    @Test
    void everyTabIsFoundWhereItIsDrawnAndNowhereElse() {
        for (int i = 0; i < PAGES; i++) {
            int y = SheetLayout.tabY(i);
            assertEquals(i, SheetLayout.tabAt(SheetLayout.TAB_X + 5, y + 1, PAGES));
            assertEquals(i, SheetLayout.tabAt(SheetLayout.TAB_X + SheetLayout.TAB_W - 1, y + SheetLayout.TAB_H - 1, PAGES));
        }
        assertEquals(-1, SheetLayout.tabAt(SheetLayout.TAB_X - 1, SheetLayout.tabY(0) + 5, PAGES));
        assertEquals(-1, SheetLayout.tabAt(SheetLayout.TAB_X + 5, SheetLayout.tabY(PAGES - 1) + SheetLayout.TAB_STEP, PAGES));
        assertEquals(-1, SheetLayout.tabAt(SheetLayout.TAB_X + 5, SheetLayout.TAB_Y - 1, PAGES));
    }
}
