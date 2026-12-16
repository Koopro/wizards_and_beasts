package at.koopro.wizardsandbeasts.client.spell.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton;
import at.koopro.wizardsandbeasts.client.spell.state.ClientSignatureSpellState;
import at.koopro.wizardsandbeasts.network.spell.ImperioCommandC2SPayload;
import at.koopro.wizardsandbeasts.spell.imperio.ImperioCommand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.UUID;

/**
 * The Imperius command picker: an order sheet in rubric ink.
 *
 * <p>2026-12-16: the sheet is headed by the incantation itself, large and in rubric, with the curse's standing
 * under it -- an Unforgivable, and a life sentence in Azkaban for its use on a person (Moody's lesson, GoF ch. 14).
 * The five orders are cards hung on one gilt thread down the margin, each with its number and what it makes them
 * do written under its name, so nothing waits behind a hover. The card under the mouse, or the one keyboard focus
 * is on, turns rubric. Keys 1-5 give the orders without the mouse; Cancel lets the sheet go.
 */
public class ImperioCommandScreen extends Screen {

    private static final String KEY = "gui." + WizardsAndBeastsMod.MODID + ".imperio.";
    private static final UiSurface S = UiSurface.PAGE;
    /** Clearance from the sheet's edge: its double rule runs 4-6px in. */
    private static final int EDGE = WizardsMetrics.SPACE_L;
    private static final int PANEL_W = 330;
    private static final int HEAD_H = 72;
    private static final int CARD_H = 22;
    private static final int CARD_GAP = 4;
    /** The thread runs down this far in from the sheet's left edge; cards start past it. */
    private static final int THREAD_X = 28;
    private static final int CARD_X = 40;
    private static final int KNOT_R = 6;
    private static final int BUTTON_W = 80;
    private static final int BUTTON_H = 18;

    private static final int CARD = WizardsPalette.PAGE_SHADE;
    private static final int CARD_EDGE = WizardsPalette.PAGE_DEEP;
    private static final int CARD_HOT = 0xFFF3DAD2;
    private static final int CARD_HOT_EDGE = 0xFFB24A44;
    private static final int THREAD = WizardsPalette.GILT;

    private final Component victimLine;
    private int panelX;
    private int panelY;
    private int panelH;
    private int hot = -1;

    public ImperioCommandScreen() {
        super(Component.translatable("spell." + WizardsAndBeastsMod.MODID + ".imperio.name"));
        this.victimLine = victimLine();
    }

