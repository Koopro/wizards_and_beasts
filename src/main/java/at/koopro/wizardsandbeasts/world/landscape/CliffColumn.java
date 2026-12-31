package at.koopro.wizardsandbeasts.world.landscape;

import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.at;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.clamp;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.lerp;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.random;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.smooth;

import org.jspecify.annotations.Nullable;

/**
 * The cliff coast in one column of blocks: heath on top, a broken wall falling straight into the sea, rubble at its
 * foot, stacks in front of it and sea caves behind it.
 *
 * <p>Every height is measured against the land vanilla had there ({@link #vanilla}). Where {@link #share} runs out, at
 * the edge of the region, far inland and far out at sea, the target meets that land and the tolerance around it opens,
 * so the two run into each other without a seam.
 *
 * @param x        block
 * @param z        block
 * @param share    how much of this column the landscape owns, 0 to 1
 * @param inland   blocks from the cliff's edge, negative towards the sea
 * @param vanilla  height of vanilla's land
 * @param top      height of the heath
 * @param floor    height of the sea bed
 * @param rubble   height of the fallen rock at the foot
 * @param stack    a stack's radius left over at sea level in this column, or -1
 * @param wall     how far the rock face stands back, height by height
 * @param stackTop that stack's height
 * @param caveRoof roof of a sea cave, or below {@code caveFloor} when there is none
 */
