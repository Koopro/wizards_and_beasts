package at.koopro.wizardsandbeasts.client.map.ink;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** The small drawing a named place gets on the country view, with the room the pen leaves around it. */
public enum PlaceDrawing implements StringRepresentable {
    /** Only the name. */
    NONE(0, 0),
    HAMLET(19, 12),
    VILLAGE(37, 16),
    /** A shopping street with the bank leaning over its end. */
    STREET(35, 26),
    BANK(13, 26),
    CASTLE(26, 34),
    TOWER(18, 30),
    HALL(17, 22),
    KEEP(13, 18),
    RUIN(12, 12),
    HEARTH(6, 9),
    RINGS(6, 7);

    public static final Codec<PlaceDrawing> CODEC = StringRepresentable.fromEnum(PlaceDrawing::values);

    private final int halfWidth;
    private final int height;

    PlaceDrawing(int halfWidth, int height) {
        this.halfWidth = halfWidth;
        this.height = height;
    }

    public int halfWidth() {
        return halfWidth;
    }

    /** Pixels the drawing rises over the point it stands on. */
    public int height() {
        return height;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Draws it standing on this point. */
    void draw(InkPage page, int x, int y) {
        switch (this) {
            case HAMLET -> {
                house(page, x - 16, y, 9, 6, 5);
                house(page, x + 9, y, 9, 6, 5);
                house(page, x - 3, y - 3, 9, 6, 5);
            }
            case VILLAGE -> {
                house(page, x - 19, y - 4, 9, 6, 6);
                house(page, x + 11, y - 4, 10, 7, 6);
                house(page, x - 34, y, 11, 7, 6);
                house(page, x - 6, y, 13, 9, 6);
                house(page, x + 25, y, 11, 7, 6);
            }
            case STREET -> {
                house(page, x - 32, y, 8, 9, 5);
                house(page, x - 22, y, 8, 11, 5);
                house(page, x - 12, y, 8, 9, 5);
                house(page, x - 2, y, 8, 12, 5);
                temple(page, x + 21, y);
            }
            case BANK -> temple(page, x, y);
            case CASTLE -> castle(page, x, y);
            case TOWER -> tower(page, x, y);
            case HALL -> hall(page, x, y);
            case KEEP -> keep(page, x, y);
            case RUIN -> page.stamp(x - 11, y - 11,
                    "                 #     ",
                    "  ###           ###    ",
                    "  #o#           #o#    ",
                    "  #o#  ##       #o#    ",
                    "  #o#  #o#      #o#    ",
                    "  #o#  #o#  ##  #o#    ",
                    "  #o#  #o#  #o# #o#    ",
                    "  #o#  #o#  #o# #o#  # ",
                    "  #o#  #o#  #o# #o# ###",
                    "#######################",
                    "  - - -   - - -  - -   ");
            case HEARTH -> page.stamp(x - 5, y - 8,
                    "###########",
                    " #ooooooo# ",
                    " #oo#oooo# ",
                    " #oo##o#o# ",
                    " #o#####o# ",
                    " #o##o##o# ",
                    " #oo#o#oo# ",
                    "###########");
            case RINGS -> page.stamp(x - 5, y - 6,
                    "   -----   ",
                    " --     -- ",
                    "-   +++   -",
                    "-  + # +  -",
                    "-   +++   -",
                    " --     -- ",
                    "   -----   ");
            case NONE -> {
            }
        }
    }

    private static void house(InkPage page, int x, int y, int w, int walls, int roof) {
        int eaves = y - walls;
        page.fill(x, eaves, x + w + 1, y + 1, MapInk.NONE);
        page.box(x, eaves, x + w + 1, y + 1, MapInk.INK);
        page.clearPeak(x - 1, x + w + 1, eaves, x + w / 2, eaves - roof);
        page.line(x - 1, eaves, x + w / 2, eaves - roof, MapInk.INK);
        page.line(x + w / 2, eaves - roof, x + w + 1, eaves, MapInk.INK);
        page.line(x - 1, eaves, x + w + 1, eaves, MapInk.INK);
        page.line(x + w / 2 + 2, eaves - 1, x + w - 1, eaves - 1, MapInk.THIN);
        page.fill(x + w / 2, y - 2, x + w / 2 + 1, y, MapInk.INK);
    }

    private static void temple(InkPage page, int x, int y) {
        page.fill(x - 8, y - 18, x + 9, y + 1, MapInk.NONE);
        page.box(x - 8, y - 18, x + 9, y + 1, MapInk.INK);
        page.clearPeak(x - 10, x + 10, y - 18, x, y - 24);
        page.line(x - 10, y - 18, x, y - 24, MapInk.INK);
        page.line(x, y - 24, x + 10, y - 18, MapInk.INK);
        page.line(x - 10, y - 18, x + 10, y - 18, MapInk.INK);
        for (int column : new int[]{-5, -2, 2, 5}) {
            page.line(x + column, y - 15, x + column, y - 2, MapInk.INK);
        }
    }

    private static void tower(InkPage page, int x, int y) {
        page.stamp(x - 15, y - 3,
                "         #############         ",
                "     ####             ####     ",
                "  ###                     ###  ",
                "##                           ##",
                "  ###                     ###  ",
                "     ####             ####     ",
                "         #############         ");
        page.clearPeak(x - 7, x + 7, y, x, y - 26);
        page.line(x - 7, y, x, y - 26, MapInk.INK);
        page.line(x, y - 26, x + 7, y, MapInk.INK);
        page.line(x - 7, y, x + 7, y, MapInk.INK);
        page.line(x + 1, y - 20, x + 3, y - 2, MapInk.THIN);
        page.line(x + 3, y - 12, x + 4, y - 2, MapInk.THIN);
    }

    private static void turret(InkPage page, int x, int y, int w, int walls, int roof) {
        page.fill(x, y - walls, x + w, y + 1, MapInk.NONE);
        page.box(x, y - walls, x + w, y + 1, MapInk.INK);
        int peak = x + w / 2;
        page.clearPeak(x - 1, x + w, y - walls, peak, y - walls - roof);
        page.line(x - 1, y - walls, peak, y - walls - roof, MapInk.INK);
        page.line(peak, y - walls - roof, x + w, y - walls, MapInk.INK);
        page.line(x - 1, y - walls, x + w, y - walls, MapInk.INK);
        page.line(x + w - 2, y - walls + 3, x + w - 2, y - 2, MapInk.THIN);
    }

    /** Hogwarts from the lake: many towers on one rock, the tallest off the middle. */
    private static void castle(InkPage page, int x, int y) {
        turret(page, x - 5, y - 8, 6, 14, 10);
        turret(page, x + 6, y - 8, 5, 9, 8);
        turret(page, x - 14, y - 6, 5, 10, 8);
        page.fill(x - 18, y - 9, x + 17, y + 1, MapInk.NONE);
        page.box(x - 18, y - 9, x + 17, y + 1, MapInk.INK);
        for (int crenel = -17; crenel < 16; crenel += 4) {
            page.fill(x + crenel, y - 11, x + crenel + 2, y - 9, MapInk.INK);
        }
        turret(page, x - 22, y, 6, 14, 9);
        turret(page, x + 15, y, 6, 12, 9);
        page.fill(x - 2, y - 4, x + 2, y, MapInk.INK);
        for (int window = -13; window < 13; window += 5) {
            if (Math.abs(window) > 3) {
                page.fill(x + window, y - 6, x + window + 1, y - 3, MapInk.THIN);
            }
        }
    }

    private static void hall(InkPage page, int x, int y) {
        page.fill(x - 14, y - 11, x + 15, y + 1, MapInk.NONE);
        page.box(x - 14, y - 11, x + 15, y + 1, MapInk.INK);
        page.fill(x - 15, y - 13, x + 16, y - 11, MapInk.INK);
        page.clearPeak(x - 5, x + 5, y - 13, x, y - 20);
        page.line(x - 5, y - 13, x, y - 20, MapInk.INK);
        page.line(x, y - 20, x + 5, y - 13, MapInk.INK);
        for (int bay = -11; bay <= 9; bay += 4) {
            page.fill(x + bay, y - 8, x + bay + 2, y - 4, MapInk.THIN);
        }
        page.fill(x - 1, y - 5, x + 2, y, MapInk.INK);
    }

    private static void keep(InkPage page, int x, int y) {
        page.fill(x - 8, y - 11, x + 9, y + 1, MapInk.NONE);
        page.box(x - 8, y - 11, x + 9, y + 1, MapInk.INK);
        for (int crenel = -8; crenel <= 6; crenel += 4) {
            page.fill(x + crenel, y - 13, x + crenel + 3, y - 11, MapInk.INK);
        }
        page.fill(x - 1, y - 5, x + 2, y, MapInk.INK);
        page.fill(x + 5, y - 8, x + 6, y - 2, MapInk.THIN);
    }
}
