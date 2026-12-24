package at.koopro.wizardsandbeasts.knockturn;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Who stands in Knockturn Alley: the same for the same world and time, never twice, and the vampire only by night. */
class KnockturnShiftsTest {

    private static final long SEED = 8126471L;

    @Test
    void aShiftIsFiveTradersOnSixPlacesAndTwoOrThreePassers() {
        for (long index = -20; index < 2000; index++) {
            KnockturnShifts.Shift shift = KnockturnShifts.draw(SEED, index);
            List<String> traders = shift.traders().stream().filter(Objects::nonNull).toList();
            assertEquals(KnockturnShifts.PLACES, shift.traders().size());
            assertEquals(KnockturnShifts.TRADING, traders.size());
            assertEquals(traders.size(), new HashSet<>(traders).size(), "somebody stands twice in " + shift);
            assertTrue(KnockturnShifts.TRADERS.containsAll(traders) && KnockturnShifts.PASSERS.containsAll(shift.passers()));
            assertTrue(shift.passers().size() == 2 || shift.passers().size() == 3, shift.toString());
            assertEquals(shift.passers().size(), new HashSet<>(shift.passers()).size());
            assertEquals(shift, KnockturnShifts.draw(SEED, index), "the same shift drawn twice differs");
            assertTrue(shift.night() || !shift.has(KnockturnShifts.VAMPIRE), "the vampire is out by day in " + index);
        }
    }

    @Test
    void everybodyTurnsUpInTheEndAndNoWorldIsLikeAnother() {
        Set<String> seen = new HashSet<>();
        int same = 0;
        for (long index = 0; index < 60; index++) {
            KnockturnShifts.Shift shift = KnockturnShifts.draw(SEED, index);
            seen.addAll(shift.passers());
            shift.traders().stream().filter(Objects::nonNull).forEach(seen::add);
            if (shift.traders().equals(KnockturnShifts.draw(SEED + 1, index).traders())) {
                same++;
            }
        }
        assertTrue(seen.containsAll(KnockturnShifts.TRADERS) && seen.containsAll(KnockturnShifts.PASSERS), "seen: " + seen);
        assertTrue(same <= 1, same + " of 60 shifts are the same in two worlds");
    }

    @Test
    void theShiftChangesAtDawnAndAtDusk() {
        long dusk = KnockturnShifts.indexAt(13000);
        assertEquals(dusk - 1, KnockturnShifts.indexAt(12999));
        assertEquals(dusk, KnockturnShifts.indexAt(22999));
        assertEquals(dusk + 1, KnockturnShifts.indexAt(23000));
        assertEquals(dusk + 1, KnockturnShifts.indexAt(24000 + 12999));
        assertEquals(dusk - 1, KnockturnShifts.indexAt(0));
        assertTrue(KnockturnShifts.at(SEED, 18000).night());
        assertFalse(KnockturnShifts.at(SEED, 6000).night());
        assertNotEquals(KnockturnShifts.at(SEED, 6000), KnockturnShifts.at(SEED, 30000));
    }

    @Test
    void theStrangersWareFollowsItsOdds() {
        Map<String, Float> odds = Map.of("often", 1.0f, "seldom", 0.1f);
        Map<String, Integer> seen = new HashMap<>();
        for (long index = 0; index < 4000; index++) {
            seen.merge(KnockturnShifts.ware(SEED, index, odds), 1, Integer::sum);
        }
        assertEquals(4000 / 11.0, seen.get("seldom"), 90.0);
        assertNull(KnockturnShifts.ware(SEED, 1, Map.of()));
    }
}
