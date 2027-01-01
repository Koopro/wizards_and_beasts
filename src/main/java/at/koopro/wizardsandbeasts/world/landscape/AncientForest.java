package at.koopro.wizardsandbeasts.world.landscape;

import org.jspecify.annotations.Nullable;

import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.at;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.clamp;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.lerp;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.smooth;

/** The ancient forest: a floor of humps and hollows, rock breaking through the knolls, glades and a brook in its gully. */
final class AncientForest {

    static final int GLADE_CELL = 150;
    /** Height of the brook's water. It is the same everywhere, so the brook never has to fall. */
    static final int BROOK = 76;
    private static final double BROOK_SCALE = 170;
    /** A gentler slope of the brook's noise than this counts as this one, or the brook would widen into a lake. */
    private static final double FLATTEST = 0.003;

    private AncientForest() {}

    static double region(double noiseX, double noiseZ) {
        return smooth(-0.04, 0.12, at(noiseX / 640 + 83, noiseZ / 640) + 0.25 * at(noiseX / 170, noiseZ / 170 + 29));
    }

    static ForestColumn column(int x, int z, double noiseX, double noiseZ, double share, double vanilla, @Nullable Glade glade) {
        double base = 83 + 0.5 * clamp(vanilla - 83, -12, 40) + 6 * at(noiseX / 95, noiseZ / 95);
        double height = base + 15 * Math.abs(at(noiseX / 27, noiseZ / 27)) + 2.2 * at(noiseX / 9, noiseZ / 9) - 3
                + 8 * smooth(0.22, 0.48, at(noiseX / 44 + 20, noiseZ / 44));
        double open = ForestColumn.FAR;
        if (glade != null) {
            open = Math.hypot((x - glade.x) / 1.2, z - glade.z) + 6 * at(noiseX / 15, noiseZ / 15) - glade.radius;
            height = lerp(smooth(-2, 15, open), base + 1.2 * at(noiseX / 20, noiseZ / 20), height);
        }
        double brook = brook(noiseX, noiseZ);
        // The gully runs out before the forest does.
        height = lerp(smooth(0.7, 0.95, share), height, Math.min(height, lerp(smooth(3.5, 22, brook), BROOK + 1, height)));
        double top = lerp(share, vanilla, height);
        int water = 0;
        if (banked(share, brook)) {
            top = Math.max(top, BROOK + 1);
            if (share > 0.94 && brook < 2.7 + at(noiseX / 16, noiseZ / 16)) {
                top = BROOK;
                water = brook < 1.5 ? 2 : 1;
            }
        }
        return new ForestColumn(x, z, noiseX, noiseZ, share, vanilla, top, open, brook, water);
    }

    /** Whether the ground here is raised to keep the brook in. */
    static boolean banked(double share, double brook) {
        return share > 0.9 && brook < 9;
    }

    static double brook(double noiseX, double noiseZ) {
        double off = Math.abs(line(noiseX, noiseZ));
        if (off > 0.25) {
            return ForestColumn.FAR;
        }
        double slope = Math.hypot(line(noiseX + 6, noiseZ) - line(noiseX - 6, noiseZ), line(noiseX, noiseZ + 6) - line(noiseX, noiseZ - 6)) / 12;
        return off / Math.max(FLATTEST, slope);
    }

    private static double line(double noiseX, double noiseZ) {
        return at(noiseX / BROOK_SCALE + 40, noiseZ / BROOK_SCALE) + 0.1 * at(noiseX / 38, noiseZ / 38);
    }

    /** A clearing; radius 0 for a cell that has none. */
    record Glade(int cellX, int cellZ, double x, double z, double radius) {
        boolean reaches(int blockX, int blockZ) {
            return radius > 0 && Math.hypot(blockX - x, blockZ - z) < radius * 1.2 + 32;
        }
    }
}
