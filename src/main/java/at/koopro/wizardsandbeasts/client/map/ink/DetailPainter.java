package at.koopro.wizardsandbeasts.client.map.ink;

import at.koopro.wizardsandbeasts.map.chart.MapGlyph;
import at.koopro.wizardsandbeasts.map.chart.MapSheet;
import at.koopro.wizardsandbeasts.map.chart.MapStorey;

/**
 * Draws the close view: rooms as a floor plan, and open country with its shores, contour lines and single trees.
 *
 * <p>Works on one {@link InkPage} at a time at four or two pixels a block. Blocks are square and a pen is not, so
 * water, paths and heights are smoothed over the neighbouring blocks before a line is drawn along their edge; rooms
 * keep their corners.
 */
public final class DetailPainter {

    /** Pixels drawn beyond the page so that distances and crowns at its edge come out like on the next page. */
    private static final int MARGIN = 12;
    /** Blocks between two contour lines. */
    private static final int CONTOUR_STEP = 5;
    private static final int FAR = InkField.FAR;

    private final DetailSource source;
    private final int scale;
    private final MapStorey storey;
    private final InkPage page;
    private final InkField field;
    private final int left;
    private final int top;

    private DetailPainter(DetailSource source, MapStorey storey, int scale, InkPage page) {
        this.source = source;
        this.storey = storey;
        this.scale = scale;
        this.page = page;
        this.field = new InkField(page, MARGIN);
        this.left = field.left();
        this.top = field.top();
    }

    /** @param scale pixels a block, 4 or 2 */
    public static InkPage paint(DetailSource source, MapStorey storey, int scale, int pageX, int pageZ) {
        InkPage page = new InkPage(pageX, pageZ);
        DetailPainter painter = new DetailPainter(source, storey, scale, page);
        if (storey == MapStorey.GROUND) {
            painter.paintCountry();
        }
        painter.paintRooms();
        return page;
    }

    private int block(int pixel) {
        return Math.floorDiv(pixel, scale);
    }

    private boolean inRoom(int x, int z) {
        return source.plan(storey, x, z) != MapGlyph.UNKNOWN;
    }

    // -- Open country

    private void paintCountry() {
        int size = field.size();
        boolean[] water = field.smooth(scale, (x, z) -> {
            byte glyph = source.surface(x, z);
            return glyph == MapGlyph.WATER || glyph == MapGlyph.BRIDGE;
        });
        boolean[] path = field.smooth(scale, (x, z) -> source.surface(x, z) == MapGlyph.PATH);
        int[] toWater = field.distance(water, true);
        int[] toLand = field.distance(water, false);
        int[] toPath = field.distance(path, true);
        float[] ground = heights();

        for (int j = 1; j < size; j++) {
            for (int i = 1; i < size; i++) {
                int x = left + i;
                int y = top + j;
                int bx = block(x);
                int bz = block(y);
                byte glyph = source.surface(bx, bz);
                if (glyph == MapGlyph.UNKNOWN || inRoom(bx, bz)) {
                    continue;
                }
                int at = j * size + i;
                if (glyph == MapGlyph.BUILDING) {
                    roof(x, y, bx, bz);
                    continue;
                }
                if (!water[at]) {
                    if (toWater[at] <= 1) {
                        page.dot(x, y, MapInk.INK);
                    } else if (glyph != MapGlyph.BRIDGE && toPath[at] == 1 && Math.floorMod(Math.floorDiv(x, 4), 4) != 0) {
                        page.dot(x, y, MapInk.THIN);
                    } else if (toWater[at] > scale && !path[at] && contour(ground, at)) {
                        page.dot(x, y, MapInk.FAINT);
                    }
                } else if (glyph != MapGlyph.BRIDGE) {
                    if (toLand[at] == 4 && Math.floorMod(Math.floorDiv(x, 5) + Math.floorDiv(y, 5), 3) != 0) {
                        page.dot(x, y, MapInk.THIN);
                    } else if (toLand[at] == 9 && Math.floorMod(Math.floorDiv(x, 4) + Math.floorDiv(y, 4), 3) == 0) {
                        page.dot(x, y, MapInk.FAINT);
                    } else if (toLand[at] > 11 && Math.floorMod(y, 13) == 0
                            && Math.floorMod(Math.floorDiv(x, 9) + Math.floorDiv(y, 13) * 2, 5) == 0) {
                        page.dot(x, y, MapInk.FAINT);
                    }
                }
            }
        }
        paintThings();
    }

