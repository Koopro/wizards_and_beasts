package at.koopro.wizardsandbeasts.client.gui.widget;

import at.koopro.wizardsandbeasts.client.gui.util.LineWrap;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Handwriting over several ruled lines: one text without line breaks, wrapped to the paper. It draws no box, only ink,
 * and lets vanilla's {@link EditBox} do the typing, selecting and clipboard work.
 *
 * <p>{@link #shouted} shows everything in capitals while the value keeps what was typed.
 */
public class WrappedTextField extends EditBox {

    private static final int CURSOR_BLINK_MS = 300;
    private static final int GLYPH_H = 9;

    private final Font font;
    private final int step;
    private final int rows;
    private final int ink;
    private final int hintInk;
    private boolean shouted;
    private @Nullable Component inkHint;
    private int firstRow;

    /** @param step pixels from one ruled line to the next */
    public WrappedTextField(@NonNull Font font, int x, int y, int w, int step, int rows, @NonNull Component narration,
                            int ink, int hintInk) {
        super(font, x, y, w, step * rows, narration);
        this.font = font;
        this.step = step;
        this.rows = rows;
        this.ink = ink;
        this.hintInk = hintInk;
    }

    /** Shows the text in capitals. */
    public WrappedTextField shouted() {
        this.shouted = true;
        return this;
    }

    public WrappedTextField inkHint(@Nullable Component hint) {
        this.inkHint = hint;
        return this;
    }

    /** What is drawn: as long as the value, letter for letter, so positions in one are positions in the other. */
    private String shown() {
        String value = getValue();
        if (!shouted) {
            return value;
        }
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            out.append(Character.toUpperCase(value.charAt(i)));
        }
        return out.toString();
    }

    private List<LineWrap.Line> lines(String shown) {
        // One pixel kept free for the cursor at the end of a full line.
        return LineWrap.wrap(shown, getWidth() - 1, font::width);
    }

    @Override
    public void renderWidget(@NonNull GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!isVisible()) {
            return;
        }
        String shown = shown();
        List<LineWrap.Line> lines = lines(shown);
        int cursor = Mth.clamp(getCursorPosition(), 0, shown.length());
        int cursorRow = LineWrap.lineOf(lines, cursor);
        firstRow = Mth.clamp(firstRow, Math.max(0, cursorRow - rows + 1), cursorRow);

        if (shown.isEmpty() && !isFocused() && inkHint != null) {
            g.drawString(font, inkHint, getX(), getY(), hintInk, false);
        }
        int selected = getHighlighted().length();
        int from = cursor;
        if (selected > 0 && !getValue().startsWith(getHighlighted(), cursor)) {
            from = cursor - selected;
        }
        for (int row = firstRow; row < Math.min(lines.size(), firstRow + rows); row++) {
            LineWrap.Line line = lines.get(row);
            int y = getY() + (row - firstRow) * step;
            if (selected > 0) {
                int a = Mth.clamp(from, line.start(), line.end());
                int b = Mth.clamp(from + selected, line.start(), line.end());
                if (b > a) {
                    int x0 = getX() + font.width(shown.substring(line.start(), a));
                    g.fill(x0, y - 1, x0 + font.width(shown.substring(a, b)), y + GLYPH_H, 0x50000000 | (ink & 0xFFFFFF));
                }
            }
            g.drawString(font, shown.substring(line.start(), line.end()), getX(), y, ink, false);
        }
        if (isFocused() && (Util.getMillis() / CURSOR_BLINK_MS) % 2 == 0) {
            LineWrap.Line line = lines.get(cursorRow);
            int x = getX() + font.width(shown.substring(line.start(), Math.min(cursor, line.end())));
            int y = getY() + (cursorRow - firstRow) * step;
            g.fill(x, y - 1, x + 1, y + GLYPH_H, ink);
        }
    }

    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent event, boolean doubleClick) {
        if (!isVisible() || event.button() != 0 || !isMouseOver(event.x(), event.y())) {
            return false;
        }
        String shown = shown();
        List<LineWrap.Line> lines = lines(shown);
        int row = Mth.clamp(firstRow + (int) ((event.y() - getY()) / step), 0, lines.size() - 1);
        moveCursorTo(LineWrap.positionAt(shown, lines.get(row), (int) (event.x() - getX()), font::width),
                event.hasShiftDown());
        return true;
    }

    /** Vanilla would select along its own single line, which is not where these letters are. */
    @Override
    public boolean mouseDragged(@NonNull MouseButtonEvent event, double dragX, double dragY) {
        return false;
    }

    @Override
    public boolean keyPressed(@NonNull KeyEvent event) {
        if (isFocused() && (event.key() == GLFW.GLFW_KEY_UP || event.key() == GLFW.GLFW_KEY_DOWN)) {
            String shown = shown();
            List<LineWrap.Line> lines = lines(shown);
            int cursor = getCursorPosition();
            int row = LineWrap.lineOf(lines, cursor);
            int to = row + (event.key() == GLFW.GLFW_KEY_UP ? -1 : 1);
            if (to < 0 || to >= lines.size()) {
                return false;
            }
            LineWrap.Line line = lines.get(row);
            int x = font.width(shown.substring(line.start(), Math.min(cursor, line.end())));
            moveCursorTo(LineWrap.positionAt(shown, lines.get(to), x, font::width), event.hasShiftDown());
            return true;
        }
        return super.keyPressed(event);
    }
}
