package at.koopro.wizardsandbeasts.client.education.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The paper the Wizarding Examinations Authority writes on (GUI redesign B, 2026-12-15): its wax seals, the
 * dotted leaders of a form, a rubber stamp and the large grade letters. Shared by the examination desk, the
 * results letter and the careers leaflets so the three read as one office's stationery.
 *
 * <p>Lore: the Authority sets and marks the O.W.L.s and sends the results by owl (CANON, OotP ch.31 and HBP
 * ch.5). Its seal is ORIGINAL DESIGN, the books describe none. Drawn by {@code tools/education_textures.py}.
 */
public final class ExamInk {

    public static final Identifier SEAL = Identifier.fromNamespaceAndPath(
            WizardsAndBeastsMod.MODID, "textures/gui/education/seal.png");
    public static final int SEAL_SIZE = 20;
    public static final Identifier LETTER_SEAL = Identifier.fromNamespaceAndPath(
            WizardsAndBeastsMod.MODID, "textures/gui/education/letter_seal.png");
    public static final int LETTER_SEAL_W = 28;
    public static final int LETTER_SEAL_H = 36;

    /** A card lying on the sheet: one shade darker than the paper, with a pressed edge. */
    public static final int CARD = 0xFFE6D6AE;
    public static final int CARD_EDGE = 0xFFC9B284;
    public static final int LEADER = 0xFFB99B63;

    private ExamInk() {}

    public static void seal(GuiGraphics g, int x, int y) {
        g.blit(RenderPipelines.GUI_TEXTURED, SEAL, x, y, 0, 0, SEAL_SIZE, SEAL_SIZE, SEAL_SIZE, SEAL_SIZE);
    }

    public static void letterSeal(GuiGraphics g, int x, int y) {
        g.blit(RenderPipelines.GUI_TEXTURED, LETTER_SEAL, x, y, 0, 0, LETTER_SEAL_W, LETTER_SEAL_H,
                LETTER_SEAL_W, LETTER_SEAL_H);
    }

    public static void card(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, CARD_EDGE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, CARD);
    }

    /** A dotted leader from {@code x0} to {@code x1}, on the baseline of a text row starting at {@code y}. */
    public static void leader(GuiGraphics g, int x0, int x1, int y) {
        for (int x = x0; x < x1; x += 3) {
            g.fill(x, y + 6, x + 1, y + 7, LEADER);
        }
    }

    /** A label on the left, its value right-aligned at {@code right}, a dotted leader between them. */
    public static void ledger(GuiGraphics g, Font font, Component label, Component value, int x, int right, int y) {
        int lw = font.width(label);
        int vw = font.width(value);
        g.drawString(font, label, x, y, WizardsPalette.PAGE_INK_2, false);
        g.drawString(font, value, right - vw, y, WizardsPalette.PAGE_INK, false);
        leader(g, x + lw + 2, right - vw - 2, y);
    }

    /** A rubber stamp: the word in a double-ruled box, right edge at {@code right}. Returns its left edge. */
    public static int stamp(GuiGraphics g, Font font, Component text, int right, int y, int colour) {
        int w = font.width(text) + 8;
        int x = right - w;
        outline(g, x, y, w, 14, colour);
        outline(g, x + 1, y + 1, w - 2, 12, colour);
        g.drawString(font, text, x + 4, y + 3, colour, false);
        return x;
    }

    public static void outline(GuiGraphics g, int x, int y, int w, int h, int colour) {
        g.fill(x, y, x + w, y + 1, colour);
        g.fill(x, y + h - 1, x + w, y + h, colour);
        g.fill(x, y, x + 1, y + h, colour);
        g.fill(x + w - 1, y, x + w, y + h, colour);
    }

    /** Text drawn at a whole-number scale, top-left at (x, y). */
    public static void big(GuiGraphics g, Font font, Component text, int x, int y, int scale, int colour) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);
        g.drawString(font, text, 0, 0, colour, false);
        pose.popMatrix();
    }
}
