package at.koopro.wizardsandbeasts.azkaban.prison;

import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.AzkabanBlueprint;
import at.koopro.wizardsandbeasts.ministry.law.MagicalOffence;
import net.minecraft.SharedConstants;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SentenceRulesTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theTermFollowsTheCrime() {
        assertEquals(24_000, SentenceRules.term(MagicalOffence.CRUCIO, 0, 20));
        assertEquals(14_400, SentenceRules.term(MagicalOffence.GRAVE_SECRECY_BREACH, 0, 20));
        assertEquals(30_000, SentenceRules.term(MagicalOffence.IMPERIO, 1, 20));
        assertEquals(48_000, SentenceRules.term(MagicalOffence.AVADA_KEDAVRA, 40, 20), "twice the term is the most");
        assertEquals(24_000, SentenceRules.term(MagicalOffence.CRUCIO, -1, 20));
        assertEquals(0, SentenceRules.term(MagicalOffence.CRUCIO, 3, 0), "switched off");
        assertEquals(SentenceRules.TICKS_PER_MINUTE, SentenceRules.term(MagicalOffence.GRAVE_SECRECY_BREACH, 0, 1));
    }

    @Test
    void workAboutHalvesTheTime() {
        // One round: eight strokes and the rest after them. What passes by itself counts too.
        double round = SentenceRules.CHORE_REST + SentenceRules.CHORE_STROKES * 12.0;
        double share = round / (round + SentenceRules.CHORE_WORTH);
        assertTrue(share > 0.4 && share < 0.6, "working all the time serves " + share + " of the term");
    }

    @Test
    void theWorstAreKeptHigh() {
        assertTrue(SentenceRules.suits(true, 10));
        assertFalse(SentenceRules.suits(true, 5));
        assertTrue(SentenceRules.suits(false, 0));
        assertFalse(SentenceRules.suits(false, 5));
    }

    @Test
    void dementorsFeelAnAnimalLeast() {
        assertTrue(SentenceRules.feltFrom(true, false) < SentenceRules.feltFrom(false, true));
        assertTrue(SentenceRules.feltFrom(false, true) < SentenceRules.feltFrom(false, false));
    }

    @Test
    void theWardenSeesWhatIsBeforeHim() {
        assertTrue(SentenceRules.wardenSees(13.0, false, false, 1.0));
        assertFalse(SentenceRules.wardenSees(13.0, true, false, 1.0), "creeping is no use against him");
        assertTrue(SentenceRules.wardenSees(6.0, true, false, 1.0));
        assertFalse(SentenceRules.wardenSees(6.0, false, false, -0.2), "he sees behind him");
        assertFalse(SentenceRules.wardenSees(6.0, false, true, 1.0), "he sees through a cloak");
    }

    /** From his desk he must not see somebody creeping down into the old fortress: that is the one way out. */
    @Test
    void theWayBelowCanBeCreptPastTheDesk() {
        int[] desk = AzkabanBlueprint.WARDEN;
        double toTheStair = Math.hypot(desk[0] - 21.5, desk[2] - 20.5);
        assertFalse(SentenceRules.wardenSees(toTheStair, true, false, 1.0));
        assertTrue(SentenceRules.wardenSees(toTheStair, false, false, 1.0));
    }

    @Test
    void theClockReadsMinutesAndSeconds() {
        assertEquals("20:00", SentenceRules.clock(24_000));
        assertEquals("0:01", SentenceRules.clock(1));
        assertEquals("1:05", SentenceRules.clock(1_300));
        assertEquals("0:00", SentenceRules.clock(-5));
    }

    @Test
    void aPrisonerSurvivesASave() {
        PrisonerState state = PrisonerState.NONE.withHome(GlobalPos.of(Level.NETHER, new BlockPos(1, 2, 3)))
                .withTerm(500).lockedUp(4, 1000L).withDoorStrokes(7).withNextChore(2000L).withAlarmUntil(9L)
                .withPhase(PrisonerState.Phase.LOOSE, 1100L);
        Tag saved = PrisonerState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        assertEquals(state, PrisonerState.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow());
        assertTrue(state.inCustody());
        assertFalse(state.withPhase(PrisonerState.Phase.ESCAPED, 0L).inCustody());
    }
}
