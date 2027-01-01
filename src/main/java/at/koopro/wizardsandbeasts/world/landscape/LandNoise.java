package at.koopro.wizardsandbeasts.world.landscape;

/**
 * Plain gradient noise for the small forms of a landscape (ledges, cracks, rubble). Vanilla's noise costs several times
 * as much and brings nothing here; the world seed comes in through the offsets {@link Landscape} adds.
 */
final class LandNoise {

    private LandNoise() {}

    static double lerp(double t, double a, double b) {
        return a + (b - a) * t;
    }

    static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /** 0 below {@code from}, 1 above {@code to}, smooth between them. */
    static double smooth(double from, double to, double value) {
        double t = clamp((value - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }

    static int hash(int x, int y, int z) {
        long h = x * 0x632BE59BD9B4E019L + y * 0xD6E8FEB86659FD93L + z * 0xA0761D6478BD642FL + 0x9E3779B97F4A7C15L;
        h ^= h >>> 32;
        h *= 0xD6E8FEB86659FD93L;
        h ^= h >>> 29;
        h *= 0x9E3779B97F4A7C15L;
        h ^= h >>> 32;
        return (int) h;
    }

    /** A fixed value from 0 to 1 for a lattice point. */
    static double random(int x, int y, int z) {
        return (hash(x, y, z) >>> 1) / (double) Integer.MAX_VALUE;
    }

    /** How far vanilla's own bumps may stick out of the ground where a landscape has little share. */
    private static final double TOLERANCE = 30;
    /** Below this under the ground vanilla's caves are left alone. */
    private static final double SKIN = 24;
    private static final double SOFT = 16;

    /** Vanilla's density at height {@code y}, bent to ground that ends at {@code top}: above 0 is rock. */
    static double ground(int y, double density, double share, double vanilla, double top) {
        if (share <= 0) {
            return density;
        }
        double rock = top - y;
        double tolerance = TOLERANCE * (1 - smooth(0, 0.6, share));
        if (rock < -tolerance) {
            return Math.min(density, clamp((rock + tolerance) / SOFT, -0.4, -0.01));
        }
        if (rock > tolerance && y > Math.min(vanilla, top) - SKIN) {
            return Math.max(density, clamp((rock - tolerance) / SOFT, 0.01, 0.4));
        }
        return density;
    }

    static double at(double x, double z) {
        return 1.25 * at(x, 0.37, z);
    }

    /** About -1 to 1, 0 on average. */
    static double at(double x, double y, double z) {
        int cellX = (int) Math.floor(x);
        int cellY = (int) Math.floor(y);
        int cellZ = (int) Math.floor(z);
        double dx = x - cellX;
        double dy = y - cellY;
        double dz = z - cellZ;
        double u = fade(dx);
        double v = fade(dy);
        return lerp(fade(dz), layer(cellX, cellY, cellZ, dx, dy, dz, u, v),
                layer(cellX, cellY, cellZ + 1, dx, dy, dz - 1, u, v));
    }

    private static double layer(int x, int y, int z, double dx, double dy, double dz, double u, double v) {
        return lerp(v,
                lerp(u, slope(hash(x, y, z), dx, dy, dz), slope(hash(x + 1, y, z), dx - 1, dy, dz)),
                lerp(u, slope(hash(x, y + 1, z), dx, dy - 1, dz), slope(hash(x + 1, y + 1, z), dx - 1, dy - 1, dz)));
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static double slope(int hash, double x, double y, double z) {
        int k = hash & 15;
        double u = k < 8 ? x : y;
        double v = k < 4 ? y : (k == 12 || k == 14 ? x : z);
        return ((k & 1) == 0 ? u : -u) + ((k & 2) == 0 ? v : -v);
    }
}
