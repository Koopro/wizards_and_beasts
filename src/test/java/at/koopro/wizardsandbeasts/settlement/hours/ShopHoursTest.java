package at.koopro.wizardsandbeasts.settlement.hours;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShopHoursTest {

    private static final long TENTH_DAY = 10L * ShopHours.DAY;

    @Test
    void aDayShopOpensAndShuts() {
        ShopHours hours = new ShopHours(1000, 12500);
        assertFalse(hours.open(TENTH_DAY + 999, 0));
        assertTrue(hours.open(TENTH_DAY + 1000, 0));
        assertTrue(hours.open(TENTH_DAY + 12499, 0));
        assertFalse(hours.open(TENTH_DAY + 12500, 0));
    }

    @Test
    void aNightShopIsOpenOverMidnightAndThroughTheTurnOfTheDay() {
        ShopHours hours = new ShopHours(13000, 2000);
        assertTrue(hours.open(TENTH_DAY + 23999, 0));
        assertTrue(hours.open(TENTH_DAY, 0));
        assertFalse(hours.open(TENTH_DAY + 2000, 0));
        assertFalse(hours.open(TENTH_DAY + 12999, 0));
    }

    @Test
    void theLateOneIsLateAtBothEnds() {
        ShopHours hours = new ShopHours(0, 12000);
        assertFalse(hours.open(TENTH_DAY + 299, 300));
        assertTrue(hours.open(TENTH_DAY + 12299, 300));
        assertFalse(hours.open(TENTH_DAY + 12300, 300));
    }

    @Test
    void theNextOpeningIsTheFirstTickItIsOpenAgain() {
        ShopHours hours = new ShopHours(1000, 12500);
        for (long from : new long[]{TENTH_DAY, TENTH_DAY + 1000, TENTH_DAY + 18000, TENTH_DAY + 23999}) {
            long next = hours.nextOpening(from, 120);
            assertTrue(next > from && next - from <= ShopHours.DAY, "from " + from + " to " + next);
            assertTrue(hours.open(next, 120) && !hours.open(next - 1, 120), "from " + from + " to " + next);
        }
    }

    @Test
    void theSpreadIsSteadyAndBounded() {
        for (String role : new String[]{"wizards_and_beasts:wandmaker", "wizards_and_beasts:zonkos", ""}) {
            int late = ShopHours.spread(role);
            assertEquals(late, ShopHours.spread(role));
            assertTrue(late >= 0 && late < ShopHours.SPREAD);
        }
    }

    @Test
    void theClockOnTheWall() {
        assertEquals("6:00", ShopHours.clock(0));
        assertEquals("12:00", ShopHours.clock(6000));
        assertEquals("19:30", ShopHours.clock(13500));
        assertEquals("0:00", ShopHours.clock(18000));
    }
}
