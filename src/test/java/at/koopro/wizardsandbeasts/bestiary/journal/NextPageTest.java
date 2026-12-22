package at.koopro.wizardsandbeasts.bestiary.journal;

import at.koopro.wizardsandbeasts.bestiary.CreatureProfile.StudyAct;
import at.koopro.wizardsandbeasts.bestiary.DiscoveryTier;
import at.koopro.wizardsandbeasts.bestiary.EncounterRule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NextPageTest {

    @Test
    void anEncounteredCreatureNeedsCalmWatching() {
        NextPage page = NextPage.of(DiscoveryTier.ENCOUNTERED, 400, List.of(StudyAct.FEED), true).orElseThrow();
        assertEquals(new NextPage(DiscoveryTier.OBSERVED, NextPage.Need.WATCH, EncounterRule.OBSERVED_TICKS - 400,
                StudyAct.WATCH, 400f / EncounterRule.OBSERVED_TICKS), page);
    }

    @Test
    void handsOnCreaturesAreNotStudiedByWatching() {
        assertEquals(NextPage.Need.ACT, NextPage.of(DiscoveryTier.OBSERVED, 99999,
                List.of(StudyAct.WATCH, StudyAct.FEED), false).orElseThrow().need());
        assertEquals(NextPage.Need.WATCH, NextPage.of(DiscoveryTier.OBSERVED, 700,
                List.of(StudyAct.WATCH), false).orElseThrow().need());
    }

    @Test
    void aSignatureIsWaitedForAndACompletePageNeedsNothing() {
        assertEquals(NextPage.Need.SIGNATURE,
                NextPage.of(DiscoveryTier.STUDIED, 0, List.of(StudyAct.WATCH), true).orElseThrow().need());
        assertEquals(DiscoveryTier.KNOWN,
                NextPage.of(DiscoveryTier.STUDIED, 0, List.of(StudyAct.WATCH), false).orElseThrow().next());
        assertTrue(NextPage.of(DiscoveryTier.KNOWN, 0, List.of(), false).isEmpty());
        assertTrue(NextPage.of(DiscoveryTier.UNKNOWN, 0, List.of(), false).isEmpty());
    }
}
