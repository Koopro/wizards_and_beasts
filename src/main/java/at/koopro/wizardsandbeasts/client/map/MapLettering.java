package at.koopro.wizardsandbeasts.client.map;

import java.util.ArrayList;
import java.util.List;

/**
 * Keeps names from being written over each other: each asks for the places it would like in turn and gets the first
 * that is still free.
 */
final class MapLettering {

    private record Box(int x0, int y0, int x1, int y1) {
        private boolean meets(Box other) {
            return x0 < other.x1 && other.x0 < x1 && y0 < other.y1 && other.y0 < y1;
        }
    }

    private final Box page;
    private final List<Box> taken = new ArrayList<>();

    MapLettering(int x, int y, int w, int h) {
        page = new Box(x, y, x + w, y + h);
    }

    /** Takes the box if nothing is written there and it lies on the page. */
    boolean take(int x, int y, int w, int h) {
        Box box = new Box(x, y, x + w, y + h);
        if (x < page.x0 || y < page.y0 || x + w > page.x1 || y + h > page.y1) {
            return false;
        }
        for (Box other : taken) {
            if (box.meets(other)) {
                return false;
            }
        }
        taken.add(box);
        return true;
    }

    /** Whether something is written, or a dot lies, within this many pixels of the point. */
    boolean near(int x, int y, int reach) {
        for (Box box : taken) {
            if (x >= box.x0 - reach && x < box.x1 + reach && y >= box.y0 - reach && y < box.y1 + reach) {
                return true;
            }
        }
        return false;
    }

    /** Marks a box as used without asking, for a dot or a name that is written wherever it falls. */
    void keep(int x, int y, int w, int h) {
        taken.add(new Box(x, y, x + w, y + h));
    }
}