    /** Whether the ground passes a whole contour between this pixel and the ones before it. */
    private boolean contour(float[] ground, int at) {
        float here = ground[at];
        float west = ground[at - 1];
        float north = ground[at - field.size()];
        if (Float.isNaN(here) || Float.isNaN(west) || Float.isNaN(north)) {
            return false;
        }
        int level = (int) Math.floor(here / CONTOUR_STEP);
        return level != (int) Math.floor(west / CONTOUR_STEP) || level != (int) Math.floor(north / CONTOUR_STEP);
    }

    /** A house nobody has been in: its outline, and a little hatching inside it. */
    private void roof(int x, int y, int bx, int bz) {
        int edge = FAR;
        int px = Math.floorMod(x, scale);
        int pz = Math.floorMod(y, scale);
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if ((dx != 0 || dz != 0) && source.surface(bx + dx, bz + dz) != MapGlyph.BUILDING
                        && !inRoom(bx + dx, bz + dz)) {
                    edge = Math.min(edge, Math.max(gap(dx, px), gap(dz, pz)));
                }
            }
        }
        if (edge == 1) {
            page.dot(x, y, MapInk.INK);
        } else if (edge <= 4 && Math.floorMod(x + y, 3) == 0) {
            page.dot(x, y, MapInk.FAINT);
        }
    }

    /** Pixels from a pixel in its own block to the neighbouring block on one axis; the first one next to it is 1. */
    private int gap(int direction, int inBlock) {
        return direction == 0 ? 0 : direction < 0 ? inBlock + 1 : scale - inBlock;
    }

    /** Trees, fences, bridges and cave mouths, from the north down so that the nearer one stands in front. */
    private void paintThings() {
        int reach = 3;
        int x0 = block(page.left()) - reach;
        int x1 = block(page.left() + InkPage.SIZE - 1) + reach;
        int z0 = block(page.top()) - reach;
        int z1 = block(page.top() + InkPage.SIZE - 1) + reach;
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                if (inRoom(x, z)) {
                    continue;
                }
                int px = x * scale;
                int py = z * scale;
                switch (source.surface(x, z)) {
                    case MapGlyph.BRIDGE -> {
                        page.fill(px, py, px + scale, py + scale, MapInk.NONE);
                        page.fill(px, py, px + 1, py + scale, MapInk.THIN);
                    }
                    case MapGlyph.FENCE -> post(px, py);
                    case MapGlyph.TREE -> tree(px + scale / 2, py + scale / 2);
                    case MapGlyph.PINE -> pine(px + scale / 2, py + scale / 2);
                    default -> {
                    }
                }
            }
        }
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                if (source.surface(x, z) == MapGlyph.CAVE) {
                    cave(x * scale + scale / 2, z * scale + scale / 2);
                }
            }
        }
    }

    private void post(int px, int py) {
        if (scale >= 4) {
            page.box(px, py, px + scale, py + scale, MapInk.THIN);
        } else {
            page.dot(px, py, MapInk.THIN);
            page.dot(px + 1, py + 1, MapInk.THIN);
        }
    }

    private void tree(int x, int y) {
        if (scale >= 4) {
            page.stamp(x - 4, y - 7,
                    "  ####  ",
                    " #oooo# ",
                    "#oooo+o#",
                    "#oooo+o#",
                    "#oooo+o#",
                    "#oooooo#",
                    " #oooo# ",
                    "  ####  ",
                    "    #   ",
                    "    #   ");
        } else {
            page.stamp(x - 2, y - 4,
                    " ### ",
                    "#oo+#",
                    "#oo+#",
                    " ### ",
                    "  #  ");
        }
    }

    private void pine(int x, int y) {
        if (scale >= 4) {
            page.stamp(x - 4, y - 8,
                    "    #    ",
                    "   #o#   ",
                    "   #o#   ",
                    "  #oo+#  ",
                    "  #oo+#  ",
                    " #ooo+o# ",
                    " #oooo+# ",
                    "#oooooo+#",
                    "#########",
                    "    #    ");
        } else {
            page.stamp(x - 2, y - 4,
                    "  #  ",
                    " #o# ",
                    " #+# ",
                    "#oo+#",
                    "#####");
        }
    }

    private void cave(int x, int y) {
        if (scale >= 4) {
            page.stamp(x - 9, y - 7,
                    "      #######      ",
                    "    ###########    ",
                    "   #############   ",
                    "  ###############  ",
                    "  ###############  ",
                    " ################# ",
                    " ################# ",
                    " ################# ",
                    "###################");
        } else {
            page.stamp(x - 4, y - 4,
                    "  #####  ",
                    " ####### ",
                    " ####### ",
                    " ####### ",
                    "#########");
        }
    }

    // -- Rooms

    private void paintRooms() {
        int x0 = block(page.left()) - 1;
        int x1 = block(page.left() + InkPage.SIZE - 1) + 1;
        int z0 = block(page.top()) - 1;
        int z1 = block(page.top() + InkPage.SIZE - 1) + 1;
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                byte glyph = source.plan(storey, x, z);
                int px = x * scale;
                int py = z * scale;
                switch (glyph) {
                    case MapGlyph.WALL -> wall(x, z);
                    case MapGlyph.FURNITURE -> post(px, py);
                    case MapGlyph.STAIRS -> {
                        page.fill(px, py + scale / 4, px + scale, py + scale / 4 + 1, MapInk.FAINT);
                        if (scale >= 4) {
                            page.fill(px, py + 3, px + scale, py + 4, MapInk.FAINT);
                        }
                    }
                    case MapGlyph.POOL -> page.fill(px + Math.floorMod(z, 2), py + scale / 2,
                            px + scale - 1 + Math.floorMod(z, 2), py + scale / 2 + 1, MapInk.FAINT);
                    default -> {
                    }
                }
            }
        }
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                if (source.plan(storey, x, z) == MapGlyph.DOOR) {
                    door(x * scale, z * scale);
                }
            }
        }
    }

    /** The room's side of a wall is a line; behind it the hand hatches one block deep and stops. */
    private void wall(int bx, int bz) {
        for (int pz = 0; pz < scale; pz++) {
            for (int px = 0; px < scale; px++) {
                int near = FAR;
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if ((dx != 0 || dz != 0) && MapGlyph.isRoom(source.plan(storey, bx + dx, bz + dz))) {
                            near = Math.min(near, Math.max(gap(dx, px), gap(dz, pz)));
                        }
                    }
                }
                int x = bx * scale + px;
                int y = bz * scale + pz;
                if (near == 1) {
                    page.dot(x, y, MapInk.INK);
                } else if (near < scale && Math.floorMod(x + y, 3) == 0) {
                    page.dot(x, y, MapInk.THIN);
                } else if (near == scale && Math.floorMod(x * 7 + y * 3, 11) != 0) {
                    page.dot(x, y, MapInk.FAINT);
                }
            }
        }
    }

    /** A leaf standing open, in the red the holder's own steps are drawn in. */
    private void door(int px, int py) {
        if (scale >= 4) {
            for (int t = 0; t < 6; t++) {
                page.dot(px + t / 2 + 1, py + 3 - t, MapInk.RED);
            }
        } else {
            page.dot(px, py + 1, MapInk.RED);
            page.dot(px + 1, py, MapInk.RED);
            page.dot(px + 1, py - 1, MapInk.RED);
        }
    }

    // -- Heights

    /** Ground height at every pixel, smoothed over the neighbouring 4x4 patches; NaN where one of them is unknown. */
    private float[] heights() {
        int patch = 4 * scale;
        int size = field.size();
        int p0x = Math.floorDiv(left, patch) - 1;
        int p0z = Math.floorDiv(top, patch) - 1;
        int across = size / patch + 4;
        float[] soft = new float[across * across];
        for (int z = 0; z < across; z++) {
            for (int x = 0; x < across; x++) {
                soft[z * across + x] = softHeight(p0x + x, p0z + z);
            }
        }
        float[] out = new float[size * size];
        for (int j = 0; j < size; j++) {
            float v = (top + j + 0.5F) / patch - 0.5F - p0z;
            int z = (int) v;
            float fz = v - z;
            for (int i = 0; i < size; i++) {
                float u = (left + i + 0.5F) / patch - 0.5F - p0x;
                int x = (int) u;
                float fx = u - x;
                float north = soft[z * across + x] * (1 - fx) + soft[z * across + x + 1] * fx;
                float south = soft[(z + 1) * across + x] * (1 - fx) + soft[(z + 1) * across + x + 1] * fx;
                out[j * size + i] = north * (1 - fz) + south * fz;
            }
        }
        return out;
    }

    /** One patch's height, weighted with the known ones around it; a house in the way does not stop the hill. */
    private float softHeight(int px, int pz) {
        float sum = 0;
        float weight = 0;
        int known = 0;
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                short h = source.height((px + dx) * 4, (pz + dz) * 4);
                if (h != MapSheet.NO_HEIGHT) {
                    float w = 1F / (1 + dx * dx + dz * dz);
                    sum += h * w;
                    weight += w;
                    known++;
                }
            }
        }
        return known < 5 ? Float.NaN : sum / weight;
    }
}
