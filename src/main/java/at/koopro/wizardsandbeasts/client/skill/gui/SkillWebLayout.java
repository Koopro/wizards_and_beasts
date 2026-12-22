package at.koopro.wizardsandbeasts.client.skill.gui;

/**
 * Where everything on the skill web stands: the paths on the left, the chart in the middle, the chosen path's card on
 * the right. Pure numbers, so a test can hold it to every window size.
 *
 * <p>Below {@link #CARD_BESIDE_MIN} the card has no column of its own. It opens over the chart instead, from a button
 * under the paths ({@link #cardBeside} says which).
 */
public record SkillWebLayout(Rect panel, Rect paths, Rect chart, Rect card, int headerY, int rowsY, int rowH,
                             int pointsY, int hintY, boolean cardBeside) {

    public record Rect(int x, int y, int w, int h) {
        public int right() { return x + w; }
        public int bottom() { return y + h; }

        public boolean contains(double px, double py) {
            return px >= x && px < right() && py >= y && py < bottom();
        }
    }

    /** The sheet never grows past this, however large the window. */
    public static final int MAX_W = 632;
    public static final int MAX_H = 352;
    /** Sheet width from which the card stands beside the chart. */
    public static final int CARD_BESIDE_MIN = 470;
    /** Paper kept clear between the sheet's double border and what is written on it. */
    public static final int INSET = 10;
    public static final int HEADER_H = 16;
    private static final int GAP = 8;
    private static final int WINDOW_MARGIN = 4;
    /** The hint line under the chart. */
    private static final int HINT_H = 16;
    /** Points to spend, points earned, and the button that opens the card in a small window. */
    public static final int POINTS_H = 30;
    public static final int CARD_BUTTON_H = 16;
    public static final int ROW_MAX = 27;
    /** From here a row has its bar under its name with the count beside it; below, name and count share a line. */
    public static final int ROW_ROOMY = 23;
    public static final int ROW_MIN = 14;

    /** @param paths how many paths the list shows; 0 for a web without builds (goblins, elves), which has no card */
    public static SkillWebLayout of(int screenW, int screenH, int paths) {
        int w = Math.min(screenW - 2 * WINDOW_MARGIN, MAX_W);
        int h = Math.min(screenH - 2 * WINDOW_MARGIN, MAX_H);
        Rect panel = new Rect((screenW - w) / 2, (screenH - h) / 2, w, h);
        int left = panel.x() + INSET;
        int right = panel.right() - INSET;
        int bottom = panel.bottom() - INSET;
        int headerY = panel.y() + INSET;
        int top = headerY + HEADER_H + 5;

        int pathsW = Math.clamp(w * 19L / 100, 84, 120);
        boolean beside = paths > 0 && w >= CARD_BESIDE_MIN;
        int cardW = beside ? Math.clamp(w / 4, 124, 154) : 0;

        int chartX = left + pathsW + GAP;
        int chartRight = beside ? right - cardW - GAP - 2 : right;
        Rect chart = new Rect(chartX, top, chartRight - chartX, bottom - HINT_H - top + 4);
        Rect card = beside
                ? new Rect(right - cardW, headerY, cardW, bottom - headerY)
                : chart;

        int pointsH = POINTS_H + (paths > 0 && !beside ? CARD_BUTTON_H + 2 : 0);
        int rowsY = top + 2;
        int room = bottom - pointsH - rowsY;
        int rowH = paths == 0 ? 0 : Math.clamp(room / paths, ROW_MIN, ROW_MAX);
        int pointsY = rowsY + rowH * paths + 3;
        return new SkillWebLayout(panel, new Rect(left, headerY, pathsW, bottom - headerY), chart, card,
                headerY, rowsY, rowH, pointsY, chart.bottom() + 5, beside);
    }

    public Rect row(int index) {
        return new Rect(paths.x(), rowsY + index * rowH, paths.w(), rowH);
    }

    public boolean roomyRows() {
        return rowH >= ROW_ROOMY;
    }
}
