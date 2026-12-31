package at.koopro.wizardsandbeasts.azkaban.structure.blueprint;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas.AIR;
import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas.FLOOR;

/**
 * The tower: a right-angled wedge, hollow and open to the sky, as in the fifth film. Along the two short walls run
 * eleven galleries with three room slots each; what stands in a slot is rolled. The long wall is bare but for the gate
 * and the slit above it.
 */
final class Tower {

    /** Length of the two short walls; the long wall is the diagonal x + z = LEG. */
    static final int LEG = 59;
    static final int LEVELS = 11;
    static final int LEVEL_HEIGHT = 8;
    private static final int SLOTS = 3;
    private static final int TOP = FLOOR + LEVELS * LEVEL_HEIGHT + 9;

    private static final String[] MASONRY = {"deepslate_bricks", "deepslate_bricks", "deepslate_bricks", "deepslate_bricks",
            "deepslate_bricks", "deepslate_bricks", "cracked_deepslate_bricks", "wb:knockturn_slate_bricks",
            "wb:knockturn_slate_bricks", "polished_deepslate"};
    private static final String TILES = "wb:knockturn_slate_tiles";
    private static final String FLAGS = "wb:hogwarts_flagstone";
    private static final String DARK = "wb:hogwarts_dark_stone";
    private static final String PILLAR = "wb:knockturn_slate_pillar[axis=y]";
    private static final String RAIL = "polished_deepslate_wall";

    enum Kind {
        CELLS(6), BROKEN_CELL(2), GUARDROOM(1.2), INTERROGATION(1), HIGH_SECURITY(1.2), MORTUARY(0.8),
        STAIRS(0), STAIRHEAD(0);

        private final double weight;

        Kind(double weight) {
            this.weight = weight;
        }

        /** The worst are kept high up, where the Dementors gather. */
        double weight(int level) {
            return this != HIGH_SECURITY ? weight : level >= 6 ? weight * 2.5 : level > 3 ? weight : weight * 0.2;
        }
    }

    private final Canvas canvas;
    private final Random random;
    private final List<AzkabanBlueprint.Cell> lockable = new ArrayList<>();

    Tower(Canvas canvas, Random random) {
        this.canvas = canvas;
        this.random = random;
    }

    /** The cells with walls and a door, lowest level first; known once the tower is drawn. */
    List<AzkabanBlueprint.Cell> lockable() {
        return List.copyOf(lockable);
    }

    private String stone() {
        return MASONRY[random.nextInt(MASONRY.length)];
    }

    List<List<String>> draw() {
        shell();
        floors();
        List<Kind[]> plan = roll();
        for (int level = 0; level < LEVELS; level++) {
            for (int slot = 0; slot < 2 * SLOTS; slot++) {
                room(new Slot(slot, level), plan.get(level)[slot]);
            }
        }
        for (int level = 0; level < LEVELS; level++) {
            for (int slot = 0; slot < 2 * SLOTS; slot++) {
                if (plan.get(level)[slot] == Kind.STAIRS) {
                    openStairwell(new Slot(slot, level));
                }
            }
        }
        corner();
        bridges();
        chains();
        List<List<String>> names = new ArrayList<>();
        for (Kind[] row : plan) {
            List<String> line = new ArrayList<>();
            for (Kind kind : row) {
                line.add(kind.name().toLowerCase(java.util.Locale.ROOT));
            }
            names.add(line);
        }
        return names;
    }

    // ── walls ────────────────────────────────────────────────────────────────

