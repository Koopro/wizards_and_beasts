package at.koopro.wizardsandbeasts.artefact.portrait;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A sitter is never in two frames at once, and a portrait remembers little and forgets in order. */
class PortraitVisitTest {

    private static final PortraitVisit VISIT = new PortraitVisit(Sitter.STERN_WITCH, new UUID(0, 1), new UUID(0, 2),
            1000, 1080, 1400, 1, -1);

    @Test
    void nobodyIsInTwoFramesAtOnce() {
        for (int time = 990; time < VISIT.over() + 20; time++) {
            assertFalse(VISIT.outOfHome(time) < 1f && VISIT.outOfHost(time) < 1f, "in both frames at " + time);
        }
    }

    @Test
    void theWalkHasNoJumps() {
        for (int time = 1000; time < VISIT.over(); time++) {
            float here = Math.min(1f, VISIT.outOfHome(time));
            float next = Math.min(1f, VISIT.outOfHome(time + 1));
            assertTrue(Math.abs(here - next) < 0.05f, "home jumps at " + time);
            here = Math.min(1f, VISIT.outOfHost(time));
            next = Math.min(1f, VISIT.outOfHost(time + 1));
            assertTrue(Math.abs(here - next) < 0.05f, "host jumps at " + time);
        }
        assertEquals(0f, VISIT.outOfHome(VISIT.over()));
    }

    @Test
    void fivePassersAreRememberedNewestFirst() {
        PortraitMind mind = PortraitMind.EMPTY;
        for (int i = 0; i < 8; i++) {
            mind = mind.seen(new PortraitMind.Passer(new UUID(1, i), Component.literal("p" + i), 100 + i, false));
        }
        assertEquals(PortraitMind.REMEMBERS, mind.passers().size());
        assertEquals(107, mind.passers().getFirst().at());
        mind = mind.seen(new PortraitMind.Passer(new UUID(1, 4), Component.literal("p4"), 200, false));
        assertEquals(PortraitMind.REMEMBERS, mind.passers().size(), "one person is remembered twice");
        assertEquals(new UUID(1, 4), mind.passers().getFirst().who());
    }

    @Test
    void whatItIsToldIsHearsay() {
        PortraitMind other = PortraitMind.EMPTY.seen(new PortraitMind.Passer(new UUID(1, 1), Component.literal("x"), 50, false));
        PortraitMind mind = PortraitMind.EMPTY.hearing(other);
        assertTrue(mind.passers().getFirst().told());
        PortraitMind own = PortraitMind.EMPTY.seen(new PortraitMind.Passer(new UUID(1, 1), Component.literal("x"), 90, false)).hearing(other);
        assertFalse(own.passers().getFirst().told(), "older hearsay replaced what it saw itself");
    }

    @Test
    void aPasswordIsHeardWhateverItsCapitals() {
        PortraitMind.Watchword word = new PortraitMind.Watchword("Caput Draconis", new UUID(0, 9));
        assertTrue(word.isSaidIn("  caput draconis! "));
        assertFalse(word.isSaidIn("caput"));
        assertFalse(word.isSaidIn("I said caput draconis"));
        assertEquals(Optional.of(word), PortraitMind.EMPTY.guarding(Optional.of(word)).watchword());
    }
}
