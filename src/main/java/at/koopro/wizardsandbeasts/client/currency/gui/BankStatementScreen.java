package at.koopro.wizardsandbeasts.client.currency.gui;

import at.koopro.wizardsandbeasts.client.currency.state.ClientBankStatementState;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette.GuiSkin;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui.Rect;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.util.UiContrast;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper;
import at.koopro.wizardsandbeasts.network.currency.BankStatementS2CPayload.Line;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/** Where the money came from and where it went: one line a movement, newest first, on the bank's own ledger sheet. */
@NullMarked
public class BankStatementScreen extends Screen {

    private static final GuiSkin SKIN = GuiSkin.GOBLIN_LEDGER;
    private static final UiSurface S = UiSurface.of(SKIN);
    private static final String KEY = "gui.wizards_and_beasts.gringotts.statement";
    private static final int ROW_H = 13;
    private static final int PAD = 7;
    private static final int IN = UiContrast.readableOn(0x3E8E41, SKIN.base(), UiContrast.AA_TEXT);
    private static final int OUT = UiContrast.readableOn(0xB03A2E, SKIN.base(), UiContrast.AA_TEXT);

    private final Screen parent;
    private GringottsLayout layout;
    private Rect sheet;
    private Rect list;
    private double scroll;

    public BankStatementScreen(Screen parent) {
        super(Component.translatable(KEY));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        layout = GringottsLayout.of(width, height, new GringottsLayout.Measure(0, 0, 0, 0));
        Rect c = layout.content();
        int top = layout.ruleY() + 5;
        int backY = c.bottom() - GringottsLayout.BUTTON_H;
        sheet = new Rect(c.x(), top, c.w(), backY - 4 - top);
        int listTop = sheet.y() + PAD + 14;
        list = new Rect(sheet.x() + PAD, listTop, sheet.w() - 2 * PAD, sheet.bottom() - PAD - listTop);
        int backW = font.width(Component.translatable(KEY + ".back")) + 24;
        addRenderableWidget(new ThemedButton(c.x() + (c.w() - backW) / 2, backY, backW, GringottsLayout.BUTTON_H,
                Component.translatable(KEY + ".back"), this::onClose));
        scroll = Mth.clamp(scroll, 0, maxScroll());
    }

    private int maxScroll() {
        return Math.max(0, ClientBankStatementState.lines().size() * ROW_H - list.h());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        scroll = Mth.clamp(scroll - dy * ROW_H, 0, maxScroll());
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderMenuBackground(g);
        Rect p = layout.panel();
        Ui.panel(g, S, p.x(), p.y(), p.w(), p.h());
        Rect c = layout.content();
        Component name = UiText.title(title);
        g.drawString(font, name, c.x() + (c.w() - font.width(name)) / 2, layout.titleY() + 1, S.ink(), false);
        Ui.diamondRule(g, S, c.x(), layout.ruleY(), c.w());
        Ui.row(g, S, sheet.x(), sheet.y(), sheet.w(), sheet.h(), false, false);

        List<Line> lines = ClientBankStatementState.lines();
        if (lines.isEmpty()) {
            Ui.emptyState(g, font, S, sheet, Component.translatable(KEY + ".empty"),
                    Component.translatable(KEY + ".empty.body"));
        } else {
            renderLines(g, lines);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    private void renderLines(GuiGraphics g, List<Line> lines) {
        long in = 0;
        long out = 0;
        for (Line line : lines) {
            if (line.knuts() >= 0) {
                in += line.knuts();
            } else {
                out -= line.knuts();
            }
        }
        int headY = sheet.y() + PAD;
        UiText.draw(g, font, S, Component.translatable(KEY + ".in", CurrencyHelper.formatFromKnuts(in)), list.x(), headY, IN);
        UiText.drawRight(g, font, S, Component.translatable(KEY + ".out", CurrencyHelper.formatFromKnuts(out)),
                list.right(), headY, OUT);
        Ui.hairline(g, S, list.x(), headY + 11, list.w());

        int dayW = Math.max(font.width(Component.translatable(KEY + ".today")),
                font.width(Component.translatable(KEY + ".days", 999))) + 8;
        g.enableScissor(list.x(), list.y(), list.right(), list.bottom());
        int y = list.y() - (int) scroll;
        for (Line line : lines) {
            if (y + ROW_H > list.y() && y < list.bottom()) {
                Component day = line.daysAgo() == 0 ? Component.translatable(KEY + ".today")
                        : Component.translatable(KEY + ".days", Math.min(999, line.daysAgo()));
                Component sum = Component.literal((line.knuts() < 0 ? "- " : "+ ")
                        + CurrencyHelper.formatFromKnuts(Math.abs(line.knuts())));
                UiText.draw(g, font, S, day, list.x(), y + 2, S.ink2());
                UiText.drawFit(g, font, S, Component.translatable("currency.wizards_and_beasts.flow." + line.flow()),
                        list.x() + dayW, y + 2, list.w() - dayW - font.width(sum) - 8, S.ink());
                UiText.drawRight(g, font, S, sum, list.right(), y + 2, line.knuts() < 0 ? OUT : IN);
            }
            y += ROW_H;
        }
        g.disableScissor();
        Ui.scrollFade(g, list.x(), list.y(), list.w(), list.h(), SKIN.base(), (float) scroll, maxScroll(), Ui.FADE);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
