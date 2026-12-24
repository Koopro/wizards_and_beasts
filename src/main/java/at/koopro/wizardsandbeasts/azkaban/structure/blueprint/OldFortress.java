package at.koopro.wizardsandbeasts.azkaban.structure.blueprint;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas.AIR;
import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas.FLOOR;

/**
 * What stood here first: the fortress of Ekrizdis, who lured sailors to the island, and where the first Dementors were
 * found. Ten chambers in the rock under the shaft, joined by a rolled maze, older and finer than the prison above.
 */
final class OldFortress {

    private static final int GRID = 4;
    private static final int CELL = 9;
    private static final int ORIGIN = 4;
    /** Floor block of the chambers and the block above their heads. */
    static final int BOTTOM = FLOOR - 11;
    private static final int CEILING = 1;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    enum Chamber { STAIR, LABORATORY, OSSUARY, OLD_CELLS, SAILORS_GOODS, FLOODED, PILLARS, COLLAPSED, RITUAL }

    private final Canvas canvas;
    private final Random random;
    private final Chamber[][] chambers = new Chamber[GRID][GRID];
    private final boolean[][][] doors = new boolean[GRID][GRID][4];

    OldFortress(Canvas canvas, Random random) {
        this.canvas = canvas;
        this.random = random;
    }

    /** The rooms of {@code below} that have a chest in {@code canvas}, and where they lie from the foot of the stair. */
    static List<AzkabanBlueprint.ChestRoom> withChests(Canvas canvas, List<String> below) {
        List<AzkabanBlueprint.ChestRoom> found = new ArrayList<>();
        int next = 0;
        for (int gx = 0; gx < GRID; gx++) {
            for (int gz = 0; gz < GRID; gz++) {
                if (exists(gx, gz) && next < below.size()) {
                    String room = below.get(next++);
                    if (hasChest(canvas, ORIGIN + CELL * gx, ORIGIN + CELL * gz)) {
                        found.add(new AzkabanBlueprint.ChestRoom(room, gx - 1, gz - 1));
                    }
                }
            }
        }
        return found;
    }

