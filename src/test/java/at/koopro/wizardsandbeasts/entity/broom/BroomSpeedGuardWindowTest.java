package at.koopro.wizardsandbeasts.entity.broom;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link BroomSpeedGuard.Window}: the guard judges travel per second of real time, not per server tick.
 *
 * <p>The case that motivated it (stability pass F8): a server that falls behind handles two or three of the rider's
 * move packets in one tick, so one server tick carries two or three ticks' honest travel. Judged per tick that looks
 * like a rider flying at twice the ceiling, and a boosted flier on a busy server was set down.
 */
class BroomSpeedGuardWindowTest {

    /** A boosted broom at its honest top speed, blocks per (client) tick. */
    private static final double HONEST = 1.0;
    /** {@link BroomSpeedGuard#ceiling} for it: top × tolerance + slack. */
    private static final float CEILING = (float) (HONEST * BroomSpeedGuard.TOLERANCE + BroomSpeedGuard.SLACK);
    private static final double MS_PER_TICK = 50.0;

    /** Feeds {@code ticks} server ticks {@code stepMillis} apart, each carrying {@code travel}; true if it tripped. */
    private static boolean fly(BroomSpeedGuard.Window window, int ticks, long stepMillis, double travel) {
        long now = 1_000_000;
        boolean tripped = false;
        for (int i = 0; i < ticks; i++) {
            tripped |= window.observe(travel, CEILING, now, MS_PER_TICK);
            now += stepMillis;
        }
        return tripped;
    }

    @Test
    void anHonestFlightOnAHealthyServerIsNeverSetDown() {
        assertFalse(fly(new BroomSpeedGuard.Window(), 20 * 30, 50, HONEST));
    }

    @Test
    void aLaggingServerDoesNotMakeAnHonestRiderAFastOne() {
        // 8 TPS: each server tick is 125 ms and carries the 2.5 client ticks of travel the rider flew meanwhile.
        // Per tick that is 2.5 > the 1.8 ceiling every single tick, which the old rule struck twice per tick.
        assertFalse(fly(new BroomSpeedGuard.Window(), 8 * 30, 125, HONEST * 2.5));
        // 5 TPS, a badly overloaded server.
        assertFalse(fly(new BroomSpeedGuard.Window(), 5 * 30, 200, HONEST * 4));
    }

    @Test
    void bunchedPacketsOnAHealthyServerAverageOut() {
        BroomSpeedGuard.Window window = new BroomSpeedGuard.Window();
        long now = 0;
        boolean tripped = false;
        for (int i = 0; i < 20 * 30; i++) {
            // network jitter: two moves land in one tick, none in the next
            tripped |= window.observe(i % 2 == 0 ? HONEST * 2 : 0, CEILING, now, MS_PER_TICK);
            now += 50;
        }
        assertFalse(tripped);
    }

    @Test
    void aLagSpikeIsTheTimeItTookAsWellAsTheTravel() {
        BroomSpeedGuard.Window window = new BroomSpeedGuard.Window();
        long now = 0;
        boolean tripped = false;
        for (int i = 0; i < 200; i++) {
            if (i % 50 == 25) {
                now += 2000;                                   // a two-second stall (a GC, a chunk save) ...
                tripped |= window.observe(HONEST * 40, CEILING, now, MS_PER_TICK); // ... and forty moves at once
            } else {
                now += 50;
                tripped |= window.observe(HONEST, CEILING, now, MS_PER_TICK);
            }
        }
        assertFalse(tripped);
    }

    @Test
    void aForgedSpeedIsStillCaughtWithinSeconds() {
        BroomSpeedGuard.Window window = new BroomSpeedGuard.Window();
        long now = 0;
        int trippedAt = -1;
        for (int i = 0; i < 20 * 10 && trippedAt < 0; i++) {
            if (window.observe(HONEST * 3, CEILING, now, MS_PER_TICK)) trippedAt = i;
            now += 50;
        }
        assertTrue(trippedAt > 0, "three times the top speed was never caught");
        assertTrue(trippedAt <= 31, "caught only after " + trippedAt + " ticks");
    }

    @Test
    void aGrossSpeedIsStoppedInsideHalfASecond() {
        // The admin GameTest's case: four blocks a tick against a Cleansweep's 1.37 ceiling.
        BroomSpeedGuard.Window window = new BroomSpeedGuard.Window();
        long now = 0;
        int trippedAt = -1;
        for (int i = 0; i < 40 && trippedAt < 0; i++) {
            if (window.observe(4.0, 1.37f, now, MS_PER_TICK)) trippedAt = i;
            now += 50;
        }
        assertTrue(trippedAt > 0 && trippedAt <= 11, "four blocks a tick stopped at tick " + trippedAt);
    }

    @Test
    void aServerFasterThanRealTimeStillJudgesEveryHalfSecondOfTicks() {
        // /tick sprint, or the GameTest server, which never waits between ticks: real time barely moves.
        assertTrue(fly(new BroomSpeedGuard.Window(), 30, 2, HONEST * 3), "a forged speed on a sprinting server");
        assertFalse(fly(new BroomSpeedGuard.Window(), 20 * 30, 2, HONEST), "honest flight on a sprinting server");
    }

    @Test
    void aForgedSpeedOnALaggingServerIsCaughtToo() {
        // 8 TPS and three times the real-time ceiling's worth per tick: lag is no cover for forging.
        assertTrue(fly(new BroomSpeedGuard.Window(), 8 * 10, 125, HONEST * 2.5 * 3));
    }

