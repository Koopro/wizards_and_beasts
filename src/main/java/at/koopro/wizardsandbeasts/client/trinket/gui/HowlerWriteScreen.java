package at.koopro.wizardsandbeasts.client.trinket.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette.GuiSkin;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedTextField;
import at.koopro.wizardsandbeasts.client.gui.widget.WrappedTextField;
import at.koopro.wizardsandbeasts.item.trinket.HowlerItem;
import at.koopro.wizardsandbeasts.network.trinket.HowlerSealC2SPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NonNull;
import org.lwjgl.glfw.GLFW;

/**
 * Writing a Howler: the card half out of its red envelope, a name at the top, a few ruled lines under it. What is
 * written stands in capitals, because that is how it will be heard. With a name on it the owl takes it at once;
 * without one it goes back into the writer's hand.
 */
public class HowlerWriteScreen extends Screen {

    private static final int PANEL_W = 240;
    private static final int PANEL_H = 178;
    /** The open envelope with its ruled card; the texture carries the lines the text sits on. */
    private static final Identifier ENVELOPE = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
            "textures/gui/artefact/howler/envelope.png");
    /** Iron-gall ink on the card. */
    private static final int CARD_INK = 0xFF2A2118;
    private static final int CARD_HINT = 0xFF7A6A52;
    private static final int CARD_FULL = 0xFF8E2320;
    private static final int CARD_L = 38;
    private static final int CARD_R = 202;
    private static final int ROWS = 5;
    private static final int ROW_STEP = 13;
    private static final int MAX_NAME = 16;
    private static final String KEY = "gui.wizards_and_beasts.howler.";

    private String keptTo = "";
    private String keptText = "";
    private ThemedTextField to;
    private WrappedTextField field;
    private ThemedButton seal;
    private int px;
    private int py;
    /** The rest of an online wizard's name while one is being written; Tab takes it. */
    private String completion = "";

    public HowlerWriteScreen() {
        super(Component.translatable(KEY + "title"));
    }

    /** A screen with something on the card already, for the screen capture. */
    public static HowlerWriteScreen written(String to, String text) {
        HowlerWriteScreen screen = new HowlerWriteScreen();
        screen.keptTo = to;
        screen.keptText = text;
        return screen;
    }

    @Override
    protected void init() {
        super.init();
        px = (width - PANEL_W) / 2;
        py = (height - PANEL_H) / 2;

        to = new ThemedTextField(font, px + 50, py + 16, 92, 16, Component.translatable(KEY + "to"))
                .bare(CARD_INK, CARD_HINT, CARD_INK)
                .inkHint(Component.translatable(KEY + "to.hint"));
        to.setMaxLength(MAX_NAME);
        to.setValue(keptTo);
        to.setResponder(text -> {
            keptTo = text;
            suggest();
        });
        addRenderableWidget(to);

        field = new WrappedTextField(font, px + CARD_L, py + 37, CARD_R - CARD_L, ROW_STEP, ROWS,
                Component.translatable(KEY + "field"), CARD_INK, CARD_HINT)
                .shouted()
                .inkHint(Component.translatable(KEY + "hint"));
        field.setMaxLength(HowlerItem.MAX_MESSAGE);
        field.setValue(keptText);
        field.setResponder(text -> {
            keptText = text;
            refresh();
        });
        addRenderableWidget(field);

        // Either side of the wax seal, on the envelope.
        seal = addRenderableWidget(ThemedButton.skinned(px + 10, py + 154, 78, 18,
                Component.translatable(KEY + "seal"), this::onSeal, GuiSkin.HOWLER));
        addRenderableWidget(ThemedButton.skinned(px + 152, py + 154, 78, 18,
                Component.translatable(KEY + "tear"), this::onClose, GuiSkin.HOWLER));
        setInitialFocus(field);
        suggest();
        refresh();
    }

    private void refresh() {
        if (seal != null && field != null) {
            seal.active = !field.getValue().isBlank();
        }
    }

    /** Offers the first online wizard whose name starts with what is written. */
    private void suggest() {
        completion = "";
        String written = keptTo;
        if (!written.isEmpty() && minecraft != null && minecraft.getConnection() != null && minecraft.player != null) {
            String self = minecraft.player.getGameProfile().name();
            for (var info : minecraft.getConnection().getOnlinePlayers()) {
                String name = info.getProfile().name();
                if (!name.equals(self) && name.length() > written.length()
                        && name.regionMatches(true, 0, written, 0, written.length())) {
                    completion = name.substring(written.length());
                    break;
                }
            }
        }
        to.setSuggestion(completion.isEmpty() ? null : completion);
    }

    @Override
    public void render(@NonNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderMenuBackground(g);
        g.blit(RenderPipelines.GUI_TEXTURED, ENVELOPE, px, py, 0.0F, 0.0F, PANEL_W, PANEL_H, PANEL_W, PANEL_H);
        g.drawString(font, Component.translatable(KEY + "to"), px + CARD_L, py + 20, CARD_HINT, false);
        int length = field.getValue().length();
        Component count = Component.translatable(KEY + "count", length, HowlerItem.MAX_MESSAGE);
        g.drawString(font, count, px + CARD_R - font.width(count), py + 20,
                length >= HowlerItem.MAX_MESSAGE ? CARD_FULL : CARD_HINT, false);
        g.drawString(font, Component.translatable(KEY + "fuse"), px + CARD_L, py + 102, CARD_HINT, false);
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == GLFW.GLFW_KEY_TAB && to.isFocused() && !completion.isEmpty()) {
            to.setValue(keptTo + completion);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (to.isFocused()) {
                setFocused(field);
                return true;
            }
            if (field.isFocused() && seal.active) {
                onSeal();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void onSeal() {
        String text = field.getValue().trim();
        if (!text.isEmpty()) {
            ClientPacketDistributor.sendToServer(new HowlerSealC2SPayload(text, to.getValue().trim()));
        }
        onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