    /** "<name> is yours to command", or a nameless line when the victim is not loaded on this client. */
    private static Component victimLine() {
        Minecraft mc = Minecraft.getInstance();
        @Nullable UUID victim = ClientSignatureSpellState.getImperioBoundVictim();
        if (victim != null && mc.level != null) {
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (victim.equals(entity.getUUID())) {
                    return Component.translatable(KEY + "bound", entity.getDisplayName());
                }
            }
        }
        return Component.translatable(KEY + "bound_unknown");
    }

    @Override
    protected void init() {
        int count = ImperioCommand.values().length;
        panelH = EDGE + HEAD_H + count * (CARD_H + CARD_GAP) + 6 + BUTTON_H + EDGE;
        panelX = (width - PANEL_W) / 2;
        panelY = (height - panelH) / 2;
        addRenderableWidget(new ThemedButton(panelX + (PANEL_W - BUTTON_W) / 2, panelY + panelH - EDGE - BUTTON_H,
                BUTTON_W, BUTTON_H, Component.translatable("gui.cancel"), this::onClose));
    }

    private int cardY(int index) {
        return panelY + EDGE + HEAD_H + index * (CARD_H + CARD_GAP);
    }

    private int cardAt(double mouseX, double mouseY) {
        if (mouseX < panelX + CARD_X || mouseX >= panelX + PANEL_W - EDGE) {
            return -1;
        }
        for (int i = 0; i < ImperioCommand.values().length; i++) {
            int y = cardY(i);
            if (mouseY >= y && mouseY < y + CARD_H) {
                return i;
            }
        }
        return -1;
    }

    private void send(ImperioCommand cmd) {
        ClientPacketDistributor.sendToServer(new ImperioCommandC2SPayload(cmd.ordinal()));
        Minecraft.getInstance().setScreen(null);
    }

    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() == 0) {
            int index = cardAt(event.x(), event.y());
            if (index >= 0) {
                send(ImperioCommand.values()[index]);
                return true;
            }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public void render(@NonNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // No renderBackground() here: Screen.renderWithTooltipAndSubtitles already ran it for
        // this frame, and a second call blurs twice ("Can only blur once per frame").
        Ui.panel(graphics, S, panelX, panelY, PANEL_W, panelH);
        // A rubric double rule inside the sheet's own: the order is written on a restricted page.
        graphics.renderOutline(panelX + 4, panelY + 4, PANEL_W - 8, panelH - 8, S.bad());
        graphics.renderOutline(panelX + 6, panelY + 6, PANEL_W - 12, panelH - 12, 0xFFC9837F);

        int cx = panelX + PANEL_W / 2;
        int w = PANEL_W - 2 * EDGE;
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(cx - font.width(title), panelY + EDGE);
        pose.scale(2.0f, 2.0f);
        graphics.drawString(font, title, 0, 0, S.bad(), false);
        pose.popMatrix();
        int y = panelY + EDGE + 20;
        centred(graphics, Component.translatable(KEY + "rubric").getString().toUpperCase(java.util.Locale.ROOT), cx, y, w, S.ink2());
        centred(graphics, Component.translatable(KEY + "azkaban").getString(), cx, y + 11, w, S.ink3());
        graphics.fill(panelX + EDGE, y + 23, panelX + PANEL_W - EDGE, y + 24, S.bad());
        centred(graphics, victimLine.getString(), cx, y + 29, w, S.ink());

        hot = cardAt(mouseX, mouseY);
        ImperioCommand[] commands = ImperioCommand.values();
        int threadX = panelX + THREAD_X;
        graphics.fill(threadX, cardY(0) - 10, threadX + 1, cardY(commands.length - 1) + CARD_H / 2, THREAD);
        for (int i = 0; i < commands.length; i++) {
            renderCard(graphics, i, commands[i], i == hot);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderCard(GuiGraphics graphics, int index, ImperioCommand cmd, boolean isHot) {
        String id = cmd.name().toLowerCase(Locale.ROOT);
        int x = panelX + CARD_X;
        int y = cardY(index);
        int right = panelX + PANEL_W - EDGE;
        graphics.fill(x, y, right, y + CARD_H, isHot ? CARD_HOT_EDGE : CARD_EDGE);
        graphics.fill(x + 1, y + 1, right - 1, y + CARD_H - 1, isHot ? CARD_HOT : CARD);
        // The knot on the thread, with the order's key in it, tied to the card by a short strand.
        int kx = panelX + THREAD_X;
        int ky = y + CARD_H / 2;
        graphics.fill(kx, ky, x, ky + 1, THREAD);
        disc(graphics, kx, ky, KNOT_R, isHot ? S.bad() : S.ink2());
        String key = Integer.toString(index + 1);
        graphics.drawString(font, key, kx - font.width(key) / 2 + 1, ky - 3, WizardsPalette.PAGE_LIGHT, false);

        int tw = right - x - 12;
        UiText.drawFit(graphics, font, S, Component.translatable(KEY + "command." + id), x + 7, y + 3, tw,
                isHot ? S.bad() : S.ink());
        UiText.drawFit(graphics, font, S, Component.translatable(KEY + "command." + id + ".desc"), x + 7, y + 12, tw,
                S.ink2());
    }

    /** A filled disc, row by row: the mod's GUIs draw with fills, and a 5px knot needs no texture. */
    private static void disc(GuiGraphics graphics, int cx, int cy, int r, int colour) {
        for (int dy = -r; dy <= r; dy++) {
            int half = (int) Math.floor(Math.sqrt(r * r - dy * dy + 0.5));
            graphics.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, colour);
        }
    }

    private void centred(GuiGraphics graphics, String text, int cx, int y, int w, int colour) {
        String fitted = font.plainSubstrByWidth(text, w);
        graphics.drawString(font, fitted, cx - font.width(fitted) / 2, y, colour, false);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int index = event.key() - GLFW.GLFW_KEY_1;
        ImperioCommand[] commands = ImperioCommand.values();
        if (index >= 0 && index < commands.length) {
            send(commands[index]);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
