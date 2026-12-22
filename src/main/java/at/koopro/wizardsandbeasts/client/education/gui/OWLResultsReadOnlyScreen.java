package at.koopro.wizardsandbeasts.client.education.gui;

import at.koopro.wizardsandbeasts.client.career.gui.ProfessionSelectionScreen;

import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.education.ClientOWLCache;
import at.koopro.wizardsandbeasts.education.exam.OWLGrade;
import at.koopro.wizardsandbeasts.education.exam.OWLSubject;
import at.koopro.wizardsandbeasts.career.Profession;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The O.W.L. results, as the letter that brings them (GUI redesign B, 2026-12-15).
 *
 * <p>Laid out after Harry's own results letter (CANON, HBP ch.5): the heading "Ordinary Wizarding Level
 * Results", the key of pass and fail grades, then "<name> has achieved:" and one line a subject with its
 * letter. The letters are written large, green for a pass and red for a fail, because the letter is what a
 * candidate's eye goes to. Subjects the game does not examine are named once at the foot ("Not sat") rather
 * than listed with a dash each. The Authority's seal closes the letter.
 *
 * <p>Opened from the examination desk after a sitting. Read-only; the careers leaflets are one click away
 * while the career choice is open.
 */
public class OWLResultsReadOnlyScreen extends ScaledParchmentScreen {

    private static final int W = 272;
    private static final int PAD = 22;
    private static final int ROW_H = 17;
    private static final int BUTTON_H = 16;
    /** Heading, rule, the grade key and the "has achieved" line: where the first subject row starts. */
    private static final int ROWS_TOP = 109;
    private static final String KEY = "owls.letter.";

    private final Map<OWLSubject, OWLGrade> grades;
    @Nullable
    private final Profession profession;
    private final List<OWLSubject> examined = new ArrayList<>();
    private final List<OWLSubject> notSat = new ArrayList<>();
    private int h;

    public OWLResultsReadOnlyScreen(
            @NonNull Map<OWLSubject, OWLGrade> grades,
            @Nullable Profession profession) {
        super(Component.translatable("owls.screen.results_title"));
        this.grades = grades;
        this.profession = profession;
        for (OWLSubject subject : OWLSubject.values()) {
            (subject.examined() ? examined : notSat).add(subject);
        }
    }

    @Override
    protected void init() {
        super.init();
        h = ROWS_TOP + examined.size() * ROW_H + 8 + (notSat.isEmpty() ? 0 : 24) + footLines() * 10 + 8
                + BUTTON_H + PAD;
        h = (h + 7) / 8 * 8;
        layout(W, h);
        int left = width / 2 - W / 2 + PAD;
        int by = height / 2 + h / 2 - PAD - BUTTON_H + 4;
        int x = left;
        addRenderableWidget(new ThemedButton(sx(x), sy(by), sw(76), sw(BUTTON_H),
                Component.translatable(KEY + "fold"), this::onClose).paper());
        x += 80;
        if (ClientOWLCache.isCareerOpen()) {
            addRenderableWidget(new ThemedButton(sx(x), sy(by), sw(96), sw(BUTTON_H),
                    Component.translatable("education.desk.leaflets"), () -> {
                        assert minecraft != null;
                        minecraft.setScreen(new ProfessionSelectionScreen(grades));
                    }).paper().tone(McStylePanel.ButtonTone.CONFIRM));
        }
    }

    private int footLines() {
        return 1 + (resitDays() > 0 ? 1 : 0) + (profession != null ? 1 : 0);
    }

