package at.koopro.wizardsandbeasts.client.equipment.gui;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.gui.McStylePanel;
import at.koopro.wizardsandbeasts.client.gui.WizardsPalette;
import at.koopro.wizardsandbeasts.client.gui.ui.FamilyIcons;
import at.koopro.wizardsandbeasts.client.gui.ui.Ui;
import at.koopro.wizardsandbeasts.client.gui.ui.UiSurface;
import at.koopro.wizardsandbeasts.client.gui.ui.UiText;
import at.koopro.wizardsandbeasts.equipment.WardrobeLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The wardrobe's look (UI renaissance P6, 2026-11-18): an open walnut armoire with the player in a gilt mirror, slot
 * pairs down both sides (outer = worn, inner = look), and the player's inventory on a parchment strip below, as under
 * Hermione's bag. Positions come from {@link WardrobeLayout}, which the server menu uses too.
 */
@NullMarked
public final class WardrobeLook {

    public static final int W = WardrobeLayout.W;
    public static final int H = WardrobeLayout.H;

    /** The mirror: a pointed arch in a brass frame, the board's colour outside it. Laid over the figure. */
    private static final Identifier MIRROR = Identifier.fromNamespaceAndPath(
            WizardsAndBeastsMod.MODID, "textures/gui/container/wardrobe/mirror.png");
    private static final int BRASS = WizardsPalette.BOARD_BRASS_LIGHT;
    private static final int BRASS_DARK = WizardsPalette.BOARD_BRASS;
    /** The room in the mirror: a plain wall and floor. */
    private static final int MIRROR_WALL = 0xFF3A2F26;
    private static final int MIRROR_FLOOR = 0xFF4A3B2C;
    private static final int MIRROR_FLOOR_H = 22;
    private static final int MIRROR_EDGE = 3;
    /** How far the reflection turns after the pointer: it glances, but always faces out of the mirror. */
    private static final float GLANCE = 0.2f;

    private static final int CHIP_H = WardrobeLayout.RAIL_H;
    private static final int CHIP_W = 34;
    private static final int CHIP_GAP = 2;
    private static final int CHIPS_X = 50;
    /** The rail's text keeps clear of the board's line. */
    private static final int RAIL_INSET = 10;

    private static final int MIRROR_X = 60;
    private static final int MIRROR_Y = 27;
    private static final int MIRROR_W = W - 2 * MIRROR_X;
    private static final int MIRROR_H = 96;
    /** The eye toggle's box, relative to the look slot's item origin. */
    public static final int EYE_DX = 12;
    public static final int EYE_DY = -2;
    public static final int EYE_W = 6;
    public static final int EYE_H = 5;

    private WardrobeLook() {}

