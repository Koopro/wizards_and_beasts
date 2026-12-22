package at.koopro.wizardsandbeasts.map.chart;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The close view's save and wire format, and the rules by which one look replaces another. */
class MapSheetTest {

    private static MapSheet full(long seed) {
        Random random = new Random(seed);
        byte[] surface = new byte[MapSheet.CELLS];
        for (int i = 0; i < surface.length; i++) {
            surface[i] = (byte) (1 + random.nextInt(9));
        }
        short[] heights = new short[MapSheet.HEIGHT_SIDE * MapSheet.HEIGHT_SIDE];
        for (int i = 0; i < heights.length; i++) {
            heights[i] = (short) (random.nextInt(384) - 64);
        }
        MapSheet sheet = new MapSheet();
        sheet.setSurface(surface, heights);
        for (MapStorey storey : MapStorey.values()) {
            sheet.openPlan(storey, 60 + storey.ordinal() * 10, 3);
            for (int i = 0; i < MapSheet.CELLS; i++) {
                sheet.setPlan(storey, i & 15, i >> 4, (byte) (20 + random.nextInt(6)));
            }
        }
        for (int i = 0; i < MapSheet.MAX_LABELS; i++) {
            sheet.addLabel(new MapSheet.Label(MapStorey.byId(i % 3), -i, i * 1000, i % 2 == 0,
                    i + "x".repeat(MapSheet.MAX_LABEL_LENGTH - 1)));
        }
        return sheet;
    }

    @Test
    void packedAndReadBackItIsTheSameSheet() {
        MapSheet sheet = full(7);
        MapSheet back = MapSheet.unpack(sheet.pack());
        assertNotNull(back);
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                assertEquals(sheet.surface(x, z), back.surface(x, z));
                assertEquals(sheet.height(x, z), back.height(x, z));
                for (MapStorey storey : MapStorey.values()) {
                    assertEquals(sheet.plan(storey, x, z), back.plan(storey, x, z));
                }
            }
        }
        assertEquals(sheet.labels(), back.labels());
        assertArrayEquals(sheet.pack(), back.pack());
    }

    @Test
    void theFullestSheetStillFitsItsPacket() {
        assertTrue(full(3).pack().length < 8192);
    }

    @Test
    void anythingCutOffIsRefusedWhole() {
        byte[] packed = full(11).pack();
        for (int length : new int[]{0, 1, 2, packed.length / 4, packed.length / 2}) {
            assertNull(MapSheet.unpack(Arrays.copyOf(packed, length)), "cut to " + length);
        }
    }

    @Test
    void theFirstByteSaysWhetherTheCountryIsDrawn() {
        MapSheet rooms = new MapSheet();
        rooms.openPlan(MapStorey.BELOW, 20, 8);
        assertFalse(MapSheet.packedHasSurface(rooms.pack()));
        assertTrue(MapSheet.packedHasSurface(full(1).pack()));
    }

    @Test
    void worldCoordinatesFindTheirCellOnBothSidesOfZero() {
        MapSheet sheet = new MapSheet();
        sheet.openPlan(MapStorey.GROUND, 64, 3);
        sheet.setPlan(MapStorey.GROUND, -1, -16, MapGlyph.DOOR);
        assertEquals(MapGlyph.DOOR, sheet.plan(MapStorey.GROUND, 15, 0));
    }

    @Test
    void aNewLookFromAboveKeepsTheMouthOfACave() {
        MapSheet sheet = new MapSheet();
        byte[] meadow = new byte[MapSheet.CELLS];
        Arrays.fill(meadow, MapGlyph.GROUND);
        short[] flat = new short[16];
        assertTrue(sheet.setSurface(meadow.clone(), flat));
        assertTrue(sheet.markCave(5, 5));
        assertFalse(sheet.markCave(7, 7), "one mouth is drawn once");
        assertFalse(sheet.setSurface(meadow.clone(), flat), "nothing has changed");
        assertEquals(MapGlyph.CAVE, sheet.surface(5, 5));
    }

    @Test
    void anotherStoreyOfTheTowerReplacesTheOneBefore() {
        MapSheet sheet = new MapSheet();
        sheet.openPlan(MapStorey.UPPER, 80, 3);
        sheet.setPlan(MapStorey.UPPER, 1, 1, MapGlyph.FLOOR);
        sheet.addLabel(new MapSheet.Label(MapStorey.UPPER, 1, 1, false, "Attic"));
        assertFalse(sheet.openPlan(MapStorey.UPPER, 82, 3), "two steps up is the same floor");
        assertEquals(MapGlyph.FLOOR, sheet.plan(MapStorey.UPPER, 1, 1));
        assertTrue(sheet.openPlan(MapStorey.UPPER, 90, 3));
        assertEquals(MapGlyph.UNKNOWN, sheet.plan(MapStorey.UPPER, 1, 1));
        assertEquals(List.of(), sheet.labels());
    }

    @Test
    void aNameStandsOnceOnEachFloor() {
        MapSheet sheet = new MapSheet();
        sheet.addLabel(new MapSheet.Label(MapStorey.GROUND, 1, 1, false, "Ollivanders"));
        sheet.addLabel(new MapSheet.Label(MapStorey.GROUND, 4, 1, false, "Ollivanders"));
        sheet.addLabel(new MapSheet.Label(MapStorey.UPPER, 4, 1, false, "Ollivanders"));
        assertEquals(2, sheet.labels().size());
        assertFalse(sheet.addLabel(new MapSheet.Label(MapStorey.GROUND, 1, 1, false, " ")));
    }

    @Test
    void floorsAreCountedFromTheGround() {
        assertEquals(MapStorey.GROUND, MapStorey.of(64, 64));
        assertEquals(MapStorey.GROUND, MapStorey.of(67, 64), "a raised shop floor");
        assertEquals(MapStorey.UPPER, MapStorey.of(68, 64));
        assertEquals(MapStorey.GROUND, MapStorey.of(62, 64), "two steps down to a door");
        assertEquals(MapStorey.BELOW, MapStorey.of(61, 64));
    }

    @Test
    void theBookForgetsTheSheetLongestUntouched() {
        MapSheetBook book = new MapSheetBook();
        byte[] blank = new MapSheet().pack();
        for (int i = 0; i < MapSheetBook.MAX_SHEETS; i++) {
            book.putPacked(MapSheetBook.key(i, -i), blank);
        }
        book.putPacked(MapSheetBook.key(0, 0), blank);
        book.putPacked(MapSheetBook.key(-7, 3), blank);
        assertEquals(MapSheetBook.MAX_SHEETS, book.size());
        assertNotNull(book.packed(MapSheetBook.key(0, 0)), "touched again, so it stays");
        assertNull(book.packed(MapSheetBook.key(1, -1)));
        assertEquals(-7, MapSheetBook.keyX(MapSheetBook.key(-7, 3)));
        assertEquals(3, MapSheetBook.keyZ(MapSheetBook.key(-7, 3)));
    }
}
