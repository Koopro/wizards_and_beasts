package at.koopro.wizardsandbeasts.client.journey.gui;

import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.BookChrome;
import at.koopro.wizardsandbeasts.client.gui.ui.BookScroll;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedChip;
import at.koopro.wizardsandbeasts.client.journey.PlannerPin;
import at.koopro.wizardsandbeasts.network.career.CareerActionC2SPayload;
import at.koopro.wizardsandbeasts.network.education.EducationActionC2SPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Homework Planner (OotP ch. 23): an open leather planner with one list. The left page holds everything there is
 * to do in the order it is due, or what is done; under it the planner nags in rhyme. The right page reads the chosen
 * task: what to do, how far along, what it pays, and a button that pins it to the screen as a note
 * ({@link PlannerPin}).
 *
 * <p>Read-only over synced state ({@link QuestJournal}); it asks once for fresh career and exam news when it opens and
 * re-reads the list twice a second, so a task done while it is open leaves the list by itself.
 */
@NullMarked
public final class QuestJournalScreen extends Screen {

    private static final String KEY = "gui.wizards_and_beasts.journal.";
    private static final UiSurface S = UiSurface.PAGE;
    static final int W = 320;
    static final int H = 200;
    private static final int PAD = 8;
    private static final int ROW_H = 25;
    private static final int LIST_TOP = 32;
    /** Two lines of rhyme under the list. */
    private static final int FOOT_H = 26;
    private static final int BUTTON_H = 14;
    private static final int REFRESH_TICKS = 10;

    private final BookScroll page = new BookScroll();
    private final Map<String, ItemStack> icons = new HashMap<>();
    private boolean showDone;
    private @Nullable String selected;
    private List<QuestJournal.Entry> todo = List.of();
    private List<QuestJournal.Entry> entries = List.of();
    private @Nullable ThemedButton pin;
    private boolean asked;
    private int scroll;
    private int age;
    private int left;
    private int top;

    public QuestJournalScreen() {
        this(false);
    }

    /** The planner opened on what is done, or on what is left (the capture harness asks for both). */
    public QuestJournalScreen(boolean showDone) {
        super(Component.translatable(KEY + "title"));
        this.showDone = showDone;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        if (!asked) {
            asked = true;
            ClientPacketDistributor.sendToServer(new CareerActionC2SPayload(CareerActionC2SPayload.Action.VIEW, ""));
            ClientPacketDistributor.sendToServer(EducationActionC2SPayload.of(EducationActionC2SPayload.Action.VIEW));
        }
        int cx = listX();
        for (boolean done : new boolean[]{false, true}) {
            Component label = Component.translatable(KEY + (done ? "tab.done" : "tab.todo"));
            int w = ThemedChip.widthFor(font, label);
            addRenderableWidget(new ThemedChip(cx, top + BookChrome.BORDER + 4, w, 13, label, () -> {
                showDone = done;
                selected = null;
                scroll = 0;
                page.reset();
                refresh();
            }, () -> showDone == done).paper());
            cx += w + 3;
        }
        Component up = Component.translatable(KEY + "pin");
        Component down = Component.translatable(KEY + "unpin");
        int w = Math.max(font.width(up), font.width(down)) + 12;
        pin = addRenderableWidget(new ThemedButton(detailX() + detailW() - w, detailBottom() - BUTTON_H, w, BUTTON_H, up,
                this::togglePin).paper());
        refresh();
    }

    @Override
    public void tick() {
        if (++age % REFRESH_TICKS == 0) {
            refresh();
        }
    }

    private void refresh() {
        todo = QuestJournal.todo();
        entries = showDone ? QuestJournal.done() : todo;
        if (indexOfSelected() < 0) {
            selected = entries.isEmpty() ? null : entries.getFirst().id();
            page.reset();
        }
        ThemedButton button = pin;
        if (button != null) {
            String id = selected;
            button.visible = !showDone && id != null;
            button.setMessage(Component.translatable(KEY + (id != null && PlannerPin.isPinned(id) ? "unpin" : "pin")));
        }
    }

    private void togglePin() {
        String id = selected;
        if (id != null) {
            PlannerPin.pin(PlannerPin.isPinned(id) ? null : id);
            refresh();
        }
    }

