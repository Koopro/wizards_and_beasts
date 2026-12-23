package at.koopro.wizardsandbeasts.client.gui.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import org.jspecify.annotations.NullMarked;

/**
 * A page of a book that may hold more than fits: its writing is clipped to the page and moved with the wheel, and a
 * thin rule in the margin shows how far down one is. A page that fits draws no rule and does not move.
 */
@NullMarked
public final class BookScroll {

    /** How far one notch of the wheel moves the page: one line of prose. */
    private static final int STEP = 12;

    /** Draws the page's content from {@code y} down and returns the y below it. */
    @FunctionalInterface
    public interface Content {
        int draw(int y);
    }

    /** The paper of a book's page ({@code gui/journal/page.png}). */
    private static final int PAPER = 0xFFE4D2A6;

    private int offset;
    private int overflow;

    /** Back to the top, for another page's worth of content. */
    public void reset() {
        offset = 0;
    }

    public void scroll(double notches) {
        offset = Mth.clamp(offset - (int) Math.signum(notches) * STEP, 0, overflow);
    }

    public void draw(GuiGraphics g, UiSurface s, int x, int top, int w, int bottom, Content content) {
        g.enableScissor(x - 1, top, x + w + 1, bottom);
        int end = content.draw(top - offset);
        g.disableScissor();
        overflow = Math.max(0, end + offset - bottom);
        offset = Mth.clamp(offset, 0, overflow);
        if (overflow > 0) {
            Ui.scrollFade(g, x - 1, top, w + 2, bottom - top, PAPER, offset, overflow, Ui.FADE_BOOK);
            int h = bottom - top;
            int mark = Math.max(STEP, h * h / (h + overflow));
            int y = top + (h - mark) * offset / overflow;
            g.fill(x + w + 2, y, x + w + 3, y + mark, s.ink3());
        }
    }
}
