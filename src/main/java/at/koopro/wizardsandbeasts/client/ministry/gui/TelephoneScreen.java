package at.koopro.wizardsandbeasts.client.ministry.gui;

import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.util.GuiScaleHelper;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.ministry.building.MinistryBuilding;
import at.koopro.wizardsandbeasts.network.ministry.TelephoneDialC2SPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.lwjgl.glfw.GLFW;

/**
 * The telephone in the red box. It is an ordinary one, with the letters of the alphabet under its numbers, and that is
 * the whole of the secret: the Ministry's number spells MAGIC (CANON, OotP ch. 7: six, two, four, four, two). A full
 * number is sent off by itself. Whether it was the right one is the server's to say.
 */
@NullMarked
public final class TelephoneScreen extends Screen {

    private static final int W = 184;
    private static final int H = 196;
    private static final int KEY_W = 46;
    private static final int KEY_H = 22;
    private static final int GAP = 4;
    private static final String KEYS = "123456789*0#";
    private static final String[] LETTERS = {"", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ", "", "", ""};
    private static final int RED = 0xFF9E1B1B;
    private static final int RED_DARK = 0xFF5E0F10;
    private static final int LINE = 0xFF10140F;
    private static final int LIT = 0xFF9FD98A;
    private static final int UNLIT = 0xFF3C4A38;

    private final BlockPos box;
    private final StringBuilder digits = new StringBuilder();
    private GuiScaleHelper.Layout layout = GuiScaleHelper.Layout.panel(W, H, W, H);

    public TelephoneScreen(BlockPos box) {
        super(Component.translatable("ministry.wizards_and_beasts.box.title"));
        this.box = box;
    }

    @Override
    protected void init() {
        layout = GuiScaleHelper.Layout.panel(width, height, W, H);
        int left = layout.panelX() + (layout.panelW() - layout.s(3 * KEY_W + 2 * GAP)) / 2;
        int top = layout.panelY() + layout.s(68);
        int keyH = Math.max(2 * WizardsMetrics.PANEL_SPRITE_BORDER + 2, layout.s(KEY_H));
        for (int i = 0; i < KEYS.length(); i++) {
            char key = KEYS.charAt(i);
            String label = LETTERS[i].isEmpty() ? String.valueOf(key) : key + " " + LETTERS[i];
            addRenderableWidget(new ThemedButton(left + (i % 3) * layout.s(KEY_W + GAP),
                    top + (i / 3) * (keyH + layout.s(GAP)), layout.s(KEY_W), keyH, Component.literal(label),
                    () -> press(key)));
        }
    }

    private void press(char key) {
        if (key == '*' || key == '#') {
            digits.setLength(0);
            return;
        }
        if (digits.length() >= MinistryBuilding.NUMBER.length()) {
            return;
        }
        digits.append(key);
        if (digits.length() == MinistryBuilding.NUMBER.length()) {
            TelephoneDialC2SPayload dialled = new TelephoneDialC2SPayload(box, digits.toString());
            if (MinistryBuilding.NUMBER.contentEquals(digits)) {
                // The door closes first; only then is the number sent, and the box sinks.
                minecraft.setScreen(new BoxDepartureScreen(true, () -> ClientPacketDistributor.sendToServer(dialled)));
            } else {
                ClientPacketDistributor.sendToServer(dialled);
                onClose();
            }
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) {
            press((char) ('0' + key - GLFW.GLFW_KEY_0));
            return true;
        }
        if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) {
            press((char) ('0' + key - GLFW.GLFW_KEY_KP_0));
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            digits.setLength(Math.max(0, digits.length() - 1));
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderMenuBackground(graphics);
        int x = layout.panelX();
        int y = layout.panelY();
        int w = layout.panelW();
        McStylePanel.drawThemedPanel(graphics, x, y, w, layout.panelH());
        // The enamel plate over the keys, as on the box itself.
        graphics.fill(x + layout.s(10), y + layout.s(10), x + w - layout.s(10), y + layout.s(28), RED_DARK);
        graphics.fill(x + layout.s(11), y + layout.s(11), x + w - layout.s(11), y + layout.s(27), RED);
        UiText.headline(graphics, font, title, x + w / 2, y + layout.s(20), w - layout.s(30), 0xFFF6E9C8);

        int cell = layout.s(22);
        int count = MinistryBuilding.NUMBER.length();
        int from = x + (w - cell * count) / 2;
        graphics.fill(from - layout.s(4), y + layout.s(34), from + cell * count + layout.s(4), y + layout.s(52), LINE);
        for (int i = 0; i < count; i++) {
            boolean dialled = i < digits.length();
            String glyph = dialled ? String.valueOf(digits.charAt(i)) : "_";
            graphics.drawString(font, glyph, from + cell * i + (cell - font.width(glyph)) / 2, y + layout.s(39),
                    dialled ? LIT : UNLIT, false);
        }
        Component card = Component.translatable("ministry.wizards_and_beasts.box.card");
        graphics.drawString(font, card, x + (w - font.width(card)) / 2, y + layout.s(56), WizardsPalette.BOARD_INK_2, false);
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