    private int indexOfSelected() {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).id().equals(selected)) {
                return i;
            }
        }
        return -1;
    }

    // -- geometry --------------------------------------------------------------------------------

    private int listX() {
        return BookChrome.leftPageX(left) + PAD;
    }

    private static int listW() {
        return BookChrome.pageW(W) - 2 * PAD - 4;
    }

    private static int visibleRows() {
        return (H - BookChrome.BORDER - LIST_TOP - FOOT_H) / ROW_H;
    }

    private int detailX() {
        return BookChrome.rightPageX(left, W) + PAD;
    }

    private static int detailW() {
        return BookChrome.pageW(W) - PAD - BookChrome.RIBBON_INSET - 4;
    }

    private int detailBottom() {
        return top + H - BookChrome.BORDER - 4;
    }

    // -- drawing ---------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        BookChrome.draw(g, BookChrome.FIELD_JOURNAL, left, top, W, H);
        super.render(g, mouseX, mouseY, partialTick);
        drawList(g, mouseX, mouseY);
        int i = indexOfSelected();
        if (i >= 0) {
            QuestJournal.Entry entry = entries.get(i);
            page.draw(g, S, detailX(), top + BookChrome.BORDER + 4, detailW(),
                    detailBottom() - (showDone ? 0 : BUTTON_H + 4), y -> drawDetail(g, entry, y));
        }
    }

    private void drawList(GuiGraphics g, int mouseX, int mouseY) {
        int x = listX();
        int w = listW();
        UiText.drawRight(g, font, S, Component.translatable(KEY + "day", QuestJournal.day()), x + w,
                top + BookChrome.BORDER + 7, S.ink3());
        Ui.hairline(g, S, x, top + LIST_TOP - 6, w);
        UiText.drawWrapped(g, font, S, UiText.Role.CAPTION, QuestJournal.rhyme(todo), x,
                top + H - BookChrome.BORDER - FOOT_H + 4, w, 2);
        if (entries.isEmpty()) {
            String state = showDone ? "empty.done" : "empty.todo";
            Ui.emptyState(g, font, S, new Ui.Rect(x, top + LIST_TOP, w, visibleRows() * ROW_H),
                    Component.translatable(KEY + state), Component.translatable(KEY + state + ".hint"));
            return;
        }
        int rows = visibleRows();
        scroll = Mth.clamp(scroll, 0, Math.max(0, entries.size() - rows));
        int over = rowAt(mouseX, mouseY);
        for (int r = 0; r < rows && scroll + r < entries.size(); r++) {
            QuestJournal.Entry e = entries.get(scroll + r);
            int ry = top + LIST_TOP + r * ROW_H;
            if (e.id().equals(selected)) {
                g.fill(x - 2, ry - 2, x + w + 2, ry + ROW_H - 3, S.selectWash());
                g.fill(x - 2, ry - 2, x - 1, ry + ROW_H - 3, WizardsPalette.PAGE_RUBRIC);
            } else if (over == scroll + r) {
                g.fill(x - 2, ry - 2, x + w + 2, ry + ROW_H - 3, S.hoverWash());
            }
            g.renderItem(icon(e.icon()), x, ry + 1);
            UiText.drawFit(g, font, S, e.title(), x + 19, ry, w - 19, S.ink());
            UiText.drawFit(g, font, S, e.status(), x + 19, ry + 10, w - 19, colour(e.tone()));
        }
        if (entries.size() > rows) {
            // a mark in the margin, as on the page opposite: the rhyme keeps the foot to itself
            int h = rows * ROW_H - 4;
            int mark = Math.max(12, h * rows / entries.size());
            int y = top + LIST_TOP + (h - mark) * scroll / (entries.size() - rows);
            g.fill(x + w + 3, y, x + w + 4, y + mark, S.ink3());
        }
    }

    private static int colour(QuestJournal.Tone tone) {
        return switch (tone) {
            case PLAIN -> S.ink2();
            case GOOD -> WizardsPalette.PAGE_GOOD;
            case SOON -> WizardsPalette.GILT_DARK;
            case URGENT -> WizardsPalette.PAGE_RUBRIC;
        };
    }

    private ItemStack icon(String id) {
        return icons.computeIfAbsent(id, i -> new ItemStack(BuiltInRegistries.ITEM.getValue(
                Identifier.fromNamespaceAndPath("wizards_and_beasts", i))));
    }

    /** Draws the chosen task from {@code y} down and returns where it ends. */
    private int drawDetail(GuiGraphics g, QuestJournal.Entry e, int y) {
        int x = detailX();
        int w = detailW();
        y = UiText.drawWrapped(g, font, S, UiText.Role.HEADING, e.title(), x, y + 2, w, 2);
        Ui.hairline(g, S, x, y, w);
        y = UiText.drawWrapped(g, font, S, UiText.Role.BODY, e.body(), x, y + 5, w, 24) + 3;
        for (QuestJournal.Bar bar : e.bars()) {
            y = Ui.labelledBar(g, font, S, x, y, w, bar.label(), bar.value(), bar.fraction(), WizardsPalette.GILT_DARK);
        }
        Component reward = e.reward();
        if (reward == null) {
            return y;
        }
        Component get = Component.translatable(KEY + "you_get");
        g.drawString(font, get, x, y, S.ink3(), false);
        if (font.width(get) + 6 + font.width(reward) <= w) {
            UiText.drawRight(g, font, S, reward, x + w, y, WizardsPalette.PAGE_GOOD);
            return y + 12;
        }
        for (var line : font.split(reward, w)) {
            y += 11;
            g.drawString(font, line, x, y, WizardsPalette.PAGE_GOOD, false);
        }
        return y + 12;
    }

    // -- input -----------------------------------------------------------------------------------

    private int rowAt(double mouseX, double mouseY) {
        int x = listX();
        int y0 = top + LIST_TOP - 2;
        if (mouseX < x - 2 || mouseX >= x + listW() + 2 || mouseY < y0) {
            return -1;
        }
        int r = (int) ((mouseY - y0) / ROW_H);
        int i = scroll + r;
        return r < visibleRows() && i < entries.size() ? i : -1;
    }

    private void select(int i) {
        if (i < 0 || i >= entries.size()) {
            return;
        }
        selected = entries.get(i).id();
        page.reset();
        if (i < scroll) {
            scroll = i;
        } else if (i >= scroll + visibleRows()) {
            scroll = i - visibleRows() + 1;
        }
        refresh();
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0f));
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        int i = rowAt(event.x(), event.y());
        select(i);
        return i >= 0;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_DOWN || event.key() == GLFW.GLFW_KEY_UP) {
            select(indexOfSelected() + (event.key() == GLFW.GLFW_KEY_DOWN ? 1 : -1));
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= BookChrome.rightPageX(left, W)) {
            page.scroll(scrollY);
        } else {
            scroll -= (int) Math.signum(scrollY);
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
