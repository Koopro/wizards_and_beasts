package at.koopro.wizardsandbeasts.client.gui.config;

import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.client.education.gui.ScaledParchmentScreen;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.ConfirmDialog;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.util.GuiText;
import at.koopro.wizardsandbeasts.client.gui.widget.ScrollList;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedTextField;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The mod's settings: one Ministry sheet with the chapters down the left and the chosen chapter's settings on the
 * right, each with a plain name, a line that says what it does, and its control. What differs from how the mod came
 * can be put back one by one or by the page, and a search runs through every chapter at once.
 *
 * <p>Laid out in design pixels and drawn in one scaled pass, controls included ({@link ConfigWidgets}); only the text
 * fields draw themselves. Settings off the page keep their widgets, parked outside the window, so Tab walks all of them
 * and the page follows.
 */
public class WizardsConfigScreen extends ScaledParchmentScreen {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final UiSurface S = UiSurface.BOARD;
    private static final String KEY = ConfigWidgets.KEY;

    private static final int W = 520;
    private static final int H = 300;
    private static final int EDGE = 16;
    private static final int LEFT_W = 134;
    private static final int CHAPTER_Y = 54;
    private static final int CHAPTER_STEP = 17;
    private static final int CHAPTER_H = 16;
    private static final int PAGE_X = 166;
    private static final int PAGE_Y = 52;
    private static final int ROW_H = 38;
    private static final int ROWS = 6;
    /** Name and line on the left of a row, control on the right of this column. */
    private static final int CONTROL_W = 116;
    private static final int DIAL_W = 64;
    private static final int TAB_W = 5;
    private static final int TOGGLE_W = 40;
    private static final int CHOICE_W = 90;
    private static final int FIELD_W = 58;
    private static final int CONTROL_H = 16;
    private static final int CONTROL_DY = 4;
    private static final int ASIDE_DY = 23;
    /** Where the widgets of settings that are scrolled off the page wait. */
    private static final int PARKED = -10_000;

    /** One setting on the page. {@code widget} is null for a list, which is only shown. */
    private record Row(SettingsChapter chapter, SettingsChapter.Entry entry, ModConfigSpec.ConfigValue<?> value,
                       @Nullable AbstractWidget widget, ConfigWidgets.Spot reset) {}

    private final Screen parent;
    private final Map<SettingsChapter, ConfigWidgets.Spot> chapters = new EnumMap<>(SettingsChapter.class);
    private final List<Row> rows = new ArrayList<>();
    private final ScrollList list = new ScrollList(ROW_H);
    private final ConfirmDialog confirm = new ConfirmDialog();
    private final Set<ModConfigSpec.ConfigValue<?>> unsaved = new HashSet<>();
    private SettingsChapter chapter = SettingsChapter.SPELLS;
    private String query = "";
    private @Nullable ThemedTextField search;
    private ConfigWidgets.@Nullable Spot resetPage;
    private ConfigWidgets.@Nullable Spot done;

    public WizardsConfigScreen(Screen parent) {
        super(Component.translatable(KEY + "title"));
        this.parent = parent;
    }

    /** The screen open at one chapter, by its id, for the UI capture harness. */
    public static Screen chapter(Screen parent, String name) {
        WizardsConfigScreen screen = new WizardsConfigScreen(parent);
        screen.chapter = SettingsChapter.valueOf(name.toUpperCase(Locale.ROOT));
        return screen;
    }

    /** The screen with something looked for, for the UI capture harness. */
    public static Screen searching(Screen parent, String words) {
        WizardsConfigScreen screen = new WizardsConfigScreen(parent);
        screen.query = words;
        return screen;
    }

    /** The Blood Quill gate, for the UI capture harness. */
    public static Screen darkArtsGate(Screen parent) {
        return new DarkArtsGateScreen(parent, () -> parent);
    }

    // ── building ──────────────────────────────────────────────────────────

