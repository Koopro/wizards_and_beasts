package at.koopro.wizardsandbeasts.client.map.ink;

import at.koopro.wizardsandbeasts.map.MapRelief;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Draws the country view: coasts and rivers as lines, mountains, woods and grass as single small drawings, and the
 * places somebody has found.
 *
 * <p>The drawings keep their size whatever the scale, so zooming out shows fewer of them for the same land, the way a
 * person would draw it.
 */
public final class CountryPainter {

    private static final int MARGIN = 28;
    /** Pixels one tree may take up, and one mountain. */
    private static final int WOOD_GRID = 9;
    private static final int PEAK_GRID_X = 20;
    private static final int PEAK_GRID_Y = 14;
    private static final int NAME_HEIGHT = 15;

    private final CountrySource source;
    private final int scale;
    private final InkPage page;
    private final InkField field;

    private record Thing(int x, int y, MapGrowth growth, int peak) {
    }

    private CountryPainter(CountrySource source, int scale, InkPage page) {
        this.source = source;
        this.scale = scale;
        this.page = page;
        this.field = new InkField(page, MARGIN);
    }

    /** @param scale pixels a chunk: 16, 8 or 4 */
    public static InkPage paint(CountrySource source, int scale, int pageX, int pageZ) {
        InkPage page = new InkPage(pageX, pageZ);
        new CountryPainter(source, scale, page).paint();
        return page;
    }

    private int chunk(int pixel) {
        return Math.floorDiv(pixel, scale);
    }

    private boolean isWater(int x, int z) {
        MapRelief relief = source.relief(x, z);
        return relief != null && relief.isWater();
    }

    private void paint() {
        boolean[] water = field.smooth(scale, this::isWater);
        boolean[] known = field.smooth(scale, (x, z) -> source.relief(x, z) != null);
        int[] toWater = field.distance(water, true);
        int[] toLand = field.distance(water, false);
        int[] toBlank = field.distance(known, false);

        for (int y = page.top(); y < page.top() + InkPage.SIZE; y++) {
            for (int x = page.left(); x < page.left() + InkPage.SIZE; x++) {
                int at = field.index(x, y);
                // Where the walk ended the lines break off instead of stopping at a ruled edge.
                if (!known[at] || toBlank[at] < 10 && Math.floorMod(x * 3 + y * 5, 4) != 0) {
                    continue;
                }
                if (!water[at]) {
                    if (toWater[at] <= 1) {
                        page.dot(x, y, MapInk.INK);
                    }
                    continue;
                }
                int out = toLand[at];
                if (out == 4 && Math.floorMod(Math.floorDiv(x, 5), 4) != 0) {
                    page.dot(x, y, MapInk.THIN);
                } else if (out == 9 && Math.floorMod(Math.floorDiv(x, 4), 3) == 0) {
                    page.dot(x, y, MapInk.FAINT);
                } else if (out > 17 && Math.floorMod(y, 13) == 0
                        && Math.floorMod(Math.floorDiv(x, 9) + Math.floorDiv(y, 13) * 2, 5) == 0) {
                    page.dot(x, y, MapInk.FAINT);
                }
            }
        }

        List<Thing> things = new ArrayList<>();
        gatherPeaks(things, toWater, toBlank);
        gatherGrowth(things, toWater, toBlank);
        things.sort(Comparator.comparingInt(Thing::y).thenComparingInt(Thing::x));
        for (Thing thing : things) {
            draw(thing);
        }
        for (CountrySource.Place place : source.places()) {
            place.drawing().draw(page, place.x(), place.y());
        }
    }

    /** The same number for the same spot of the drawing, whichever page asks. */
    private static int chance(int x, int y, int salt) {
        int h = x * 0x2C1B3C6D + y * 0x297A2D39 + salt * 0x1B873593;
        h = (h ^ (h >>> 15)) * 0x85EBCA6B;
        h = (h ^ (h >>> 13)) * 0xC2B2AE35;
        return (h ^ (h >>> 16)) & 0x7FFFFFFF;
    }

    private boolean nearPlace(int x, int y, int halfWidth) {
        for (CountrySource.Place place : source.places()) {
            int half = Math.max(place.drawing().halfWidth(), place.nameWidth() / 2 + 3) + halfWidth;
            int below = place.nameWidth() > 0 ? NAME_HEIGHT + 12 : 10;
            if (Math.abs(x - place.x()) <= half && y > place.y() - place.drawing().height() - 2 && y < place.y() + below) {
                return true;
            }
        }
        return false;
    }

    private void gatherPeaks(List<Thing> out, int[] toWater, int[] toBlank) {
        int x0 = Math.floorDiv(page.left() - 20, PEAK_GRID_X);
        int x1 = Math.floorDiv(page.left() + InkPage.SIZE + 20, PEAK_GRID_X);
        int y0 = Math.floorDiv(page.top() - 4, PEAK_GRID_Y);
        int y1 = Math.floorDiv(page.top() + InkPage.SIZE + 22, PEAK_GRID_Y);
        for (int gy = y0; gy <= y1; gy++) {
            for (int gx = x0; gx <= x1; gx++) {
                int dice = chance(gx, gy, 1);
                int x = gx * PEAK_GRID_X + (Math.floorMod(gy, 2) == 0 ? 0 : PEAK_GRID_X / 2) + dice % 7 - 3
                        + PEAK_GRID_X / 2;
                int y = gy * PEAK_GRID_Y + (dice >> 4) % 6 + 4;
                MapRelief relief = source.relief(chunk(x), chunk(y - 4));
                if (relief != MapRelief.MOUNTAIN && relief != MapRelief.PEAK && relief != MapRelief.HILL) {
                    continue;
                }
                int at = field.index(x, y);
                if (toWater[at] < 9 || toBlank[at] < 6 || nearPlace(x, y, 9)) {
                    continue;
                }
                if (relief == MapRelief.HILL) {
                    // Low hills share the ground with what grows on them: only every other one is drawn.
                    if ((dice >> 9) % 5 < 2) {
                        out.add(new Thing(x, y, MapGrowth.BARE, 0));
                    }
                } else {
                    out.add(new Thing(x, y, MapGrowth.BARE, (relief == MapRelief.PEAK ? 11 : 9) + (dice >> 12) % 3));
                }
            }
        }
    }

