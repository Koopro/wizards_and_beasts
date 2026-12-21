package at.koopro.wizardsandbeasts.client.education.gui;

import at.koopro.wizardsandbeasts.client.career.gui.ProfessionSelectionScreen;

import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.education.ClientEducationState;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.character.tab.EducationTab;
import at.koopro.wizardsandbeasts.client.gui.util.GuiText;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.education.ClientOWLCache;
import at.koopro.wizardsandbeasts.education.EducationView;
import at.koopro.wizardsandbeasts.network.education.EducationActionC2SPayload;
import at.koopro.wizardsandbeasts.network.education.EducationActionC2SPayload.Action;
import at.koopro.wizardsandbeasts.education.exam.Qualification;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The examination desk, on the Wizarding Examinations Authority's paper.
 *
 * <p>Three faces, all drawn from the server's {@link EducationView}:
 * <ul>
 *   <li><b>Desk</b> — when each level may be sat, the latest marks, and the buttons to open an O.W.L. or N.E.W.T.
 *       sitting, read the full sheet or choose a career;</li>
 *   <li><b>Sitting</b> — the clock and every paper's practical, ticked off as the server credits it. The candidate
 *       leaves to do them (a brew or a herb specimen is handed in by using it on the desk) and comes back to hand in;</li>
 *   <li><b>Paper</b> — the written questions, one at a time; the last choice hands the paper in.</li>
 * </ul>
 * Every button sends an intent; the server answers with a fresh view, and the screen re-lays itself out.
 */
public class OWLExamScreen extends ScaledParchmentScreen {

    private static final int BG_WIDTH = 320;
    private static final int BG_HEIGHT = 248;
    /** One paper's two lines in the sitting view. */
    private static final int PAPER_H = 22;

    /** The sheet's height this layout: the sitting grows to hold every paper (an O.W.L. sets nine). */
    private int bgHeight = BG_HEIGHT;
    private static final int PAD = 14;
    private static final int BUTTON_H = 20;
    private static final String KEY = "education.desk.";

    private long seenVersion = -1;
    /** Answering the paper: the question shown, and the choices so far. */
    private boolean answering;
    private final List<Integer> chosen = new ArrayList<>();

    public OWLExamScreen() {
        super(Component.translatable("owls.screen.title"));
    }

    private EducationView view() {
        return ClientEducationState.get();
    }

    private int left() {
        return width / 2 - BG_WIDTH / 2;
    }

    private int top() {
        return height / 2 - bgHeight / 2;
    }

