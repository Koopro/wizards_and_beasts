package at.koopro.wizardsandbeasts.client.skill;

import at.koopro.wizardsandbeasts.client.skill.gui.NodeLabels;
import at.koopro.wizardsandbeasts.client.skill.gui.SkillWebLayout;
import at.koopro.wizardsandbeasts.client.skill.gui.SkillWebLayout.Rect;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The skill web's three columns at every window size the game offers, and the names' free spots. */
class SkillWebLayoutTest {

    private static final int PATHS = 7;
    private static final int[][] WINDOWS = {{320, 240}, {427, 240}, {480, 270}, {640, 360}, {960, 540}, {1280, 720}};

    @Test
    void everythingStaysOnTheSheetAndApart() {
        for (int[] window : WINDOWS) {
            SkillWebLayout l = SkillWebLayout.of(window[0], window[1], PATHS);
            String at = window[0] + "x" + window[1] + ": " + l;
            for (Rect part : new Rect[]{l.paths(), l.chart(), l.card()}) {
                assertTrue(part.x() >= l.panel().x() + 5 && part.right() <= l.panel().right() - 5
                        && part.y() >= l.panel().y() + 5 && part.bottom() <= l.panel().bottom() - 5, at);
            }
            assertTrue(l.paths().right() < l.chart().x(), at);
            if (l.cardBeside()) {
                assertTrue(l.chart().right() < l.card().x(), at);
            }
            assertTrue(l.hintY() + 8 <= l.panel().bottom() - 5, at);
            // Three buttons, a search field worth typing in, and "Start over".
            assertTrue(l.chart().w() >= 190, at);
        }
    }

    @Test
    void theWholeListAndThePointsFit() {
        for (int[] window : WINDOWS) {
            SkillWebLayout l = SkillWebLayout.of(window[0], window[1], PATHS);
            String at = window[0] + "x" + window[1] + ": " + l;
            assertTrue(l.rowH() >= SkillWebLayout.ROW_MIN, at);
            assertTrue(l.row(PATHS - 1).bottom() <= l.pointsY(), at);
            int foot = l.cardBeside() ? l.paths().bottom() : l.paths().bottom() - SkillWebLayout.CARD_BUTTON_H;
            assertTrue(l.pointsY() + 21 <= foot, at);
        }
    }

    @Test
    void theCardStandsBesideTheChartOnlyWhereThereIsRoom() {
        assertFalse(SkillWebLayout.of(427, 240, PATHS).cardBeside());
        assertTrue(SkillWebLayout.of(480, 270, PATHS).cardBeside());
        assertFalse(SkillWebLayout.of(640, 360, 0).cardBeside(), "a web without builds has no card");
    }

    @Test
    void namesNeverLieOverEachOther() {
        NodeLabels labels = new NodeLabels(0, 0, 200, 100);
        labels.keepClear(100, 50, 5);
        assertEquals(58, labels.place(100, 50, 5, 40).y(), "under its star first");
        assertEquals(34, labels.place(100, 50, 5, 40).y(), "then above it");
        for (int i = 0; i < 9; i++) {
            labels.place(100, 50, 5, 40);
        }
        assertNull(labels.place(100, 50, 5, 40), "left out rather than written over another");
    }

    @Test
    void aNameAtTheEdgeIsMovedInboard() {
        NodeLabels.Spot spot = new NodeLabels(0, 0, 200, 100).place(198, 50, 5, 60);
        assertNotNull(spot);
        assertTrue(spot.x() + spot.w() <= 200);
    }
}