    private long resitDays() {
        long today = minecraft == null || minecraft.level == null ? 0L : minecraft.level.getDayTime() / 24_000L;
        return Math.max(0L, ClientOWLCache.getNextSittingDay() - today);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // No renderBackground() here: the screen framework already ran it for this frame.
        int left = width / 2 - W / 2;
        int top = height / 2 - h / 2;
        int x = left + PAD;
        int right = left + W - PAD;
        beginScaledPass(g);
        drawForm(g, W, h);

        Component heading = Component.translatable(KEY + "heading");
        drawCentred(g, Component.translatable("education.desk.authority"), width / 2, top + 20, WizardsPalette.PAGE_INK_2);
        UiText.headline(g, font, heading, width / 2, top + 34, right - x + 4, WizardsPalette.PAGE_INK);
        g.fill(x, top + 45, right, top + 47, WizardsPalette.PAGE_INK);
        g.fill(x, top + 48, right, top + 49, WizardsPalette.PAGE_INK);

        // The key, as printed on every results letter.
        int ky = top + 53;
        int failX = x + (right - x) * 5 / 8;
        g.drawString(font, Component.translatable(KEY + "pass_grades"), x, ky, WizardsPalette.PAGE_GOOD, false);
        g.drawString(font, Component.translatable(KEY + "fail_grades"), failX, ky, WizardsPalette.PAGE_RUBRIC, false);
        OWLGrade[] all = OWLGrade.values();
        for (int i = 0; i < 3; i++) {
            keyLine(g, all[i], x + 4, ky + 10 + i * 9, failX - x - 8);
            keyLine(g, all[i + 3], failX + 4, ky + 10 + i * 9, right - failX - 4);
        }
        g.fill(x, top + 91, right, top + 92, WizardsPalette.PAGE_INK);

        String name = minecraft == null || minecraft.player == null ? "" : minecraft.player.getName().getString();
        g.drawString(font, Component.translatable(KEY + "achieved", name.toUpperCase(Locale.ROOT)), x, top + 95,
                WizardsPalette.PAGE_INK, false);

        int y = top + ROWS_TOP;
        int passed = 0;
        for (OWLSubject subject : examined) {
            OWLGrade grade = grades.getOrDefault(subject, OWLGrade.T);
            if (grade.passing) passed++;
            Component subjectName = Component.translatable(subject.translationKey());
            int letterX = right - 12;
            String shown = UiText.fit(font, subjectName.getString(), letterX - x - 14);
            g.drawString(font, shown, x + 6, y, WizardsPalette.PAGE_INK, false);
            ExamInk.leader(g, x + 8 + font.width(shown), letterX - 4, y);
            g.drawString(font, UiText.title(Component.literal(grade.name())), letterX, y,
                    grade.passing ? WizardsPalette.PAGE_GOOD : WizardsPalette.PAGE_RUBRIC, false);
            y += ROW_H;
        }
        y += 2;
        g.fill(x, y, right, y + 1, WizardsPalette.PAGE_SHADE);
        y += 6;
        if (!notSat.isEmpty()) {
            List<String> names = notSat.stream().map(s -> Component.translatable(s.translationKey()).getString()).toList();
            var lines = font.split(Component.translatable(KEY + "not_sat", String.join(", ", names)), right - x - 36);
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                g.drawString(font, lines.get(i), x, y + i * 10, WizardsPalette.PAGE_INK_3, false);
            }
            y += 24;
        }
        g.drawString(font, Component.translatable(KEY + "passed", passed), x, y, WizardsPalette.PAGE_INK, false);
        y += 10;
        long days = resitDays();
        if (days > 0) {
            g.drawString(font, Component.translatable("owls.screen.resit_in", days), x, y, WizardsPalette.PAGE_INK_2, false);
            y += 10;
        }
        if (profession != null) {
            g.drawString(font, Component.translatable("owls.screen.profession_chosen",
                    Component.translatable(profession.translationKey())), x, y, WizardsPalette.PAGE_RUBRIC, false);
        }
        ExamInk.letterSeal(g, right - ExamInk.LETTER_SEAL_W + 2, top + h - PAD - ExamInk.LETTER_SEAL_H + 2);

        g.pose().popMatrix();
        super.render(g, mouseX, mouseY, partialTick);
    }

    /** "Outstanding (O)", shortened if the column is narrow. */
    private void keyLine(GuiGraphics g, OWLGrade grade, int x, int y, int w) {
        String text = Component.translatable(grade.translationKey()).getString() + " (" + grade.name() + ")";
        g.drawString(font, UiText.fit(font, text, w), x, y, WizardsPalette.PAGE_INK_2, false);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
