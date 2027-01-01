package at.koopro.wizardsandbeasts.journey;

import at.koopro.wizardsandbeasts.journey.NextSpell.Shelved;
import at.koopro.wizardsandbeasts.journey.NextSpell.Standing;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which leads are open to whom, and which spell is named next. */
class LeadTest {

    private static final List<Shelved> SHELF = List.of(new Shelved("grade_1", List.of("a", "b")),
            new Shelved("grade_2", List.of("c", "d")));

    @Test
    void nobodyIsGivenLeadsBeforeTheFirstSteps() {
        assertTrue(Lead.open(new Lead.Facts(false, true, false, true, true, true, false)).isEmpty());
    }

    @Test
    void examsThenACareerAndNeverBoth() {
        assertEquals(List.of(Lead.EXAMS), Lead.open(new Lead.Facts(true, true, false, false, false, false, false)));
        assertEquals(List.of(Lead.CAREER), Lead.open(new Lead.Facts(true, true, true, true, false, false, false)));
        assertTrue(Lead.open(new Lead.Facts(true, true, true, false, false, false, false)).isEmpty());
    }

    @Test
    void switchedOffExaminationsLeadNowhere() {
        List<Lead> open = Lead.open(new Lead.Facts(true, false, false, true, true, true, false));
        assertFalse(open.contains(Lead.EXAMS) || open.contains(Lead.CAREER));
    }

    @Test
    void theVillageIsALeadUntilItIsVisited() {
        assertEquals(List.of(Lead.VILLAGE), Lead.open(new Lead.Facts(true, true, true, false, false, true, false)));
        assertTrue(Lead.open(new Lead.Facts(true, true, true, false, false, true, true)).isEmpty());
    }

    @Test
    void neverMoreThanAFewAtOnce() {
        for (int bits = 0; bits < 1 << 7; bits++) {
            int b = bits;
            var facts = new Lead.Facts((b & 1) != 0, (b & 2) != 0, (b & 4) != 0, (b & 8) != 0, (b & 16) != 0,
                    (b & 32) != 0, (b & 64) != 0);
            assertTrue(Lead.open(facts).size() <= Lead.MAX_OPEN, facts::toString);
        }
    }

    @Test
    void aSpellThatCanBeLearnedComesBeforeAnEarlierOneThatCannot() {
        var standing = Map.of("a", Standing.KNOWN, "b", Standing.LOCKED, "c", Standing.NEVER, "d", Standing.READY);
        assertEquals(new NextSpell("grade_2", "d", true), NextSpell.pick(SHELF, standing::get));
    }

    @Test
    void withNothingToLearnNowTheFirstLockedSpellIsNamed() {
        var standing = Map.of("a", Standing.KNOWN, "b", Standing.NEVER, "c", Standing.LOCKED, "d", Standing.LOCKED);
        assertEquals(new NextSpell("grade_2", "c", false), NextSpell.pick(SHELF, standing::get));
    }

    @Test
    void aFinishedShelfNamesNothing() {
        assertNull(NextSpell.pick(SHELF, spell -> Standing.KNOWN));
    }

    @Test
    void whatWasNotHeardYetIsToldFirstAndThenTheyComeRound() {
        List<Lead> open = List.of(Lead.EXAMS, Lead.SPELL, Lead.VILLAGE);
        assertEquals(Lead.EXAMS, Lead.tell(open, Set.of(), null));
        assertEquals(Lead.SPELL, Lead.tell(open, Set.of("exams"), Lead.EXAMS));
        Set<String> all = Set.of("exams", "spell", "village");
        assertEquals(Lead.VILLAGE, Lead.tell(open, all, Lead.SPELL));
        assertEquals(Lead.EXAMS, Lead.tell(open, all, Lead.VILLAGE));
        assertEquals(Lead.EXAMS, Lead.tell(open, all, Lead.CAREER), "the one told last is no longer open");
        assertNull(Lead.tell(List.of(), Set.of(), Lead.SPELL));
    }

    @Test
    void everyLeadHasItsWords() throws java.io.IOException {
        var lang = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/resources/assets/wizards_and_beasts/lang/en_us.json"))).getAsJsonObject();
        for (Lead lead : Lead.values()) {
            assertEquals(lead, Lead.byId(lead.id()));
            for (String end : List.of("", ".said", ".body")) {
                assertTrue(lang.has("journey.wizards_and_beasts.lead." + lead.id() + end), lead.id() + end);
            }
        }
        for (String end : List.of("owned.said", "owned.body", "later.said", "later.body")) {
            assertTrue(lang.has("journey.wizards_and_beasts.lead.spell." + end), end);
        }
    }
}