    private void shell() {
        int[] crown = new int[90];
        int[] steps = {-6, -3, -1, 0, 0, 2, 5};
        for (int i = 0; i < crown.length; i++) {
            crown[i] = steps[random.nextInt(steps.length)];
        }
        for (int k = -54; k <= 54; k += 9) {     // fins of uneven height on the long wall
            if (Math.abs(k) < 9) {
                continue;
            }
            int height = TOP - 4 - random.nextInt(43);
            int depth = 1 + random.nextInt(3);
            for (int y = 0; y < height; y++) {
                int reach = y < height - 8 * depth ? depth : Math.max(0, (height - y) / 8);
                for (int o = 0; o <= 2 * reach; o++) {
                    int x = Math.floorDiv(LEG + 1 + o + k, 2);
                    int z = LEG + 1 + o - x;
                    if (x > -1 && z > -1) {
                        canvas.put(x, y, z, y > FLOOR + 4 ? stone() : DARK);
                        canvas.put(x + 1, y, z, stone());
                    }
                }
            }
        }
        for (int x = -1; x <= LEG + 1; x++) {
            for (int z = -1; z <= LEG + 1; z++) {
                int q = x + z;
                int k = x - z;
                boolean base = x >= 0 && z >= 0 && q <= LEG;
                boolean rib = z == -1 && (x % 9 == 4 || x % 9 == 5) || x == -1 && (z % 9 == 4 || z % 9 == 5)
                        || q == LEG + 1 && Math.floorMod(k, 14) <= 2 && Math.abs(k) > 6;
                if (!base && !(rib && q <= LEG + 1)) {
                    continue;
                }
                boolean longWall = q > LEG - 5;
                boolean wall = x < 3 || z < 3 || longWall;
                int cut = TOP - q / 10 + crown[longWall ? (k + 90) / 6 : q / 6 + 40] + random.nextInt(2);
                for (int y = 0; y < cut; y++) {
                    if (y >= FLOOR && !wall && base) {
                        continue;
                    }
                    if (longWall && Math.abs(k) <= 2 && y > FLOOR + 10 && y < TOP - 14) {
                        continue;                // the slit in the long wall
                    }
                    boolean streak = Math.floorMod(x * 7 + z * 13, 11) == 0 && y > TOP - 40;
                    canvas.put(x, y, z, y < FLOOR + 5 ? DARK : streak ? "blackstone" : stone());
                }
            }
        }
    }

    private void floors() {
        for (int x = 3; x < LEG - 4; x++) {
            for (int z = 3; z < LEG - 4; z++) {
                if (x + z > LEG - 5) {
                    continue;
                }
                int m = Math.min(x, z);
                canvas.fill(x, FLOOR + 1, z, x, FLOOR + LEVELS * LEVEL_HEIGHT, z, AIR);
                if (m <= 10 && Math.max(x, z) >= 14 + 9 * SLOTS) {      // past the last room: rock, not a shaft of its own
                    for (int y = FLOOR; y < FLOOR + LEVELS * LEVEL_HEIGHT; y++) {
                        canvas.put(x, y, z, stone());
                    }
                }
                canvas.put(x, FLOOR, z, m <= 10 ? FLAGS : m <= 13 || random.nextInt(14) != 0 ? TILES : "cracked_deepslate_tiles");
                for (int level = 1; level <= LEVELS; level++) {
                    int y = FLOOR + level * LEVEL_HEIGHT;
                    if (level == LEVELS) {
                        if (m <= 10) {
                            canvas.put(x, y, z, stone());
                        }
                        continue;
                    }
                    if (m >= 11 && m <= 13) {
                        canvas.put(x, y, z, TILES);
                    } else if (m <= 13 && x < 14 && z < 14) {
                        canvas.put(x, y, z, FLAGS);
                    }
                    if (m == 13) {
                        canvas.put(x, y + 1, z, RAIL);
                    }
                }
            }
        }
    }

    private void corner() {
        for (int level = 0; level < LEVELS; level++) {
            int y = FLOOR + level * LEVEL_HEIGHT;
            for (int[] at : new int[][] {{4, 4}, {9, 4}, {4, 9}}) {
                canvas.fill(at[0], y + 1, at[1], at[0], y + 7, at[1], PILLAR);
            }
            canvas.put(6, y + 1, 6, "soul_campfire[lit=true]");
            for (int slot = 0; slot < 2 * SLOTS; slot++) {
                Slot at = new Slot(slot, level);
                // An open stairwell has no front wall to carry a torch.
                if ((slot % SLOTS + level) % 2 == 0 && Canvas.full(at.state(0, 4, 7))) {
                    at.put(0, 4, 8, "soul_wall_torch[facing=front]");
                }
            }
        }
    }

