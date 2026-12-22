package at.koopro.wizardsandbeasts.memory;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the Pensieve does to a wizard's memories. */
class PensieveMemoryTest {

    private static final MemoryEntry JOY = new MemoryEntry(MemoryType.HAPPY, 0.5f, "sorted", 10);
    private static final MemoryEntry PAIN = new MemoryEntry(MemoryType.PAINFUL, 0.7f, "cruciatus", 20);

    @Test
    void painLeftInTheBasinWeighsNothingUntilTakenBack() {
        PlayerMemoryData data = new PlayerMemoryData();
        data.addMemory(PAIN);
        assertTrue(data.setInBasin(PAIN.key(), true));
        assertFalse(data.setInBasin(PAIN.key(), true));
        assertEquals(0f, data.intensitySum(MemoryType.PAINFUL));
        assertTrue(data.forgetNewest(MemoryType.PAINFUL).isEmpty());
        assertTrue(data.setInBasin(PAIN.key(), false));
        assertEquals(0.7f, data.intensitySum(MemoryType.PAINFUL), 1e-6);
    }

    @Test
    void onlyPainCanBeLeftBehind() {
        PlayerMemoryData data = new PlayerMemoryData();
        data.addMemory(JOY);
        assertFalse(data.setInBasin(JOY.key(), true));
    }

    @Test
    void thePatronusMemoryCountsTwiceAndIsLetGoAgain() {
        PlayerMemoryData data = new PlayerMemoryData();
        data.addMemory(JOY);
        data.addMemory(PAIN);
        assertTrue(data.togglePatronus(JOY.key()));
        assertEquals(1.0f, data.happyIntensitySum(), 1e-6);
        assertFalse(data.togglePatronus(PAIN.key()));
        assertEquals(JOY.key(), data.patronus());
        assertTrue(data.togglePatronus(JOY.key()));
        assertEquals(0.5f, data.happyIntensitySum(), 1e-6);
    }

    @Test
    void aFriendsMemoryIsNeitherJoyNorPainAndCanBePouredAway() {
        PlayerMemoryData data = new PlayerMemoryData();
        MemoryEntry gift = JOY.inVial("Friend");
        data.addMemory(gift);
        data.addMemory(PAIN.inVial("Friend"));
        assertEquals(0f, data.happyIntensitySum());
        assertEquals(0f, data.intensitySum(MemoryType.PAINFUL));
        assertFalse(data.togglePatronus(gift.key()));
        assertTrue(data.pourAway(gift.key()));
        assertEquals("Friend", gift.inVial("Another").from(), "a borrowed memory stays its owner's");
    }

    @Test
    void ownMemoriesCannotBePouredAway() {
        PlayerMemoryData data = new PlayerMemoryData();
        data.addMemory(PAIN);
        assertFalse(data.pourAway(PAIN.key()));
        assertEquals(1, data.memories().size());
    }

    @Test
    void theFaintestJoyFadesFirstAndPainStays() {
        PlayerMemoryData data = new PlayerMemoryData();
        MemoryEntry faint = new MemoryEntry(MemoryType.HAPPY, 0.1f, "sleep", 1);
        data.addMemory(faint);
        data.addMemory(PAIN);
        assertTrue(data.togglePatronus(faint.key()));
        for (int i = 0; i < PlayerMemoryData.MAX_MEMORIES; i++) {
            data.addMemory(new MemoryEntry(MemoryType.HAPPY, 0.3f, "levelup", 100 + i));
        }
        assertEquals(PlayerMemoryData.MAX_MEMORIES, data.memories().size());
        assertTrue(data.find(PAIN.key()).isPresent());
        assertTrue(data.find(faint.key()).isPresent(), "the one held on to never fades");
        assertTrue(data.find("levelup@100@").isEmpty(), "the oldest of equals goes first");
    }

    @Test
    void theKindLeavesOutSubjectAndBand() {
        assertEquals("dementor_chill", new MemoryEntry(MemoryType.PAINFUL, 0.1f, "dementor_chill_2", 1).kind());
        assertEquals("bestiary", new MemoryEntry(MemoryType.HAPPY, 0.6f, "bestiary:a:b_2", 1).kind());
    }

    @Test
    void theDayHasItsParts() {
        assertEquals(List.of("morning", "noon", "afternoon", "evening", "night", "morning"),
                List.of(0L, 6000L, 9000L, 12500L, 18000L, 23000L).stream().map(MemoryText::partOfDay).toList());
        assertEquals("evening", MemoryText.partOfDay(24000L * 5 + 12500L));
    }
}
