package at.koopro.wizardsandbeasts.animagus.ritual;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The ritual's clock (CANON_ANIMAGUS.md §1.4): moon, sun on the phial, recital windows, dew. */
class AnimagusRitualRulesTest {

    private static final long DAY = 24000L;

    private static long at(long day, long timeOfDay) {
        return day * DAY + timeOfDay;
    }

    @Test
    void fullMoonIsTheNightOfEveryEighthDay() {
        assertTrue(AnimagusRitualRules.fullMoonNight(at(0, 18000)));
        assertTrue(AnimagusRitualRules.fullMoonNight(at(8, 13000)));
        assertFalse(AnimagusRitualRules.fullMoonNight(at(8, 6000)), "full-moon day, but daylight");
        assertFalse(AnimagusRitualRules.fullMoonNight(at(4, 18000)), "new moon");
    }

    @Test
    void theLeafIsHeldFromFullMoonToFullMoon() {
        long leafDay = 16;
        assertFalse(AnimagusRitualRules.leafReady(leafDay, at(16, 20000)), "the same night it went in");
        assertFalse(AnimagusRitualRules.leafReady(leafDay, at(23, 20000)), "a day short");
        assertTrue(AnimagusRitualRules.leafReady(leafDay, at(24, 13000)), "the next full moon");
        assertEquals(8, AnimagusRitualRules.leafDaysLeft(leafDay, at(16, 20000)));
        assertEquals(0, AnimagusRitualRules.leafDaysLeft(leafDay, at(24, 13000)));
    }

    @Test
    void missingThatFullMoonSpendsTheLeaf() {
        assertFalse(AnimagusRitualRules.leafOverdue(0, at(8, 23999)), "still the full-moon night");
        assertTrue(AnimagusRitualRules.leafOverdue(0, at(9, 0)), "the morning after");
    }

    @Test
    void daylightSpoilsTheSealedPhialFromTheNextMorning() {
        long sealed = 8;
        assertFalse(AnimagusRitualRules.daylightSpoils(sealed, at(8, 20000), true), "the moonlit night itself");
        assertTrue(AnimagusRitualRules.daylightSpoils(sealed, at(9, 1000), true), "sunrise under open sky");
        assertFalse(AnimagusRitualRules.daylightSpoils(sealed, at(9, 6000), false), "kept in the dark");
        assertFalse(AnimagusRitualRules.daylightSpoils(sealed, at(10, 18000), true), "night again: no sun");
    }

    @Test
    void eachSunriseAndSundownIsOneWindow() {
        long lateDawn = AnimagusRitualRules.recitalWindow(at(3, 23500));
        long earlyDawn = AnimagusRitualRules.recitalWindow(at(4, 500));
        assertEquals(lateDawn, earlyDawn, "one dawn across midnight");
        long dusk = AnimagusRitualRules.recitalWindow(at(4, 12500));
        assertNotEquals(earlyDawn, dusk);
        assertNotEquals(dusk, AnimagusRitualRules.recitalWindow(at(5, 12500)));
        assertEquals(-1L, AnimagusRitualRules.recitalWindow(at(4, 6000)), "noon is no time for it");
        assertEquals(-1L, AnimagusRitualRules.recitalWindow(at(4, 18000)), "nor midnight");
    }

    @Test
    void theSecondHeartbeatComesAfterThreeDaysOfRecitals() {
        assertFalse(AnimagusRitualRules.heartbeat(5));
        assertTrue(AnimagusRitualRules.heartbeat(6));
    }

    @Test
    void dewWantsSevenFullDays() {
        long since = at(2, 3000);
        assertFalse(AnimagusRitualRules.dewReady(since, at(9, 2999)));
        assertTrue(AnimagusRitualRules.dewReady(since, at(9, 3000)));
        assertEquals(7, AnimagusRitualRules.dewDaysLeft(since, since));
        assertEquals(1, AnimagusRitualRules.dewDaysLeft(since, at(8, 4000)));
        assertEquals(0, AnimagusRitualRules.dewDaysLeft(since, at(9, 3000)));
    }

    @Test
    void ingredientsFillInAnyOrderAndOnlyAllThreeStoreIt() {
        AnimagusRitual brewing = AnimagusRitual.NONE.withLeaf(0).sealed(
                net.minecraft.core.GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD,
                        net.minecraft.core.BlockPos.ZERO), 8);
        assertEquals(AnimagusRitual.Stage.BREWING, brewing.stage());
        AnimagusRitual two = brewing.withChrysalis().withHair();
        assertEquals(AnimagusRitual.Stage.BREWING, two.stage());
        assertEquals(AnimagusRitual.Stage.STORED, two.withDew().stage());
    }

    @Test
    void aRestartKeepsTheDewErrandAndCountsTheFailure() {
        var spot = net.minecraft.core.GlobalPos.of(net.minecraft.world.level.Level.OVERWORLD,
                new net.minecraft.core.BlockPos(1, 2, 3));
        AnimagusRitual r = AnimagusRitual.NONE.withDewSpot(java.util.Optional.of(spot), 500L).withLeaf(0).restart();
        assertEquals(AnimagusRitual.Stage.NONE, r.stage());
        assertEquals(java.util.Optional.of(spot), r.dewSpot());
        assertEquals(1, r.restarts());
    }
}