    /** Crooked bridges from one gallery across the angle to the other. */
    private void bridges() {
        for (int level = 1; level < LEVELS; level++) {
            if (random.nextDouble() >= 0.55) {
                continue;
            }
            int y = FLOOR + level * LEVEL_HEIGHT;
            int c = 17 + random.nextInt(8);
            boolean holed = false;
            for (int x = 14; x <= c; x++) {
                int z = c + 14 - x;
                boolean gap = false;
                for (int d = 0; d < 3; d++) {
                    // Only the middle tile falls out, and never in two rows running, so that no tile is left hanging alone.
                    boolean fallen = random.nextDouble() <= 0.1 && d == 1 && !holed;
                    gap |= fallen;
                    if (!fallen) {
                        canvas.put(x + d, y, z, TILES);
                    }
                }
                holed = gap;
                if (x % 3 == 0) {
                    canvas.put(x, y, z, TILES);
                    canvas.put(x + 2, y, z, TILES);
                    canvas.put(x, y + 1, z, "wb:knockturn_slate_wall");
                    canvas.put(x + 2, y + 1, z, "wb:knockturn_slate_wall");
                }
            }
            for (int d = -1; d < 3; d++) {
                canvas.put(13, y + 1, c + d, AIR);
                canvas.put(c + d, y + 1, 13, AIR);
            }
        }
    }

    private void chains() {
        int top = FLOOR + LEVELS * LEVEL_HEIGHT;
        for (int n = 0; n < 26; n++) {
            int x = 16 + random.nextInt(17);
            int z = 16 + random.nextInt(17);
            int length = 10 + random.nextInt(37);
            boolean light = random.nextBoolean();
            if (x + z >= LEG - 10) {
                continue;
            }
            // Hung from a beam across the open top, not from nothing.
            for (int bx = x; bx + z <= LEG - 4; bx++) {
                canvas.put(bx, top + 2, z, "deepslate_tile_slab[type=top]");
            }
            for (int bx = x; bx >= 11; bx--) {
                canvas.put(bx, top + 2, z, "deepslate_tile_slab[type=top]");
            }
            canvas.put(x, top + 2, z, "polished_deepslate");
            for (int y = top + 1; y > top - length; y--) {
                if (!canvas.state(x, y, z).equals("minecraft:air") && !canvas.state(x, y, z).isEmpty()) {
                    light = false;
                    break;
                }
                canvas.put(x, y, z, "iron_chain[axis=y]");
                if (y == top - length + 1 && light && canvas.state(x, y - 1, z).equals(AIR)) {
                    canvas.put(x, y - 1, z, "soul_lantern[hanging=true]");
                }
            }
        }
    }

    // ── rooms ────────────────────────────────────────────────────────────────

    /** One flight per level, never above the last one, and at most two of a special room so cells stay the rule. */
    private List<Kind[]> roll() {
        List<Kind[]> plan = new ArrayList<>();
        int below = -1;
        for (int level = 0; level < LEVELS; level++) {
            Kind[] row;
            int flight;
            do {
                row = new Kind[2 * SLOTS];
                for (int slot = 0; slot < row.length; slot++) {
                    row[slot] = pick(level);
                }
                flight = -1;
                if (level < LEVELS - 1) {
                    do {
                        flight = random.nextInt(row.length);
                    } while (below >= 0 && Math.abs(flight - below) <= 1);
                    row[flight] = Kind.STAIRS;
                }
                if (below >= 0) {
                    row[below] = Kind.STAIRHEAD;
                }
            } while (!mixed(row));
            plan.add(row);
            below = flight;
        }
        return plan;
    }

    private static boolean mixed(Kind[] row) {
        int[] count = new int[Kind.values().length];
        for (Kind kind : row) {
            count[kind.ordinal()]++;
        }
        for (Kind kind : Kind.values()) {
            if (kind != Kind.CELLS && count[kind.ordinal()] > 2) {
                return false;
            }
        }
        return count[Kind.CELLS.ordinal()] >= 1;
    }

