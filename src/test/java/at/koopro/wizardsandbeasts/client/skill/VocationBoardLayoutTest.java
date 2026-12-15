package at.koopro.wizardsandbeasts.client.skill;

import at.koopro.wizardsandbeasts.client.skill.gui.VocationBoardLayout;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The vocation board: plates in a row inside the vellum, each clickable where it is drawn, the controls apart. */
class VocationBoardLayoutTest {

    @Test
    void sevenPlatesFitWithRoomForTheirNames() {
        for (int n = 1; n <= 9; n++) {
            int first = VocationBoardLayout.plateX(0, n);
            int last = VocationBoardLayout.plateX(n - 1, n) + VocationBoardLayout.plateW(n);
            assertTrue(first >= VocationBoardLayout.PAD && last <= VocationBoardLayout.W - VocationBoardLayout.PAD,
                    n + " plates leave the board");
        }
        // The seven shipped vocations: "Beastmaster" is about 60px in the vanilla font.
        assertTrue(VocationBoardLayout.plateW(7) >= 60, "plate width " + VocationBoardLayout.plateW(7));
    }

    @Test
    void eachPlateIsFoundWhereItIsDrawn() {
        int n = 7;
        for (int i = 0; i < n; i++) {
            int x = VocationBoardLayout.plateX(i, n);
            assertEquals(i, VocationBoardLayout.plateAt(x, VocationBoardLayout.PLATES_Y, n));
            assertEquals(i, VocationBoardLayout.plateAt(x + VocationBoardLayout.plateW(n) - 1,
                    VocationBoardLayout.PLATES_Y + VocationBoardLayout.PLATE_H - 1, n));
        }
        int gapX = VocationBoardLayout.plateX(0, n) + VocationBoardLayout.plateW(n);
        assertEquals(-1, VocationBoardLayout.plateAt(gapX, VocationBoardLayout.PLATES_Y + 10, n));
        assertEquals(-1, VocationBoardLayout.plateAt(VocationBoardLayout.plateX(0, n), VocationBoardLayout.DETAIL_Y, n));
    }

    @Test
    void theControlsSitBelowTheRecordAndApart() {
        assertTrue(VocationBoardLayout.declareX() + VocationBoardLayout.DECLARE_W < VocationBoardLayout.doneX());
        assertTrue(VocationBoardLayout.BUTTON_Y + VocationBoardLayout.BUTTON_H <= VocationBoardLayout.H - 8);
        assertTrue(VocationBoardLayout.DETAIL_Y > VocationBoardLayout.PLATES_Y + VocationBoardLayout.PLATE_H);
        // Name (20), pillar (14), heading (11) and the path's three stages of up to two lines each.
        assertTrue(VocationBoardLayout.DETAIL_Y + 20 + 14 + 11 + 3 * 22 <= VocationBoardLayout.BUTTON_Y + 4);
    }
}
