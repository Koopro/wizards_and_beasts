package at.koopro.wizardsandbeasts.world.landscape;

import java.util.List;

/**
 * Rock islands in one column of blocks. Unlike the cliffs these only ever add rock to the open sea; what they take away
 * is their own holes, the arches and the passage a boat goes through.
 *
 * @param x       block
 * @param z       block
 * @param noiseX  the same place in the unseeded small noise
 * @param noiseZ  the same place in the unseeded small noise
 * @param rocks   every rock that reaches into this column
 * @param arch    the opening under an arch, or {@link Hole#NONE}
 * @param passage the opening of the boat passage, or {@link Hole#NONE}
 */
public record IsleColumn(int x, int z, double noiseX, double noiseZ, List<Slice> rocks, Hole arch, Hole passage) {

    public static final IsleColumn NONE = new IsleColumn(0, 0, 0, 0, List.of(), Hole.NONE, Hole.NONE);

    /** Below this the rock widens into the shallow plinth an island stands on. */
    private static final int PLINTH = CliffColumn.SEA - 5;
    private static final double SOFT = 16;

    /** One rock's part in a column: blocks inside its outline at sea level, height of its top, and its broken side. */
    record Slice(double inside, double top, CliffColumn.Wall wall) {
        double rock(int y) {
            return Math.min(top - y, inside - wall.back(y) + Math.max(0, PLINTH - y) * 0.8);
        }
    }

    /** Open air or water from {@code low} to {@code high}, both included. */
    record Hole(double low, double high) {
        static final Hole NONE = new Hole(1, 0);

        boolean has(int y) {
            return y >= low && y <= high;
        }
    }

    /** What is left of the density at height {@code y}: above 0 is rock. */
    public double shape(int y, double density) {
        if (rocks.isEmpty()) {
            return density;
        }
        if (arch.has(y) || passage.has(y)) {
            return Math.min(density, -0.2);
        }
        double rock = rock(y);
        return rock > 0 ? Math.max(density, LandNoise.clamp(rock / SOFT, 0.01, 0.4)) : density;
    }

    private double rock(int y) {
        double rock = -99;
        for (Slice slice : rocks) {
            rock = Math.max(rock, slice.rock(y));
        }
        return rock;
    }

    /** Whether an arch or the boat passage opens this column. */
    public boolean hollow() {
        return arch != Hole.NONE || passage != Hole.NONE;
    }

    /** Height of the rock's top, or 0 where there is only its foot under water. */
    public double top() {
        double top = 0;
        for (Slice slice : rocks) {
            if (slice.inside > 0) {
                top = Math.max(top, slice.top);
            }
        }
        return top;
    }

    /** Whether an island stands here or right beside this column, so that its flanks belong to it and not to the sea. */
    boolean ashore() {
        for (Slice slice : rocks) {
            if (slice.inside > -8 && slice.top > CliffColumn.SEA + 4) {
                return true;
            }
        }
        return false;
    }

    /** Whether bare rock shows here rather than soil: the sides, the holes and a strip along the edge. */
    boolean bare(int y) {
        if (y <= CliffColumn.SEA + 1 || nearHole(arch, y) || nearHole(passage, y)) {
            return true;
        }
        for (Slice slice : rocks) {
            if (y <= slice.top + 1 && y > slice.top - 5
                    && slice.inside - slice.wall.back(y) > 1.8 + 2 * LandNoise.at(noiseX / 6, noiseZ / 6)) {
                return false;
            }
        }
        return true;
    }

    private static boolean nearHole(Hole hole, int y) {
        return hole != Hole.NONE && y >= hole.low - 4 && y <= hole.high + 2;
    }
}
