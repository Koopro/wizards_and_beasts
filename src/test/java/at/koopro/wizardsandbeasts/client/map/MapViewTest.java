package at.koopro.wizardsandbeasts.client.map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The turn from world to page, which is where every off-by-one in a map that can be moved lives.
 *
 * <p>{@link MapView} has no Minecraft in it precisely so this can exist: navigation that feels wrong is nearly
 * impossible to debug through a running game, and nearly trivial to pin down here.
 */
class MapViewTest {

    private static final int FURTHEST = 4;

    private MapView view;

    @BeforeEach
    void setUp() {
        view = new MapView();
        view.setViewport(20, 40, 400, 240);
        view.lookAt(1000, -500);
    }

    @Test
    void whatIsLookedAtLiesInTheMiddle() {
        for (int zoom = 0; zoom <= FURTHEST; zoom++) {
            view.setZoom(zoom);
            assertEquals(20 + 200, view.pageX(1000), "x at distance " + zoom);
            assertEquals(40 + 120, view.pageY(-500), "z at distance " + zoom);
        }
    }

    @Test
    void worldAndPageRoundTripWithinOnePixel() {
        for (int zoom = 0; zoom <= FURTHEST; zoom++) {
            view.setZoom(zoom);
            double pixel = 1 / view.scale();
            for (double at : new double[]{-4000, -1, 0, 1, 1000, 29_999_999}) {
                assertEquals(at, view.worldX(view.pageX(at)), pixel, "x at distance " + zoom);
                assertEquals(at, view.worldZ(view.pageY(at)), pixel, "z at distance " + zoom);
            }
        }
    }

    @Test
    void neighbouringBlocksAreAlwaysTheSameDistanceApart() {
        view.setZoom(0);
        view.lookAt(-0.37, 0.81);
        for (int x = -20; x < 20; x++) {
            assertEquals(4, view.pageX(x + 1) - view.pageX(x), "between block " + x + " and the next");
        }
    }

    @Test
    void draggingMovesThePaperAndNotTheEye() {
        for (int zoom = 0; zoom <= FURTHEST; zoom++) {
            view.setZoom(zoom);
            view.lookAt(1000, -500);
            view.drag(40, -16);
            assertEquals(220 + 40, view.pageX(1000), "distance " + zoom);
            assertEquals(160 - 16, view.pageY(-500), "distance " + zoom);
        }
    }

    @Test
    void theBlockUnderTheCursorStaysThereWhenTheMapComesCloser() {
        view.setZoom(3);
        double x = view.worldX(137);
        double z = view.worldZ(199);
        for (int step = 0; step < 3; step++) {
            view.zoomAbout(137, 199, -1);
            assertEquals(137, view.pageX(x), 1.0);
            assertEquals(199, view.pageY(z), 1.0);
        }
        assertEquals(0, view.zoom());
    }

    @Test
    void thereIsANearestAndAFurthestDistance() {
        view.setZoom(-3);
        assertEquals(4, view.scale());
        assertFalse(view.isCountry());
        view.setZoom(99);
        assertEquals(0.25, view.scale());
        assertTrue(view.isCountry());
        assertEquals(4, view.chunkScale());
    }

    @Test
    void containsIsHalfOpenSoTheFlapAndTheMapDoNotBothClaimAPixel() {
        assertTrue(view.contains(20, 40));
        assertTrue(view.contains(419, 279));
        assertFalse(view.contains(19, 40));
        assertFalse(view.contains(420, 40));
        assertFalse(view.contains(20, 280));
    }
}
