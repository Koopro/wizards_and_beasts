package at.koopro.wizardsandbeasts.animagus.ritual;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The animal the rite shows (CANON_ANIMAGUS.md §3.1) and how practice frees the way back (§1.3). */
class AnimagusFormDrawTest {

    private static final List<String> POOL = List.of("animagus_cat", "animagus_dog", "animagus_stag", "animagus_rat",
            "animagus_beetle", "animagus_horse", "animagus_wolf", "animagus_fox", "animagus_hare", "animagus_goat",
            "animagus_bat");

    private static double share(String patronus, String form) {
        Random seeds = new Random(7);
        int hits = 0;
        int n = 4000;
        for (int i = 0; i < n; i++) {
            UUID person = new UUID(seeds.nextLong(), seeds.nextLong());
            if (AnimagusFormDraw.draw(person, patronus, POOL).equals(form)) {
                hits++;
            }
        }
        return hits / (double) n;
    }

    @Test
    void theSamePersonAlwaysSeesTheSameAnimal() {
        UUID minerva = UUID.fromString("1c0a0000-0000-4000-8000-00000000c47a");
        String first = AnimagusFormDraw.draw(minerva, "minecraft:cat", POOL);
        for (int i = 0; i < 5; i++) {
            assertEquals(first, AnimagusFormDraw.draw(minerva, "minecraft:cat", POOL));
        }
        assertTrue(POOL.contains(first));
    }

    @Test
    void thePatronusPullsButDoesNotDecide() {
        double cats = share("minecraft:cat", "animagus_cat");
        // 0.4 pulled + 0.6 / 11 by chance = about 0.45
        assertTrue(cats > 0.40 && cats < 0.51, "cat share with a cat Patronus: " + cats);
        double plain = share("minecraft:wolf", "animagus_cat");
        assertTrue(plain < 0.08, "cat share with a wolf Patronus: " + plain);
    }

    @Test
    void aPatronusWithNoBodyHerePullsNothing() {
        double hawks = share("minecraft:parrot", "animagus_hawk");
        assertEquals(0.0, hawks, "the hawk has no body in this pool");
        double none = share(null, "animagus_cat");
        assertTrue(none > 0.06 && none < 0.13, "no Patronus: an even draw, got " + none);
    }

    @Test
    void aBeginnerIsHeldLessWithEachChange() {
        assertEquals(500, AnimagusMastery.beginnerLockTicks(0));
        assertEquals(100, AnimagusMastery.beginnerLockTicks(4));
        assertEquals(0, AnimagusMastery.beginnerLockTicks(5));
        AnimagusMastery m = AnimagusMastery.NONE.changed(1000);
        assertEquals(1, m.changes());
        assertTrue(m.locked(1499));
        assertFalse(m.locked(1500));
    }

    @Test
    void theAnimalMindHoldsUntilSunriseThroughTheFirstChange() {
        assertEquals(6000, AnimagusMastery.ticksUntilDawn(18000));
        assertEquals(24000, AnimagusMastery.ticksUntilDawn(48000));
        AnimagusMastery seized = AnimagusMastery.NONE.seized(1000 + 6000);
        AnimagusMastery changed = seized.changed(1000);
        assertTrue(changed.animalMind());
        assertEquals(7000, changed.lockUntil());
    }
}
