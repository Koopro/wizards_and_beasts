package at.koopro.wizardsandbeasts.client.floo.gui;

import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.util.GuiScaleHelper;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedTextField;
import at.koopro.wizardsandbeasts.network.floo.FlooRegisterRequestC2SPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NonNull;
import org.lwjgl.glfw.GLFW;

/**
 * The Floo Network Authority's registration form: a name, who may arrive, and a price.
 *
 * <p>Visibility is chosen <b>here</b> rather than afterwards by command, because the moment a player
 * names their house is the moment they have an opinion about who should be able to walk into it. A
 * private hearth that has to be made private in a second step is a public hearth for however long
 * that step takes.
 *
 * <p>It defaults to <b>private</b>. The asymmetry is deliberate: a player who wanted public and got
 * private is inconvenienced, and a player who wanted private and got public has had their home
 * published to the whole server. Only one of those is recoverable by noticing.
 */
public class FlooRegistrationScreen extends Screen {

    private static final int PANEL_W = 280;
    private static final int PANEL_H = 176;
    /** The printed border round it, whose ornaments repeat every eight pixels. */
    private static final int FRAME = 12;
    private static final int FORM_W = PANEL_W + 2 * FRAME;
    private static final int FORM_H = PANEL_H + 2 * FRAME;
    /** The Authority's letterhead band across the top: soot green with the green fire of the Floo along its foot. */
    private static final int BAND_H = 34;
    private static final int BAND = 0xFF1C4A24;
    private static final int FIRE = 0xFF2F7A3A;
    private static final int FIRE_LIGHT = 0xFF6FD37A;
    private static final int BAND_INK = 0xFFE9F5E0;
    private static final int BAND_INK_2 = 0xFFB8E0B0;
    private static final int STAMP = 0xFF8E2320;
    /** The two tick boxes, design-space rows relative to the panel: private first, as it is the default. */
    private static final int CHOICE_X = 16;
    private static final int PRIVATE_Y = 86;
    private static final int PUBLIC_Y = 110;
    private static final int CHOICE_W = 170;
    private static final int CHOICE_H = 22;

    /** Smallest a nine-sliced control can be drawn: two 8px borders plus a pixel of face. */
    private static final int MIN_SKINNED = 2 * WizardsMetrics.PANEL_SPRITE_BORDER + 2;

    /** Matches {@code FlooAddress.MAX_LENGTH}; the server validates regardless. */
    private static final int ADDRESS_MAX_LENGTH = 48;

    private final BlockPos hearthPos;
    private final String initialAddress;
    private final int feeKnuts;

    private EditBox addressField;
    private ThemedButton submitButton;
    private boolean isPublic = false;
    private GuiScaleHelper.Layout layout;

    public FlooRegistrationScreen(@NonNull BlockPos hearthPos, @NonNull String currentAddress, int feeKnuts) {
        super(Component.translatable("floo.wizards_and_beasts.gui.register.title"));
        this.hearthPos = hearthPos;
        this.initialAddress = currentAddress;
        this.feeKnuts = feeKnuts;
    }

    /** Where the form's own space begins, inside its border. */
    private int left() {
        return layout.panelX() + layout.s(FRAME);
    }

    private int top() {
        return layout.panelY() + layout.s(FRAME);
    }

    @Override
    protected void init() {
        super.init();
        layout = GuiScaleHelper.Layout.panel(width, height, FORM_W, FORM_H);
        int px = left();
        int py = top();
        int panelW = layout.s(PANEL_W);
        int panelH = layout.s(PANEL_H);

        // A well pressed into the form, in the memo's ink: vanilla's field is a black box with
        // white text, which cannot sit on a sheet of paper.
        addressField = new ThemedTextField(font, px + layout.s(12), py + layout.s(50),
                panelW - layout.s(24), Math.max(MIN_SKINNED, layout.s(18)),
                Component.translatable("floo.wizards_and_beasts.gui.register.field"))
                .inkHint(Component.translatable("floo.wizards_and_beasts.gui.register.field"))
                .paper();
        addressField.setMaxLength(ADDRESS_MAX_LENGTH);
        addressField.setValue(initialAddress);
        addressField.setResponder(text -> refreshSubmit());
        addRenderableWidget(addressField);
        setFocused(addressField);
        addressField.setFocused(true);

        int btnH = Math.max(MIN_SKINNED, layout.s(18));
        int btnW = layout.s(124);
        int btnY = py + panelH - layout.s(12) - btnH;
        submitButton = addRenderableWidget(new ThemedButton(
                px + panelW / 2 - btnW - layout.s(4), btnY, btnW, btnH,
                Component.translatable("floo.wizards_and_beasts.gui.register.submit"),
                this::onSubmit).paper().tone(McStylePanel.ButtonTone.CONFIRM));

        addRenderableWidget(new ThemedButton(
                px + panelW / 2 + layout.s(4), btnY, btnW, btnH,
                Component.translatable("floo.wizards_and_beasts.gui.button.cancel"),
                this::onClose).paper());

        refreshSubmit();
    }

    /**
     * Only a blank check.
     *
     * <p>Whether the address is well-formed, unique and affordable are all server questions. Greying
     * the button out on a client guess would mean two validators to keep in step, and the client's
     * copy being wrong in either direction is worse than not having one: too strict and it refuses a
     * name the server would have taken, too loose and it promises one the server will not.
     */
    private void refreshSubmit() {
        if (submitButton != null && addressField != null) {
            submitButton.active = !addressField.getValue().isBlank();
        }
    }

