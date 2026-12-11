package at.koopro.wizardsandbeasts.client.handbook;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.NullMarked;

/**
 * The Ministry Handbook's drawing kit: the book, the folded map, the small marks (ribbons, seals, the memo aeroplane,
 * arrows, map nodes) and the colours they share. Art is hand-set pixel by pixel in {@code textures/gui/handbook/}; this
 * class only places it. Coordinates are the book's design space, which the screen scales to fit.
 */
@NullMarked
final class HandbookArt {

    static final Identifier BOOK = tex("book");
    static final Identifier MAP = tex("map");
    static final Identifier MARKS = tex("marks");
    static final Identifier EMBLEM = tex("emblem");

    static final int BOOK_W = 360;
    static final int BOOK_H = 224;
    static final int MAP_W = 340;
    static final int MAP_H = 204;
    private static final int MARKS_W = 96;
    private static final int MARKS_H = 64;

    // ── the inks (memo stock, Ministry purple, gilt; WizardsPalette's Ministry brand) ──
    static final int INK = 0xFF2A1433;
    /** Secondary text on the page: the ink laid thin, still readable at AA on parchment. */
    static final int INK_THIN = 0xFF5E4A66;
    static final int TITLE = WizardsPalette.MINISTRY;
    /** The second hand in the margins: iron-gall blue-black, plainly not the Ministry's. */
    static final int HAND = 0xFF24456E;
    static final int RED = 0xFFA3262A;
    static final int RED_LIGHT = 0xFFC2595A;
    static final int REDACTION = 0xFF2B2230;
    static final int PAPER = 0xFFEFE4C6;
    static final int PAPER_SHADE = 0xFFE3D4AE;
    static final int PAPER_DARK = 0xFFCDB98A;
    static final int PAPER_DEEP = 0xFFB09A68;
    static final int HOVER = 0xFFE6D7B0;
    static final int GILT = WizardsPalette.GILT;
    static final int GILT_DARK = WizardsPalette.GILT_DARK;
    static final int GILT_LIGHT = WizardsPalette.GILT_LIGHT;

