package at.koopro.wizardsandbeasts.client.gui.character.widget;

import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The few shapes every page of the Character Sheet is put together from (screens, second pass): a card, a
 * heading with something written across from it, a thin bar, counted squares and a small button.
 *
 * <p>Drawn by hand rather than as widgets because the pages scroll and the sheet is scaled as a whole; a page
 * registers its own click rectangle for a button ({@code ScrollingTab#clickable}).
 */
@NullMarked
public final class SheetDraw {

    private static final UiSurface S = UiSurface.BOARD;

    /** What a {@link #head} takes, from its text to the first line under it. */
    public static final int HEAD_H = 18;
    public static final int BAR_H = 3;
    /** One counted square and the step to the next. */
    public static final int PIP = 6;
    public static final int PIP_STEP = 8;
    public static final int TICK = 9;
    public static final int BUTTON_H = 11;
    private static final int BUTTON_PAD = 4;

    private SheetDraw() {}

    /** A card on the board. */
    public static void card(GuiGraphics g, int x, int y, int w, int h) {
        Ui.row(g, S, x, y, w, h, false, false);
    }

    /** A section heading in brass, with an optional note at the right. Returns the y under it. */
    public static int head(GuiGraphics g, Font font, int x, int y, int w, Component title,
                           @Nullable Component note, int noteColour) {
        int noteW = note == null ? 0 : font.width(note);
        UiText.heading(g, font, title, x, y + 4, w - noteW - 6, S.heading());
        if (note != null) {
            UiText.drawRight(g, font, S, note, x + w, y + 4, noteColour);
        }
        return y + HEAD_H;
    }

    public static int head(GuiGraphics g, Font font, int x, int y, int w, Component title) {
        return head(g, font, x, y, w, title, null, 0);
    }

    /** A flat bar on its track. */
    public static void bar(GuiGraphics g, int x, int y, int w, float fraction, int colour) {
        g.fill(x, y, x + w, y + BAR_H, WizardsPalette.BOARD_SHADE);
        int filled = Math.round(w * Math.max(0.0f, Math.min(1.0f, fraction)));
        if (filled > 0) {
            g.fill(x, y, x + filled, y + BAR_H, colour);
        }
    }

    /** {@code size} squares, the first {@code count} filled. */
    public static void pips(GuiGraphics g, int x, int y, int count, int size) {
        for (int i = 0; i < size; i++) {
            int px = x + i * PIP_STEP;
            g.fill(px, y, px + PIP, y + PIP, i < count ? WizardsPalette.BOARD_BRASS : WizardsPalette.BOARD_SHADE);
        }
    }

    /** A small box to tick, {@link #TICK} square. */
    public static void tick(GuiGraphics g, int x, int y, boolean done) {
        g.renderOutline(x, y, TICK, TICK, S.ink2());
        if (done) {
            for (int i = 0; i < 5; i++) {
                int top = y + (i < 2 ? 3 + i : 6 - i);
                g.fill(x + 2 + i, top, x + 3 + i, top + 2, S.good());
            }
        }
    }

    public static int buttonWidth(Font font, Component label) {
        return font.width(label) + 2 * BUTTON_PAD;
    }

    /** A small button of {@code h} high whose right edge is at {@code right}. Returns its left edge. */
    public static int button(GuiGraphics g, Font font, int right, int y, int h, Component label, boolean hovered) {
        int w = buttonWidth(font, label);
        int x = right - w;
        g.fill(x, y, right, y + h, hovered ? WizardsPalette.BOARD_SHADE : WizardsPalette.BOARD_LIGHT);
        g.renderOutline(x, y, w, h, hovered ? WizardsPalette.BOARD_BRASS_LIGHT : WizardsPalette.BOARD_BRASS);
        g.drawString(font, label, x + BUTTON_PAD, y + (h - 8) / 2, S.ink(), false);
        return x;
    }
}
