package at.koopro.wizardsandbeasts.client.skill.gui;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds a free spot for each star's name. A name is tried under its star first, then above, then beside it, and is
 * left out rather than written over another name or another named star. Pure geometry.
 *
 * <p>Feed it the names that matter most first: they get the best spots.
 */
public final class NodeLabels {

    /** Text height, and the paper kept clear around it. */
    static final int TEXT_H = 8;
    static final int PAD = 1;
    private static final int GAP = 3;

    /** Where a name goes: the text's top left corner. */
    public record Spot(int x, int y, int w) {}

    private record Box(int x0, int y0, int x1, int y1) {
        boolean clear(Box o) {
            return x1 <= o.x0 || x0 >= o.x1 || y1 <= o.y0 || y0 >= o.y1;
        }
    }

    private final Box bounds;
    private final List<Box> taken = new ArrayList<>();

    public NodeLabels(int x, int y, int w, int h) {
        bounds = new Box(x, y, x + w, y + h);
    }

    /** Keeps names off a star. Call for every star that matters before placing the first name. */
    public void keepClear(int cx, int cy, int radius) {
        taken.add(new Box(cx - radius, cy - radius, cx + radius, cy + radius));
    }

    /** The first free spot for a name {@code textW} wide at a star, or {@code null} when there is none. */
    public @Nullable Spot place(int cx, int cy, int radius, int textW) {
        int mid = cx - textW / 2;
        int below = cy + radius + GAP;
        int above = cy - radius - GAP - TEXT_H;
        int level = cy - TEXT_H / 2;
        int right = cx + radius + GAP + 1;
        int left = cx - radius - GAP - 1 - textW;
        int[][] spots = {{mid, below}, {mid, above}, {right, level}, {left, level},
                {cx + 4, above}, {cx - 4 - textW, above}, {cx + 4, below}, {cx - 4 - textW, below},
                {mid, below + TEXT_H + 2}};
        for (int[] spot : spots) {
            // Slid inboard rather than cut by the chart's edge.
            int x = Math.max(bounds.x0 + 2, Math.min(spot[0], bounds.x1 - 2 - textW));
            Box box = new Box(x - PAD, spot[1] - PAD, x + textW + PAD, spot[1] + TEXT_H + PAD);
            if (box.y0 < bounds.y0 || box.y1 > bounds.y1 || box.x0 < bounds.x0 || box.x1 > bounds.x1) {
                continue;
            }
            if (taken.stream().allMatch(box::clear)) {
                taken.add(box);
                return new Spot(x, spot[1], textW);
            }
        }
        return null;
    }
}