    private Kind pick(int level) {
        double sum = 0;
        for (Kind kind : Kind.values()) {
            sum += kind.weight(level);
        }
        double roll = random.nextDouble() * sum;
        for (Kind kind : Kind.values()) {
            roll -= kind.weight(level);
            if (roll < 0) {
                return kind;
            }
        }
        return Kind.CELLS;
    }

    private void room(Slot s, Kind kind) {
        switch (kind) {
            case CELLS -> cells(s, false);
            case BROKEN_CELL -> cells(s, true);
            case GUARDROOM -> guardroom(s);
            case INTERROGATION -> interrogation(s);
            case HIGH_SECURITY -> highSecurity(s);
            case MORTUARY -> mortuary(s);
            case STAIRS -> stairs(s);
            case STAIRHEAD -> stairhead(s);
        }
    }

    private void box(Slot s, boolean front) {
        for (int u = 0; u < 9; u++) {
            for (int w = 0; w < 8; w++) {
                for (int v = 0; v < 8; v++) {
                    boolean solid = v == 0 || v == 7 || u == 0 || u == 8 || w == 7 && front || w == 0;
                    s.put(u, v, w, !solid ? AIR : v == 0 ? FLAGS : stone());
                }
            }
        }
    }

    private void window(Slot s, int u) {
        for (int w = -3; w <= 0; w++) {
            s.put(u, 4, w, AIR);
            s.put(u, 5, w, AIR);
        }
        s.put(u, 4, 0, "iron_bars");
        s.put(u, 5, 0, "iron_bars");
    }

    private void cells(Slot s, boolean broken) {
        box(s, true);
        for (int cell = 0; cell < 2; cell++) {
            int x = 1 + cell * 4;
            for (int w = 1; w < 7; w++) {
                for (int v = 1; v < 7; v++) {
                    s.put(4, v, w, stone());
                }
            }
            for (int u = x; u < x + 3; u++) {
                for (int v = 1; v < 5; v++) {
                    s.put(u, v, 7, "iron_bars");
                }
            }
            boolean open = random.nextInt(4) == 0;
            s.put(x + 1, 1, 7, "wb:knockturn_iron_door[half=lower,facing=back,hinge=left,open=" + open + "]");
            s.put(x + 1, 2, 7, "wb:knockturn_iron_door[half=upper,facing=back,hinge=left,open=" + open + "]");
            if (!broken) {
                lockable.add(new AzkabanBlueprint.Cell(s.level, s.at(x + 1, 1, 2), s.at(x + 1, 1, 7), s.at(x + 1, 1, 9),
                        s.mirrored));
            }
            window(s, x + 1);
            s.put(x, 1, 1, "dark_oak_slab[type=bottom]");
            s.put(x, 1, 2, "dark_oak_slab[type=bottom]");
            s.put(x + 2, 1, 1, "cauldron");
            if (random.nextBoolean()) {
                s.put(x + random.nextInt(3), 1, 3 + random.nextInt(3), "skeleton_skull[rotation=" + random.nextInt(16) + "]");
            }
            if (random.nextBoolean()) {
                s.put(x, 5, 1, "cobweb");
            }
            for (int v = 5; v < 7; v++) {
                s.put(x + 2, v, 1, "iron_chain[axis=y]");
            }
            s.put(x + 2, 4, 1, "soul_lantern[hanging=true]");      // dim, but a prisoner has work to see
        }
        if (broken) {
            for (int u = 0; u < 9; u++) {
                for (int v = 0; v < 8; v++) {
                    for (int w = -4; w < 3; w++) {
                        if (Math.hypot(u - 5, (v - 3.5) * 1.1) + random.nextDouble() * 1.2 < 3.6) {
                            s.clear(u, v, w);
                        }
                    }
                }
            }
            for (int n = 0; n < 9; n++) {
                int u = 1 + random.nextInt(7);
                int w = 2 + random.nextInt(5);
                if (Canvas.full(s.state(u, 0, w)) && s.state(u, 1, w).equals(AIR)) {
                    s.put(u, 1, w, Island.rock(random));
                }
            }
            for (int u : new int[] {3, 7}) {     // a chain whose ceiling fell goes with it
                for (int v = 6; v > 3; v--) {
                    String above = s.state(u, v + 1, 1);
                    if (s.state(u, v, 1).contains("chain") && !Canvas.full(above) && !above.contains("chain")) {
                        s.put(u, v, 1, AIR);
                    }
                }
            }
        }
    }

