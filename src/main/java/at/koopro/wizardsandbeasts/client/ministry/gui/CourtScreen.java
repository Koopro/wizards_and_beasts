package at.koopro.wizardsandbeasts.client.ministry.gui;

import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.util.GuiScaleHelper;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.network.ministry.CourtOpenS2CPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.NullMarked;

/**
 * The charge sheet, read out before the plea (CANON, OotP ch. 8: Fudge reads the charges and asks whether the accused
 * received the warning; that the accused then pleads is our own). Closing it answers nothing: the question stays in the
 * chat, and sitting down again asks it anew.
 */
@NullMarked
public final class CourtScreen extends Screen {

    private static final String KEY = "ministry.wizards_and_beasts.court.";
    private static final int W = 280;
    private static final int LINE = 10;
    private static final int TOP = 36;
    private static final int GAP = 5;
    private static final int FOOT = 62;

    private final CourtOpenS2CPayload court;
    private GuiScaleHelper.Layout layout = GuiScaleHelper.Layout.panel(W, 160, W, 160);

    public CourtScreen(CourtOpenS2CPayload court) {
        super(Component.translatable(KEY + "sheet"));
        this.court = court;
    }

    @Override
    protected void init() {
        int room = W - 28;
        int text = court.charges().isEmpty() ? LINE : 0;
        for (CourtOpenS2CPayload.Charge charge : court.charges()) {
            text += (font.split(charge.act(), room).size() + 1) * LINE + GAP;
        }
        int h = TOP + text + FOOT;
        layout = GuiScaleHelper.Layout.panel(width, height, W, h);
        int buttonH = Math.max(2 * WizardsMetrics.PANEL_SPRITE_BORDER + 2, layout.s(18));
        int half = (layout.panelW() - layout.s(30)) / 2;
        int y = layout.panelY() + layout.panelH() - layout.s(10) - buttonH;
        addRenderableWidget(new ThemedButton(layout.panelX() + layout.s(12), y, half, buttonH,
                Component.translatable(KEY + "button.contest"), () -> plead("contest")));
        addRenderableWidget(new ThemedButton(layout.panelX() + layout.panelW() - layout.s(12) - half, y, half, buttonH,
                Component.translatable(KEY + "button.guilty"), () -> plead("guilty")));
    }

    private void plead(String plea) {
        if (minecraft.player != null) {
            minecraft.player.connection.sendCommand("wandb ministry summons answer " + plea);
        }
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = layout.panelX();
        int w = layout.panelW();
        McStylePanel.drawThemedPanel(graphics, x, layout.panelY(), w, layout.panelH());
        UiText.headline(graphics, font, title, x + w / 2, layout.panelY() + layout.s(14), w - layout.s(30),
                WizardsPalette.BOARD_INK);
        int left = x + layout.s(14);
        int room = w - layout.s(28);
        int y = layout.panelY() + layout.s(TOP);
        for (CourtOpenS2CPayload.Charge charge : court.charges()) {
            y = lines(graphics, charge.act(), left, y, room, WizardsPalette.BOARD_INK);
            y = lines(graphics, Component.translatable(KEY + (charge.proven() ? "evidence.strong" : "evidence.thin")),
                    left + 8, y, room - 8, charge.proven() ? UiSurface.BOARD.bad() : UiSurface.BOARD.good()) + GAP;
        }
        if (court.charges().isEmpty()) {
            lines(graphics, Component.translatable(KEY + "no_charges"), left, y, room, WizardsPalette.BOARD_INK);
        }
        lines(graphics, Component.translatable(KEY + "advice"), left,
                layout.panelY() + layout.panelH() - layout.s(10) - layout.s(18) - 2 * LINE - 4, room,
                WizardsPalette.BOARD_INK_2);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private int lines(GuiGraphics graphics, Component text, int x, int y, int room, int colour) {
        for (FormattedCharSequence line : font.split(text, room)) {
            graphics.drawString(font, line, x, y, colour, false);
            y += LINE;
        }
        return y;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // The court stays in sight behind the sheet.
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
