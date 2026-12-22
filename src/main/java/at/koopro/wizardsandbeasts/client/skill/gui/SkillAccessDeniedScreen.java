package at.koopro.wizardsandbeasts.client.skill.gui;

import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The skill web will not open: one card with the reason and a way out. */
public class SkillAccessDeniedScreen extends Screen {

    private static final UiSurface S = UiSurface.BOARD;
    private static final int PANEL_W = 250;
    private static final int PAD = 14;
    private static final int BUTTON_W = 96;

    private final Component detail;
    private int px;
    private int py;
    private int panelH;

    public SkillAccessDeniedScreen(Component detail) {
        super(Component.translatable("screen.wizards_and_beasts.skill_access_denied.title"));
        this.detail = detail;
    }

    @Override
    protected void init() {
        super.init();
        int lines = UiText.lineCount(font, detail, PANEL_W - 2 * PAD);
        panelH = PAD + 13 + lines * (font.lineHeight + 3) + 8 + 18 + PAD;
        px = (width - PANEL_W) / 2;
        py = (height - panelH) / 2;
        addRenderableWidget(new ThemedButton(px + PANEL_W - PAD - BUTTON_W, py + panelH - PAD - 18, BUTTON_W, 18,
                Component.translatable("screen.wizards_and_beasts.skill_access_denied.ok"), this::onClose));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderMenuBackground(g);
        Ui.panel(g, S, px, py, PANEL_W, panelH);
        UiText.heading(g, font, this.title, px + PAD, py + PAD + 1, PANEL_W - 2 * PAD, S.heading());
        UiText.drawWrapped(g, font, S, UiText.Role.BODY, detail, px + PAD, py + PAD + 13, PANEL_W - 2 * PAD, 8);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
