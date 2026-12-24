package at.koopro.wizardsandbeasts.ministry.building.blueprint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The drawing board for the Ministry: a dense box of block states written as text ({@code wb:} and no prefix stand for
 * the mod's and the game's own namespace). Plain Java, so the whole building can be drawn and walked in a unit test;
 * {@code MinistryBuilding} turns the palette into real states once.
 *
 * <p>A cell never drawn stays {@link #UNTOUCHED}: outside the walls the pocket is simply void.
 */
public final class Board {

    public static final int WIDTH = 102;
    public static final int HEIGHT = 128;
    public static final int DEPTH = 42;
    public static final short UNTOUCHED = 0;
    static final String AIR = "air";

    private final short[] cells = new short[WIDTH * HEIGHT * DEPTH];
    private final List<String> palette = new ArrayList<>(List.of(""));
    private final Map<String, Short> index = new HashMap<>();

    private static int cell(int x, int y, int z) {
        return (x * DEPTH + z) * HEIGHT + y;
    }

    public static boolean inside(int x, int y, int z) {
        return x >= 0 && x < WIDTH && y >= 0 && y < HEIGHT && z >= 0 && z < DEPTH;
    }

    void put(int x, int y, int z, String state) {
        if (!inside(x, y, z)) {
            throw new IllegalArgumentException("outside the board: " + x + " " + y + " " + z + " " + state);
        }
        cells[cell(x, y, z)] = index.computeIfAbsent(state, s -> {
            palette.add(s.startsWith("wb:") ? "wizards_and_beasts:" + s.substring(3) : "minecraft:" + s);
            return (short) (palette.size() - 1);
        });
    }

    /** Leaves alone whatever stands there already. */
    void putIfAir(int x, int y, int z, String state) {
        if (state(x, y, z).equals("minecraft:air")) {
            put(x, y, z, state);
        }
    }

    void fill(int x0, int y0, int z0, int x1, int y1, int z1, String state) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
            for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                    put(x, y, z, state);
                }
            }
        }
    }

    /** Only where nothing was drawn yet: the shell round a room must not wall up the room beside it. */
    void shell(int x0, int y0, int z0, int x1, int y1, int z1, String state) {
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    if (at(x, y, z) == UNTOUCHED) {
                        put(x, y, z, state);
                    }
                }
            }
        }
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

    /** Nothing in the way: air, or the invisible fill light. */
    public boolean air(int x, int y, int z) {
        String state = state(x, y, z);
        return state.equals("minecraft:air") || state.startsWith("minecraft:light[");
    }
}
