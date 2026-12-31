package at.koopro.wizardsandbeasts.entity.beast;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which head is which (Fantastic Beasts): for someone facing the snake, planner left, dreamer middle, critic right. */
class RunespoorHeadTest {

    @Test
    void theHeadsSitWhereTheBookPutsThem() {
        assertTrue(RunespoorHead.PLANNER.left() < 0, "the planner is left for someone facing it: its own right");
        assertEquals(0.0, RunespoorHead.DREAMER.left(), "the dreamer is in the middle");
        assertTrue(RunespoorHead.CRITIC.left() > 0, "the critic is right for someone facing it: its own left");
    }

    @Test
    void theDreamerBitesLeast() {
        Map<RunespoorHead, Integer> bites = new EnumMap<>(RunespoorHead.class);
        for (int i = 0; i < 100; i++) {
            bites.merge(RunespoorHead.biting(i), 1, Integer::sum);
        }
        assertEquals(20, bites.get(RunespoorHead.DREAMER));
        assertEquals(40, bites.get(RunespoorHead.PLANNER));
        assertEquals(40, bites.get(RunespoorHead.CRITIC));
        assertEquals(RunespoorHead.biting(0), RunespoorHead.biting(-5), "a counter that wrapped still names a head");
    }
}
