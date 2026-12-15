package at.koopro.wizardsandbeasts.client.skill.gui;

/**
 * Where the vocation board's pieces sit, relative to its top-left corner, in its own design space (the screen scales
 * the whole board down on a small window and never up).
 *
 * <p>A row of constellation plates under the title, the chosen vocation's record under them in two columns, and the
 * two controls at the foot. Pure numbers, checked by {@code VocationBoardLayoutTest} without a client.
 */
public final class VocationBoardLayout {

    public static final int W = 500;
    public static final int H = 286;
    public static final int PAD = 16;
    public static final int TITLE_Y = 10;
    public static final int SUBTITLE_Y = 21;

    public static final int PLATES_Y = 38;
    public static final int PLATE_H = 84;
    /** How far the focused plate rises out of the row. */
    public static final int PLATE_LIFT = 4;
    public static final int PLATE_GAP = 4;

    public static final int DETAIL_Y = PLATES_Y + PLATE_H + 12;
    public static final int COLUMN_GAP = 16;

    public static final int BUTTON_H = 18;
    public static final int BUTTON_Y = H - 10 - BUTTON_H;
    public static final int DECLARE_W = 120;
    public static final int DONE_W = 60;

    private VocationBoardLayout() {}

    /** Width of each of {@code count} plates across the board's inner width. */
    public static int plateW(int count) {
        int inner = W - 2 * PAD;
        return count <= 0 ? inner : Math.min(72, (inner - (count - 1) * PLATE_GAP) / count);
    }

    /** Left edge of plate {@code i} of {@code count}: the row is centred on the board. */
    public static int plateX(int i, int count) {
        int pw = plateW(count);
        int row = count * pw + Math.max(0, count - 1) * PLATE_GAP;
        return (W - row) / 2 + i * (pw + PLATE_GAP);
    }

    /** The plate under {@code (x, y)}, relative to the board, or -1. The lifted plate's extra strip counts. */
    public static int plateAt(double x, double y, int count) {
        if (y < PLATES_Y - PLATE_LIFT || y >= PLATES_Y + PLATE_H) return -1;
        for (int i = 0; i < count; i++) {
            int px = plateX(i, count);
            if (x >= px && x < px + plateW(count)) return i;
        }
        return -1;
    }

    public static int declareX() {
        return W - PAD - DONE_W - 6 - DECLARE_W;
    }

    public static int doneX() {
        return W - PAD - DONE_W;
    }

    /** Left column (the path) and right column (what it asks) under the plates. */
    public static int leftColumnW() {
        return (W - 2 * PAD - COLUMN_GAP) / 2;
    }

    public static int rightColumnX() {
        return PAD + leftColumnW() + COLUMN_GAP;
    }
}
