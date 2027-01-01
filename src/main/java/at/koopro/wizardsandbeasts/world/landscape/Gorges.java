package at.koopro.wizardsandbeasts.world.landscape;

import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.at;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.clamp;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.lerp;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.random;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.smooth;

/** Gorges: wooded high ground along one of vanilla's rivers, which runs deep down between walls. */
final class Gorges {

    static final int CELL = 420;
    /** Blocks between two points of a {@link Crossing}'s line along the river. */
    static final int STEP = 12;
    /** Blocks along the river from the bridge to where its path starts down. */
    private static final int PATH_START = 24;
    private static final double PATH_FALL = 0.34;
    private static final double PATH_STEEPEST = 0.8;

    private Gorges() {}

    /** Where gorges may lie. The same noise as the highlands', from its other end, so the two never meet. */
    static double region(double noiseX, double noiseZ) {
        return 1 - smooth(-0.29, -0.14, Highlands.lie(noiseX, noiseZ));
    }

    /** The high ground goes with the river and comes down to vanilla's land to both sides. */
    static double near(double noiseX, double noiseZ, double river) {
        return 1 - smooth(85, 215, Math.abs(river) + 30 * at(noiseX / 90, noiseZ / 90));
    }

    static GorgeColumn column(int x, int z, double noiseX, double noiseZ, double share, double river, double vanilla, Crossing crossing) {
        double high = 120 + 12 * at(noiseX / 130, noiseZ / 130) + 6 * at(noiseX / 48, noiseZ / 48) + 2 * at(noiseX / 17, noiseZ / 17);
        // Where vanilla's land is higher still, the gorge is deeper.
        high += 0.5 * clamp(vanilla - high, 0, 60);
        // The ledge starts at the rim, where the ground has come down half way.
        double rim = lerp(share, vanilla, high) - 2;
        double wobbled = river + 4 * at(noiseX / 16, noiseZ / 16);
        high -= 9 * Math.exp(-wobbled * wobbled / 400);
        double top = lerp(share, vanilla, high);
        double along = GorgeColumn.FAR;
        double path = 0;
        int side = 1;
        if (crossing != null && Math.abs(wobbled) < GorgeColumn.WIDEST) {
            along = crossing.along(x, z);
            side = crossing.side;
            double down = along < GorgeColumn.FAR ? crossing.evenly(x, z) - PATH_START : 0;
            if (down > 0 && along < crossing.end()) {
                double fall = clamp((rim - CliffColumn.SEA) / (crossing.end() - PATH_START - 14), PATH_FALL, PATH_STEEPEST);
                path = rim - down * fall;
                path = path > CliffColumn.SEA ? path : 0;
            }
        }
        return Math.abs(wobbled) < GorgeColumn.WIDEST
                ? GorgeColumn.cut(x, z, noiseX, noiseZ, share, vanilla, top, wobbled, along, path, side)
                : new GorgeColumn(x, z, noiseX, noiseZ, share, vanilla, top, wobbled, along, path, side, 0, 0, 0);
    }

    /** A natural bridge and the river's line from it on, which the path down follows. */
    record Crossing(int cellX, int cellZ, double[] line, int side) {
        static Crossing none(int cellX, int cellZ) {
            return new Crossing(cellX, cellZ, new double[0], 1);
        }

        boolean isEmpty() {
            return line.length == 0;
        }

        /** Arc length the line covers; the first stretch lies behind the bridge. */
        double end() {
            return (line.length / 2 - 2) * STEP;
        }

        double distance(int x, int z) {
            double best = 1e9;
            for (int i = 0; i < line.length; i += 2) {
                best = Math.min(best, Math.hypot(x - line[i], z - line[i + 1]));
            }
            return best;
        }

        /** Like {@link #along}, but without the leaps the inside of a bend has; a path of whole steps needs that. */
        double evenly(int x, int z) {
            double sum = 0;
            double weight = 1e-9;
            for (int i = 0; i < line.length; i += 2) {
                double dx = x - line[i];
                double dz = z - line[i + 1];
                double near = Math.exp(-(dx * dx + dz * dz) / 450);
                sum += near * (i / 2 - 1) * STEP;
                weight += near;
            }
            return sum / weight;
        }

        double along(int x, int z) {
            double best = 1e9;
            double along = GorgeColumn.FAR;
            for (int i = 0; i + 3 < line.length; i += 2) {
                double dx = line[i + 2] - line[i];
                double dz = line[i + 3] - line[i + 1];
                double raw = ((x - line[i]) * dx + (z - line[i + 1]) * dz) / (dx * dx + dz * dz);
                double t = clamp(raw, 0, 1);
                double off = Math.hypot(x - line[i] - t * dx, z - line[i + 1] - t * dz);
                if (off < best) {
                    best = off;
                    boolean past = i == 0 && raw < 0 || i + 4 >= line.length && raw > 1;
                    along = past ? GorgeColumn.FAR : (i / 2 - 1 + t) * STEP;
                }
            }
            return along;
        }
    }

    static double chance(int cellX, int cellZ, int what) {
        return random(cellX, 60 + what, cellZ);
    }
}