    /**
     * Everything but the items and the player.
     *
     * @param wornFilled per place: is something worn there (no empty hint then)
     * @param shown      per place: Curios' render toggle (open or shut eye), null to draw open eyes
     * @param sealed     per place: no Curios slot behind it (drawn dimmed, no eye)
     */
    public static void drawBackground(GuiGraphics g, Font font, int x, int y, Component title,
                                      boolean[] wornFilled, boolean @Nullable [] shown,
                                      boolean[] sealed) {
        Ui.panel(g, UiSurface.BOARD, x, y, W, H);
        Component heading = UiText.title(title);
        g.drawString(font, heading, x + (W - font.width(heading)) / 2, y + 14, WizardsPalette.BOARD_INK, false);

        for (int i = 0; i < WardrobeLayout.PLACES.size(); i++) {
            WardrobeLayout.Place place = WardrobeLayout.PLACES.get(i);
            int sy = y + place.y();
            boolean dead = i < sealed.length && sealed[i];
            for (int sx : new int[]{x + place.wornX(), x + place.lookX()}) {
                Ui.slot(g, sx, sy);
            }
            if (dead) {
                g.fill(x + place.wornX() - 1, sy - 1, x + place.wornX() + 17, sy + 17, 0x80000000);
                g.fill(x + place.lookX() - 1, sy - 1, x + place.lookX() + 17, sy + 17, 0x80000000);
                continue;
            }
            if (i >= wornFilled.length || !wornFilled[i]) {
                FamilyIcons.equipmentSlot(g, place.iconCell(), x + place.wornX(), sy, 0.45f);
            }
            eye(g, x + place.lookX() + EYE_DX, sy + EYE_DY, shown == null || i >= shown.length || shown[i]);
        }

        int mx = x + MIRROR_X;
        int bottom = y + MIRROR_Y + MIRROR_H;
        g.fill(mx, y + MIRROR_Y, mx + MIRROR_W, bottom - MIRROR_FLOOR_H, MIRROR_WALL);
        g.fill(mx, bottom - MIRROR_FLOOR_H, mx + MIRROR_W, bottom, MIRROR_FLOOR);

        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                Ui.slot(g, x + WardrobeLayout.INV_X + c * 18, y + WardrobeLayout.INV_Y + r * 18);
            }
        }
        for (int c = 0; c < 9; c++) {
            Ui.slot(g, x + WardrobeLayout.INV_X + c * 18, y + WardrobeLayout.HOTBAR_Y);
        }
    }

    /** A small brass eye: open (the piece is drawn on you) or shut (hidden). */
    private static void eye(GuiGraphics g, int ex, int ey, boolean open) {
        g.fill(ex - 1, ey - 1, ex + EYE_W + 1, ey + EYE_H + 1, BRASS_DARK);
        g.fill(ex, ey, ex + EYE_W, ey + EYE_H, WizardsPalette.BOARD_WELL);
        if (open) {
            g.fill(ex + 1, ey + 2, ex + EYE_W - 1, ey + 3, BRASS);
            g.fill(ex + 2, ey + 1, ex + EYE_W - 2, ey + 4, BRASS);
            g.fill(ex + 2, ey + 2, ex + 4, ey + 3, WizardsPalette.BOARD_WELL);
        } else {
            g.fill(ex + 1, ey + 3, ex + EYE_W - 1, ey + 4, BRASS);
        }
    }

    /** The player standing in the mirror, looking out of it. */
    public static void drawReflection(GuiGraphics g, int x, int y, LocalPlayer player, float mouseX, float mouseY) {
        int mx = x + MIRROR_X;
        int my = y + MIRROR_Y;
        int scale = Math.round((MIRROR_H - 8) * 0.9f / 1.8f);
        float cx = mx + MIRROR_W / 2.0f;
        float cy = my + MIRROR_H * 0.3f;
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, mx, my + 2, mx + MIRROR_W, my + MIRROR_H - 2,
                scale, 0.0625f, cx + (mouseX - cx) * GLANCE, cy + (mouseY - cy) * GLANCE, player);
        g.nextStratum();
        int frameW = MIRROR_W + 2 * MIRROR_EDGE;
        int frameH = MIRROR_H + 2 * MIRROR_EDGE;
        McStylePanel.drawTexture(g, MIRROR, mx - MIRROR_EDGE, my - MIRROR_EDGE, frameW, frameH, frameW, frameH);
    }

    // -- the outfit rail -------------------------------------------------------------------------------------

    /** Where outfit chip {@code i} sits on screen. */
    public static Ui.Rect chip(int x, int y, int i) {
        return new Ui.Rect(x + CHIPS_X + i * (CHIP_W + CHIP_GAP), y + WardrobeLayout.RAIL_Y, CHIP_W, CHIP_H);
    }

    /** The word at the rail's right end: Keep, or Save while a name is being written. */
    public static Ui.Rect keep(Font font, Component label, int x, int y) {
        int w = font.width(label) + 4;
        return new Ui.Rect(x + W - RAIL_INSET + 2 - w, y + WardrobeLayout.RAIL_Y, w, CHIP_H);
    }

    /** The name field lies over the chips. */
    public static Ui.Rect nameField(int x, int y) {
        Ui.Rect first = chip(x, y, 0);
        return new Ui.Rect(first.x(), first.y() - 1, 3 * CHIP_W + 2 * CHIP_GAP, CHIP_H + 2);
    }

    /** The line of outfits: its heading and the word at its end. */
    public static void drawRail(GuiGraphics g, Font font, int x, int y, Component keepLabel, boolean keepHovered) {
        int top = y + WardrobeLayout.RAIL_Y;
        g.drawString(font, Component.translatable("gui.wizards_and_beasts.wardrobe.outfits"), x + RAIL_INSET, top + 2,
                WizardsPalette.BOARD_INK_2, false);
        Ui.Rect keep = keep(font, keepLabel, x, y);
        g.drawString(font, keepLabel, keep.x() + 2, keep.y() + 2, keepHovered ? WizardsPalette.BOARD_INK : BRASS, false);
    }

    /**
     * One outfit on the rail.
     *
     * @param name    its name, or null for a free place
     * @param worn    it is what hangs in the wardrobe now
     * @param chosen  Keep would write here
     * @param lacking pieces of it are missing
     */
    public static void drawChip(GuiGraphics g, Font font, Ui.Rect r, @Nullable String name, boolean worn, boolean chosen,
                                boolean lacking, boolean hovered) {
        Ui.row(g, UiSurface.BOARD, r.x(), r.y(), r.w(), r.h(), worn, hovered);
        if (chosen) {
            g.renderOutline(r.x(), r.y(), r.w(), r.h(), WizardsPalette.BOARD_BRASS_LIGHT);
        }
        String text = UiText.fit(font, name != null ? name
                : Component.translatable("gui.wizards_and_beasts.wardrobe.outfit.empty").getString(), r.w() - 4);
        g.drawString(font, text, r.x() + (r.w() - font.width(text)) / 2, r.y() + 2,
                name == null || lacking ? WizardsPalette.BOARD_INK_3 : WizardsPalette.BOARD_INK, false);
    }

    /** Index of the place whose eye is under the pointer, or -1. */
    public static int eyeAt(int x, int y, double mouseX, double mouseY) {
        for (int i = 0; i < WardrobeLayout.PLACES.size(); i++) {
            WardrobeLayout.Place place = WardrobeLayout.PLACES.get(i);
            int ex = x + place.lookX() + EYE_DX;
            int ey = y + place.y() + EYE_DY;
            if (mouseX >= ex - 1 && mouseX < ex + EYE_W + 1 && mouseY >= ey - 1 && mouseY < ey + EYE_H + 1) {
                return i;
            }
        }
        return -1;
    }

    /** The name of the worn or look slot for {@code place}. */
    public static Component slotName(WardrobeLayout.Place place, boolean look) {
        return Component.translatable("gui.wizards_and_beasts.wardrobe.slot." + (look ? "look" : "worn"),
                Component.translatable("gui.wizards_and_beasts.wardrobe.part." + place.key()));
    }
}
