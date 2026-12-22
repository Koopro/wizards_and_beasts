package at.koopro.wizardsandbeasts.client.gui.character.tab;

import at.koopro.wizardsandbeasts.career.Profession;
import at.koopro.wizardsandbeasts.career.ProfessionEligibility;
import at.koopro.wizardsandbeasts.client.education.ClientEducationState;
import at.koopro.wizardsandbeasts.client.education.ClientOWLCache;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.character.widget.SheetDraw;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.education.EducationView;
import at.koopro.wizardsandbeasts.education.exam.GradeScale;
import at.koopro.wizardsandbeasts.education.exam.OWLGrade;
import at.koopro.wizardsandbeasts.education.exam.OWLGradeRules;
import at.koopro.wizardsandbeasts.education.exam.OWLSubject;
import at.koopro.wizardsandbeasts.education.exam.Qualification;
import at.koopro.wizardsandbeasts.network.education.EducationActionC2SPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The Education page: when the examiners next sit and what they would mark today, then every examined subject on one
 * scale from Troll to Outstanding with the pass line drawn through it, and what counts for the subject pointed at.
 *
 * <p>A readout. Everything drawn comes from {@link ClientEducationState}, the view the server built, plus the synced
 * grade sheets the career requirements are checked against with the rule the server uses
 * ({@link ProfessionEligibility}). Sittings are opened at an examination desk, not here.
 */
@NullMarked
public final class EducationTab extends ScrollingTab {

    private static final UiSurface S = UiSurface.PAGE;
    private static final String KEY = "gui.wizards_and_beasts.character_sheet.education.";

    private static final int CARD_H = 38;
    private static final int ROW_H = 14;
    private static final int LINE = 12;
    /** Where the scale begins, the step from one grade to the next, and how wide each is inked. */
    private static final int SCALE_X = 122;
    private static final int GRADE_STEP = 13;
    private static final int GRADE_W = 12;
    private static final int COLOR_PASSING = WizardsPalette.GILT_DARK;
    private static final int COLOR_FAILING = 0xFFB08A5A;
    /** Troll to Outstanding, left to right. */
    private static final OWLGrade[] SCALE = {OWLGrade.T, OWLGrade.D, OWLGrade.P, OWLGrade.A, OWLGrade.E, OWLGrade.O};

    /** The subject last pointed at; what counts for it stays on the page after the pointer has left. */
    private @Nullable OWLSubject chosen;

    @Override
    public String translationKey() {
        return "gui.wizards_and_beasts.character_sheet.tab.education";
    }

    @Override
    public void onShown() {
        resetScroll();
        if (Minecraft.getInstance().getConnection() != null) {
            ClientPacketDistributor.sendToServer(EducationActionC2SPayload.of(EducationActionC2SPayload.Action.VIEW));
        }
    }

