package at.koopro.wizardsandbeasts.client.wand.gui;

import net.minecraft.client.gui.GuiGraphics;
import org.jspecify.annotations.NullMarked;

/**
 * A wand lying flat, seen from the side in its wood's colour: a turned grip with a ring, then a shaft that thins to
 * the point. Used wherever a screen shows a wand as an object rather than as an item icon: in Ollivander's boxes and
 * on the Character Sheet.
 */
@NullMarked
public final class WandSilhouette {

    private static final int GRIP_L = 24;

    private WandSilhouette() {}

    /** Draws a wand {@code length} long with its butt at {@code x}, centred on {@code y}. */
    public static void draw(GuiGraphics g, int x, int y, int length, int tint) {
        int light = shade(tint, 1.25f);
        int mid = shade(tint, 1.0f);
        int dark = shade(tint, 0.65f);
        int shaft = length - GRIP_L - 2;
        int thick = shaft * 3 / 5;
        section(g, x, y, GRIP_L, 3, light, mid, dark);
        section(g, x, y, 2, 4, light, mid, dark);
        section(g, x + GRIP_L, y, 2, 4, light, mid, dark);
        section(g, x + GRIP_L + 2, y, thick, 2, light, mid, dark);
        section(g, x + GRIP_L + 2 + thick, y, shaft - thick, 1, light, mid, dark);
    }

    private static void section(GuiGraphics g, int x, int y, int length, int half, int light, int mid, int dark) {
        g.fill(x, y - half, x + length, y + half, mid);
        g.fill(x, y - half, x + length, y - half + 1, light);
        g.fill(x, y + half - 1, x + length, y + half, dark);
    }

    private static int shade(int argb, float by) {
        int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * by));
        int gr = Math.min(255, Math.round(((argb >> 8) & 0xFF) * by));
        int b = Math.min(255, Math.round((argb & 0xFF) * by));
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }
}
