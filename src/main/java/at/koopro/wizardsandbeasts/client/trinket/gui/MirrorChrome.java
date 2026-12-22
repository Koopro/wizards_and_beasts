package at.koopro.wizardsandbeasts.client.trinket.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsMetrics;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

/**
 * The two-way mirror's materials: an engraved pewter frame round plain silvered glass (light for the call, dark behind
 * the face it shows) and pewter buttons ({@code sprites/mirror/}). The glass is flat where anything is written on it;
 * its only glint is up in the corner, clear of the text.
 *
 * <p>Inks are slate on the light glass and pale on the dark.
 */
final class MirrorChrome {

    /** Folder of the pewter button sprites, for {@code ThemedButton.skinned}. */
    static final String BUTTONS = "mirror";
    /** Frame width up to where the glass begins: the sprite's outer seven rows. */
    static final int FRAME = 7;
    static final int INK = 0xFF1E2630;
    static final int INK_2 = 0xFF36414E;
    static final int INK_OFF = 0xFF5A6572;
    /** What is written on the dark glass: yours, theirs quieter. */
    static final int PALE = 0xFFE6ECF2;
    static final int PALE_2 = 0xFF97A6B6;
    static final int GLASS = 0xFFA8B4C2;
    static final int GLASS_DARK = 0xFF2B313C;
    private static final int GLINT = 0xFFC6D0DA;

    private static final Identifier FRAME_TEX = tex("frame");

    private MirrorChrome() {}

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/gui/artefact/mirror/" + name + ".png");
    }

    /** The whole mirror: glass inside, then the frame over its edge. */
    static void mirror(GuiGraphics g, int x, int y, int w, int h, boolean dark) {
        g.fill(x + FRAME, y + FRAME, x + w - FRAME, y + h - FRAME, dark ? GLASS_DARK : GLASS);
        if (!dark) {
            for (int line = 0; line < 3; line++) {
                for (int i = 0; i < 24; i++) {
                    int px = x + w - FRAME - 34 + line * 5 + i;
                    int py = y + FRAME + 30 - i;
                    if (px < x + w - FRAME - 2) {
                        g.fill(px, py, px + 1, py + 1, GLINT);
                    }
                }
            }
        }
        frame(g, x, y, w, h);
    }

    /** Where one writes on the glass: a flat patch with an engraved line under it. */
    static void line(GuiGraphics g, int x, int y, int w, int h, boolean dark) {
        g.fill(x, y, x + w, y + h, dark ? 0xFF3D4754 : 0xFFC9D0DC);
        g.fill(x, y + h, x + w, y + h + 1, dark ? 0xFFC9D0DC : INK);
    }

    static void frame(GuiGraphics g, int x, int y, int w, int h) {
        McStylePanel.drawNineSliceTiled(g, FRAME_TEX, x, y, w, h,
                WizardsMetrics.PANEL_SPRITE_SIZE, WizardsMetrics.PANEL_SPRITE_BORDER);
    }

    /** An engraved line across the glass. */
    static void rule(GuiGraphics g, int x, int y, int w, boolean dark) {
        g.fill(x, y, x + w, y + 1, dark ? 0xFF56606C : INK_2);
    }
}
