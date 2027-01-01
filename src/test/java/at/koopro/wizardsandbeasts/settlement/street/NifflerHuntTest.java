package at.koopro.wizardsandbeasts.settlement.street;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NifflerHuntTest {

    @Test
    void aboutOneDayInFourAndNeverByNight() {
        int days = 0;
        for (long index = 0; index < 4000; index++) {
            int hour = NifflerHunt.hour(99L, index);
            if (Shifts.night(index)) {
                assertEquals(-1, hour);
            } else if (hour >= 0) {
                assertTrue(hour >= 1000 && hour < 10000, "at " + hour);
                days++;
            }
        }
        assertTrue(days > 400 && days < 600, days + " of 2000 days");
    }

    @Test
    void theSameDayIsTheSameAfterARestart() {
        for (long index = 0; index < 50; index++) {
            assertEquals(NifflerHunt.hour(7L, index), NifflerHunt.hour(7L, index));
        }
    }
}
