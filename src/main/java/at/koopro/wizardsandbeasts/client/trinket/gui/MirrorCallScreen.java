package at.koopro.wizardsandbeasts.client.trinket.gui;

import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedTextField;
import at.koopro.wizardsandbeasts.network.trinket.MirrorConnectC2SPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.UUID;

/**
 * "Speak the other's name" — text input that opens a two-way-mirror connection.
 *
 * <p>The mirror in the hand, with nobody in it yet. The one with a face in it is {@link MirrorViewScreen}, which opens once the other side takes the call up; until then their mirror is
 * warm and yours stays dark.
 */
public class MirrorCallScreen extends Screen {

    private static final int PANEL_W = WizardsMetrics.PANEL_MODAL_W;
    private static final int PANEL_H = WizardsMetrics.PANEL_MODAL_H;
    /** Clearance from the sheet's edge: its double rule runs 4-6px in. */
    private static final int EDGE = WizardsMetrics.SPACE_L;
    private static final int TITLE_Y = 10;
    private static final int TITLE_RULE_Y = 18;
    private static final int PROMPT_Y = 38;
    private static final int FIELD_Y = 50;
    private static final int FIELD_H = 18;
    private static final int HINT_Y = FIELD_Y + FIELD_H + 6;
    private static final int BUTTON_H = 20;
    static final String KEY = "gui.wizards_and_beasts.mirror.";

    private final UUID pairId;
    private final String twin;
    private ThemedTextField nameField;
    private int panelX;
    private int panelY;

    public MirrorCallScreen(UUID pairId, String twin) {
        super(Component.translatable(KEY + "title"));
        this.pairId = pairId;
        this.twin = twin;
    }

    @Override
    protected void init() {
        super.init();
        panelX = (width - PANEL_W) / 2;
        panelY = (height - PANEL_H) / 2;
        int innerW = PANEL_W - 2 * EDGE;

        nameField = new ThemedTextField(font, panelX + EDGE + 4, panelY + FIELD_Y, innerW - 8, FIELD_H,
                Component.translatable(KEY + "name"))
                .bare(MirrorChrome.INK, MirrorChrome.INK_2, MirrorChrome.INK)
                .inkHint(Component.translatable(KEY + "name_hint"));
        nameField.setMaxLength(40);
        addRenderableWidget(nameField);
        setInitialFocus(nameField);

        int buttonW = (innerW - WizardsMetrics.SPACE_M) / 2;
        int buttonY = panelY + PANEL_H - EDGE - BUTTON_H;
        addRenderableWidget(ThemedButton.skinned(panelX + EDGE, buttonY, buttonW, BUTTON_H,
                Component.translatable(KEY + "call"), this::connect, MirrorChrome.BUTTONS, null, 0,
                MirrorChrome.INK, MirrorChrome.INK_OFF));
        addRenderableWidget(ThemedButton.skinned(panelX + PANEL_W - EDGE - buttonW, buttonY, buttonW,
                BUTTON_H, Component.translatable(KEY + "close"), this::onClose, MirrorChrome.BUTTONS, null, 0,
                MirrorChrome.INK, MirrorChrome.INK_OFF));
    }

    private void connect() {
        String name = nameField.getValue().trim();
        if (name.isEmpty()) {
            return;
        }
        ClientPacketDistributor.sendToServer(new MirrorConnectC2SPayload(pairId, name));
        // The server says above the hotbar whether the other mirror is warm; the glass opens when they answer.
        onClose();
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER && nameField.isFocused()) {
            connect();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        MirrorChrome.mirror(graphics, panelX, panelY, PANEL_W, PANEL_H, false);
        int innerW = PANEL_W - 2 * EDGE;
        graphics.drawString(font, this.title, panelX + EDGE, panelY + TITLE_Y, MirrorChrome.INK, false);
        MirrorChrome.rule(graphics, panelX + EDGE, panelY + TITLE_RULE_Y + 3, innerW - 34, false);
        graphics.drawString(font, Component.translatable(KEY + "prompt"), panelX + EDGE,
                panelY + PROMPT_Y, MirrorChrome.INK_2, false);
        MirrorChrome.line(graphics, panelX + EDGE, panelY + FIELD_Y, innerW, FIELD_H, false);
        Component hint = twin.isEmpty() ? Component.translatable(KEY + "twin_unknown")
                : Component.translatable(KEY + "twin", twin);
        graphics.drawString(font, UiText.fit(font, hint.getString(), innerW), panelX + EDGE, panelY + HINT_Y,
                MirrorChrome.INK_2, false);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