    @Override
    protected void init() {
        super.init();
        layout(W, H);
        rows.clear();
        chapters.clear();

        search = new ThemedTextField(font, sx(left() + EDGE), sy(top() + 34), sw(LEFT_W), sw(16),
                Component.translatable(KEY + "search")).inkHint(Component.translatable(KEY + "search"));
        search.setMaxLength(40);
        search.setValue(query);
        search.setResponder(text -> {
            if (!text.equals(query)) {
                query = text;
                turnPage();
            }
        });
        addRenderableWidget(search);
        for (SettingsChapter c : SettingsChapter.values()) {
            ConfigWidgets.Spot spot = new ConfigWidgets.Spot(Component.translatable(c.nameKey()), () -> open(c));
            place(spot, left() + EDGE, top() + CHAPTER_Y + c.ordinal() * CHAPTER_STEP, LEFT_W, CHAPTER_H);
            chapters.put(c, addRenderableWidget(spot));
        }
        Component all = Component.translatable(KEY + "reset_page");
        resetPage = addRenderableWidget(new ConfigWidgets.Spot(all, this::askResetPage));
        place(resetPage, right() - font.width(all), top() + 35, font.width(all), 12);
        Component finished = Component.translatable("gui.done");
        done = addRenderableWidget(new ConfigWidgets.Spot(finished, this::onClose));
        place(done, right() - font.width(finished), top() + 13, font.width(finished), 12);

        list.setBounds(left() + PAGE_X, top() + PAGE_Y, W - PAGE_X - EDGE, ROWS * ROW_H);
        fillRows();
    }

    private int left() {
        return width / 2 - W / 2;
    }

    private int top() {
        return height / 2 - H / 2;
    }

    private int right() {
        return left() + W - EDGE;
    }

    private void place(AbstractWidget widget, int x, int y, int w, int h) {
        widget.setX(sx(x));
        widget.setY(sy(y));
        widget.setWidth(sw(w));
        widget.setHeight(sw(h));
    }

    private void open(SettingsChapter picked) {
        chapter = picked;
        query = "";
        if (search != null) {
            search.setValue("");
        }
        turnPage();
    }

    /** Another chapter or another search: new rows, from the top. */
    private void turnPage() {
        list.setScrollOffset(0);
        fillRows();
    }

    private boolean searching() {
        return !query.isBlank();
    }

    private void fillRows() {
        for (Row row : rows) {
            if (row.widget() != null) {
                removeWidget(row.widget());
            }
            removeWidget(row.reset());
        }
        rows.clear();
        if (Config.SPEC.isLoaded()) {
            for (SettingsChapter c : SettingsChapter.values()) {
                if (searching() || c == chapter) {
                    for (SettingsChapter.Entry entry : c.entries()) {
                        if (!searching() || matches(c, entry)) {
                            addRow(c, entry);
                        }
                    }
                }
            }
        }
        list.setItemCount(rows.size());
        relayout();
    }

    private void addRow(SettingsChapter c, SettingsChapter.Entry entry) {
        if (!(Config.SPEC.getValues().get(entry.key()) instanceof ModConfigSpec.ConfigValue<?> value)) {
            LOGGER.warn("Settings chapter {} names config key '{}', which the spec does not have", c, entry.key());
            return;
        }
        AbstractWidget widget = ConfigWidgets.control(entry, value, unsaved::add);
        if (widget != null) {
            addWidget(widget);
        }
        ConfigWidgets.Spot reset = new ConfigWidgets.Spot(Component.translatable(KEY + "reset"), () -> {
            ConfigWidgets.reset(value);
            fillRows();
        });
        reset.visible = ConfigWidgets.changed(value);
        addWidget(reset);
        rows.add(new Row(c, entry, value, widget, reset));
    }

    /** Every word written must stand somewhere in the name, the line or the chapter. */
    private boolean matches(SettingsChapter c, SettingsChapter.Entry entry) {
        String text = (ConfigWidgets.label(entry.key()).getString() + ' ' + ConfigWidgets.line(entry.key()).getString() + ' '
                + Component.translatable(c.nameKey()).getString()).toLowerCase(Locale.ROOT);
        for (String word : query.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (!text.contains(word)) {
                return false;
            }
        }
        return true;
    }

