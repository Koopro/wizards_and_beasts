package at.koopro.wizardsandbeasts.client.map;

/**
 * Where on the parchment the reader is looking and how close.
 *
 * <p>Split out of the screen because it is pure arithmetic: the turn from world to page is the one thing most likely
 * to be wrong by one, and it can be tested without a game.
 *
 * <p>The middle is held in world blocks. The five distances are fixed because the drawing is made of whole pixels: at
 * four and two pixels a block the map is the close view, from one pixel a block it is the country.
 */
public final class MapView {

    /** Pixels a block, nearest first. */
    private static final double[] SCALES = {4, 2, 1, 0.5, 0.25};
    /** The first distance that shows the country instead of the blocks. */
    public static final int COUNTRY = 2;

    private double middleX;
    private double middleZ;
    private int zoom;
    private int x;
    private int y;
    private int w = 1;
    private int h = 1;

    public void setViewport(int left, int top, int width, int height) {
        x = left;
        y = top;
        w = Math.max(1, width);
        h = Math.max(1, height);
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public int w() {
        return w;
    }

    public int h() {
        return h;
    }

    public boolean contains(double px, double py) {
        return px >= x && py >= y && px < x + w && py < y + h;
    }

    public double middleX() {
        return middleX;
    }

    public double middleZ() {
        return middleZ;
    }

    public void lookAt(double worldX, double worldZ) {
        middleX = worldX;
        middleZ = worldZ;
    }

    public int zoom() {
        return zoom;
    }

    public void setZoom(int level) {
        zoom = Math.clamp(level, 0, SCALES.length - 1);
    }

    public boolean isCountry() {
        return zoom >= COUNTRY;
    }

    public double scale() {
        return SCALES[zoom];
    }

    /** Pixels a chunk, which the country is drawn by. */
    public int chunkScale() {
        return (int) (SCALES[zoom] * 16);
    }

    /** One step closer or further with the block under the cursor staying under it. */
    public void zoomAbout(double px, double py, int step) {
        double worldX = worldX(px);
        double worldZ = worldZ(py);
        setZoom(zoom + step);
        middleX += worldX - worldX(px);
        middleZ += worldZ - worldZ(py);
    }

    public void drag(double dx, double dy) {
        middleX -= dx / scale();
        middleZ -= dy / scale();
    }

    /** Pixel of the whole drawing that lies in the upper left corner of the page. */
    public int originX() {
        return (int) Math.floor(middleX * scale()) - w / 2;
    }

    public int originY() {
        return (int) Math.floor(middleZ * scale()) - h / 2;
    }

    public int pageX(double worldX) {
        return x + (int) Math.floor(worldX * scale()) - originX();
    }

    public int pageY(double worldZ) {
        return y + (int) Math.floor(worldZ * scale()) - originY();
    }

    public double worldX(double px) {
        return (px - x + originX()) / scale();
    }

    public double worldZ(double py) {
        return (py - y + originY()) / scale();
    }
}
