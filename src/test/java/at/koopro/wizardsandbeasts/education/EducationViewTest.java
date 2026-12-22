package at.koopro.wizardsandbeasts.education;

import at.koopro.wizardsandbeasts.education.data.ExamSitting;
import at.koopro.wizardsandbeasts.education.exam.OWLGrade;
import at.koopro.wizardsandbeasts.education.exam.OWLSubject;
import at.koopro.wizardsandbeasts.career.Profession;
import at.koopro.wizardsandbeasts.education.exam.Qualification;
import at.koopro.wizardsandbeasts.education.exam.data.PlayerOWLData;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The view the sheet and desk draw: it crosses the wire intact, and its "next" lines point the right way. */
class EducationViewTest {

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static List<String> keys(List<Component> lines) {
        return lines.stream().map(c -> ((TranslatableContents) c.getContents()).getKey()).toList();
    }

    @Test
    void theViewCrossesTheWireIntactAndNeverCarriesAnAnswer() {
        EducationView.SubjectLine charms = new EducationView.SubjectLine(OWLSubject.CHARMS, 9, new int[] {3, 9, 16},
                OWLGrade.E, OWLGrade.A, false, 9, new int[] {16, 22, 28}, OWLGrade.D, null, 2,
                ExamRules.Practical.CHARM_CAST.translationKey());
        EducationView.SittingView sitting = new EducationView.SittingView(Qualification.OWL, 4_000L,
                List.of(new EducationView.PaperLine(OWLSubject.CHARMS, "k", false, true)),
                List.of(new EducationView.QuestionLine(OWLSubject.HISTORY_OF_MAGIC, Component.translatable("q"),
                        List.of(Component.translatable("a"), Component.translatable("b")))), false);
        EducationView view = new EducationView(true, 1, 0, new EducationView.Week(7, 2, 3), 9L, 0L, false, true, true, List.of(charms), sitting,
                List.of(new EducationView.ResultView(Qualification.OWL, OWLSubject.CHARMS, OWLGrade.A, OWLGrade.E, true)),
                List.of(Component.translatable("education.next.first_newt", 1)));

        ByteBuf buf = Unpooled.buffer();
        EducationView.STREAM_CODEC.encode(buf, view);
        EducationView back = EducationView.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over");
        assertEquals(1, back.owlSittings());
        assertEquals(new EducationView.Week(7, 2, 3), back.week());
        assertEquals(9L, back.owlNext());
        assertTrue(back.maySitNewt() && back.careerOpen() && !back.maySitOwl());
        EducationView.SubjectLine line = back.subjects().getFirst();
        assertEquals(OWLGrade.E, line.projected());
        assertEquals(OWLGrade.A, line.owlRecord());
        assertNull(line.newtRecord());
        assertEquals(28, line.newt()[2]);
        assertEquals(2, line.lessons());
        assertNotNull(back.sitting());
        assertEquals(4_000L, back.sitting().deadline());
        assertEquals(2, back.sitting().questions().getFirst().options().size());
        assertTrue(back.lastResults().getFirst().lifted());
        assertEquals(List.of("education.next.first_newt"), keys(back.next()));
    }

    @Test
    void aNewCandidateIsToldToSitTheirOwls() {
        List<String> next = keys(EducationService.nextSteps(PlayerOWLData.DEFAULT, Map.of(), null, false, null, 0L, false));
        assertEquals("education.next.first_owl", next.getFirst());
        assertFalse(next.contains("education.next.career"), "careers before any exam");
    }

    @Test
    void aCandidateWithASeatIsPointedAtTheNewtAndTheNearestCareer() {
        Map<OWLSubject, OWLGrade> owl = new EnumMap<>(OWLSubject.class);
        owl.put(OWLSubject.DEFENCE_AGAINST_DARK_ARTS, OWLGrade.E);
        owl.put(OWLSubject.CHARMS, OWLGrade.E);
        owl.put(OWLSubject.POTIONS, OWLGrade.A);
        PlayerOWLData record = new PlayerOWLData(owl, true, 1, 3L);
        List<String> next = keys(EducationService.nextSteps(record, owl, Profession.JOURNALIST, false, null,
                9L, true));
        assertTrue(next.contains("education.next.first_newt"), next.toString());
        assertTrue(next.contains("education.next.seat"), "Potions A is one step from a seat: " + next);
        assertTrue(next.size() <= EducationService.MAX_NEXT);
    }

    @Test
    void anOpenSittingComesFirst() {
        ExamSitting sitting = new ExamSitting(Qualification.OWL, 0L, ExamRules.SITTING_TICKS, List.of(OWLSubject.CHARMS),
                Set.of(), List.of(), List.of());
        List<String> next = keys(EducationService.nextSteps(PlayerOWLData.DEFAULT, Map.of(), null, false, sitting, 1L,
                false));
        assertEquals("education.next.sitting", next.getFirst());
    }

    @Test
    void aResitIsSuggestedOnlyWhenTheWorkWouldMarkHigher() {
        Map<OWLSubject, OWLGrade> held = Map.of(OWLSubject.CHARMS, OWLGrade.A);
        PlayerOWLData record = new PlayerOWLData(held, true, 1, 3L);
        long later = 9L;
        assertFalse(keys(EducationService.nextSteps(record, held, null, false, null, later, false))
                .contains("education.next.resit_owl"));
        assertTrue(keys(EducationService.nextSteps(record, Map.of(OWLSubject.CHARMS, OWLGrade.E), null, false, null,
                later, false)).contains("education.next.resit_owl"));
        assertTrue(keys(EducationService.nextSteps(record, Map.of(OWLSubject.CHARMS, OWLGrade.E), null, false, null,
                4L, false)).contains("education.next.resit_owl_later"));
    }

    private static EducationView.SubjectLine line(OWLGrade projected, OWLGrade held, OWLGrade newt) {
        return new EducationView.SubjectLine(OWLSubject.CHARMS, 0, new int[] {3, 9, 16}, projected, held,
                newt != null, 0, new int[] {16, 22, 28}, newt, null, 0, "k");
    }

    private static EducationView view(long owlNext, long newtNext, EducationView.SubjectLine line) {
        return new EducationView(true, 0, 0, new EducationView.Week(7, 2, 3), owlNext, newtNext, false, false, false,
                List.of(line), null, List.of(), List.of());
    }

    @Test
    void anOwlComesOnlyForASittingThatWouldDoSomeGood() {
        assertEquals(Qualification.OWL, view(2, 2, line(OWLGrade.A, null, null)).worthSitting(1));
        assertNull(view(2, 2, line(OWLGrade.P, null, null)).worthSitting(1), "a first sheet without one pass");
        assertNull(view(2, 2, line(OWLGrade.A, OWLGrade.A, null)).worthSitting(1), "no better than the record");
        assertNull(view(9, 9, line(OWLGrade.A, null, null)).worthSitting(3), "sat already this week");
        assertEquals(Qualification.NEWT, view(2, 2, line(OWLGrade.O, OWLGrade.E, OWLGrade.A)).worthSitting(1));
        assertEquals(Qualification.OWL, view(2, 9, line(OWLGrade.O, OWLGrade.E, OWLGrade.A)).worthSitting(1));
    }
}
