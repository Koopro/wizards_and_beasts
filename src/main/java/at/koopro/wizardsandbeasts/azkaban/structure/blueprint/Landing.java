package at.koopro.wizardsandbeasts.azkaban.structure.blueprint;

import java.util.Random;

import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas.AIR;
import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas.FLOOR;
import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas.SEA;
import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Island.LEDGE;
import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Island.LEDGE_END;
import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Tower.LEG;

/**
 * The way in: a timber pier, steps over the ledge between the graves, the gate in the long wall, and inside it the desk
 * where a visitor's wand is weighed and handed over.
 *
 * <p>The steps run down the diagonal in half blocks. {@code s} counts blocks away from the long wall, {@code k} to the
 * side of the gate; both are diagonals, so a step of either is one block sideways.
 */
final class Landing {

    /** The steps leave the gate here and meet the shelf by the water there. */
    private static final int STEPS_TOP = 4;
    private static final int LEDGE_AT = STEPS_TOP + 2 * (FLOOR - LEDGE);
    private static final int SHELF = SEA + 1;
    private static final int SHELF_AT = LEDGE_END + 2 * (LEDGE - SHELF);
    private static final String STONE = "wb:hogwarts_dark_stone";

    private Landing() {}

    static void draw(Canvas canvas, Random random) {
        gate(canvas);
        steps(canvas, random);
        graves(canvas, random);
        pier(canvas);
        desk(canvas);
    }

    /** Height of the way in half blocks. */
    private static int halves(int s) {
        if (s <= STEPS_TOP) {
            return 2 * FLOOR;
        }
        if (s <= LEDGE_AT) {
            return 2 * FLOOR - (s - STEPS_TOP);
        }
        return s <= LEDGE_END ? 2 * LEDGE : Math.max(2 * SHELF, 2 * LEDGE - (s - LEDGE_END));
    }

    private static void gate(Canvas canvas) {
        for (int x = 20; x <= 40; x++) {
            for (int z = 20; z <= 40; z++) {
                int s = x + z - LEG;
                int k = Math.abs(x - z);
                if (s < -4 || s > 2 || k > 9) {
                    continue;
                }
                int head = FLOOR + 8 - Math.max(0, k - 2);       // a pointed arch
                if (s > 0 && k >= 5) {           // jambs that carry the gargoyles
                    canvas.fill(x, 0, z, x, FLOOR + 1, z, STONE);
                    canvas.fill(x, FLOOR + 2, z, x, FLOOR + 10, z, k <= 6 ? "wb:knockturn_polished_slate" : "wb:knockturn_slate_bricks");
                } else if (s > 0) {
                    canvas.fill(x, 0, z, x, FLOOR, z, "wb:knockturn_slate_tiles");
                    canvas.fill(x, FLOOR + 1, z, x, head, z, AIR);
                    canvas.fill(x, head + 1, z, x, FLOOR + 10, z, "wb:knockturn_polished_slate");
                    canvas.fill(x, FLOOR + 11, z, x, FLOOR + 12, z, "wb:knockturn_carved_slate");
                } else if (k <= 4) {
                    canvas.put(x, FLOOR, z, "wb:knockturn_slate_tiles");
                    canvas.fill(x, FLOOR + 1, z, x, head, z, AIR);
                    if (s == -2) {               // the portcullis, half down
                        canvas.fill(x, FLOOR + 4, z, x, head, z, "iron_bars");
                    }
                }
            }
        }
        for (int side : new int[] {-1, 1}) {
            int x = (LEG + 2 + side * 7) / 2;
            int z = LEG + 2 - x;
            canvas.put(x, FLOOR + 11, z, "wb:gargoyle_statue[facing=" + (side > 0 ? "south" : "east") + "]");
            int lx = (LEG - 1 + side * 4) / 2;
            canvas.put(lx, FLOOR + 6, LEG - 1 - lx, "soul_lantern[hanging=true]");
        }
    }

    private static void steps(Canvas canvas, Random random) {
        for (int x = 0; x <= LEG + 20; x++) {
            for (int z = 0; z <= LEG + 20; z++) {
                int s = x + z - LEG;
                int k = Math.abs(x - z);
                if (s < 3 || s > SHELF_AT + 8 || k > (s > SHELF_AT ? 10 : 6)) {
                    continue;
                }
                int halves = halves(s);
                int top = Math.floorDiv(halves, 2);
                boolean kerb = k > 4 && s <= SHELF_AT && (s < LEDGE_AT || s > LEDGE_END);
                boolean level = s > LEDGE_AT && s <= LEDGE_END;
                if (level && k > 4) {
                    continue;
                }
                for (int y = SEA - 14; y < top; y++) {
                    canvas.put(x, y, z, Island.rock(random));
                }
                canvas.put(x, top, z, random.nextInt(6) == 0 ? "cracked_deepslate_tiles" : "deepslate_tiles");
                canvas.fill(x, top + 1, z, x, top + 5, z, AIR);
                if (kerb) {
                    canvas.put(x, top, z, STONE);
                    canvas.put(x, top + 1, z, STONE);
                } else if (halves % 2 != 0) {
                    canvas.put(x, top + 1, z, "deepslate_tile_slab[type=bottom]");
                }
            }
        }
        for (int s : new int[] {5, 15, LEDGE_AT, LEDGE_END + 1, SHELF_AT}) {
            for (int side : new int[] {-1, 1}) {
                int x = (LEG + s + side * ((s + LEG) % 2 == 0 ? 6 : 5)) / 2;
                int z = LEG + s - x;
                int foot = Canvas.MIN_Y;
                for (int y = FLOOR + 2; y > SEA; y--) {
                    if (Canvas.full(canvas.state(x, y, z))) {
                        foot = y;
                        break;
                    }
                }
                canvas.fill(x, foot + 1, z, x, foot + 2, z, "polished_deepslate_wall");
                canvas.put(x, foot + 3, z, "soul_lantern[hanging=false]");
            }
        }
    }