    @Override
    protected int drawContent(GuiGraphics g, Font font, int x, int y, int w, int mouseX, int mouseY) {
        EducationView view = ClientEducationState.get();
        if (!view.enabled()) {
            return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "off"), x, y, w, 3);
        }
        y = sitting(g, font, x, y, w, view, mouseX, mouseY) + 7;
        y = subjects(g, font, x, y, w, view, mouseX, mouseY);
        y = results(g, font, x, y + 4, w, view);
        y = career(g, font, x, y, w);
        return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "not_examined"), x, y, w, 2);
    }

    // ── the slip: when, and what it would come to ─────────────────────────

    private static int passes(EducationView view) {
        return (int) view.subjects().stream().filter(line -> line.projected().passing).count();
    }

    private int sitting(GuiGraphics g, Font font, int x, int y, int w, EducationView view, int mouseX, int mouseY) {
        long now = gameTime();
        long seats = view.subjects().stream().filter(EducationView.SubjectLine::newtSeat).count();
        Component head;
        Component where;
        EducationView.SittingView open = view.sitting();
        if (open != null) {
            long done = open.papers().stream().filter(EducationView.PaperLine::done).count();
            head = Component.translatable(KEY + "sitting", Component.translatable(open.level().translationKey()),
                    clock(open.deadline() - now));
            where = Component.translatable(KEY + "papers", done, open.papers().size());
        } else {
            long today = today();
            head = when("owl", view.maySitOwl(), view.owlNext() - today);
            where = seats > 0 ? when("newt", view.maySitNewt(), view.newtNext() - today)
                    : Component.translatable(KEY + (!view.maySitOwl() && (view.wouldRise(Qualification.OWL) > 0) ? "owl_reminds" : "where"));
        }
        SheetDraw.card(g, x, y, w, CARD_H);
        UiText.drawFit(g, font, S, head, x + 7, y + 4, w - 14, S.heading());
        UiText.drawFit(g, font, S, where, x + 7, y + 15, w - 14, S.ink());
        UiText.drawFit(g, font, S, Component.translatable(KEY + "today", passes(view), view.subjects().size()),
                x + 7, y + 26, w - 14, S.ink2());
        if (hovered(x, y, w, CARD_H, mouseX, mouseY)) {
            List<Component> more = new ArrayList<>();
            more.add(Component.translatable(KEY + "sat", view.owlSittings(), view.newtSittings()));
            if (seats > 0) {
                more.add(Component.translatable(KEY + "seats", seats));
            }
            more.addAll(view.next());
            tooltip(more);
        }
        return y + CARD_H;
    }

    /** "O.W.L. sitting open now", "… tomorrow", "… in 3 days". */
    private static Component when(String level, boolean open, long days) {
        if (open) {
            return Component.translatable(KEY + level + ".now");
        }
        return days <= 1 ? Component.translatable(KEY + level + ".tomorrow")
                : Component.translatable(KEY + level + ".in_days", days);
    }

    // ── the subjects ──────────────────────────────────────────────────────

    private int subjects(GuiGraphics g, Font font, int x, int y, int w, EducationView view, int mouseX, int mouseY) {
        g.drawString(font, Component.translatable(KEY + "subject"), x, y, S.ink3(), false);
        for (int i = 0; i < SCALE.length; i++) {
            UiText.drawCentered(g, font, S, Component.literal(SCALE[i].name()), x + SCALE_X + i * GRADE_STEP + 6, y,
                    SCALE[i].passing ? S.ink2() : S.ink3());
        }
        UiText.drawRight(g, font, S, Component.translatable(Qualification.OWL.translationKey()), x + w, y, S.ink3());
        g.fill(x, y + 10, x + w, y + 11, WizardsPalette.PAGE_DEEP);
        y += SheetDraw.HEAD_H;

        for (EducationView.SubjectLine line : view.subjects()) {
            if (hovered(x, y - 3, w, ROW_H, mouseX, mouseY)) {
                chosen = line.subject();
                tooltip(more(line));
            }
        }
        EducationView.SubjectLine shown = shown(view);
        for (EducationView.SubjectLine line : view.subjects()) {
            if (line == shown) {
                g.fill(x, y - 3, x + w, y - 3 + ROW_H, S.hoverWash());
            }
            subject(g, font, x, y, w, line);
            y += ROW_H;
        }
        g.fill(x, y, x + w, y + 1, WizardsPalette.PAGE_DEEP);
        y += 5;
        return shown == null ? y : counts(g, font, x, y, w, shown);
    }

    private void subject(GuiGraphics g, Font font, int x, int y, int w, EducationView.SubjectLine line) {
        UiText.drawFit(g, font, S, Component.translatable(KEY + "row." + id(line.subject())), x, y, SCALE_X - 6, S.ink());
        int sx = x + SCALE_X;
        boolean both = line.newtSeat() && line.hasNewt();
        float at = GradeScale.position(line.score(), line.owl());
        scale(g, sx, y + 1, both ? 4 : 6, at, line.projected().passing ? COLOR_PASSING : COLOR_FAILING);
        if (both) {
            // The seat is earned: the thinner line under it is the same scale for the N.E.W.T.
            scale(g, sx, y + 6, 2, GradeScale.position(line.newtScore(), line.newt()), S.ink2());
        }
        int pass = sx + GradeScale.PASS * GRADE_STEP - 1;
        g.fill(pass, y - 1, pass + 1, y + 9, S.heading());

        String record = grade(line.owlRecord()) + (line.newtRecord() == null ? "" : " " + grade(line.newtRecord()));
        g.drawString(font, record, x + w - font.width(record) - (line.newtRecord() == null ? 9 : 0), y,
                line.owlRecord() != null && line.owlRecord().passing ? S.good() : S.ink3(), false);
    }

    private static void scale(GuiGraphics g, int x, int y, int h, float at, int ink) {
        for (int i = 0; i < GradeScale.STEPS; i++) {
            int sx = x + i * GRADE_STEP;
            g.fill(sx, y, sx + GRADE_W, y + h, WizardsPalette.PAGE_SHADE);
            int filled = (int) (GRADE_W * Math.max(0f, Math.min(1f, at - i)));
            if (filled > 0) {
                g.fill(sx, y, sx + filled, y + h, ink);
            }
        }
    }

    /** The subject last pointed at, else the first that would fail today, else the first. */
    private EducationView.@Nullable SubjectLine shown(EducationView view) {
        EducationView.SubjectLine failing = null;
        for (EducationView.SubjectLine line : view.subjects()) {
            if (line.subject() == chosen) {
                return line;
            }
            if (failing == null && !line.projected().passing) {
                failing = line;
            }
        }
        return failing != null || view.subjects().isEmpty() ? failing : view.subjects().getFirst();
    }

    private static int counts(GuiGraphics g, Font font, int x, int y, int w, EducationView.SubjectLine line) {
        Component to = toNext(line.score(), line.owl());
        int toW = font.width(to);
        UiText.drawFit(g, font, S, Component.translatable(KEY + "counts",
                Component.translatable(KEY + "row." + id(line.subject()))), x, y, w - toW - 6, S.heading());
        UiText.drawRight(g, font, S, to, x + w, y, S.ink2());
        // Always room for two lines, so what follows does not jump as the pointer moves down the list.
        UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "counts." + id(line.subject())),
                x, y + 11, w, 2);
        return y + 11 + 2 * 10;
    }

    /** "9 of 16 for an O", or that there is nothing above. */
    private static Component toNext(int score, int[] ladder) {
        int mark = GradeScale.nextMark(score, ladder);
        if (mark == 0) {
            return Component.translatable(KEY + "top");
        }
        // Where two grades share a mark, the better one is what the score earns.
        OWLGrade next = mark == ladder[2] ? OWLGrade.O : mark == ladder[1] ? OWLGrade.E : OWLGrade.A;
        return Component.translatable(KEY + "to", score, mark, next.name());
    }

    /** The hover card: what a row has no room for. */
    private static List<Component> more(EducationView.SubjectLine line) {
        List<Component> out = new ArrayList<>();
        out.add(Component.translatable(line.subject().translationKey()));
        out.add(Component.translatable(KEY + "coursework", Component.translatable(line.projected().translationKey())));
        if (OWLGradeRules.teachable(line.subject())) {
            out.add(Component.translatable(KEY + "lessons", Math.min(line.lessons(), OWLGradeRules.LESSONS_TO_A),
                    OWLGradeRules.LESSONS_TO_A));
        }
        out.add(Component.translatable(KEY + "practical", Component.translatable(line.practical())));
        if (line.hasNewt()) {
            if (line.newtSeat() && line.newtProjected() != null) {
                out.add(Component.translatable(KEY + "coursework_newt",
                        Component.translatable(line.newtProjected().translationKey()), toNext(line.newtScore(), line.newt())));
            } else {
                out.add(Component.translatable(KEY + "seat_needs", OWLGrade.E.name()));
            }
        }
        return out;
    }

    // ── the latest marks, and the career's demands ────────────────────────

    private static int results(GuiGraphics g, Font font, int x, int y, int w, EducationView view) {
        if (view.lastResults().isEmpty()) {
            return y;
        }
        long passed = view.lastResults().stream().filter(r -> r.result().passing).count();
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "last_sitting",
                        Component.translatable(view.lastResults().getFirst().level().translationKey())),
                Component.translatable(KEY + "passed", passed, view.lastResults().size()), S.ink2());
        for (EducationView.ResultView r : view.lastResults()) {
            Component mark = r.lifted() ? Component.translatable(KEY + "lifted", r.result().name(), r.coursework().name())
                    : Component.literal(r.result().name());
            int markW = font.width(mark);
            UiText.drawFit(g, font, S, Component.translatable(r.subject().translationKey()), x, y, w - markW - 6, S.ink());
            UiText.drawRight(g, font, S, mark, x + w, y, r.result().passing ? S.good() : S.ink3());
            y += LINE;
        }
        return y + 4;
    }

    /** The chosen career's requirements, met or not: the rule the server checks with. */
    private static int career(GuiGraphics g, Font font, int x, int y, int w) {
        Profession profession = ClientOWLCache.getProfession();
        if (profession == null) {
            return y;
        }
        List<ProfessionEligibility.Requirement> asked =
                ProfessionEligibility.requirements(profession, ClientOWLCache.isGoblin());
        y = SheetDraw.head(g, font, x, y, w, Component.translatable(KEY + "career",
                Component.translatable(profession.translationKey())));
        if (asked.isEmpty()) {
            return UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, Component.translatable(KEY + "career_open"),
                    x, y, w, 2) + 4;
        }
        for (ProfessionEligibility.Requirement r : asked) {
            boolean met = r.metBy(ClientOWLCache.getGrades(), ClientOWLCache.getNewtGrades());
            SheetDraw.tick(g, x, y - 1, met);
            UiText.drawFit(g, font, S, Component.translatable(KEY + "requirement",
                    Component.translatable(r.level().translationKey()), Component.translatable(r.subject().translationKey()),
                    Component.translatable(r.minGrade().translationKey())), x + 13, y, w - 13, met ? S.ink3() : S.ink());
            y += LINE;
        }
        return y + 4;
    }

    // ── helpers ───────────────────────────────────────────────────────────

    private static String id(OWLSubject subject) {
        return subject.name().toLowerCase(Locale.ROOT);
    }

    private static String grade(@Nullable OWLGrade grade) {
        return grade == null ? "–" : grade.name();
    }

    /** "7:42" from ticks left. */
    public static String clock(long ticksLeft) {
        long seconds = Math.max(0L, ticksLeft) / 20L;
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60L, seconds % 60L);
    }

    private static long today() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getDayTime() / 24_000L;
    }

    private static long gameTime() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0L : mc.level.getGameTime();
    }
}