    @Test
    void oneBadHalfSecondAloneDoesNotSetAnyoneDown() {
        BroomSpeedGuard.Window window = new BroomSpeedGuard.Window();
        long now = 0;
        boolean tripped = false;
        for (int i = 0; i < 20 * 10; i++) {
            double travel = i < 11 ? HONEST * 3 : HONEST;     // one fast half-second, then honest flight
            tripped |= window.observe(travel, CEILING, now, MS_PER_TICK);
            now += 50;
        }
        assertFalse(tripped);
        assertEquals(0.0, window.debt(), "the debt is paid back by honest seconds");
    }

    @Test
    void resetForgetsTheStrikes() {
        BroomSpeedGuard.Window window = new BroomSpeedGuard.Window();
        fly(window, 11, 50, HONEST * 3);
        assertTrue(window.debt() > 0);
        window.reset();
        assertEquals(0.0, window.debt());
        assertFalse(fly(window, 11, 50, HONEST * 3), "a fresh window starts owing nothing");
    }

    @Test
    void alternatingOneFastWindowWithOneHonestOneIsCaught() {
        // The hole the strike count left: +1 for a window just under the gross limit, -1 for the honest one after
        // it, and a forged client flew at nearly twice the ceiling half the time, for ever.
        BroomSpeedGuard.Window window = new BroomSpeedGuard.Window();
        long now = 0;
        int trippedAt = -1;
        for (int i = 0; i < 20 * 30 && trippedAt < 0; i++) {
            boolean fastWindow = (i / 10) % 2 == 0;
            double travel = fastWindow ? CEILING * 1.9 : HONEST;
            if (window.observe(travel, CEILING, now, MS_PER_TICK)) trippedAt = i;
            now += 50;
        }
        assertTrue(trippedAt > 0, "alternating fast and honest half-seconds was never caught");
        assertTrue(trippedAt <= 20 * 3, "caught only after " + trippedAt + " ticks");
    }

    @Test
    void flyingRightAtTheCeilingOwesNothing() {
        assertFalse(fly(new BroomSpeedGuard.Window(), 20 * 60, 50, CEILING));
    }

    @Test
    void aShortKnockIsBorrowedAndPaidBack() {
        // one tick carrying five blocks (a blast, a shove), otherwise honest flight
        BroomSpeedGuard.Window window = new BroomSpeedGuard.Window();
        long now = 0;
        boolean tripped = false;
        for (int i = 0; i < 20 * 10; i++) {
            tripped |= window.observe(i == 30 ? 5.0 : HONEST, CEILING, now, MS_PER_TICK);
            now += 50;
        }
        assertFalse(tripped);
    }

    @Test
    void theBoostCountsForItsGraceAfterTheServerLastSawIt() {
        BroomSpeedGuard.Window window = new BroomSpeedGuard.Window();
        assertFalse(window.boostCounts(100), "a broom that never boosted");
        window.boostSeen(100);
        assertTrue(window.boostCounts(100 + BroomSpeedGuard.BOOST_GRACE_TICKS));
        assertFalse(window.boostCounts(101 + BroomSpeedGuard.BOOST_GRACE_TICKS));
        window.reset();
        assertFalse(window.boostCounts(101), "a reset forgets the boost");
    }

    @Test
    void aWindowThatOwesNothingSaysSoOnTheTickItCloses() {
        // The set-down puts a rider back where the last such window closed.
        BroomSpeedGuard.Window window = new BroomSpeedGuard.Window();
        long now = 0;
        int cleanCloses = 0;
        for (int i = 0; i < 41; i++) {
            window.observe(HONEST, CEILING, now, MS_PER_TICK);
            if (window.closedOwingNothing()) cleanCloses++;
            now += 50;
        }
        assertEquals(4, cleanCloses, "four honest half-seconds");
        window = new BroomSpeedGuard.Window();
        now = 0;
        boolean anyClean = false;
        for (int i = 0; i < 11; i++) {
            window.observe(HONEST * 2.5, CEILING, now, MS_PER_TICK);
            anyClean |= window.closedOwingNothing();
            now += 50;
        }
        assertFalse(anyClean, "a half-second that ran up a debt is no place to put anyone back");
    }

    @Test
    void aWindowSaysWhenItOpensOnTheFirstTickAndOnEachClose() {
        // The guard's anchor is where the last clean window opened, so a forged jump on a window's closing tick,
        // small enough for the window to absorb, is not where a set-down rider is put back.
        BroomSpeedGuard.Window window = new BroomSpeedGuard.Window();
        long now = 0;
        int opened = 0;
        int closes = 0;
        for (int i = 0; i < 41; i++) {
            window.observe(HONEST, CEILING, now, MS_PER_TICK);
            if (window.openedThisTick()) {
                opened++;
                assertTrue(i % 10 == 0, "opened on tick " + i + ", not the first tick or a close");
            }
            if (window.closedOwingNothing()) {
                closes++;
                assertTrue(window.openedThisTick(), "a window that closes starts the next one the same tick");
            }
            now += 50;
        }
        assertEquals(1 + closes, opened, "the first tick and each of the " + closes + " closes");
        assertEquals(5, opened);
        window.reset();
        window.observe(HONEST, CEILING, now, MS_PER_TICK);
        assertTrue(window.openedThisTick(), "after a reset the next tick opens a window");
        window.observe(HONEST, CEILING, now + 50, MS_PER_TICK);
        assertFalse(window.openedThisTick(), "a tick inside a window opens nothing");
    }
}
