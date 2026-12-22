package at.koopro.wizardsandbeasts.client.education.gui;

import at.koopro.wizardsandbeasts.client.career.gui.ProfessionSelectionScreen;

import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.education.ClientEducationState;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.character.tab.EducationTab;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.education.ClientOWLCache;
import at.koopro.wizardsandbeasts.education.EducationView;
import at.koopro.wizardsandbeasts.network.education.EducationActionC2SPayload;
import at.koopro.wizardsandbeasts.network.education.EducationActionC2SPayload.Action;
import at.koopro.wizardsandbeasts.education.exam.OWLGrade;
import at.koopro.wizardsandbeasts.education.exam.Qualification;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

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

    private static final int BG_WIDTH = 336;
    private static final int BG_HEIGHT = 264;
    /** One paper's two lines in the sitting view. */
    private static final int PAPER_H = 22;

    /** The sheet's height this layout: the sitting grows to hold every paper (an O.W.L. sets nine). */
    private int bgHeight = BG_HEIGHT;
    private static final int PAD = 22;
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
        bgHeight = showsPapers ? Math.max(BG_HEIGHT, 46 + sitting.papers().size() * PAPER_H + 44 + BUTTON_H + PAD)
                : sitting == null ? BG_HEIGHT + lastResultsH() : BG_HEIGHT;
        bgHeight = (bgHeight + 7) / 8 * 8;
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

    private static final int CARD_Y = 70;
    private static final int CARD_W = 142;
    private static final int CARD_H = 136;
    private static final int DESK_BUTTON_H = 18;
    /** Where a card's last block begins: what today would bring, or how a seat is earned. */
    private static final int FORECAST_Y = 74;
    private static final int DAY_BOX = 14;
    private static final int DAY_STEP = 13;
    /** A datapack's longer cycle is written out instead. */
    private static final int MAX_DAY_BOXES = 9;
    private static final int COLOR_OPEN_DAY = 0xFFC9D3A0;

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
        long today = today();
        int cardBottom = top() + CARD_Y + CARD_H;
        ThemedButton owl = button(owlCardX() + 8, cardBottom - DESK_BUTTON_H - 6, CARD_W - 16, DESK_BUTTON_H,
                view.maySitOwl() ? Component.translatable(KEY + "begin", Component.translatable(Qualification.OWL.translationKey()))
                        : opens(view.owlNext(), today),
                () -> send(Action.BEGIN_OWL));
        owl.tone(McStylePanel.ButtonTone.CONFIRM);
        owl.active = view.maySitOwl();
        long seats = newtSeats(view);
        Component newtLabel = view.maySitNewt()
                ? Component.translatable(KEY + "begin", Component.translatable(Qualification.NEWT.translationKey()))
                : seats == 0 ? Component.translatable(KEY + "no_seat")
                : opens(view.newtNext(), today);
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
        ExamInk.seal(g, cx - ExamInk.SEAL_SIZE / 2, top + 18);
        UiText.headline(g, font, Component.translatable(KEY + "authority"), cx, top + 45, right - x, WizardsPalette.PAGE_INK);
        String name = minecraft == null || minecraft.player == null ? "" : minecraft.player.getName().getString();
        drawCentred(g, Component.translatable(KEY + "candidate", name), cx, top + 54, WizardsPalette.PAGE_INK_2);
        g.fill(x, top + 64, right, top + 66, WizardsPalette.PAGE_INK);
        g.fill(x, top + 67, right, top + 68, WizardsPalette.PAGE_INK);

        long today = today();
        long seats = newtSeats(view);
        long owlPassed = ClientOWLCache.getGrades().values().stream().filter(gr -> gr.passing).count();
        renderCard(g, owlCardX(), Qualification.OWL, KEY + "owl_full",
                Component.translatable(KEY + "times", view.owlSittings()),
                Component.translatable(KEY + "best"), view.owlSittings() == 0 ? Component.translatable(KEY + "none_yet")
                        : Component.translatable(KEY + "passed", owlPassed),
                view.maySitOwl() ? Component.translatable(KEY + "stamp_open") : stampDays(view.owlNext(), today),
                view.maySitOwl(), null, forecast(view, Qualification.OWL));
        renderCard(g, newtCardX(), Qualification.NEWT, KEY + "newt_full",
                Component.translatable(KEY + "times", view.newtSittings()),
                Component.translatable(KEY + "seats"), Component.translatable(KEY + "seats_value", seats),
                seats == 0 ? null : view.maySitNewt() ? Component.translatable(KEY + "stamp_open") : stampDays(view.newtNext(), today),
                view.maySitNewt(), seats == 0 ? Component.translatable(KEY + "newt_note") : null,
                forecast(view, Qualification.NEWT));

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
        int wy = top + bgHeight - PAD - DESK_BUTTON_H - 15;
        week(g, view, x, wy, right - x, today);
        // How grades are made: under the cursor over the week and over what today would bring.
        if (designMouseOver(mouseX, mouseY, x, wy, right - x, DAY_BOX)
                || designMouseOver(mouseX, mouseY, owlCardX(), top + CARD_Y + FORECAST_Y, CARD_W, 28)) {
            g.setTooltipForNextFrame(font, font.split(Component.translatable(KEY + "brief"), 220), mouseX, mouseY);
        }
    }

    /** The exam week day by day: today inked red, the days the examiners sit in green, and what that comes to. */
    private void week(GuiGraphics g, EducationView view, int x, int y, int w, long today) {
        EducationView.Week week = view.week();
        int first = week.notice() + 1;
        int last = week.notice() + week.window();
        int tx = x;
        if (week.cycle() <= MAX_DAY_BOXES) {
            int now = (int) Math.floorMod(today, (long) week.cycle());
            for (int day = 0; day < week.cycle(); day++) {
                int dx = x + day * DAY_STEP;
                boolean open = week.open(day);
                g.fill(dx, y, dx + DAY_BOX - 1, y + DAY_BOX - 1, WizardsPalette.GILT_DARK);
                g.fill(dx + 1, y + 1, dx + DAY_BOX - 2, y + DAY_BOX - 2, open ? COLOR_OPEN_DAY : WizardsPalette.PAGE_LIGHT);
                if (day == now) {
                    g.fill(dx + 3, y + 3, dx + DAY_BOX - 4, y + DAY_BOX - 4, WizardsPalette.PAGE_RUBRIC);
                } else {
                    String number = String.valueOf(day + 1);
                    g.drawString(font, number, dx + 7 - (font.width(number) + 1) / 2, y + 2,
                            open ? WizardsPalette.PAGE_INK : WizardsPalette.PAGE_INK_3, false);
                }
            }
            tx += week.cycle() * DAY_STEP + 7;
        }
        Component when = first == last ? Component.translatable(KEY + "week.day", first, week.cycle())
                : Component.translatable(KEY + "week.days", first, last, week.cycle());
        // Promised only to a wizard the owl would really come to.
        if (view.wouldRise(Qualification.OWL) > 0 || view.wouldRise(Qualification.NEWT) > 0) {
            when = when.copy().append(" ").append(Component.translatable(KEY + "week.owl"));
        }
        g.drawString(font, UiText.fit(font, when.getString(), x + w - tx), tx, y + 3, WizardsPalette.PAGE_INK_2, false);
    }

    /** How many papers would come back with each grade today, best grade first; {@code null} with no paper to sit. */
    private static @Nullable Map<OWLGrade, Integer> forecast(EducationView view, Qualification level) {
        Map<OWLGrade, Integer> out = new EnumMap<>(OWLGrade.class);
        for (EducationView.SubjectLine line : view.subjects()) {
            OWLGrade grade = level == Qualification.OWL ? line.projected() : line.newtSeat() ? line.newtProjected() : null;
            if (grade != null) {
                out.merge(grade, 1, Integer::sum);
            }
        }
        return out.isEmpty() ? null : out;
    }

    private void forecast(GuiGraphics g, Map<OWLGrade, Integer> grades, int x, int y) {
        g.drawString(font, Component.translatable(KEY + "forecast"), x, y, WizardsPalette.PAGE_INK_2, false);
        // Six grades at most, on a card 126 wide inside.
        int step = grades.size() > 5 ? 21 : 26;
        for (Map.Entry<OWLGrade, Integer> each : grades.entrySet()) {
            g.fill(x, y + 11, x + step - 2, y + 26, WizardsPalette.PAGE_DEEP);
            g.fill(x + 1, y + 12, x + step - 3, y + 25, WizardsPalette.PAGE_LIGHT);
            String count = String.valueOf(each.getValue());
            String grade = each.getKey().name();
            int tx = x + (step - 2 - font.width(count) - 3 - font.width(grade)) / 2 + 1;
            g.drawString(font, count, tx, y + 15, WizardsPalette.PAGE_INK, false);
            g.drawString(font, grade, tx + font.width(count) + 3, y + 15,
                    each.getKey().passing ? WizardsPalette.PAGE_GOOD : WizardsPalette.PAGE_RUBRIC, false);
            x += step;
        }
    }

    private void renderCard(GuiGraphics g, int x, Qualification level, String fullKey, Component sat,
                            Component secondLabel, Component secondValue, @Nullable Component stamp, boolean open,
                            @Nullable Component note, @Nullable Map<OWLGrade, Integer> forecast) {
        int y = top() + CARD_Y;
        int right = x + CARD_W - 8;
        ExamInk.card(g, x, y, CARD_W, CARD_H);
        UiText.heading(g, font, Component.translatable(level.translationKey()), x + 8, y + 12, CARD_W - 16, WizardsPalette.PAGE_INK);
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
        if (forecast != null) {
            forecast(g, forecast, x + 8, y + FORECAST_Y);
        }
        if (note == null) {
            return;
        }
        int ny = y + FORECAST_Y;
        for (FormattedCharSequence seq : font.split(note, CARD_W - 16)) {
            if (ny > y + CARD_H - DESK_BUTTON_H - 16) break;
            g.drawString(font, seq, x + 8, ny, WizardsPalette.PAGE_INK_3, false);
            ny += 10;
        }
    }

    private static long newtSeats(EducationView view) {
        return view.subjects().stream().filter(EducationView.SubjectLine::newtSeat).count();
    }

    private static long dayCount(long next, long today) {
        return Math.max(1L, next - today);
    }

    private static Component opens(long next, long today) {
        long days = dayCount(next, today);
        return days == 1 ? Component.translatable(KEY + "opens_tomorrow") : Component.translatable(KEY + "opens_in", days);
    }

    private static Component stampDays(long next, long today) {
        long days = dayCount(next, today);
        return days == 1 ? Component.translatable(KEY + "stamp_tomorrow") : Component.translatable(KEY + "stamp_in", days);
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
        int y = top() + 21;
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
        int y = top() + 21;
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
        drawForm(graphics, BG_WIDTH, bgHeight);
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
        return addRenderableWidget(new ThemedButton(sx(designX), sy(designY), sw(designW), sw(designH), label, action).paper());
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

    private long today() {
        return minecraft == null || minecraft.level == null ? 0L : minecraft.level.getDayTime() / 24_000L;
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
