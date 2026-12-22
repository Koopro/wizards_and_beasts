package at.koopro.wizardsandbeasts.client.gui.character.widget;

import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.NonNull;

/**
 * Renders the local player's 3D model in a fixed viewport rectangle.
 * The model looks toward the cursor (like the vanilla inventory) and supports scroll-zoom.
 */
public final class PlayerModelViewport {

    /**
     * Fraction of the viewport's height the player should occupy at 1x zoom, and the
     * player's height in entity units.
     *
     * <p>This used to be a flat {@code BASE_SCALE = 30}, which is vanilla's number for the
     * inventory's ~54px doll. In a 112px-tall viewport that drew the player at under half
     * the height available, which is why the sheet showed a small figure marooned in a
     * large black box. Deriving the scale from the box means the framing holds if the
     * viewport is ever resized.
     */
    private static final float FILL_FRACTION = 0.88f;
    private static final float PLAYER_UNITS  = 1.8f;

    private int vx, vy, vw, vh;
    /** The body's height in blocks; a standard player unless set. */
    private float bodyHeight = PLAYER_UNITS;

    /** Draws the model at its own size (a form or a people's rig already is its height), not stretched to it. */
    private boolean trueSize;

    public void setBodyHeight(float blocks) {
        setBody(blocks, false);
    }

    public void setBody(float blocks, boolean drawnAtTrueSize) {
        this.bodyHeight = blocks <= 0 ? PLAYER_UNITS : blocks;
        this.trueSize = drawnAtTrueSize;
    }

    /**
     * @param mouseX,mouseY cursor position in the same (design) coordinate space as {@code x,y,w,h}
     *        so the look-at angle matches what the player sees, even when the sheet is GUI-scaled.
     */
    public void render(@NonNull GuiGraphics g, int x, int y, int w, int h,
                       float partialTick, @NonNull LocalPlayer player, float mouseX, float mouseY) {
        render(g, UiSurface.BOARD, x, y, w, h, partialTick, player, mouseX, mouseY);
    }

    /** The same viewport recessed into {@code surface}'s well -- the night sheet's, or parchment's. */
    public void render(@NonNull GuiGraphics g, @NonNull UiSurface surface, int x, int y, int w, int h,
                       float partialTick, @NonNull LocalPlayer player, float mouseX, float mouseY) {
        this.vx = x; this.vy = y; this.vw = w; this.vh = h;

        // The surface's own well rather than a hand-mixed bevel: the three COLOR_ constants this
        // used were a private approximation of the same thing.
        Ui.inset(g, surface, x, y, w, h);
        renderFigure(g, x, y, w, h, partialTick, player, mouseX, mouseY);
    }

    /**
     * The figure alone, with no well behind it: for a viewport whose ground is already drawn, like the Character
     * Sheet's portrait canvas.
     */
    public void renderFigure(@NonNull GuiGraphics g, int x, int y, int w, int h,
                             float partialTick, @NonNull LocalPlayer player, float mouseX, float mouseY) {
        this.vx = x; this.vy = y; this.vw = w; this.vh = h;

        // Drawn by the body's height, not the entity's: the gate previews a people's height on a player who may
        // still be (or already be) another size (heritage remake P6). The taller of body and human fills the well,
        // and when they differ a hairline marks an ordinary witch or wizard's height.
        float entityHeight = Math.max(0.1f, player.getBbHeight());
        float body = bodyHeight != PLAYER_UNITS ? bodyHeight : entityHeight;
        float unit = h * FILL_FRACTION / Math.max(body, PLAYER_UNITS);
        int scale = Math.max(1, Math.round(trueSize ? unit : unit * body / entityHeight));
        if (Math.abs(body - PLAYER_UNITS) > 0.05f) {
            int feet = y + h - Math.round(h * (1f - FILL_FRACTION) / 2f);
            int humanTop = feet - Math.round(unit * PLAYER_UNITS);
            g.fill(x + 3, humanTop, x + w - 3, humanTop + 1, 0x66000000);
        }
        // Vanilla helper: entity head/body track the cursor relative to the viewport rect.
        InventoryScreen.renderEntityInInventoryFollowsMouse(
                g,
                x, y, x + w, y + h,
                scale,
                0.0625f,
                mouseX,
                mouseY,
                player
        );
    }

}
