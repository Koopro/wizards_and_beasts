package at.koopro.wizardsandbeasts.client.bestiary.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BestiaryKeyboardScrollTest {

    @Test
    void indexPagingStaysWithinAvailablePages() {
        assertEquals(0, BestiaryKeyboardScroll.page(0, 4, -1));
        assertEquals(2, BestiaryKeyboardScroll.page(1, 4, 1));
        assertEquals(3, BestiaryKeyboardScroll.page(8, 4, 1));
        assertEquals(0, BestiaryKeyboardScroll.page(2, 0, 1));
        assertEquals(1, BestiaryKeyboardScroll.page(1, 4, 0));
    }

    @Test
    void contentPagingMovesByVisibleAreaAndClampsBothEnds() {
        assertEquals(7, BestiaryKeyboardScroll.offset(0, 9, 1, 7));
        assertEquals(9, BestiaryKeyboardScroll.offset(4, 9, 1, 7));
        assertEquals(0, BestiaryKeyboardScroll.offset(4, 9, -1, 7));
        assertEquals(0, BestiaryKeyboardScroll.offset(9, 0, 1, 7));
        assertEquals(4, BestiaryKeyboardScroll.offset(4, 9, 0, 7));
    }

    @Test
    void visibleAreaAlwaysContainsAtLeastOneLine() {
        assertEquals(1, BestiaryKeyboardScroll.visibleLines(0, 10));
        assertEquals(15, BestiaryKeyboardScroll.visibleLines(156, 10));
        assertEquals(1, BestiaryKeyboardScroll.visibleLines(20, 0));
    }
}