    /** Right edge of the rows: short of the scrollbar when there is one. */
    private int rowRight() {
        return left() + PAGE_X + list.rowWidth() - (list.scrollable() ? WizardsMetrics.SPACE_S : 0);
    }

    private boolean onPage(int index) {
        return index >= list.firstVisible() && index < list.lastVisibleExclusive();
    }

    private void relayout() {
        int r = rowRight();
        Component word = Component.translatable(KEY + "reset");
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            int y = list.rowTop(i);
            AbstractWidget w = row.widget();
            if (w instanceof ConfigWidgets.Dial) {
                place(w, r - CONTROL_W, y + CONTROL_DY, DIAL_W, CONTROL_H);
            } else if (w instanceof EditBox box) {
                place(w, r - FIELD_W, y + CONTROL_DY, FIELD_W, CONTROL_H);
                if (!box.isFocused()) {
                    // Filled before it had its width, the box had scrolled its own number out of sight.
                    box.moveCursorToEnd(false);
                }
            } else if (w != null) {
                int across = row.value().get() instanceof Boolean ? TOGGLE_W : CHOICE_W;
                place(w, r - across, y + CONTROL_DY, across, CONTROL_H);
            }
            place(row.reset(), r - font.width(word), y + ASIDE_DY - 1, font.width(word), 10);
            if (!onPage(i)) {
                if (w != null) {
                    w.setY(PARKED);
                }
                row.reset().setY(PARKED);
            }
        }
    }

    // ── resetting ─────────────────────────────────────────────────────────

    private void askResetPage() {
        confirm.open(Component.translatable(KEY + "reset_page.title"),
                Component.translatable(KEY + "reset_page.body", Component.translatable(chapter.nameKey())),
                Component.translatable(KEY + "reset"), Component.translatable("gui.cancel"),
                McStylePanel.ButtonTone.DANGER, () -> {
                    for (Row row : rows) {
                        if (ConfigWidgets.changed(row.value())) {
                            ConfigWidgets.reset(row.value());
                        }
                    }
                    fillRows();
                });
    }

    /** What a dial has set since the last save. Not on every pixel of a drag: each save writes the whole file. */
    private void save() {
        unsaved.forEach(ModConfigSpec.ConfigValue::save);
        unsaved.clear();
    }

    // ── drawing ───────────────────────────────────────────────────────────

    @Override
    public void render(@NonNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean anyChanged = false;
        for (Row row : rows) {
            row.reset().visible = ConfigWidgets.changed(row.value());
            anyChanged |= row.reset().visible;
        }
        if (resetPage != null) {
            resetPage.visible = anyChanged && !searching();
        }

        beginScaledPass(g);
        Ui.panel(g, S, left(), top(), W, H);
        Component header = UiText.title(Component.translatable(KEY + "header"));
        g.drawString(font, header, left() + (W - font.width(header)) / 2, top() + 15, S.ink(), false);
        Ui.diamondRule(g, S, left() + EDGE, top() + 28, right() - left() - EDGE);
        word(g, done, S.ink2());
        drawChapters(g);
        g.fill(left() + PAGE_X - 10, top() + 34, left() + PAGE_X - 9, top() + H - 14, S.edge());
        drawPageHead(g);
        for (int i = list.firstVisible(); i < list.lastVisibleExclusive(); i++) {
            drawRow(g, rows.get(i), list.rowTop(i));
        }
        if (rows.isEmpty()) {
            UiText.drawWrapped(g, font, S, UiText.Role.CAPTION,
                    Component.translatable(KEY + (Config.SPEC.isLoaded() ? "nothing" : "not_loaded")),
                    left() + PAGE_X, top() + PAGE_Y + 6, W - PAGE_X - EDGE, 3);
        }
        if (list.scrollable()) {
            list.renderScrollbar(g, S);
        }
        if (guest() && !chapter.ownGame()) {
            UiText.drawFit(g, font, S, Component.translatable(KEY + "server_rules"), left() + PAGE_X, top() + H - 18,
                    W - PAGE_X - EDGE, S.bad());
        }
        g.pose().popMatrix();

        super.render(g, mouseX, mouseY, partialTick);
        for (int i = list.firstVisible(); i < list.lastVisibleExclusive(); i++) {
            Row row = rows.get(i);
            if (row.widget() != null) {
                row.widget().render(g, mouseX, mouseY, partialTick);
            }
            row.reset().render(g, mouseX, mouseY, partialTick);
        }
        confirm.render(g, font, width, height, mouseX, mouseY);
    }

    /** On somebody else's server, whose own file decides. */
    private static boolean guest() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && !mc.hasSingleplayerServer();
    }

    private void drawChapters(GuiGraphics g) {
        int x = left() + EDGE;
        for (Map.Entry<SettingsChapter, ConfigWidgets.Spot> each : chapters.entrySet()) {
            int y = top() + CHAPTER_Y + each.getKey().ordinal() * CHAPTER_STEP;
            if (each.getKey() == chapter && !searching()) {
                g.fill(x, y, x + LEFT_W, y + CHAPTER_H, S.selectWash());
                g.fill(x, y, x + 2, y + CHAPTER_H, WizardsPalette.BOARD_RUBRIC);
            } else if (each.getValue().isHoveredOrFocused()) {
                g.fill(x, y, x + LEFT_W, y + CHAPTER_H, S.hoverWash());
            }
            UiText.drawFit(g, font, S, Component.translatable(each.getKey().nameKey()), x + 9, y + 4, LEFT_W - 12, S.ink());
        }
    }

    private void drawPageHead(GuiGraphics g) {
        Component head = searching() ? Component.translatable(KEY + "found", rows.size())
                : Component.translatable(chapter.nameKey());
        UiText.heading(g, font, head, left() + PAGE_X, top() + 39, W - PAGE_X - EDGE - 60, WizardsPalette.BOARD_RUBRIC);
        word(g, resetPage, S.ink2());
    }

    /** A word to press: ink, underlined under the hand. */
    private void word(GuiGraphics g, ConfigWidgets.@Nullable Spot spot, int ink) {
        if (spot == null || !spot.visible) {
            return;
        }
        Component text = spot.getMessage();
        int x = right() - font.width(text);
        int y = spot == done ? top() + 15 : top() + 37;
        g.drawString(font, text, x, y, spot.isHoveredOrFocused() ? S.ink() : ink, false);
        if (spot.isHoveredOrFocused()) {
            g.fill(x, y + 9, x + font.width(text), y + 10, S.ink());
        }
    }

    private void drawRow(GuiGraphics g, Row row, int y) {
        int x = left() + PAGE_X;
        int r = rowRight();
        // A list has a count and no control, and its second line says where it is written.
        boolean listed = row.value().get() instanceof List<?>;
        int textW = listed ? r - font.width(ConfigWidgets.listed((List<?>) row.value().get())) - 8 - x : r - CONTROL_W - 8 - x;
        Component name = ConfigWidgets.label(row.entry().key());
        if (searching()) {
            name = Component.translatable(KEY + "in_chapter", Component.translatable(row.chapter().nameKey()), name);
        }
        UiText.drawFit(g, font, S, name, x, y + 4, textW, S.ink());
        List<FormattedCharSequence> lines = font.split(ConfigWidgets.line(row.entry().key()), textW);
        for (int i = 0; i < Math.min(listed ? 1 : 2, lines.size()); i++) {
            g.drawString(font, lines.get(i), x, y + 15 + i * 9, S.ink2(), false);
        }
        g.fill(x, y + ROW_H - 3, r, y + ROW_H - 2, WizardsPalette.BOARD_SHADE);
        drawControl(g, row, y, r);
        if (row.reset().visible) {
            Component reset = row.reset().getMessage();
            int rx = r - font.width(reset);
            g.drawString(font, reset, rx, y + ASIDE_DY, S.bad(), false);
            if (row.reset().isHoveredOrFocused()) {
                g.fill(rx, y + ASIDE_DY + 9, r, y + ASIDE_DY + 10, S.bad());
            }
        }
    }

    private void drawControl(GuiGraphics g, Row row, int y, int r) {
        Object now = row.value().get();
        AbstractWidget w = row.widget();
        int cy = y + CONTROL_DY;
        if (now instanceof Boolean on && w != null) {
            button(g, w, r - TOGGLE_W, cy, TOGGLE_W, ConfigWidgets.onOff(on),
                    on ? McStylePanel.ButtonTone.CONFIRM : McStylePanel.ButtonTone.NEUTRAL);
        } else if (now instanceof Enum<?> choice && w != null) {
            button(g, w, r - CHOICE_W, cy, CHOICE_W, ConfigWidgets.choice(row.entry().key(), choice),
                    McStylePanel.ButtonTone.NEUTRAL);
        } else if (w instanceof ConfigWidgets.Dial dial && now instanceof Number number) {
            int x = r - CONTROL_W;
            int mid = cy + CONTROL_H / 2;
            g.fill(x, mid - 1, x + DIAL_W, mid + 1, S.edge());
            int tab = x + (int) Math.round(dial.position() * (DIAL_W - TAB_W));
            g.fill(tab, mid - 6, tab + TAB_W, mid + 6,
                    dial.isHoveredOrFocused() ? WizardsPalette.BOARD_BRASS_LIGHT : WizardsPalette.BOARD_BRASS);
            Component text = ConfigWidgets.amount(row.entry().unit(), number);
            GuiText.drawFitted(g, font, text.getString(), Math.max(x + DIAL_W + 4, r - font.width(text)), cy + 4,
                    CONTROL_W - DIAL_W - 4, S.ink());
        } else if (now instanceof Number number && row.entry().unit() != SettingsChapter.Unit.NONE) {
            // The file counts in Knuts and ticks; beside the number stands what that comes to.
            Component text = Component.translatable(KEY + "unit.equals", ConfigWidgets.amount(row.entry().unit(), number));
            int end = r - FIELD_W - 4;
            GuiText.drawFitted(g, font, text.getString(), Math.max(r - CONTROL_W, end - font.width(text)), cy + 4,
                    CONTROL_W - FIELD_W - 4, S.ink2());
        } else if (now instanceof List<?> items) {
            UiText.drawRight(g, font, S, ConfigWidgets.listed(items), r, cy + 4, S.ink());
            Component where = Component.translatable(KEY + "list_edit_in_file");
            UiText.drawFit(g, font, S, where, left() + PAGE_X, y + 24, r - CONTROL_W - left() - PAGE_X, S.ink3());
        }
    }

    private void button(GuiGraphics g, AbstractWidget w, int x, int y, int across, Component text, McStylePanel.ButtonTone tone) {
        McStylePanel.drawThemedButton(g, x, y, across, CONTROL_H, tone,
                McStylePanel.ControlState.of(true, w.isHoveredOrFocused()));
        GuiText.drawFittedCentered(g, font, text.getString(), x + 3, y + 4, across - 6,
                McStylePanel.labelColour(tone, true, false));
    }

    // ── input ─────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent event, boolean isDoubleClick) {
        return confirm.mouseClicked(event.x(), event.y()) || super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean mouseReleased(@NonNull MouseButtonEvent event) {
        boolean used = super.mouseReleased(event);
        save();
        return used;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!confirm.isOpen() && list.mouseScrolled(scrollY)) {
            relayout();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(@NonNull KeyEvent event) {
        return confirm.keyPressed(event.key()) || super.keyPressed(event);
    }

    /** Tab and the arrow keys reach every setting; the page follows the focus. */
    @Override
    public void setFocused(@Nullable GuiEventListener focused) {
        super.setFocused(focused);
        for (int i = 0; focused != null && i < rows.size(); i++) {
            if (rows.get(i).widget() == focused || rows.get(i).reset() == focused) {
                if (!onPage(i)) {
                    list.scrollTo(i);
                    relayout();
                }
                return;
            }
        }
    }

    @Override
    public void removed() {
        save();
        super.removed();
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
