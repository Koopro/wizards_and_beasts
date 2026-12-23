package at.koopro.wizardsandbeasts.azkaban.structure.blueprint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The drawing board for Azkaban: a dense box of block states, written as text ({@code minecraft:iron_bars[north=true]}).
 *
 * <p>Plain Java on purpose. Nothing here touches Minecraft, so the whole fortress can be drawn, walked and checked in a
 * unit test; {@code AzkabanPiece} turns the palette into real states once and copies chunk by chunk.
 *
 * <p>Local coordinates: the tower's right angle stands at x = z = 0, its floor block is y = {@link #FLOOR}, and the
 * sea's surface is y = {@link #SEA}. A cell that was never drawn is {@link #UNTOUCHED} and leaves the world as it is.
 */
public final class Canvas {

    public static final int MIN = -46;
    public static final int MAX = 106;
    public static final int MIN_Y = -42;
    public static final int MAX_Y = 116;
    /** Surface block of the sea. */
    public static final int SEA = -9;
    /** Floor block of the shaft. */
    public static final int FLOOR = 6;

    public static final short UNTOUCHED = 0;
    static final String AIR = "minecraft:air";

    private static final int WIDTH = MAX - MIN + 1;
    private static final int HEIGHT = MAX_Y - MIN_Y + 1;

    private final short[] cells = new short[WIDTH * WIDTH * HEIGHT];
    private final List<String> palette = new ArrayList<>(List.of(""));
    private final Map<String, Short> index = new HashMap<>();
    private final Map<Long, String> loot = new TreeMap<>();

    static boolean inside(int x, int y, int z) {
        return x >= MIN && x <= MAX && z >= MIN && z <= MAX && y >= MIN_Y && y <= MAX_Y;
    }

    private static int cell(int x, int y, int z) {
        return ((x - MIN) * WIDTH + (z - MIN)) * HEIGHT + (y - MIN_Y);
    }

    /** Draws a state; {@code wb:} and no prefix stand for the mod's and the game's own namespace. */
    void put(int x, int y, int z, String state) {
        if (!inside(x, y, z)) {
            throw new IllegalArgumentException("outside the board: " + x + " " + y + " " + z + " " + state);
        }
        cells[cell(x, y, z)] = index.computeIfAbsent(state, s -> {
            String full = s.startsWith("wb:") ? "wizards_and_beasts:" + s.substring(3) : s.contains(":") ? s : "minecraft:" + s;
            int known = palette.indexOf(full);
            if (known > 0) {
                return (short) known;
            }
            palette.add(full);
            return (short) (palette.size() - 1);
        });
    }

    void fill(int x0, int y0, int z0, int x1, int y1, int z1, String state) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                    put(x, y, z, state);
                }
            }
        }
    }

    /** A shelf with some of its books gone; the same {@code seed} always leaves the same gaps. */
    static String shelf(String facing, int seed) {
        java.util.Random gaps = new java.util.Random(seed * 0x9E3779B9L);
        gaps.nextInt();
        StringBuilder state = new StringBuilder("chiseled_bookshelf[facing=").append(facing);
        for (int slot = 0; slot < 6; slot++) {
            state.append(",slot_").append(slot).append("_occupied=").append(gaps.nextInt(10) < 6);
        }
        return state.append(']').toString();
    }

    void chest(int x, int y, int z, String facing, String table) {
        put(x, y, z, "chest[facing=" + facing + "]");
        loot.put(pack(x, y, z), "wizards_and_beasts:chests/" + table);
    }

    public short at(int x, int y, int z) {
        return inside(x, y, z) ? cells[cell(x, y, z)] : UNTOUCHED;
    }

    /** The full state text at a spot, or an empty string where nothing was drawn. */
    public String state(int x, int y, int z) {
        return palette.get(at(x, y, z));
    }

    /** States by the number {@link #at} returns; entry 0 is the untouched cell. */
    public List<String> palette() {
        return palette;
    }

    /** Whether a box of drawn air stands at a spot: {@code reach} to each side and {@code height} up. */
    public boolean clear(int x, int y, int z, int reach, int height) {
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                for (int dy = 0; dy < height; dy++) {
                    if (!state(x + dx, y + dy, z + dz).equals(AIR)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /** Loot table of the chest at a spot, or null. */
    public String lootAt(int x, int y, int z) {
        return loot.get(pack(x, y, z));
    }

    public int chests() {
        return loot.size();
    }

    private static long pack(int x, int y, int z) {
        return ((long) (x - MIN) << 40) | ((long) (z - MIN) << 20) | (y - MIN_Y);
    }

    static String name(String state) {
        int bracket = state.indexOf('[');
        return bracket < 0 ? state : state.substring(0, bracket);
    }

    /** Whether a state fills its block, so that bars and walls join it and feet can stand on it. */
    public static boolean full(String state) {
        String name = name(state);
        if (name.isEmpty() || name.equals(AIR) || name.endsWith("water")) {
            return false;
        }
        for (String part : new String[] {"stairs", "slab", "wall", "bars", "door", "lantern", "candle", "torch", "campfire",
                "carpet", "chain", "cobweb", "skull", "cauldron", "chest", "fence", "desk", "chair", "statue", "table",
                "stand", "bush", "lectern", "pressure_plate", "roots", "vine", "gravestone", "cage", "potion", "rod"}) {
            if (name.contains(part)) {
                return name.contains("chiseled_bookshelf");
            }
        }
        return true;
    }

    /** Joins bars, walls and fences to their neighbours: a structure piece gets no neighbour updates for these. */
    void connect() {
        int[][] sides = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        String[] names = {"north", "south", "west", "east"};
        for (int x = MIN + 1; x < MAX; x++) {
            for (int z = MIN + 1; z < MAX; z++) {
                for (int y = MIN_Y; y < MAX_Y; y++) {
                    short at = cells[cell(x, y, z)];
                    if (at == UNTOUCHED) {
                        continue;
                    }
                    String name = name(palette.get(at));
                    boolean bars = name.endsWith("iron_bars");
                    boolean fence = name.endsWith("_fence");
                    boolean wall = name.endsWith("_wall");
                    if (!bars && !fence && !wall) {
                        continue;
                    }
                    boolean[] joined = new boolean[4];
                    int count = 0;
                    for (int i = 0; i < 4; i++) {
                        String other = state(x + sides[i][0], y, z + sides[i][1]);
                        String kind = name(other);
                        joined[i] = full(other) || (fence ? kind.endsWith("_fence")
                                : kind.endsWith("_wall") && !kind.endsWith("torch") || kind.endsWith("iron_bars"));
                        count += joined[i] ? 1 : 0;
                    }
                    StringBuilder text = new StringBuilder(name).append('[');
                    for (int i = 0; i < 4; i++) {
                        text.append(i > 0 ? "," : "").append(names[i]).append('=')
                                .append(wall ? joined[i] ? "low" : "none" : String.valueOf(joined[i]));
                    }
                    if (wall) {
                        boolean straight = count == 2 && (joined[0] && joined[1] || joined[2] && joined[3]);
                        boolean loaded = !state(x, y + 1, z).isEmpty() && !state(x, y + 1, z).equals(AIR);
                        text.append(",up=").append(!straight || loaded);
                    }
                    put(x, y, z, text.append(']').toString());
                }
            }
        }
    }
}
