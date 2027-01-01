package at.koopro.wizardsandbeasts.world.landscape;

/**
 * A gorge and the high ground it is cut into, in one column of blocks. The walls are a width that changes with height,
 * not a height per column, so they may lean out and still hang together.
 *
 * @param x       block
 * @param z       block
 * @param noiseX  the same place in the unseeded small noise
 * @param noiseZ  the same place in the unseeded small noise
 * @param share   how much of this column the gorge owns, 0 to 1
 * @param vanilla height of vanilla's land
 * @param top     height of the high ground, over the river too, where only a bridge reaches it
 * @param river   blocks from the middle of the river, negative on one side
 * @param along   blocks along the river from the nearest natural bridge, positive towards its path, or {@link #FAR}
 * @param path    height of the ledge that leads down here, or 0
 * @param side    the wall the ledge runs along, -1 or 1
 * @param bed     height of the river's bed, with banks of gravel along some walls
 * @param base    half the width of the gorge over the water, before the walls lean in and out
 * @param ledge   half the width where the ledge runs
 */
public record GorgeColumn(int x, int z, double noiseX, double noiseZ, double share, double vanilla, double top, double river,
                          double along, double path, int side, double bed, double base, double ledge) {

    static final double FAR = 9999;
    public static final GorgeColumn NONE = new GorgeColumn(0, 0, 0, 0, 0, 0, 0, FAR, FAR, 0, 1, 0, 0, 0);

    private static final int SEA = CliffColumn.SEA;
    /** Further from the river than this no wall reaches. */
    static final double WIDEST = 36;
    /** How far vanilla's own bumps may stick out of the target where the gorge has little share. */
    private static final double TOLERANCE = 30;
    /** Below this under the ground vanilla's caves are left alone. */
    private static final double SKIN = 24;
    private static final double SOFT = 16;
    private static final double LEDGE = 4.5;
    private static final double HEADROOM = 5;

    /** What is left of vanilla's density at height {@code y}: above 0 is rock. */
    public double shape(int y, double density) {
        if (share <= 0) {
            return density;
        }
        if (open(y)) {
            return Math.min(density, -0.2);
        }
        double rock = top - y;
        double tolerance = TOLERANCE * (1 - LandNoise.smooth(0, 0.6, share));
        if (rock < -tolerance) {
            return Math.min(density, LandNoise.clamp((rock + tolerance) / SOFT, -0.4, -0.01));
        }
        if (rock > tolerance && y > Math.min(vanilla, top) - SKIN) {
            return Math.max(density, LandNoise.clamp((rock - tolerance) / SOFT, 0.01, 0.4));
        }
        return density;
    }

    /** Whether the gorge is open air or water here. */
    public boolean open(int y) {
        double off = Math.abs(river);
        if (off > WIDEST || y < SEA - 9) {
            return false;
        }
        boolean onPath = path > 0 && river * side > 0;
        if (onPath && y > path && y <= path + HEADROOM && off < ledge + 1) {
            return true;
        }
        double width = width(y);
        if (off >= width || y < bed) {
            return false;
        }
        if (onPath && y <= path && off > ledge - LEDGE && y > path - 12 + 1.5 * (ledge - off)) {
            return false;
        }
        return !bridge(y, off / width);
    }

    /** A column of the open gorge, with what stays the same from its bed to its rim worked out once. */
    static GorgeColumn cut(int x, int z, double noiseX, double noiseZ, double share, double vanilla, double top, double river,
                           double along, double path, int side) {
        double bank = LandNoise.smooth(0.08, 0.4, LandNoise.at(noiseX / 27 + (river > 0 ? 50 : 0), noiseZ / 27));
        double bed = SEA - 5 + 1.5 * LandNoise.at(noiseX / 9, noiseZ / 9) + 8 * bank * LandNoise.smooth(4, 11, Math.abs(river));
        double base = 11.5 + 3.2 * LandNoise.at(noiseX / 37, noiseZ / 37);
        double drift = Math.abs(along) < 24 ? 7 * LandNoise.at(noiseX / 22, noiseZ / 22) : 0;
        return new GorgeColumn(x, z, noiseX, noiseZ, share, vanilla, top, river, along + drift, path, side, bed, base,
                smoothWidth(path, top, base));
    }

    private boolean bridge(int y, double across) {
        double off = Math.abs(along);
        if (off > 16) {
            return false;
        }
        double half = 5 + 5 * across * across + 1.5 * LandNoise.at(noiseX / 8, y / 5.0, noiseZ / 8);
        return off < half && y > top - 6 - 15 * Math.pow(across, 2.4) + 2 * LandNoise.at(noiseX / 7, noiseZ / 7);
    }

    /** Half the width of the gorge at a height: hollowed out over the water, narrowest high up, open at the rim. */
    private double width(double y) {
        double deep = LandNoise.smooth(8, 42, top - SEA);
        int bed = (int) Math.floor((y + noiseX * 0.05) / 5);
        // Where the gorge runs out into low land the ledges go first, or they would be left standing in the water.
        double rough = 3.6 * deep * (LandNoise.random(bed, river > 0 ? 8 : 9, 4) - 0.5)
                + 3 * deep * LandNoise.at(noiseX / 12, y / 11, noiseZ / 12);
        return smoothWidth(y, top, base) + rough;
    }

    /** The same without the ledges and bulges of the rock. The path keeps to this line, or it would break off at each bed. */
    private static double smoothWidth(double y, double top, double base) {
        double deep = LandNoise.smooth(8, 42, top - SEA);
        double t = (y - SEA) / Math.max(12, top - SEA);
        return base + 9 * Math.pow(Math.max(0, t), 2.2)
                + deep * (bump((t - 0.16) / 0.14) * 5 - bump((t - 0.62) / 0.13) * 2.2);
    }

    private static double bump(double t) {
        return Math.exp(-t * t);
    }

    /** Whether bare rock shows here rather than soil: the walls, and the underside of a bridge. */
    boolean bare(int y, int depth) {
        double off = Math.abs(river);
        if (off > WIDEST) {
            return false;
        }
        return y > SEA - 9 && (depth > 2 || y < top - 4) && off < width(y) + 5;
    }
}