    private static boolean hasChest(Canvas canvas, int x0, int z0) {
        for (int x = x0 + 1; x < x0 + CELL; x++) {
            for (int z = z0 + 1; z < z0 + CELL; z++) {
                for (int y = BOTTOM + 1; y < CEILING; y++) {
                    if (canvas.lootAt(x, y, z) != null) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean exists(int gx, int gz) {
        return gx >= 0 && gz >= 0 && gx + gz < GRID;
    }

    private String brick() {
        return switch (random.nextInt(9)) {
            case 0, 1 -> "wb:ancient_cracked_runestone_bricks";
            case 2, 3 -> "wb:ancient_mossy_runestone_bricks";
            case 4 -> "wb:ancient_runestone";
            default -> "wb:ancient_runestone_bricks";
        };
    }

    List<String> draw() {
        maze();
        assign();
        List<String> names = new ArrayList<>();
        for (int gx = 0; gx < GRID; gx++) {
            for (int gz = 0; gz < GRID; gz++) {
                if (exists(gx, gz)) {
                    shell(gx, gz);
                }
            }
        }
        for (int gx = 0; gx < GRID; gx++) {
            for (int gz = 0; gz < GRID; gz++) {
                if (exists(gx, gz)) {
                    openDoors(gx, gz);
                    furnish(gx, gz);
                    names.add(chambers[gx][gz].name().toLowerCase(Locale.ROOT));
                }
            }
        }
        return names;
    }

    /** The stair comes down against the wall towards (1, 0), so nothing opens there. */
    private static boolean blocked(int gx, int gz, int side) {
        return gx == 1 && gz == 1 && side == 3 || gx == 1 && gz == 0 && side == 2;
    }

    private void join(int gx, int gz, int side) {
        doors[gx][gz][side] = true;
        doors[gx + SIDES[side][0]][gz + SIDES[side][1]][side ^ 1] = true;
    }

    private void maze() {
        boolean[][] seen = new boolean[GRID][GRID];
        Deque<int[]> path = new ArrayDeque<>();
        path.push(new int[] {1, 1});
        seen[1][1] = true;
        while (!path.isEmpty()) {
            int[] at = path.peek();
            List<Integer> order = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
            Collections.shuffle(order, random);
            boolean moved = false;
            for (int side : order) {
                int nx = at[0] + SIDES[side][0];
                int nz = at[1] + SIDES[side][1];
                if (exists(nx, nz) && !seen[nx][nz] && !blocked(at[0], at[1], side)) {
                    join(at[0], at[1], side);
                    seen[nx][nz] = true;
                    path.push(new int[] {nx, nz});
                    moved = true;
                    break;
                }
            }
            if (!moved) {
                path.pop();
            }
        }
        for (int extra = 0; extra < 2; extra++) {        // a loop or two, so it is a maze and not a corridor
            int gx = random.nextInt(GRID);
            int gz = random.nextInt(GRID);
            int side = random.nextInt(4);
            if (exists(gx, gz) && exists(gx + SIDES[side][0], gz + SIDES[side][1]) && !blocked(gx, gz, side)) {
                join(gx, gz, side);
            }
        }
    }

    /** The ritual chamber is the one furthest from the stair; the rest are dealt out. */
    private void assign() {
        int[][] distance = new int[GRID][GRID];
        for (int[] row : distance) {
            Arrays.fill(row, -1);
        }
        Deque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[] {1, 1});
        distance[1][1] = 0;
        int[] far = {1, 1};
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            if (distance[at[0]][at[1]] > distance[far[0]][far[1]]) {
                far = at;
            }
            for (int side = 0; side < 4; side++) {
                if (doors[at[0]][at[1]][side]) {
                    int nx = at[0] + SIDES[side][0];
                    int nz = at[1] + SIDES[side][1];
                    if (distance[nx][nz] < 0) {
                        distance[nx][nz] = distance[at[0]][at[1]] + 1;
                        queue.add(new int[] {nx, nz});
                    }
                }
            }
        }
        List<Chamber> deck = new ArrayList<>(List.of(Chamber.LABORATORY, Chamber.OSSUARY, Chamber.OLD_CELLS,
                Chamber.SAILORS_GOODS, Chamber.FLOODED, Chamber.PILLARS, Chamber.COLLAPSED));
        Chamber[] again = {Chamber.OLD_CELLS, Chamber.PILLARS, Chamber.COLLAPSED, Chamber.OSSUARY};
        deck.add(again[random.nextInt(again.length)]);
        Collections.shuffle(deck, random);
        chambers[1][1] = Chamber.STAIR;
        chambers[far[0]][far[1]] = Chamber.RITUAL;
        int next = 0;
        for (int gx = 0; gx < GRID; gx++) {
            for (int gz = 0; gz < GRID; gz++) {
                if (exists(gx, gz) && chambers[gx][gz] == null) {
                    chambers[gx][gz] = deck.get(next++);
                }
            }
        }
    }

    private void shell(int gx, int gz) {
        int x0 = ORIGIN + CELL * gx;
        int z0 = ORIGIN + CELL * gz;
        for (int x = x0; x <= x0 + CELL; x++) {
            for (int z = z0; z <= z0 + CELL; z++) {
                boolean wall = x == x0 || z == z0 || x == x0 + CELL || z == z0 + CELL;
                canvas.put(x, BOTTOM, z, random.nextInt(5) == 0 ? "wb:ancient_mossy_runestone_bricks" : "wb:ancient_runestone");
                for (int y = BOTTOM + 1; y < CEILING; y++) {
                    canvas.put(x, y, z, wall ? y == BOTTOM + 3 && (x + z) % 9 == 0 ? "wb:ancient_carved_runestone" : brick() : AIR);
                }
                canvas.put(x, CEILING, z, brick());
            }
        }
        for (int x : new int[] {x0 + 1, x0 + CELL - 1}) {        // ribs in the corners
            for (int z : new int[] {z0 + 1, z0 + CELL - 1}) {
                canvas.fill(x, BOTTOM + 1, z, x, CEILING - 1, z, "wb:ancient_runestone_pillar[axis=y]");
            }
        }
    }

    private void openDoors(int gx, int gz) {
        int x0 = ORIGIN + CELL * gx;
        int z0 = ORIGIN + CELL * gz;
        for (int side = 0; side < 4; side++) {
            if (!doors[gx][gz][side]) {
                continue;
            }
            for (int along = 4; along <= 5; along++) {
                int x = side == 0 ? x0 + CELL : side == 1 ? x0 : x0 + along;
                int z = side == 2 ? z0 + CELL : side == 3 ? z0 : z0 + along;
                canvas.put(x, BOTTOM, z, "wb:ancient_runestone");
                canvas.fill(x, BOTTOM + 1, z, x, BOTTOM + 3, z, AIR);
                canvas.put(x, BOTTOM + 4, z, "wb:ancient_carved_runestone");
            }
        }
    }

    private void furnish(int gx, int gz) {
        int x = ORIGIN + CELL * gx;
        int z = ORIGIN + CELL * gz;
        int y = BOTTOM + 1;
        switch (chambers[gx][gz]) {
            case STAIR -> stair(x, z);
            case LABORATORY -> {
                canvas.put(x + 2, y, z + 1, "wb:potion_workbench[facing=south]");
                canvas.put(x + 3, y, z + 1, "polished_blackstone_slab[type=top]");
                canvas.put(x + 3, y + 1, z + 1, "wb:potion_bottles_dark");
                canvas.put(x + 6, y, z + 1, "brewing_stand");
                canvas.put(x + 7, y, z + 1, "polished_blackstone_slab[type=top]");
                canvas.put(x + 7, y + 1, z + 1, "candle[candles=3,lit=true]");
                canvas.put(x + 7, y, z + 7, "soul_campfire[lit=true]");
                canvas.put(x + 6, y, z + 7, "water_cauldron[level=2]");
                canvas.put(x + 2, y, z + 7, "lectern[facing=north]");
                for (int v = 0; v < 3; v++) {
                    for (int d = 2; d < 4; d++) {
                        canvas.put(x + 1, y + v, z + d, Canvas.shelf("east", x * 31 + z * 17 + v * 7 + d));
                    }
                }
                canvas.chest(x + 1, y, z + 6, "east", "azkaban_old_fortress");
            }
            case OSSUARY -> {
                for (int i : new int[] {2, 3, 6, 7}) {
                    for (int w : new int[] {1, 8}) {
                        for (int v = 0; v < 4; v++) {
                            if (v % 2 == 0) {
                                canvas.put(x + i, y + v, z + w, "bone_block[axis=x]");
                            } else {
                                canvas.put(x + i, y + v, z + w, "skeleton_skull[rotation=" + (w == 1 ? 8 : 0) + "]");
                            }
                        }
                    }
                }
                canvas.put(x + 4, y, z + 4, "soul_campfire[lit=true]");
            }
            case OLD_CELLS -> {
                for (int w : new int[] {3, 6}) {
                    for (int i = 1; i < 9; i++) {
                        if (i == 4 || i == 5) {
                            continue;
                        }
                        canvas.fill(x + i, y, z + w, x + i, y + 2, z + w, "iron_bars");
                    }
                }
                for (int i : new int[] {3, 6}) {
                    for (int w : new int[] {1, 2, 7, 8}) {
                        canvas.fill(x + i, y, z + w, x + i, y + 2, z + w, "iron_bars");
                    }
                }
                canvas.fill(x + 2, y, z + 3, x + 2, y + 1, z + 3, AIR);       // rusted through
                canvas.fill(x + 7, y, z + 6, x + 7, y + 1, z + 6, AIR);
                canvas.put(x + 2, y, z + 2, "skeleton_skull[rotation=6]");
                canvas.put(x + 7, y, z + 7, "bone_block[axis=z]");
                canvas.put(x + 4, y + 4, z + 4, "soul_lantern[hanging=true]");
            }
            case SAILORS_GOODS -> {
                for (int[] at : new int[][] {{2, 1}, {3, 1}, {1, 2}, {8, 3}, {7, 8}, {6, 8}}) {
                    canvas.put(x + at[0], y, z + at[1], "barrel[facing=up]");
                }
                canvas.put(x + 2, y + 1, z + 1, "barrel[facing=south]");
                canvas.put(x + 6, y + 1, z + 8, "lantern[hanging=false]");
                canvas.fill(x + 2, y, z + 6, x + 3, y, z + 7, "spruce_slab[type=bottom]");
                canvas.put(x + 7, y, z + 1, "brown_wool");
                canvas.put(x + 7, y + 1, z + 1, "white_carpet");
                canvas.chest(x + 8, y, z + 6, "west", "azkaban_sailors_goods");
            }
            case FLOODED -> {
                for (int i = 1; i < 9; i++) {
                    for (int w = 1; w < 9; w++) {
                        canvas.put(x + i, BOTTOM - 1, z + w, "wb:ancient_mossy_runestone_bricks");
                        if (Canvas.full(canvas.state(x + i, y, z + w))) {
                            continue;
                        }
                        canvas.put(x + i, BOTTOM, z + w, random.nextInt(12) == 0 ? "wb:ancient_runestone" : "water");
                    }
                }
                canvas.put(x + 3, BOTTOM - 1, z + 6, "sea_lantern");
                canvas.put(x + 3, BOTTOM, z + 6, "water");           // no stepping stone over the only light
            }
            case PILLARS -> {
                for (int i : new int[] {3, 6}) {
                    for (int w : new int[] {3, 6}) {
                        canvas.fill(x + i, y, z + w, x + i, CEILING - 1, z + w, "wb:ancient_runestone_pillar[axis=y]");
                    }
                }
                canvas.put(x + 2, y + 4, z + 2, "cobweb");
                canvas.put(x + 7, y + 4, z + 6, "cobweb");
                canvas.fill(x + 4, y + 3, z + 7, x + 4, y + 4, z + 7, "iron_chain[axis=y]");
                canvas.put(x + 4, y + 2, z + 7, "soul_lantern[hanging=true]");
            }
            case COLLAPSED -> {
                for (int i = 1; i < 9; i++) {
                    for (int w = 1; w < 9; w++) {
                        int out = Math.min(Math.abs(i - 1), Math.abs(i - 8)) + Math.min(Math.abs(w - 1), Math.abs(w - 8));
                        boolean way = i == 4 || i == 5 || w == 4 || w == 5;
                        int pile = way ? 0 : 4 - out - random.nextInt(2);
                        for (int v = 0; v < pile; v++) {
                            canvas.put(x + i, y + v, z + w, Island.rock(random));
                        }
                    }
                }
                canvas.put(x + 5, y, z + 2, "soul_torch");
                canvas.put(x + 4, y, z + 7, "soul_torch");
            }
            case RITUAL -> ritual(x, y, z);
        }
    }

    private void ritual(int x, int y, int z) {
        for (int i = 2; i < 8; i++) {
            for (int w = 2; w < 8; w++) {
                double d = Math.hypot(i - 4.5, w - 4.5);
                if (d > 2 && d < 3.2) {
                    canvas.put(x + i, BOTTOM, z + w, "wb:glowing_runestone");
                }
            }
        }
        canvas.fill(x + 4, y, z + 4, x + 5, y, z + 5, "wb:ancient_carved_runestone");
        canvas.chest(x + 4, y + 1, z + 4, "south", "azkaban_ekrizdis");
        canvas.put(x + 5, y + 1, z + 5, "candle[candles=4,lit=true]");
        canvas.put(x + 5, y + 1, z + 4, "wither_skeleton_skull[rotation=2]");
        for (int[] at : new int[][] {{2, 2}, {7, 2}, {2, 7}, {7, 7}}) {
            canvas.put(x + at[0], y, z + at[1], "soul_campfire[lit=true]");
        }
    }

    /** Down from the shaft floor in three flights around an open well. */
    private void stair(int x0, int z0) {
        int lo = 1;
        int hi = CELL - 2;                       // the ring is two wide: 1..2 and 7..8
        canvas.fill(x0 + 1, BOTTOM + 1, z0 + 1, x0 + 8, FLOOR, z0 + 8, AIR);
        for (int y = CEILING; y < FLOOR; y++) {
            for (int i = 0; i <= CELL; i++) {
                for (int[] at : new int[][] {{i, 0}, {i, CELL}, {0, i}, {CELL, i}}) {
                    canvas.put(x0 + at[0], y, z0 + at[1], brick());
                }
            }
        }
        slab(x0 + hi, z0 + hi, FLOOR, "wb:knockturn_slate_tiles");
        for (int n = 0; n < 4; n++) {
            for (int d = 0; d < 2; d++) {
                step(x0 + 6 - n, FLOOR - n, z0 + hi + d, "east");
                step(x0 + lo + d, FLOOR - 4 - n, z0 + 6 - n, "south");
                if (n < 3) {
                    step(x0 + 3 + n, FLOOR - 8 - n, z0 + lo + d, "west");
                }
            }
        }
        slab(x0 + lo, z0 + hi, FLOOR - 4, "wb:ancient_runestone");
        slab(x0 + lo, z0 + lo, FLOOR - 8, "wb:ancient_runestone");
        for (int i = 0; i <= CELL; i++) {
            for (int[] at : new int[][] {{i, 0}, {i, CELL}, {0, i}, {CELL, i}}) {
                if (at[0] != CELL || at[1] < hi || at[1] == CELL) {
                    canvas.put(x0 + at[0], FLOOR + 1, z0 + at[1], "wb:knockturn_slate_wall");
                }
            }
        }
        canvas.put(x0, FLOOR + 2, z0, "soul_lantern[hanging=false]");
        canvas.put(x0 + CELL, FLOOR + 2, z0 + CELL, "soul_lantern[hanging=false]");
        canvas.put(x0 + 4, BOTTOM + 1, z0 + 4, "soul_campfire[lit=true]");
    }

    private void slab(int x, int z, int y, String state) {
        canvas.fill(x, y, z, x + 1, y, z + 1, state);
        canvas.fill(x, y - 1, z, x + 1, y - 1, z + 1, brick());
    }

    private void step(int x, int y, int z, String facing) {
        canvas.put(x, y, z, "wb:ancient_runestone_bricks_stairs[facing=" + facing + ",half=bottom,shape=straight]");
        canvas.put(x, y - 1, z, brick());
    }
}
