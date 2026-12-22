package at.koopro.wizardsandbeasts.client.gui.character;

/**
 * Where everything on the Character Sheet sits, relative to its top-left corner.
 *
 * <p>One dark board (2026-12-23): the wizard on the left, standing in an arched window with their name under it, and the
 * open page on the right. The pages are round medallions set into the board's top edge. They used to be register tabs
 * down the page's side; on top they give that column's width to the page, which grew from 234px of text to 270.
 *
 * <p>Pure numbers on purpose, checked by {@code SheetLayoutTest} without a client.
 */
public final class SheetLayout {

    public static final int W = 444;
    public static final int H = 256;

    /** The board; the medallions' upper halves stand above it. */
    public static final int BOARD_Y = 15, BOARD_H = H - BOARD_Y;
    /** What the board's double line and cut corners take on every side. */
    public static final int BORDER = 7;

    /** The column the wizard stands in. */
    public static final int WALL_X = 14, WALL_Y = BOARD_Y + BORDER, WALL_W = 124, WALL_H = BOARD_H - 2 * BORDER;

    /** The window's opening; its brass frame is {@link #ARCH_EDGE} wider on every side. */
    public static final int CANVAS_X = 21, CANVAS_Y = 37, CANVAS_W = 110, CANVAS_H = 124;
    public static final int ARCH_EDGE = 3;

    /** The name under the window, then lineage or heritage. */
    public static final int NAME_Y = 170, UNDER_NAME_Y = 182;

    /** Health and level under the name; then the house and the Patronus, a line each. */
    public static final int VITALS_X = CANVAS_X, VITALS_Y = 195, VITALS_W = CANVAS_W;
    public static final int VITALS_STEP = 14;
    public static final int FACTS_Y = VITALS_Y + 2 * VITALS_STEP + 1;
    public static final int FACTS_STEP = 10;

    /** The page. */
    public static final int PAGE_X = 150, PAGE_Y = BOARD_Y + BORDER, PAGE_W = W - BORDER - 7 - PAGE_X;
    public static final int PAGE_H = BOARD_H - 2 * BORDER;
    /** The page's title, on a rule with a diamond in it. */
    public static final int HEADING_Y = PAGE_Y + 17;
    public static final int RULE_Y = PAGE_Y + 28;
    /** The button to the page's window, at the right end of the title's line. */
    public static final int WINDOW_Y = PAGE_Y + 10, WINDOW_H = 13;

    /** The open page's text. */
    public static final int CONTENT_X = PAGE_X;
    public static final int CONTENT_Y = RULE_Y + 5;
    public static final int CONTENT_W = PAGE_W;
    public static final int CONTENT_H = PAGE_Y + PAGE_H - 2 - CONTENT_Y;

    /** The medallions, one per page, along the board's top edge. */
    public static final int TAB_SIZE = 28;
    public static final int TAB_Y = 1;
    public static final int TAB_STEP = 41;
    public static final int TAB_X = 23;

    private SheetLayout() {}

    /** Medallion {@code i}'s left edge. */
    public static int tabX(int i) {
        return TAB_X + i * TAB_STEP;
    }

    /** The medallion under {@code (x, y)}, both relative to the sheet, or -1. */
    public static int tabAt(double x, double y, int tabCount) {
        double r = TAB_SIZE / 2.0;
        for (int i = 0; i < tabCount; i++) {
            double dx = x - (tabX(i) + r);
            double dy = y - (TAB_Y + r);
            if (dx * dx + dy * dy < r * r) {
                return i;
            }
        }
        return -1;
    }
}
