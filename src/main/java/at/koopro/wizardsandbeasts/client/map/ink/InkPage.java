package at.koopro.wizardsandbeasts.client.map.ink;

/**
 * A square of the drawing, addressed in the coordinates of the whole drawing.
 *
 * <p>Everything drawn on one page is drawn the same on its neighbour, because both use the same coordinates and each
 * keeps only what falls on it. That is all it takes for a tree to stand across the edge of two pages.
 */
public final class InkPage {

    public static final int SIZE = 128;

    private final int left;
    private final int top;
    private final int[] pixels = new int[SIZE * SIZE];

    public InkPage(int pageX, int pageZ) {
        left = pageX * SIZE;
        top = pageZ * SIZE;
    }

    public int left() {
        return left;
    }

    public int top() {
        return top;
    }

    public int[] pixels() {
        return pixels;
    }

    public void dot(int x, int y, int colour) {
        int px = x - left;
        int py = y - top;
        if (px >= 0 && py >= 0 && px < SIZE && py < SIZE) {
            pixels[py * SIZE + px] = colour;
        }
    }

    public int at(int x, int y) {
        int px = x - left;
        int py = y - top;
        return px >= 0 && py >= 0 && px < SIZE && py < SIZE ? pixels[py * SIZE + px] : MapInk.NONE;
    }

    /** Fills the half-open rectangle. */
    public void fill(int x0, int y0, int x1, int y1, int colour) {
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                dot(x, y, colour);
            }
        }
    }

    /** Outlines the half-open rectangle. */
    public void box(int x0, int y0, int x1, int y1, int colour) {
        fill(x0, y0, x1, y0 + 1, colour);
        fill(x0, y1 - 1, x1, y1, colour);
        fill(x0, y0, x0 + 1, y1, colour);
        fill(x1 - 1, y0, x1, y1, colour);
    }

    public void line(int x0, int y0, int x1, int y1, int colour) {
        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int error = dx + dy;
        int x = x0;
        int y = y0;
        while (true) {
            dot(x, y, colour);
            if (x == x1 && y == y1) {
                return;
            }
            int twice = 2 * error;
            if (twice >= dy) {
                error += dy;
                x += sx;
            }
            if (twice <= dx) {
                error += dx;
                y += sy;
            }
        }
    }

    /** Clears the inside of a triangle standing on a level base and draws nothing: what is behind it goes. */
    public void clearPeak(int x0, int x1, int baseY, int peakX, int peakY) {
        int rise = Math.max(1, baseY - peakY);
        for (int y = peakY; y <= baseY; y++) {
            double down = (y - peakY) / (double) rise;
            int from = (int) Math.round(peakX + (x0 - peakX) * down);
            int to = (int) Math.round(peakX + (x1 - peakX) * down);
            fill(from, y, to + 1, y + 1, MapInk.NONE);
        }
    }

    /** Stamps rows of a small drawing: {@code #} ink, {@code +} thin, {@code -} faint, {@code o} clear, space nothing. */
    public void stamp(int x, int y, String... rows) {
        for (int j = 0; j < rows.length; j++) {
            String row = rows[j];
            for (int i = 0; i < row.length(); i++) {
                switch (row.charAt(i)) {
                    case '#' -> dot(x + i, y + j, MapInk.INK);
                    case '+' -> dot(x + i, y + j, MapInk.THIN);
                    case '-' -> dot(x + i, y + j, MapInk.FAINT);
                    case 'o' -> dot(x + i, y + j, MapInk.NONE);
                    default -> {
                    }
                }
            }
        }
    }
}
