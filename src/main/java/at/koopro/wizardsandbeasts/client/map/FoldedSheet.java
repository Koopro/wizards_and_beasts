package at.koopro.wizardsandbeasts.client.map;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.map.ink.MapInk;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

/**
 * The parchment itself: one large sheet, folded, lying flat. The oath is spoken over it blank and the map is drawn on
 * the same one, so both screens take it from here.
 */
final class FoldedSheet {

    /** Width of the flap on the left that carries the heading and what to show. */
    static final int FLAP = 132;
    static final int MIN_W = 612;
    static final int MIN_H = 344;
    private static final int MAX_W = 920;
    private static final int MAX_H = 520;
    private static final int PANELS = 4;

    /** The Marauders' lettering, in the size of a place name and in that of the title. */
    private static final FontDescription SWASH = new FontDescription.Resource(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "marauder"));
    private static final FontDescription SWASH_LARGE = new FontDescription.Resource(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "marauder_large"));
    /** Pixels from the top of an ordinary line of text to the foot of its letters. */
    private static final int BASELINE = 7;

    final int x;
    final int y;
    final int w;
    final int h;

    private FoldedSheet(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
    }

    /** The size a window of this size has room for: a larger window shows more country, not larger ink. */
    static int widthFor(int windowW) {
        return Math.clamp(windowW - 28, MIN_W, MAX_W);
    }

    static int heightFor(int windowH) {
        return Math.clamp(windowH - 16, MIN_H, MAX_H);
    }

    static FoldedSheet at(int x, int y, int w, int h) {
        return new FoldedSheet(x, y, w, h);
    }

    int right() {
        return x + w;
    }

    int bottom() {
        return y + h;
    }

    /** Left edge of a folded panel; panel 0 is the flap, and one past the last is the sheet's right edge. */
    private int fold(int panel) {
        return panel == 0 ? x : x + FLAP + (w - FLAP) * (panel - 1) / PANELS;
    }

    // -- Paper

    void draw(GuiGraphics g) {
        paper(g, x, y, x + w, y + h);
        g.fill(x, y, x + w, y + 1, MapInk.EDGE);
        g.fill(x, y + h - 1, x + w, y + h, MapInk.EDGE);
        g.fill(x, y, x + 1, y + h, MapInk.EDGE);
        g.fill(x + w - 1, y, x + w, y + h, MapInk.EDGE);
    }

    /** Lays bare paper, folds and all, over a part of the sheet. */
    void paper(GuiGraphics g, int x0, int y0, int x1, int y1) {
        int middle = y + h / 2;
        for (int panel = 0; panel <= PANELS; panel++) {
            int from = Math.max(x0, fold(panel));
            int to = Math.min(x1, fold(panel + 1));
            if (from >= to) {
                continue;
            }
            fill(g, from, y0, to, Math.min(y1, middle), panel % 2 == 0 ? MapInk.PAPER : MapInk.PAPER_SHADE);
            fill(g, from, Math.max(y0, middle), to, y1, panel % 2 == 0 ? MapInk.PAPER_SHADE : MapInk.PAPER);
        }
        folds(g, x0, y0, x1, y1);
    }

    private void folds(GuiGraphics g, int x0, int y0, int x1, int y1) {
        for (int panel = 1; panel <= PANELS; panel++) {
            int at = fold(panel);
            if (at >= x0 && at < x1) {
                fill(g, at, y0, at + 1, y1, MapInk.FOLD);
            }
        }
        int middle = y + h / 2;
        if (middle >= y0 && middle < y1) {
            fill(g, x0, middle, x1, middle + 1, MapInk.FOLD);
        }
    }

    private static void fill(GuiGraphics g, int x0, int y0, int x1, int y1, int colour) {
        if (x0 < x1 && y0 < y1) {
            g.fill(x0, y0, x1, y1, colour);
        }
    }

    // -- Lettering

    static Component swash(Component text) {
        return text.copy().withStyle(style -> style.withFont(SWASH));
    }

    static Component swashLarge(Component text) {
        return text.copy().withStyle(style -> style.withFont(SWASH_LARGE));
    }

    /** Writes with the feet of the letters on this line, whatever the size of the hand. */
    static void write(GuiGraphics g, Font font, Component text, int x, int baseline, int colour) {
        g.drawString(font, text, x, baseline - BASELINE, colour, false);
    }

    static void writeCentred(GuiGraphics g, Font font, Component text, int middle, int baseline, int colour) {
        write(g, font, text, middle - font.width(text) / 2, baseline, colour);
    }

    /** Writes over the drawing: the paper is left bare around the letters, as a mapmaker spaces his lines. */
    static void writeClear(GuiGraphics g, Font font, Component text, int x, int baseline, int colour) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                int away = dx * dx + dy * dy;
                if (away > 0 && away <= 5) {
                    write(g, font, text, x + dx, baseline + dy, MapInk.PAPER);
                }
            }
        }
        write(g, font, text, x, baseline, colour);
    }

    /** The heading as the Marauders wrote it (<i>Prisoner of Azkaban</i> ch. 10), at the top of the flap. */
    void heading(GuiGraphics g, Font font) {
        int middle = x + FLAP / 2;
        String key = "screen.wizards_and_beasts.marauders_map.heading.";
        for (int line = 0; line < 2; line++) {
            writeCentred(g, font, Component.translatable(key + line), middle, y + 17 + line * 10, MapInk.GREEN);
        }
        for (int line = 2; line < 5; line++) {
            writeCentred(g, font, Component.translatable(key + line), middle, y + 42 + (line - 2) * 10, MapInk.GREEN);
        }
        writeCentred(g, font, swash(Component.translatable(key + "the")), middle, y + 83, MapInk.GREEN);
        writeCentred(g, font, swashLarge(Component.translatable(key + "marauders")), middle, y + 103, MapInk.GREEN);
        writeCentred(g, font, swashLarge(Component.translatable(key + "map")), middle, y + 125, MapInk.GREEN);
        int line = y + 134;
        for (int t = 0; t < 46; t++) {
            int wave = line + (int) Math.round(2 * Math.sin(t / 7.0));
            g.fill(middle + 4 + t, wave, middle + 5 + t, wave + 1, MapInk.GREEN);
            g.fill(middle - 4 - t, wave, middle - 3 - t, wave + 1, MapInk.GREEN);
        }
        g.fill(middle - 1, line - 1, middle + 2, line + 2, MapInk.GREEN);
    }

    /** Points north, in the lower right corner. */
    void compass(GuiGraphics g, Font font) {
        int cx = x + w - 26;
        int cy = y + h - 34;
        g.fill(cx, cy - 3, cx + 1, cy + 9, MapInk.THIN);
        g.fill(cx - 7, cy, cx + 8, cy + 1, MapInk.THIN);
        for (int k = 0; k < 9; k++) {
            g.fill(cx - k / 3, cy - 12 + k, cx + 1 + k / 3, cy - 11 + k, MapInk.INK);
        }
        Component north = Component.translatable("screen.wizards_and_beasts.marauders_map.north");
        writeClear(g, font, north, cx - font.width(north) / 2 + 1, cy - 15, MapInk.INK);
    }
}
