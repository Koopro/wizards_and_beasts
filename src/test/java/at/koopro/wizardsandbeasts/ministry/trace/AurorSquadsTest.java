package at.koopro.wizardsandbeasts.ministry.trace;

import at.koopro.wizardsandbeasts.ministry.law.WantedLevel;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How many Aurors a search sends. */
class AurorSquadsTest {

    @Test
    void somebodyAlwaysComesAndNeverACrowd() {
        int before = 0;
        for (WantedLevel wanted : WantedLevel.values()) {
            int size = AurorSquads.size(wanted, false);
            assertTrue(size >= 1 && size >= before, () -> wanted + " brings " + size);
            assertTrue(AurorSquads.size(wanted, true) <= 4, () -> wanted + " brings a crowd");
            before = size;
        }
    }

    @Test
    void ignoringTheSummonsBringsOneMore() {
        WantedLevel lowest = WantedLevel.values()[0];
        assertEquals(AurorSquads.size(lowest, false) + 1, AurorSquads.size(lowest, true));
    }
}