    private HandbookArt() {}

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/gui/handbook/" + name + ".png");
    }

    static void book(GuiGraphics g, int x, int y) {
        g.blit(RenderPipelines.GUI_TEXTURED, BOOK, x, y, 0f, 0f, BOOK_W, BOOK_H, BOOK_W, BOOK_H);
    }

    static void chart(GuiGraphics g, int x, int y) {
        g.blit(RenderPipelines.GUI_TEXTURED, MAP, x, y, 0f, 0f, MAP_W, MAP_H, MAP_W, MAP_H);
    }

    static void emblem(GuiGraphics g, int x, int y, int size) {
        g.blit(RenderPipelines.GUI_TEXTURED, EMBLEM, x, y, 0f, 0f, size, size, 24, 24, 24, 24);
    }

    private static void mark(GuiGraphics g, int x, int y, int u, int v, int w, int h) {
        g.blit(RenderPipelines.GUI_TEXTURED, MARKS, x, y, u, v, w, h, MARKS_W, MARKS_H);
    }

    static void plane(GuiGraphics g, int x, int y) {
        mark(g, x, y, 0, 0, 8, 7);
    }

    static void ribbonTab(GuiGraphics g, int x, int y) {
        mark(g, x, y, 8, 0, 5, 8);
    }

    static void magnifier(GuiGraphics g, int x, int y) {
        mark(g, x, y, 16, 0, 8, 8);
    }

    enum ArrowState { ON, HOT, OFF }

    /** A page arrow, 9 x 7. */
    static void arrow(GuiGraphics g, int x, int y, boolean right, ArrowState state) {
        int u = switch (state) {
            case ON -> 24;
            case HOT -> 34;
            case OFF -> 44;
        };
        mark(g, x, y, u, right ? 0 : 8, 9, 7);
    }

    static void seal(GuiGraphics g, int x, int y) {
        mark(g, x, y, 0, 16, 9, 9);
    }

    static void smallSeal(GuiGraphics g, int x, int y) {
        mark(g, x, y, 10, 16, 5, 5);
    }

    /** The list-or-map switch, 11 x 9. */
    static void viewIcon(GuiGraphics g, int x, int y, boolean map, boolean hot) {
        mark(g, x, y, map ? 28 : 16, hot ? 26 : 16, 11, 9);
    }

    enum NodeState { READ, OPEN, LOCKED }

    /** A map node's frame, 22 x 22. */
    static void node(GuiGraphics g, int x, int y, NodeState state) {
        int u = switch (state) {
            case READ -> 0;
            case OPEN -> 22;
            case LOCKED -> 44;
        };
        mark(g, x, y, u, 32, 22, 22);
    }

    /** The long ribbon that hangs out of the foot of the book, 6 x 24. */
    static void ribbon(GuiGraphics g, int x, int y) {
        mark(g, x, y, 70, 32, 6, 24);
    }

    // ── drawn with ink, not stamped ──

    /** The double rule under a heading: a dark line with a pale one beneath it. */
    static void rule(GuiGraphics g, int x0, int x1, int y) {
        g.fill(x0, y, x1, y + 1, PAPER_DEEP);
        g.fill(x0 + 1, y + 1, x1 + 1, y + 2, PAPER_SHADE);
    }

    /**
     * A register tab of the Part's cloth, sticking out past the book's right edge: darker underside, a lit top edge
     * and a shadowed end, so it reads as a strip of cloth and not a button.
     */
    static void tab(GuiGraphics g, int x, int y, int w, int h, int rgb) {
        int base = 0xFF000000 | rgb;
        int dark = 0xFF000000 | shade(rgb, 0.68f);
        int light = 0xFF000000 | lift(rgb);
        g.fill(x, y, x + w, y + h, dark);
        g.fill(x, y, x + w - 1, y + h - 1, base);
        g.fill(x, y, x + w - 1, y + 1, light);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, dark);
    }

    /** Text blacked out by the Department: a bar the width of the words it hides. */
    static void redaction(GuiGraphics g, int x, int y, int w) {
        g.fill(x, y, x + w, y + 8, REDACTION);
        // the felt pen skips at the ends
        g.fill(x, y, x + 1, y + 1, PAPER);
        g.fill(x + w - 1, y + 7, x + w, y + 8, PAPER);
    }

    /** A rubber stamp: words in a doubled red frame. */
    static void stamp(GuiGraphics g, Font font, Component text, int x, int y) {
        int w = font.width(text) + 8;
        g.renderOutline(x, y, w, 13, RED);
        g.renderOutline(x + 1, y + 1, w - 2, 11, RED_LIGHT);
        g.drawString(font, text, x + 4, y + 3, RED, false);
    }

    /** The second hand's bracket down the left of a margin note. */
    static void bracket(GuiGraphics g, int x, int y0, int y1) {
        g.fill(x, y0, x + 1, y1, HAND);
        g.fill(x + 1, y0, x + 2, y0 + 1, HAND);
        g.fill(x + 1, y1 - 1, x + 2, y1, HAND);
    }

    /** An illuminated initial: the letter at double size in gilt, on a Ministry-purple block with a gilt edge. */
    static int initial(GuiGraphics g, Font font, String letter, int x, int y) {
        int size = 22;
        g.fill(x, y, x + size, y + size, GILT_DARK);
        g.fill(x + 1, y + 1, x + size - 1, y + size - 1, TITLE);
        g.fill(x + 1, y + 1, x + size - 1, y + 2, 0xFF5C3E66);
        int lw = font.width(letter) * 2;
        g.pose().pushMatrix();
        g.pose().translate(x + (size - lw) / 2f + 1, y + 4f);
        g.pose().scale(2f, 2f);
        g.drawString(font, letter, 0, 0, GILT_LIGHT, false);
        g.pose().popMatrix();
        return size;
    }

    static void text(GuiGraphics g, Font font, Component text, int x, int y, int colour) {
        g.drawString(font, text, x, y, colour, false);
    }

    static void text(GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, int colour) {
        g.drawString(font, text, x, y, colour, false);
    }

    static void centred(GuiGraphics g, Font font, Component text, int cx, int y, int colour) {
        g.drawString(font, text, cx - font.width(text) / 2, y, colour, false);
    }

    private static int shade(int rgb, float f) {
        int r = Math.round(((rgb >> 16) & 0xFF) * f);
        int gg = Math.round(((rgb >> 8) & 0xFF) * f);
        int b = Math.round((rgb & 0xFF) * f);
        return (r << 16) | (gg << 8) | b;
    }

    private static int lift(int rgb) {
        int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * 1.18f) + 8);
        int gg = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * 1.18f) + 8);
        int b = Math.min(255, Math.round((rgb & 0xFF) * 1.18f) + 8);
        return (r << 16) | (gg << 8) | b;
    }
}