    private void guardroom(Slot s) {
        box(s, false);
        for (int u : new int[] {0, 8}) {
            for (int w = 6; w < 8; w++) {
                for (int v = 1; v < 7; v++) {
                    s.put(u, v, w, PILLAR);
                }
            }
        }
        s.put(4, 1, 3, "wb:academy_desk[facing=front]");
        s.put(4, 1, 2, "wb:academy_chair[facing=front]");
        for (int u : new int[] {1, 2, 6, 7}) {
            for (int v = 1; v < 4; v++) {
                s.put(u, v, 1, v < 3 ? Canvas.shelf("front", s.level * 97 + s.at(u, v, 1)[0] * 31 + v * 7 + s.at(u, v, 1)[2])
                        : "barrel[facing=front]");
            }
        }
        s.put(4, 6, 4, "soul_lantern[hanging=true]");
        s.chest(7, 1, 5, "l", "azkaban_guardroom");
    }

    private void interrogation(Slot s) {
        box(s, true);
        for (int u = 3; u < 6; u++) {
            for (int v = 1; v < 4; v++) {
                s.put(u, v, 7, AIR);
            }
        }
        for (int u = 2; u < 7; u++) {
            for (int w = 2; w < 6; w++) {
                if (u == 2 || u == 6 || w == 2 || w == 5) {
                    for (int v = 1; v < 5; v++) {
                        s.put(u, v, w, "iron_bars");
                    }
                }
                s.put(u, 5, w, "polished_deepslate");
            }
        }
        s.put(4, 1, 5, AIR);                     // the cage stands open: this one's prisoner is long gone
        s.put(4, 2, 5, AIR);
        s.put(4, 1, 3, "wb:academy_chair[facing=front]");
        window(s, 4);
        s.put(1, 1, 6, "soul_campfire[lit=true]");
        s.put(7, 1, 6, "soul_campfire[lit=true]");
    }

    private void highSecurity(Slot s) {
        box(s, true);
        for (int u = 1; u < 8; u++) {
            for (int w = 1; w < 7; w++) {
                for (int v = 1; v < 7; v++) {
                    if (u == 1 || u == 7 || w == 1 || w == 6 || v == 6) {
                        s.put(u, v, w, "wb:gringotts_iron_vault_stone");
                    }
                }
            }
        }
        for (int v = 1; v < 3; v++) {
            s.put(4, v, 6, AIR);
        }
        s.put(4, 1, 7, "wb:knockturn_iron_door[half=lower,facing=back,hinge=left]");
        s.put(4, 2, 7, "wb:knockturn_iron_door[half=upper,facing=back,hinge=left]");
        s.put(3, 3, 7, "wb:glowing_runestone");
        s.put(5, 3, 7, "wb:glowing_runestone");
        for (int u : new int[] {3, 5}) {
            for (int v = 3; v < 6; v++) {
                s.put(u, v, 3, "iron_chain[axis=y]");
            }
        }
        s.put(4, 1, 3, "dark_oak_slab[type=bottom]");
        s.put(4, 5, 5, "soul_lantern[hanging=true]");              // the one light, out of a prisoner's reach
        if (random.nextInt(3) == 0) {
            s.chest(2, 1, 2, "front", "azkaban_high_security");
        }
    }

    private void mortuary(Slot s) {
        box(s, false);
        for (int u = 1; u < 8; u += 2) {
            s.put(u, 1, 2, "polished_blackstone_slab[type=bottom]");
            s.put(u, 1, 3, "polished_blackstone_slab[type=bottom]");
            s.put(u, 1, 4, "candle[candles=" + (1 + random.nextInt(4)) + ",lit=" + random.nextBoolean() + "]");
        }
        for (int u : new int[] {0, 8}) {
            for (int v = 1; v < 7; v++) {
                s.put(u, v, 7, PILLAR);
            }
        }
        s.put(4, 1, 1, "wb:gargoyle_statue[facing=front]");
    }