    /** The burial ground outside the wall: the Dementors bury those nobody claims. */
    private static void graves(Canvas canvas, Random random) {
        String[] stones = {"mossy_cobblestone_wall", "cobbled_deepslate_wall", "polished_deepslate_wall", "stone_brick_wall",
                "mossy_stone_brick_wall"};
        for (int x = 14; x < LEG + 4; x += 3) {
            for (int z = 14; z < LEG + 4; z += 4) {
                int s = x + z - LEG;
                int k = Math.abs(x - z);
                if (s < 5 || s > LEDGE_END - 3 || k < 9 || k > Island.LEDGE_SIDE - 2 || random.nextInt(5) == 0) {
                    continue;
                }
                if (!canvas.state(x, LEDGE + 1, z).isEmpty() || !canvas.state(x, LEDGE + 1, z + 1).isEmpty()) {
                    continue;
                }
                canvas.put(x, LEDGE + 1, z, stones[random.nextInt(stones.length)]);
                canvas.put(x, LEDGE, z, "cobbled_deepslate");
                for (int d = 1; d <= 2; d++) {
                    canvas.put(x, LEDGE, z + d, "podzol");
                }
                switch (random.nextInt(9)) {
                    case 0 -> canvas.put(x, LEDGE + 1, z + 1, "dead_bush");
                    case 1 -> canvas.put(x, LEDGE + 1, z + 1, "candle[candles=2,lit=false]");
                    case 2 -> {                  // an open grave, waiting
                        canvas.fill(x, LEDGE - 1, z + 1, x, LEDGE, z + 2, AIR);
                        canvas.put(x + 1, LEDGE + 1, z + 1, "coarse_dirt");
                    }
                    default -> { }
                }
            }
        }
    }

    private static void pier(Canvas canvas) {
        int z0 = (LEG + SHELF_AT) / 2 + 2;
        int x0 = (LEG + SHELF_AT) / 2 + 3;
        int length = 22;
        for (int x = x0; x < x0 + length; x++) {
            for (int z = z0; z < z0 + 3; z++) {
                canvas.put(x, SHELF, z, x % 5 == 3 && z == z0 + 1 ? "stripped_dark_oak_wood" : "dark_oak_planks");
                canvas.fill(x, SHELF + 1, z, x, SHELF + 4, z, AIR);
            }
            if ((x - x0) % 5 == 4 || x == x0 + length - 1) {
                for (int z : new int[] {z0 - 1, z0 + 3}) {
                    canvas.fill(x, SEA - 16, z, x, SHELF + 1, z, "stripped_dark_oak_log[axis=y]");
                }
            }
        }
        int end = x0 + length - 1;
        canvas.put(end, SHELF + 2, z0 - 1, "soul_lantern[hanging=false]");
        canvas.put(end, SHELF + 2, z0 + 3, "soul_lantern[hanging=false]");
        canvas.put(end - 1, SHELF + 1, z0, "barrel[facing=up]");
        canvas.put(end - 12, SHELF + 2, z0 - 1, "soul_lantern[hanging=false]");
    }

    /** Wands are weighed and left here: none goes further in. */
    private static void desk(Canvas canvas) {
        // A counter to the right of the gate, facing whoever comes in.
        canvas.fill(31, FLOOR + 1, 17, 31, FLOOR + 1, 20, "wb:knockturn_carved_slate");
        canvas.fill(31, FLOOR + 1, 16, 34, FLOOR + 1, 16, "wb:knockturn_carved_slate");
        canvas.put(31, FLOOR + 2, 18, "wb:gringotts_scales_silver[facing=west]");
        canvas.put(31, FLOOR + 2, 20, "soul_lantern[hanging=false]");
        canvas.put(33, FLOOR + 1, 18, "wb:academy_chair[facing=west]");
        canvas.fill(35, FLOOR + 1, 16, 35, FLOOR + 3, 18, "wb:knockturn_slate_bricks");
        canvas.fill(34, FLOOR + 1, 17, 34, FLOOR + 3, 18, "barrel[facing=west]");
        canvas.put(33, FLOOR + 2, 16, "wb:desk_set");
    }
}
