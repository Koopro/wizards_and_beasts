package at.koopro.wizardsandbeasts.client.gui.character;

/**
 * Where everything on the Character Sheet's portrait portfolio sits, relative to its top-left corner.
 *
 * <p>The portfolio (GUI redesign A, 2026-12-15) is one picture: a violet leather case, the player's figure as a
 * portrait in a gilt frame on a green wall with a brass name plaque under it, and the open page to the right with the
 * pages as register tabs off its edge. The page used to be a 184px column beside a 96px figure and a 92px rail of
 * buttons; the tabs moved onto the page's edge and the page grew to 234px of text.
 *
 * <p>Pure numbers on purpose, shared by the screen and {@code tools/character_sheet_textures.py} (keep them in step),
 * and checked by {@code SheetLayoutTest} without a client.
 */
public final class SheetLayout {

    public static final int W = 444;
    public static final int H = 256;

    /** The wall the portrait hangs on. */
    public static final int WALL_X = 9, WALL_Y = 9, WALL_W = 142, WALL_H = 238;

    /** The painted canvas inside the gilt frame (the frame's outer edge is 5px further out). */
    public static final int CANVAS_X = 31, CANVAS_Y = 23, CANVAS_W = 98, CANVAS_H = 126;

    /** The brass plaque under the frame: the name, then lineage or heritage. */
    public static final int PLAQUE_X = 20, PLAQUE_Y = 160, PLAQUE_W = 120, PLAQUE_H = 24;

    /** Health and level, written on the wall under the plaque; then the house and the Patronus, a line each. */
    public static final int VITALS_X = WALL_X + 10, VITALS_Y = 192, VITALS_W = WALL_W - 20;
    public static final int VITALS_STEP = 15;
    public static final int FACTS_Y = VITALS_Y + 2 * VITALS_STEP + 1;
    public static final int FACTS_STEP = 10;

    /** The page. */
    public static final int PAGE_X = 159, PAGE_Y = 9, PAGE_W = 254, PAGE_H = 238;
    public static final int PAGE_PAD = 10;
    /** The page heading's baseline row; the rule under it is drawn into the art at {@code PAGE_Y + 17}. */
    public static final int HEADING_Y = PAGE_Y + 7;
    /** The button to the page's window, across from the heading and clear of the rule under it. */
    public static final int WINDOW_Y = PAGE_Y + 3, WINDOW_H = 13;

    /** The open page's text: under the heading rule, inside the page's padding. */
    public static final int CONTENT_X = PAGE_X + PAGE_PAD;
    public static final int CONTENT_Y = PAGE_Y + 22;
    public static final int CONTENT_W = PAGE_W - 2 * PAGE_PAD;
    public static final int CONTENT_H = PAGE_Y + PAGE_H - 6 - CONTENT_Y;

    /** Register tabs, one per page, stacked down the page's right edge. */
    public static final int TAB_X = PAGE_X + PAGE_W - 1;
    public static final int TAB_Y = PAGE_Y + 3;
    public static final int TAB_W = 23;
    public static final int TAB_H = 22;
    public static final int TAB_STEP = 23;

    private SheetLayout() {}

    /** Tab {@code i}'s top edge. */
    public static int tabY(int i) {
        return TAB_Y + i * TAB_STEP;
    }

    /** The tab under {@code (x, y)}, both relative to the portfolio, or -1. */
    public static int tabAt(double x, double y, int tabCount) {
        if (x < TAB_X || x >= TAB_X + TAB_W || y < TAB_Y) return -1;
        int i = (int) ((y - TAB_Y) / TAB_STEP);
        if (i >= tabCount || y >= tabY(i) + TAB_H) return -1;
        return i;
    }
}
