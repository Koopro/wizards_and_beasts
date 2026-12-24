package at.koopro.wizardsandbeasts.client.ministry.gui;

import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.util.GuiScaleHelper;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.ministry.building.MinistryLifts;
import at.koopro.wizardsandbeasts.ministry.building.blueprint.MinistryBlueprint;
import at.koopro.wizardsandbeasts.network.ministry.LiftCallC2SPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.lwjgl.glfw.GLFW;

/**
 * The buttons of a Ministry lift, level one at the top, each with the department behind it (CANON, OotP ch. 7; level one
 * is the Minister's, OFFICIAL SUPPLEMENTARY). The level the lift stands on cannot be asked for.
 */
@NullMarked
public final class LiftScreen extends Screen {

    private static final int W = 250;
    private static final int ROW = 20;
    private static final int TOP = 32;
    private static final int H = TOP + MinistryBlueprint.LEVELS * ROW + 28;

    private GuiScaleHelper.Layout layout = GuiScaleHelper.Layout.panel(W, H, W, H);

    public LiftScreen() {
        super(Component.translatable("ministry.wizards_and_beasts.lift.title"));
    }

    @Override
    protected void init() {
        layout = GuiScaleHelper.Layout.panel(width, height, W, H);
        var player = Minecraft.getInstance().player;
        MinistryBlueprint.Cage here = player == null ? null : MinistryLifts.cageAt(player.position());
        int rowH = Math.max(2 * WizardsMetrics.PANEL_SPRITE_BORDER + 2, layout.s(ROW - 2));
        for (int level = 1; level <= MinistryBlueprint.LEVELS; level++) {
            int wanted = level;
            ThemedButton button = addRenderableWidget(new ThemedButton(layout.panelX() + layout.s(12),
                    layout.panelY() + layout.s(TOP + (level - 1) * ROW), layout.panelW() - layout.s(24), rowH,
                    Component.translatable("ministry.wizards_and_beasts.lift.button", level,
                            Component.translatable("ministry.wizards_and_beasts.lift.name." + level)),
                    () -> press(wanted)));
            button.active = here == null || here.level() != level;
        }
    }

    private void press(int level) {
        ClientPacketDistributor.sendToServer(new LiftCallC2SPayload(level));
        onClose();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int level = event.key() - GLFW.GLFW_KEY_0;
        if (level >= 1 && level <= MinistryBlueprint.LEVELS) {
            press(level);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderMenuBackground(graphics);
        int x = layout.panelX();
        int w = layout.panelW();
        McStylePanel.drawThemedPanel(graphics, x, layout.panelY(), w, layout.panelH());
        UiText.headline(graphics, font, title, x + w / 2, layout.panelY() + layout.s(14), w - layout.s(30),
                WizardsPalette.BOARD_INK);
        Component note = Component.translatable("ministry.wizards_and_beasts.lift.courtrooms");
        graphics.drawString(font, note, x + (w - font.width(note)) / 2,
                layout.panelY() + layout.panelH() - layout.s(20), WizardsPalette.BOARD_INK_2, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Drawn first thing in render.
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
