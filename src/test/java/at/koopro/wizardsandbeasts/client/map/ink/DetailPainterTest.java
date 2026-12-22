package at.koopro.wizardsandbeasts.client.map.ink;

import at.koopro.wizardsandbeasts.map.chart.MapGlyph;
import at.koopro.wizardsandbeasts.map.chart.MapSheet;
import at.koopro.wizardsandbeasts.map.chart.MapStorey;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** The close view is cut into pages that are painted apart from each other; nobody may see where. */
class DetailPainterTest {

    /** Blocks on one page held closest. */
    private static final int PAGE = InkPage.SIZE / 4;

    /** A gallery running east through several pages: floor from z 4 to 9, walls either side. */
    private static final DetailSource GALLERY = new DetailSource() {
        @Override
        public byte surface(int x, int z) {
            return MapGlyph.UNKNOWN;
        }

        @Override
        public byte plan(MapStorey storey, int x, int z) {
            if (storey != MapStorey.GROUND || z < 3 || z > 10) {
                return MapGlyph.UNKNOWN;
            }
            return z == 3 || z == 10 ? MapGlyph.WALL : MapGlyph.FLOOR;
        }

        @Override
        public short height(int x, int z) {
            return MapSheet.NO_HEIGHT;
        }
    };

    private static final DetailSource NOTHING = new DetailSource() {
        @Override
        public byte surface(int x, int z) {
            return MapGlyph.UNKNOWN;
        }

        @Override
        public byte plan(MapStorey storey, int x, int z) {
            return MapGlyph.UNKNOWN;
        }

        @Override
        public short height(int x, int z) {
            return MapSheet.NO_HEIGHT;
        }
    };

    @Test
    void whatNobodyHasSeenStaysBarePaper() {
        for (int pixel : DetailPainter.paint(NOTHING, MapStorey.GROUND, 4, 0, 0).pixels()) {
            assertEquals(MapInk.NONE, pixel);
        }
    }

    @Test
    void aWallRunsOnAcrossTheEdgeOfAPage() {
        for (int scale : new int[]{4, 2}) {
            int[] left = DetailPainter.paint(GALLERY, MapStorey.GROUND, scale, 0, 0).pixels();
            int[] right = DetailPainter.paint(GALLERY, MapStorey.GROUND, scale, 1, 0).pixels();
            int inked = 0;
            for (int y = 0; y < InkPage.SIZE; y++) {
                boolean before = left[y * InkPage.SIZE + InkPage.SIZE - 1] == MapInk.INK;
                boolean after = right[y * InkPage.SIZE] == MapInk.INK;
                assertEquals(before, after, "row " + y + " at " + scale + " pixels a block");
                inked += before ? 1 : 0;
            }
            assertNotEquals(0, inked, "both walls are drawn at " + scale + " pixels a block");
        }
    }

    @Test
    void theSameFloorIsAlwaysDrawnTheSame() {
        assertArrayEquals(DetailPainter.paint(GALLERY, MapStorey.GROUND, 4, 0, 0).pixels(),
                DetailPainter.paint(GALLERY, MapStorey.GROUND, 4, 0, 0).pixels());
    }

    @Test
    void anotherFloorIsNotDrawnAsThisOne() {
        int[] upper = DetailPainter.paint(GALLERY, MapStorey.UPPER, 4, 0, 0).pixels();
        for (int z = 0; z < PAGE * 4; z++) {
            assertNotEquals(MapInk.INK, upper[z * InkPage.SIZE + 40], "row " + z);
        }
    }
}
