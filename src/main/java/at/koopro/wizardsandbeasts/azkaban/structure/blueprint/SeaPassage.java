package at.koopro.wizardsandbeasts.azkaban.structure.blueprint;

import java.util.Random;

import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas.AIR;
import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas.SEA;

/**
 * The way Ekrizdis had his sailors brought in: from one chamber of the old fortress down a few steps into a flooded cave
 * that opens to the sea under the ledge. Forgotten by the prison above, and so the one way out of it nobody watches.
 *
 * <p>It runs along one axis from the chamber's outer wall. {@code along} counts from the tower's angle outwards and
 * {@code across} is one of the two blocks of its width; which axis is which is rolled.
 */
final class SeaPassage {

    /** The outer wall of chamber (1, 2) on this axis, and the two blocks its doors are cut at. */
    private static final int WALL = 22;
    private static final int ACROSS = 26;
    private static final int TOP = OldFortress.BOTTOM;
    /** Bed of the cave, two blocks of water below the sea's surface. */
    private static final int BED = SEA - 2;
    private static final int STEPS = TOP - BED;

    private final Canvas canvas;
    private final Random random;
    private final boolean turned;

    private SeaPassage(Canvas canvas, Random random) {
        this.canvas = canvas;
        this.random = random;
        this.turned = random.nextBoolean();
    }

    /** Cuts the passage and returns where it meets the open sea, as x, y, z on the water. */
    static int[] draw(Canvas canvas, Random random) {
        return new SeaPassage(canvas, random).cut();
    }

    private void put(int along, int y, int across, String state) {
        canvas.put(turned ? across : along, y, turned ? along : across, state);
    }

    private String state(int along, int y, int across) {
        return canvas.state(turned ? across : along, y, turned ? along : across);
    }

    private String old() {
        return random.nextInt(3) == 0 ? "wb:ancient_mossy_runestone_bricks" : "wb:ancient_cracked_runestone_bricks";
    }

    private int[] cut() {
        door();
        for (int step = 0; step < STEPS; step++) {
            int along = WALL + 1 + step;
            int y = TOP - step;
            for (int d = 0; d < 2; d++) {
                clear(along, y + 1, y + 4, ACROSS + d);
                put(along, y, ACROSS + d, "wb:ancient_runestone_bricks_stairs[facing=" + (turned ? "north" : "west")
                        + ",half=bottom,shape=straight" + (y == SEA || y == SEA - 1 ? ",waterlogged=true" : "") + "]");
                put(along, y - 1, ACROSS + d, old());
                put(along, y + 5, ACROSS + d, old());
            }
            put(along, y + 1, ACROSS - 1, old());
            put(along, y + 1, ACROSS + 2, old());
        }
        int along = WALL + 1 + STEPS;
        while (along < Canvas.MAX - 1 && !openSea(along)) {
            for (int d = 0; d < 2; d++) {
                clear(along, BED + 1, SEA + 2, ACROSS + d);
                put(along, BED, ACROSS + d, random.nextInt(4) == 0 ? "gravel" : Island.rock(random));
            }
            // In a niche beside the water: over it, it hung where a swimmer's head is.
            if ((along - WALL) % 13 == 0 && Canvas.full(state(along, SEA + 3, ACROSS - 1))
                    && Canvas.full(state(along, SEA + 2, ACROSS - 1))) {
                put(along, SEA + 2, ACROSS - 1, "soul_lantern[hanging=true]");
            }
            along++;
        }
        return new int[] {turned ? ACROSS : along + 1, SEA + 1, turned ? along + 1 : ACROSS};
    }

    /** A grating closes it, half eaten away by the salt. */
    private void door() {
        for (int d = 0; d < 2; d++) {
            put(WALL, TOP, ACROSS + d, "wb:ancient_runestone");
            for (int y = TOP + 1; y <= TOP + 3; y++) {
                put(WALL, y, ACROSS + d, d == 1 || y == TOP + 3 ? "iron_bars" : AIR);
            }
            put(WALL, TOP + 4, ACROSS + d, "wb:ancient_carved_runestone");
        }
    }

    /** Air above the sea's surface, water below it. */
    private void clear(int along, int from, int to, int across) {
        for (int y = from; y <= to; y++) {
            if (y > SEA || !state(along, y, across).isEmpty()) {
                put(along, y, across, y > SEA ? AIR : "water");
            }
        }
    }

    /** No rock left under or above the water, over the full width. */
    private boolean openSea(int along) {
        for (int d = 0; d < 2; d++) {
            for (int y = BED + 1; y <= SEA + 2; y++) {
                if (!state(along, y, ACROSS + d).isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }
}