    private void stairs(Slot s) {
        box(s, false);
        for (int w = 1; w < 8; w++) {
            for (int v = 1; v < 7; v++) {
                s.put(0, v, w, AIR);
            }
        }
        for (int u = 1; u < 9; u++) {
            for (int w = 3; w < 6; w++) {
                for (int v = 1; v < u; v++) {
                    s.put(u, v, w, stone());
                }
                s.put(u, u, w, "deepslate_brick_stairs[facing=r,half=bottom,shape=straight]");
            }
        }
        s.put(1, 4, 1, stone());
        s.put(1, 5, 1, "soul_lantern[hanging=false]");
    }

    private void stairhead(Slot s) {
        box(s, false);
        for (int u = 1; u < 9; u++) {
            s.put(u, 1, 2, RAIL);
        }
        for (int u = 3; u < 7; u++) {
            s.put(u, 1, 6, RAIL);
        }
        s.put(4, 6, 2, "soul_lantern[hanging=true]");
    }

    /** The flight breaks through the floor above and lets its climber out onto the gallery. */
    private void openStairwell(Slot s) {
        for (int u = 1; u < 9; u++) {
            for (int w = 3; w < 6; w++) {
                for (int v = u + 1; v < u + 5; v++) {
                    s.put(u, v, w, AIR);
                }
            }
        }
        for (int w = 6; w < 8; w++) {
            for (int u = 7; u < 9; u++) {
                for (int v = 9; v < 13; v++) {
                    s.put(u, v, w, AIR);
                }
            }
        }
        for (int w = 1; w < 8; w++) {
            s.put(8, 8, w, w < 3 || w > 5 ? FLAGS : "deepslate_brick_stairs[facing=r,half=bottom,shape=straight]");
        }
    }

    /**
     * A room slot seen from inside: u runs along the wall, v up from the floor block, w from the outer wall (0) to the
     * gallery (8). Slots 0 to 2 lie on the wall along x, 3 to 5 on the one along z, mirrored. Facings are written as
     * front, back, l and r and turned here.
     */
    private final class Slot {
        private final boolean mirrored;
        private final int offset;
        private final int floor;
        private final int level;

        Slot(int slot, int level) {
            this.mirrored = slot >= SLOTS;
            this.offset = 14 + 9 * (slot % SLOTS);
            this.floor = FLOOR + level * LEVEL_HEIGHT;
            this.level = level;
        }

        int[] at(int u, int v, int w) {
            return new int[] {mirrored ? 3 + w : offset + u, floor + v, mirrored ? offset + u : 3 + w};
        }

        private String facing(String side) {
            return switch (side) {
                case "front" -> mirrored ? "east" : "south";
                case "back" -> mirrored ? "west" : "north";
                case "l" -> mirrored ? "north" : "west";
                case "r" -> mirrored ? "south" : "east";
                default -> side;
            };
        }

        void put(int u, int v, int w, String state) {
            int at = state.indexOf("facing=");
            if (at >= 0) {
                int from = at + 7;
                int to = from;
                while (to < state.length() && Character.isLetter(state.charAt(to))) {
                    to++;
                }
                state = state.substring(0, from) + facing(state.substring(from, to)) + state.substring(to);
            }
            canvas.put(mirrored ? 3 + w : offset + u, floor + v, mirrored ? offset + u : 3 + w, state);
        }

        String state(int u, int v, int w) {
            return canvas.state(mirrored ? 3 + w : offset + u, floor + v, mirrored ? offset + u : 3 + w);
        }

        void clear(int u, int v, int w) {
            if (!state(u, v, w).isEmpty()) {
                put(u, v, w, AIR);
            }
        }

        void chest(int u, int v, int w, String side, String table) {
            canvas.chest(mirrored ? 3 + w : offset + u, floor + v, mirrored ? offset + u : 3 + w, facing(side), table);
        }
    }
}