public record CliffColumn(int x, int z, double share, double inland, double vanilla, double top, double floor, double rubble,
                   double stack, double stackTop, double caveFloor, double caveRoof, Wall wall, double noiseX, double noiseZ) {

    public static final int SEA = 62;
    /** Height of the edge over the sea, before the land's own ups and downs. */
    private static final double HEIGHT = 74;
    /** How far up and down vanilla's own bumps may stick out of the target where the landscape has little share. */
    private static final double TOLERANCE = 30;
    /** Below this under vanilla's land its caves are left alone. */
    private static final double SKIN = 24;
    private static final double SOFT = 16;
    private static final int WALL_FROM = SEA - 12;

    public static final CliffColumn NONE =
            new CliffColumn(0, 0, 0, 0, 0, 0, 0, 0, -1, 0, 1, 0, new Wall(0, 0, 0, 0), 0, 0);

    /** @param coast blocks from vanilla's shore, inland positive; {@code region} is the landscape's share here. */
    static CliffColumn of(int x, int z, double noiseX, double noiseZ, double region, double coast, double vanilla, Features features) {
        double share = region * smooth(-230, -70, coast) * (1 - smooth(110, 270, coast));
        if (share <= 0.001) {
            return NONE;
        }
        double inland = edge(noiseX, noiseZ, coast);
        double rise = 1 + 0.16 * at(noiseX / 170, noiseZ / 170) + 0.06 * at(noiseX / 45, noiseZ / 45);
        double heath = SEA + 1 + HEIGHT * rise + 0.05 * Math.max(0, inland) + 1.2 * at(noiseX / 14, noiseZ / 14);
        double top = lerp(share, vanilla, Math.max(heath, vanilla));
        double bed = SEA - 20 - clamp(-inland * 0.12, 0, 24) + 4 * at(noiseX / 30, noiseZ / 30);
        double floor = lerp(share, vanilla, bed);
        double foot = (inland + 4) / 10;
        double rubble = lerp(share, vanilla, SEA - 30 + 33 * Math.exp(-foot * foot) * (0.72 + 0.6 * at(noiseX / 7, noiseZ / 7)));
        double[] stack = features.stackAt(x, z, inland);
        double gully = 22 * Math.max(0, at(noiseX / 38, noiseZ / 38) - 0.1);
        Wall wall = NONE.wall;
        if (stack[0] > -1) {
            wall = new Wall(noiseX, noiseZ, stack[1], 0);
        } else if (inland > -12 && inland < 50) {
            wall = new Wall(noiseX, noiseZ, top, gully);
        }
        double[] cave = features.caveAt(x, z);
        return new CliffColumn(x, z, share, inland, vanilla, top, floor, rubble, stack[0], stack[1], cave[0], cave[1],
                wall, noiseX, noiseZ);
    }

    /** Bends the smooth shore line: headlands and bays, and now and then a geo, a narrow slot cut deep into the land. */
    static double edge(double noiseX, double noiseZ, double coast) {
        double inland = coast + 14 * at(noiseX / 58, noiseZ / 58) + 3.5 * at(noiseX / 17, noiseZ / 17);
        if (inland > -20 && inland < 90) {
            double line = at(noiseX / 95 + 40, noiseZ / 95) / 0.055;
            double length = 34 + 34 * at(noiseX / 130, noiseZ / 130 + 70);
            if (Math.abs(line) < 3 && length > 0) {
                inland -= length * Math.exp(-line * line) * (1 - smooth(0, length * 1.05, inland));
            }
        }
        return inland;
    }

    /**
     * What is left of vanilla's density at height {@code y}: above 0 is rock. Untouched where the landscape has no say.
     */
    public double shape(int y, double density) {
        if (share <= 0.001) {
            return density;
        }
        if (y >= caveFloor && y <= caveRoof) {
            return Math.min(density, -0.2);
        }
        double rock = rock(y);
        double tolerance = TOLERANCE * (1 - smooth(0, 0.6, share));
        if (rock < -tolerance) {
            return Math.min(density, clamp((rock + tolerance) / SOFT, -0.4, 0));
        }
        if (rock > tolerance && y > vanilla - SKIN) {
            return Math.max(density, clamp((rock - tolerance) / SOFT, 0.01, 0.4));
        }
        return density;
    }

    /** Blocks of rock around {@code y}, negative in the open. */
    private double rock(int y) {
        double rock = Math.max(floor, rubble) - y;
        if (inland > -12) {
            double land = top - y;
            if (land > rock && (stack <= -1 || inland > 25)) {
                rock = Math.max(rock, inland >= 50 ? land : Math.min(land, inland - wall.back(y)));
            }
        }
        if (stack > -1 && y < stackTop + 3) {
            double climbed = clamp((y - SEA) / (stackTop - SEA), 0, 1.2);
            double side = stack - 1 - 6 * climbed - 0.4 * wall.back(y);
            rock = Math.max(rock, Math.min(side, stackTop - y + 2 * at(noiseX / 4, noiseZ / 4)));
        }
        return rock;
    }

    /** Whether bare rock shows here rather than soil: the wall itself and a strip along the edge. */
    boolean bare(int y) {
        if (share < 0.3) {
            return false;
        }
        if (y >= caveFloor - 4 && y <= caveRoof + 4) {
            return true;
        }
        if (stack > -1 && y > floor) {
            return y < stackTop - 3;
        }
        double soil = y > top - 5 ? 2.5 + 2 * at(noiseX / 6, noiseZ / 6) : 40;
        return inland < soil && y > floor - 8 || y < rubble + 1 && y > vanilla - SKIN;
    }

    /**
     * How far the rock face stands back, height by height from the sea bed up. It never leans out over what is below it:
     * a column cannot see its neighbours, and a headland's tip or the rim of a geo cut off at its foot would hang in the
     * air. Worked out on first use, because most columns are only asked for their biome.
     */
    static final class Wall {
        private final double noiseX;
        private final double noiseZ;
        private final double top;
        private final double gully;
        private double @Nullable [] line;

        Wall(double noiseX, double noiseZ, double top, double gully) {
            this.noiseX = noiseX;
            this.noiseZ = noiseZ;
            this.top = top;
            this.gully = gully;
        }

        double back(int y) {
            double[] known = line;
            if (known == null) {
                known = draw();
                line = known;
            }
            return known[(int) clamp(y - WALL_FROM, 0, known.length - 1)];
        }

        private double[] draw() {
            double[] drawn = new double[Math.max(2, (int) top + 3 - WALL_FROM)];
            // Beds of different hardness, tilted a little.
            double tilt = noiseX * 0.05 + noiseZ * 0.03 + 2 * at(noiseX / 40, noiseZ / 40);
            // Ledges: every so many beds the wall steps back for good, which is where grass and birds find a place.
            double ledges = 7 * at(noiseX / 26, noiseZ / 26) + 3 * at(noiseX / 7, noiseZ / 7);
            double furthest = -99;
            for (int i = 0; i < drawn.length; i++) {
                int y = WALL_FROM + i;
                double up = y - SEA;
                double worn = (up - 1) / 3.5;
                double back = 2.4 * Math.floor((up + ledges) / 12) - 4
                        + 4.2 * (random((int) Math.floor((y + tilt) / 6.5), 7, 1) - 0.5)
                        + 3.4 * at(noiseX / 12, y / 15.0, noiseZ / 12)
                        + 5 * at(noiseX / 30, y / 34.0, noiseZ / 30)
                        + gully * smooth(SEA + 8, top, y)
                        - 0.03 * (top - y)
                        + 4 * Math.exp(-worn * worn);
                furthest = Math.max(furthest, back);
                drawn[i] = furthest;
            }
            return drawn;
        }
    }

    /** Stacks and sea caves near a column. They span several columns, so they are looked up, not computed on the spot. */
    interface Features {
        /** Radius left over in this column and height of the stack, or -1. */
        double[] stackAt(int x, int z, double inland);

        /** Floor and roof of a cave in this column; the roof lies below the floor when there is none. */
        double[] caveAt(int x, int z);
    }
}