    private void gatherGrowth(List<Thing> out, int[] toWater, int[] toBlank) {
        int x0 = Math.floorDiv(page.left() - 14, WOOD_GRID);
        int x1 = Math.floorDiv(page.left() + InkPage.SIZE + 14, WOOD_GRID);
        int y0 = Math.floorDiv(page.top() - 6, WOOD_GRID);
        int y1 = Math.floorDiv(page.top() + InkPage.SIZE + 16, WOOD_GRID);
        for (int gy = y0; gy <= y1; gy++) {
            for (int gx = x0; gx <= x1; gx++) {
                int dice = chance(gx, gy, 2);
                int x = gx * WOOD_GRID + dice % 5 + 2;
                int y = gy * WOOD_GRID + (dice >> 4) % 5 + 2;
                MapRelief relief = source.relief(chunk(x), chunk(y));
                if (relief == null || relief.isWater() || relief == MapRelief.MOUNTAIN || relief == MapRelief.PEAK) {
                    continue;
                }
                MapGrowth growth = source.growth(chunk(x), chunk(y));
                if ((dice >> 9) % 100 >= share(growth)) {
                    continue;
                }
                int at = field.index(x, y);
                if (toWater[at] < 8 || toBlank[at] < 6 || nearPlace(x, y, 4)) {
                    continue;
                }
                out.add(new Thing(x, y, growth, 0));
            }
        }
    }

    /** Of a hundred spots, how many carry the drawing. */
    private static int share(MapGrowth growth) {
        return switch (growth) {
            case TREES, PINES -> 68;
            case MUSHROOMS, SPIRES -> 30;
            case OPEN_TREES -> 12;
            case REEDS -> 16;
            case DUNES -> 9;
            case TUFTS -> 6;
            case BARE -> 0;
        };
    }

    private void draw(Thing thing) {
        int x = thing.x();
        int y = thing.y();
        if (thing.peak() > 0) {
            peak(x, y, thing.peak());
            return;
        }
        switch (thing.growth()) {
            case TREES, OPEN_TREES -> page.stamp(x - 3, y - 8,
                    "  ###  ",
                    " #ooo# ",
                    "#ooo+o#",
                    "#ooo+o#",
                    "#ooo+o#",
                    " #ooo# ",
                    "  ###  ",
                    "   #   ",
                    "   #  -");
            case PINES -> page.stamp(x - 3, y - 9,
                    "   #   ",
                    "   #   ",
                    "  #o#  ",
                    "  #+#  ",
                    " #o+o# ",
                    " #o+o# ",
                    " #o+o# ",
                    "#oo+oo#",
                    "#######",
                    "   #   ");
            case TUFTS -> page.stamp(x - 4, y - 2,
                    "-   -   -",
                    " -  -  - ",
                    " -  -  - ");
            case REEDS -> page.stamp(x - 4, y - 5,
                    "  +   +  ",
                    "  #   +  ",
                    "+ # + #  ",
                    "# + # # +",
                    "+ + + + +",
                    "---------");
            case DUNES -> page.stamp(x - 7, y - 3,
                    "    ----       ",
                    "  --    --     ",
                    " -        --   ",
                    "-           ---");
            case MUSHROOMS -> page.stamp(x - 4, y - 6,
                    "  #####  ",
                    " #oo+oo# ",
                    "#oo+oo+o#",
                    "#########",
                    "   #o#   ",
                    "   #o#   ",
                    "   ###   ");
            case SPIRES -> page.stamp(x - 3, y - 8,
                    "  #    ",
                    "  #    ",
                    " #o# # ",
                    " #o# # ",
                    " #+##o#",
                    "#o+##+#",
                    "#o+##+#",
                    "#######");
            // A low hill: one stroke over the ground.
            case BARE -> page.stamp(x - 8, y - 4,
                    "      ++++       ",
                    "   +++    ++     ",
                    "  +         +    ",
                    " +           ++  ",
                    "+              ++");
        }
    }

    private void peak(int x, int y, int r) {
        int top = y - r - 2;
        page.clearPeak(x - r, x + r, y, x - 1, top);
        page.line(x - r, y, x - r / 2, y - r / 2 - 2, MapInk.INK);
        page.line(x - r / 2, y - r / 2 - 2, x - 1, top, MapInk.INK);
        page.line(x - 1, top, x + r / 3, y - r / 2 - 3, MapInk.INK);
        page.line(x + r / 3, y - r / 2 - 3, x + r, y, MapInk.INK);
        for (int t = 0; t < 3; t++) {
            page.line(x + 1 + t * 2, y - r + 3 + t * 3, x - 1 + t * 3, y - 3 + t, MapInk.THIN);
        }
    }
}