    @Override
    protected void init() {
        super.init();
        seenVersion = ClientEducationState.version();
        EducationView.SittingView sitting = view().sitting();
        boolean showsPapers = sitting != null && !(answering && !sitting.answered() && !sitting.questions().isEmpty());
        // Title, the papers, the three-line brief and the button row.
        bgHeight = showsPapers ? Math.max(BG_HEIGHT, 30 + sitting.papers().size() * PAPER_H + 44 + BUTTON_H + PAD)
                : sitting == null ? BG_HEIGHT + lastResultsH() : BG_HEIGHT;
        layout(BG_WIDTH, bgHeight);
        if (sitting == null) {
            answering = false;
            initDesk();
        } else if (answering && !sitting.answered() && !sitting.questions().isEmpty()) {
            initPaper(sitting);
        } else {
            answering = false;
            initSitting(sitting);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (ClientEducationState.version() != seenVersion) {
            rebuildWidgets();
        }
    }

    // -- desk ----------------------------------------------------------------------------------------
    //
    // GUI redesign B (2026-12-15): the desk is a notice from the Wizarding Examinations Authority (CANON: the
    // body whose examiners set the O.W.L.s, OotP ch.31). One card per level says when it may be sat and, when it
    // may not, why; the sit button lives on its card and says the same thing instead of greying out mutely.

    private static final int CARD_Y = 64;
    private static final int CARD_W = 142;
    private static final int CARD_H = 136;
    private static final int DESK_BUTTON_H = 18;

    private int owlCardX() {
        return left() + PAD;
    }

    private int newtCardX() {
        return left() + BG_WIDTH - PAD - CARD_W;
    }

    /** Height the last sitting's marks take under the cards, 0 before any sitting. */
    private int lastResultsH() {
        int n = view().lastResults().size();
        return n == 0 ? 0 : 16 + (n + 1) / 2 * 11;
    }

    private void initDesk() {
        EducationView view = view();
        long now = now();
        int cardBottom = top() + CARD_Y + CARD_H;
        ThemedButton owl = button(owlCardX() + 8, cardBottom - DESK_BUTTON_H - 6, CARD_W - 16, DESK_BUTTON_H,
                view.maySitOwl() ? Component.translatable(KEY + "begin", Component.translatable(Qualification.OWL.translationKey()))
                        : Component.translatable(KEY + "opens_in", dayCount(view.owlNext(), now)),
                () -> send(Action.BEGIN_OWL));
        owl.tone(McStylePanel.ButtonTone.CONFIRM);
        owl.active = view.maySitOwl();
        long seats = newtSeats(view);
        Component newtLabel = view.maySitNewt()
                ? Component.translatable(KEY + "begin", Component.translatable(Qualification.NEWT.translationKey()))
                : seats == 0 ? Component.translatable(KEY + "no_seat")
                : Component.translatable(KEY + "opens_in", dayCount(view.newtNext(), now));
        ThemedButton newt = button(newtCardX() + 8, cardBottom - DESK_BUTTON_H - 6, CARD_W - 16, DESK_BUTTON_H, newtLabel,
                () -> send(Action.BEGIN_NEWT));
        newt.tone(McStylePanel.ButtonTone.CONFIRM);
        newt.active = view.maySitNewt();

        int row = top() + bgHeight - PAD - DESK_BUTTON_H;
        int x = left() + PAD;
        int inner = BG_WIDTH - 2 * PAD;
        ThemedButton results = button(x, row, 90, DESK_BUTTON_H, Component.translatable("owls.button.view_results"), () -> {
            assert minecraft != null;
            minecraft.setScreen(new OWLResultsReadOnlyScreen(ClientOWLCache.getGrades(), ClientOWLCache.getProfession()));
        });
        results.active = view.owlSittings() > 0;
        ThemedButton career = button(x + 96, row, 104, DESK_BUTTON_H, Component.translatable(KEY + "leaflets"), () -> {
            assert minecraft != null;
            minecraft.setScreen(new ProfessionSelectionScreen(ClientOWLCache.getGrades()));
        });
        career.active = view.careerOpen();
        button(x + 206, row, inner - 206, DESK_BUTTON_H, Component.translatable(KEY + "close"), this::onClose);
    }

    private void renderDesk(GuiGraphics g, int mouseX, int mouseY) {
        EducationView view = view();
        int x = left() + PAD;
        int right = left() + BG_WIDTH - PAD;
        int top = top();
        int cx = width / 2;
        ExamInk.seal(g, cx - ExamInk.SEAL_SIZE / 2, top + 9);
        drawCentred(g, Component.translatable(KEY + "authority"), cx, top + 32, WizardsPalette.PAGE_RUBRIC);
        String name = minecraft == null || minecraft.player == null ? "" : minecraft.player.getName().getString();
        drawCentred(g, Component.translatable(KEY + "candidate", name), cx, top + 43, WizardsPalette.PAGE_INK_2);
        g.fill(x, top + 54, right, top + 55, WizardsPalette.PAGE_INK);
        g.fill(x, top + 56, right, top + 57, WizardsPalette.PAGE_SHADE);

        long now = now();
        long seats = newtSeats(view);
        long owlPassed = ClientOWLCache.getGrades().values().stream().filter(gr -> gr.passing).count();
        renderCard(g, owlCardX(), Qualification.OWL, KEY + "owl_full",
                Component.translatable(KEY + "times", view.owlSittings()),
                Component.translatable(KEY + "best"), view.owlSittings() == 0 ? Component.translatable(KEY + "none_yet")
                        : Component.translatable(KEY + "passed", owlPassed),
                view.maySitOwl() ? Component.translatable(KEY + "stamp_open") : stampDays(view.owlNext(), now),
                view.maySitOwl(), Component.translatable(KEY + "owl_note"));
        renderCard(g, newtCardX(), Qualification.NEWT, KEY + "newt_full",
                Component.translatable(KEY + "times", view.newtSittings()),
                Component.translatable(KEY + "seats"), Component.translatable(KEY + "seats_value", seats),
                seats == 0 ? null : view.maySitNewt() ? Component.translatable(KEY + "stamp_open") : stampDays(view.newtNext(), now),
                view.maySitNewt(), Component.translatable(KEY + "newt_note"));

        int y = top + CARD_Y + CARD_H + 6;
        if (!view.lastResults().isEmpty()) {
            g.drawString(font, Component.translatable(KEY + "last", Component.translatable(
                    view.lastResults().getFirst().level().translationKey())), x, y, WizardsPalette.PAGE_RUBRIC, false);
            y += 12;
            int w = right - x;
            int col = 0;
            for (EducationView.ResultView r : view.lastResults()) {
                String mark = r.lifted() ? r.coursework().name() + "→" + r.result().name() : r.result().name();
                int colX = x + col * (w / 2);
                int cw = w / 2 - 6;
                g.drawString(font, UiText.fit(font, Component.translatable(r.subject().translationKey()).getString(),
                        cw - font.width(mark) - 4), colX, y, WizardsPalette.PAGE_INK, false);
                g.drawString(font, mark, colX + cw - font.width(mark), y,
                        r.result().passing ? WizardsPalette.PAGE_GOOD : WizardsPalette.PAGE_INK_3, false);
                if (++col == 2) {
                    col = 0;
                    y += 11;
                }
            }
        }
        // How grades are made, one line on the sheet and the whole brief under the cursor.
        Component hint = Component.translatable(KEY + "hint");
        int hy = top + bgHeight - PAD - DESK_BUTTON_H - 12;
        g.drawString(font, hint, x, hy, WizardsPalette.PAGE_INK_3, false);
        if (designMouseOver(mouseX, mouseY, x, hy - 1, font.width(hint), 10)) {
            g.setTooltipForNextFrame(font, font.split(Component.translatable(KEY + "brief"), 220), mouseX, mouseY);
        }
    }

    private void renderCard(GuiGraphics g, int x, Qualification level, String fullKey, Component sat,
                            Component secondLabel, Component secondValue, @Nullable Component stamp, boolean open,
                            Component note) {
        int y = top() + CARD_Y;
        int right = x + CARD_W - 8;
        ExamInk.card(g, x, y, CARD_W, CARD_H);
        ExamInk.big(g, font, Component.translatable(level.translationKey()), x + 8, y + 7, 2, WizardsPalette.PAGE_INK);
        if (stamp != null) {
            ExamInk.stamp(g, font, stamp, right + 2, y + 8, open ? WizardsPalette.PAGE_GOOD : WizardsPalette.PAGE_RUBRIC);
        }
        // The level's full name on up to two lines, never cut: "Nastily Exhausting Wizarding Test" is the joke.
        int fy = y + 26;
        for (FormattedCharSequence seq : font.split(Component.translatable(fullKey), CARD_W - 16)) {
            if (fy > y + 36) break;
            g.drawString(font, seq, x + 8, fy, WizardsPalette.PAGE_INK_2, false);
            fy += 10;
        }
        ExamInk.ledger(g, font, Component.translatable(KEY + "sat"), sat, x + 8, right, y + 50);
        ExamInk.ledger(g, font, secondLabel, secondValue, x + 8, right, y + 61);
        int ny = y + 74;
        for (FormattedCharSequence seq : font.split(note, CARD_W - 16)) {
            if (ny > y + CARD_H - DESK_BUTTON_H - 16) break;
            g.drawString(font, seq, x + 8, ny, WizardsPalette.PAGE_INK_3, false);
            ny += 10;
        }
    }

    private static long newtSeats(EducationView view) {
        return view.subjects().stream().filter(EducationView.SubjectLine::newtSeat).count();
    }

    private static long dayCount(long next, long now) {
        return Math.max(1L, (next - now + 23_999L) / 24_000L);
    }

    private static Component stampDays(long next, long now) {
        return Component.translatable(KEY + "stamp_in", dayCount(next, now));
    }

    /** Whether the cursor (screen space) is over a design-space rectangle. */
    private boolean designMouseOver(int mouseX, int mouseY, int x, int y, int w, int h) {
        int sx0 = sx(x);
        int sy0 = sy(y);
        return mouseX >= sx0 && mouseX < sx0 + sw(w) && mouseY >= sy0 && mouseY < sy0 + sw(h);
    }

    // -- sitting -------------------------------------------------------------------------------------

    private void initSitting(EducationView.SittingView sitting) {
        int cx = width / 2;
        int row = top() + bgHeight - PAD - BUTTON_H;
        boolean paper = !sitting.questions().isEmpty() && !sitting.answered();
        ThemedButton written = button(cx - 130, row, 84, Component.translatable(KEY + "paper", sitting.questions().size()),
                () -> {
                    answering = true;
                    chosen.clear();
                    rebuildWidgets();
                });
        written.active = paper;
        button(cx - 42, row, 84, Component.translatable(KEY + "hand_in"), () -> send(Action.HAND_IN))
                .tone(McStylePanel.ButtonTone.CONFIRM);
        button(cx + 46, row, 84, Component.translatable(KEY + "leave"), this::onClose);
    }

    private void renderSitting(GuiGraphics g, EducationView.SittingView sitting) {
        int x = left() + PAD;
        int w = BG_WIDTH - PAD * 2;
        int y = top() + 12;
        drawCentred(g, Component.translatable(KEY + "sitting_title", Component.translatable(sitting.level().translationKey()),
                EducationTab.clock(sitting.deadline() - now())), width / 2, y, WizardsPalette.PAGE_RUBRIC);
        y += 16;
        // Two lines a paper: the subject, then its practical in smaller ink — one line cut the practical in half.
        for (EducationView.PaperLine paper : sitting.papers()) {
            String mark = paper.done() ? "✔ " : "• ";
            g.drawString(font, UiText.fit(font, mark + Component.translatable(paper.subject().translationKey())
                    .getString(), w), x, y, paper.done() ? WizardsPalette.PAGE_GOOD : WizardsPalette.PAGE_INK, false);
            y += 10;
            g.drawString(font, UiText.fit(font, Component.translatable(paper.practical()).getString(), w - 10),
                    x + 10, y, WizardsPalette.PAGE_INK_3, false);
            y += PAPER_H - 10;
        }
        y += 4;
        paragraph(g, x, y, w, Component.translatable(KEY + "sitting_brief"), WizardsPalette.PAGE_INK_3);
    }

    // -- written paper -------------------------------------------------------------------------------

    private void initPaper(EducationView.SittingView sitting) {
        int index = chosen.size();
        if (index >= sitting.questions().size()) {
            return;
        }
        EducationView.QuestionLine question = sitting.questions().get(index);
        int x = left() + PAD;
        int y = top() + bgHeight - PAD - BUTTON_H * 4 - 12;
        for (int i = 0; i < question.options().size(); i++) {
            int option = i;
            button(x, y, BG_WIDTH - PAD * 2, question.options().get(i), () -> choose(option));
            y += BUTTON_H + 4;
        }
        button(width / 2 - 42, y, 84, Component.translatable(KEY + "back"), () -> {
            answering = false;
            chosen.clear();
            rebuildWidgets();
        });
    }

    private void choose(int option) {
        chosen.add(option);
        EducationView.SittingView sitting = view().sitting();
        if (sitting != null && chosen.size() >= sitting.questions().size()) {
            ClientPacketDistributor.sendToServer(new EducationActionC2SPayload(Action.ANSWER, List.copyOf(chosen)));
            answering = false;
            chosen.clear();
        }
        rebuildWidgets();
    }

    private void renderPaper(GuiGraphics g, EducationView.SittingView sitting) {
        int index = Math.min(chosen.size(), sitting.questions().size() - 1);
        EducationView.QuestionLine question = sitting.questions().get(index);
        int x = left() + PAD;
        int w = BG_WIDTH - PAD * 2;
        int y = top() + 12;
        drawCentred(g, Component.translatable(KEY + "question", index + 1, sitting.questions().size(),
                Component.translatable(question.subject().translationKey())), width / 2, y, WizardsPalette.PAGE_RUBRIC);
        y += 18;
        paragraph(g, x, y, w, question.question(), WizardsPalette.PAGE_INK);
    }

    // -- frame ---------------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // No renderBackground() here: the screen framework already ran it for this frame.
        beginScaledPass(graphics);
        drawParchment(graphics, BG_WIDTH, bgHeight);
        EducationView.SittingView sitting = view().sitting();
        if (sitting == null) {
            renderDesk(graphics, mouseX, mouseY);
        } else if (answering && !sitting.questions().isEmpty()) {
            renderPaper(graphics, sitting);
        } else {
            renderSitting(graphics, sitting);
        }
        graphics.pose().popMatrix();
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private ThemedButton button(int designX, int designY, int designW, Component label, Runnable action) {
        return button(designX, designY, designW, BUTTON_H, label, action);
    }

    private ThemedButton button(int designX, int designY, int designW, int designH, Component label, Runnable action) {
        return addRenderableWidget(new ThemedButton(sx(designX), sy(designY), sw(designW), sw(designH), label, action));
    }

    /**
     * A status line, wrapped to at most two lines and ellipsised past that. It was cut at the sheet's edge:
     * "N.E.W.T.: no seat yet (an O.W.L. of Exceeds Expecta".
     */
    private int line(GuiGraphics g, int x, int y, int w, Component text, int colour) {
        List<FormattedCharSequence> lines = font.split(text, w);
        for (int i = 0; i < lines.size() && i < 2; i++) {
            if (i == 1 && lines.size() > 2) {
                StringBuilder sb = new StringBuilder();
                lines.get(i).accept((index, style, cp) -> {
                    sb.appendCodePoint(cp);
                    return true;
                });
                g.drawString(font, UiText.fit(font, sb + "…", w), x, y, colour, false);
            } else {
                g.drawString(font, lines.get(i), x, y, colour, false);
            }
            y += 10;
        }
        return y + 1;
    }

    private int paragraph(GuiGraphics g, int x, int y, int w, Component text, int colour) {
        for (FormattedCharSequence seq : font.split(text, w)) {
            g.drawString(font, seq, x, y, colour, false);
            y += 10;
        }
        return y;
    }

    private long now() {
        return minecraft == null || minecraft.level == null ? 0L : minecraft.level.getGameTime();
    }

    private static void send(Action action) {
        ClientPacketDistributor.sendToServer(EducationActionC2SPayload.of(action));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
