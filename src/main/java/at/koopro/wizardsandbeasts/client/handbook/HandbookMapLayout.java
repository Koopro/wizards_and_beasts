package at.koopro.wizardsandbeasts.client.handbook;

import at.koopro.wizardsandbeasts.handbook.HandbookEntry;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Where a Part's entries sit on its map, in the map's own pixels. An entry that names a cell goes there; one that does
 * not is placed in reading order into the first free cell, so a datapack entry without a position still shows up.
 */
@NullMarked
final class HandbookMapLayout {

    static final int COLS = 9;
    static final int ROWS = 5;
    static final int CELL = 36;
    static final int NODE = 22;
    static final int LEFT = 14;
    static final int TOP = 22;

    private HandbookMapLayout() {}

    /** Top-left corner of each entry's node, relative to the map's corner. */
    static Map<Identifier, int[]> place(List<HandbookEntry> entries) {
        Map<Identifier, int[]> out = new LinkedHashMap<>();
        Set<Long> taken = new HashSet<>();
        for (HandbookEntry entry : entries) {
            entry.map().ifPresent(cell -> {
                int x = clamp(cell.x(), COLS), y = clamp(cell.y(), ROWS);
                taken.add(key(x, y));
                out.put(entry.id(), corner(x, y));
            });
        }
        int next = 0;
        for (HandbookEntry entry : entries) {
            if (out.containsKey(entry.id())) {
                continue;
            }
            while (next < COLS * ROWS && taken.contains(key(next % COLS, next / COLS))) {
                next++;
            }
            int cell = Math.min(next, COLS * ROWS - 1);
            taken.add(key(cell % COLS, cell / COLS));
            out.put(entry.id(), corner(cell % COLS, cell / COLS));
        }
        return out;
    }

    private static int[] corner(int x, int y) {
        return new int[]{LEFT + x * CELL, TOP + y * CELL};
    }

    private static int clamp(int v, int n) {
        return Math.max(0, Math.min(n - 1, v));
    }

    private static long key(int x, int y) {
        return ((long) x << 32) | (y & 0xFFFFFFFFL);
    }
}
