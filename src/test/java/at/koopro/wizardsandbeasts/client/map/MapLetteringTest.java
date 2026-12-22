package at.koopro.wizardsandbeasts.client.map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapLetteringTest {

    @Test
    void noNameIsWrittenOverAnother() {
        MapLettering lettering = new MapLettering(0, 0, 200, 100);
        assertTrue(lettering.take(10, 10, 40, 10));
        assertFalse(lettering.take(45, 15, 40, 10));
        assertTrue(lettering.take(50, 10, 40, 10), "side by side is not over each other");
        assertTrue(lettering.take(10, 20, 40, 10));
    }

    @Test
    void aNameThatWouldRunOffThePageIsNotWritten() {
        MapLettering lettering = new MapLettering(10, 10, 100, 50);
        assertFalse(lettering.take(9, 20, 20, 10));
        assertFalse(lettering.take(95, 20, 20, 10));
        assertTrue(lettering.take(90, 50, 20, 10));
    }

    @Test
    void aRefusedNameLeavesItsPlaceFree() {
        MapLettering lettering = new MapLettering(0, 0, 100, 100);
        lettering.keep(0, 0, 10, 10);
        assertFalse(lettering.take(5, 0, 40, 10));
        assertTrue(lettering.take(12, 0, 20, 10));
    }
}