    /**
     * The form as the Floo Network Authority prints it (GUI redesign C, 2026-12-15). Lore: the Authority is
     * the Ministry office that connects fireplaces to the Network (CANON, OotP ch.14 "Floo Network Authority").
     * The letterhead and the green-fire border are ORIGINAL DESIGN.
     */
    @Override
    public void render(@NonNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderMenuBackground(graphics);
        int px = left();
        int py = top();
        int panelW = layout.s(PANEL_W);

        McStylePanel.drawPaperForm(graphics, layout.panelX(), layout.panelY(), layout.panelW(), layout.panelH());
        int bandBottom = py + layout.s(BAND_H);
        graphics.fill(px + layout.s(6), py + layout.s(6), px + panelW - layout.s(6), bandBottom, BAND);
        // Tongues of green fire along the band's foot, of a few fixed heights so they never read as a pattern.
        int step = layout.s(7);
        for (int i = 0, x = px + layout.s(8); x + layout.s(4) < px + panelW - layout.s(6); i++, x += step) {
            int h = layout.s(3 + (i * 5) % 6);
            graphics.fill(x, bandBottom - h, x + layout.s(4), bandBottom, FIRE);
            graphics.fill(x + layout.s(1), bandBottom - h + layout.s(2), x + layout.s(3), bandBottom, FIRE_LIGHT);
        }
        UiText.heading(graphics, font, Component.translatable("floo.wizards_and_beasts.gui.register.authority"),
                px + layout.s(12), py + layout.s(11), panelW - layout.s(24), BAND_INK);
        graphics.drawString(font, this.title, px + layout.s(12), py + layout.s(20) + 1, BAND_INK_2, false);

        graphics.drawString(font, Component.translatable("floo.wizards_and_beasts.gui.register.prompt"),
                px + layout.s(12), py + layout.s(40), WizardsPalette.PAGE_INK_2, false);
        graphics.drawString(font, Component.translatable("floo.wizards_and_beasts.gui.register.who"),
                px + layout.s(12), py + layout.s(74), WizardsPalette.PAGE_INK_2, false);
        tickBox(graphics, px, py, PRIVATE_Y, !isPublic, "private", mouseX, mouseY);
        tickBox(graphics, px, py, PUBLIC_Y, isPublic, "public", mouseX, mouseY);

        // The fee as the Authority's stamp: boxed twice, in red, to the right of the choice.
        Component price = feeKnuts > 0
                ? Component.translatable("floo.wizards_and_beasts.gui.register.fee",
                        at.koopro.wizardsandbeasts.currency.vault.CurrencyHelper.formatFromKnuts(feeKnuts))
                : Component.translatable("floo.wizards_and_beasts.gui.register.fee_free");
        Component stampTop = Component.translatable("floo.wizards_and_beasts.gui.register.stamp");
        int sw = Math.max(font.width(price), font.width(stampTop)) + 10;
        int sx = px + panelW - layout.s(14) - sw;
        int sy = py + layout.s(92);
        graphics.renderOutline(sx, sy, sw, 26, STAMP);
        graphics.renderOutline(sx + 1, sy + 1, sw - 2, 24, STAMP);
        drawCentred(graphics, stampTop, sx + sw / 2, sy + 4, STAMP);
        drawCentred(graphics, price, sx + sw / 2, sy + 14, STAMP);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** One tick box with its label and the line saying what it means. */
    private void tickBox(GuiGraphics graphics, int px, int py, int rowY, boolean ticked, String which,
                         int mouseX, int mouseY) {
        int x = px + layout.s(CHOICE_X);
        int y = py + layout.s(rowY);
        int box = layout.s(9);
        boolean hovered = inChoice(rowY, mouseX, mouseY);
        graphics.renderOutline(x, y, box, box, hovered ? FIRE : WizardsPalette.PAGE_INK);
        if (ticked) {
            graphics.drawString(font, "✔", x + 1, y, FIRE, false);
        }
        graphics.drawString(font, Component.translatable("floo.wizards_and_beasts.gui.register." + which),
                x + layout.s(14), y + 1, WizardsPalette.PAGE_INK, false);
        graphics.drawString(font, Component.translatable("floo.wizards_and_beasts.gui.register." + which + ".note"),
                x + layout.s(14), y + layout.s(11), WizardsPalette.PAGE_INK_2, false);
    }

    private boolean inChoice(int rowY, double mouseX, double mouseY) {
        int x = left() + layout.s(CHOICE_X);
        int y = top() + layout.s(rowY);
        return mouseX >= x && mouseX < x + layout.s(CHOICE_W) && mouseY >= y && mouseY < y + layout.s(CHOICE_H);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (inChoice(PRIVATE_Y, event.x(), event.y())) {
            isPublic = false;
            return true;
        }
        if (inChoice(PUBLIC_Y, event.x(), event.y())) {
            isPublic = true;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void drawCentred(GuiGraphics graphics, Component text, int cx, int y, int colour) {
        graphics.drawString(font, text, cx - font.width(text) / 2, y, colour, false);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)
                && submitButton != null && submitButton.active) {
            onSubmit();
            return true;
        }
        return super.keyPressed(event);
    }

    private void onSubmit() {
        String typed = addressField.getValue().trim();
        if (typed.isEmpty()) {
            return;
        }
        ClientPacketDistributor.sendToServer(
                new FlooRegisterRequestC2SPayload(hearthPos, typed, isPublic));
        onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
