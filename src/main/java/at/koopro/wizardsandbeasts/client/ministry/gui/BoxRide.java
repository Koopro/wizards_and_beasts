package at.koopro.wizardsandbeasts.client.ministry.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.jspecify.annotations.NullMarked;

/**
 * What a rider of the telephone box sees: the red door of the box with its panes, and through them the earth going by.
 * Door and earth fade on their own, so the world is there first through the glass, then without the box. No two
 * rectangles of the door lie over each other, or their corners would show while it fades.
 */
@NullMarked
final class BoxRide {

    private static final int[] EARTH = {0x3A2C20, 0x2C2A28, 0x33261C, 0x24262A};
    private static final int PEBBLE = 0x514A42;
    private static final int RED = 0xA31A1A;
    private static final int RED_SHADE = 0x6E1010;
    private static final int GOLD = 0xD9B45A;
    private static final int PANES = 6;

    /** When the ride under way began, so that the screens of its parts show one ride. */
    private static long began;

    private BoxRide() {}

    static void begin() {
        began = Util.getMillis();
    }

    /** Begins a ride unless its first part is just over. */
    static void carryOn() {
        if (Util.getMillis() - began > 5000) {
            begin();
        }
    }

    static float ease(float f) {
        f = Mth.clamp(f, 0f, 1f);
        return f * f * (3f - 2f * f);
    }

    static void draw(GuiGraphics graphics, int width, int height, boolean down, float earth, float door) {
        float t = (Util.getMillis() - began) / 1000f;
        if (earth > 0.004f) {
            earth(graphics, width, height, down, t, earth);
        }
        if (door > 0.004f) {
            door(graphics, width, height, door);
        }
    }

    private static void earth(GuiGraphics graphics, int width, int height, boolean down, float t, float alpha) {
        // Going down, the ground goes up.
        int layer = Math.max(24, height / 7);
        int drift = (int) ((down ? t : -t) * layer * 2.2f);
        for (int row = Math.floorDiv(drift, layer); row * layer - drift < height; row++) {
            int y = row * layer - drift;
            graphics.fill(0, y, width, y + layer, colour(EARTH[Math.floorMod(row, EARTH.length)], alpha));
            for (int i = 0; i < 9; i++) {
                int x = Math.floorMod(row * 97 + i * 131, Math.max(1, width));
                int py = y + Math.floorMod(row * 31 + i * 17, layer - 6);
                graphics.fill(x, py, x + 5 + i % 4, py + 4, colour(PEBBLE, alpha));
            }
        }
        // The light of where one is going widens in the gap of the door.
        int half = (int) (Math.min(1f, t / 1.5f) * width / 3f);
        int glow = down ? height - height / 12 - 4 : height / 12 + 2;
        graphics.fill(width / 2 - half, glow, width / 2 + half, glow + 4, colour(GOLD, alpha));
    }

    private static void door(GuiGraphics graphics, int width, int height, float alpha) {
        int red = colour(RED, alpha);
        int shade = colour(RED_SHADE, alpha);
        int side = width / 10;
        int edge = height / 12;
        int inner = width - 2 * side;
        graphics.fill(0, 0, side, height, red);
        graphics.fill(width - side, 0, width, height, red);
        graphics.fill(side, 0, width - side, edge, red);
        graphics.fill(side, height - edge, width - side, height, red);
        int[] bars = {side + inner / 5, width - side - inner / 5};
        for (int bar : bars) {
            graphics.fill(bar - 3, edge, bar + 3, height - edge, red);
            graphics.fill(bar + 3, edge, bar + 5, height - edge, shade);
        }
        int[] from = {side, bars[0] + 5, bars[1] + 5};
        int[] to = {bars[0] - 3, bars[1] - 3, width - side};
        for (int i = 0; i < from.length; i++) {
            graphics.fill(from[i], edge, to[i], edge + 2, shade);
            for (int pane = 1; pane < PANES; pane++) {
                int y = edge + (height - 2 * edge) * pane / PANES;
                graphics.fill(from[i], y - 2, to[i], y + 2, red);
                graphics.fill(from[i], y + 2, to[i], y + 4, shade);
            }
        }
    }

    private static int colour(int rgb, float alpha) {
        return ARGB.color(Mth.clamp(Math.round(alpha * 255f), 0, 255), rgb);
    }
}
