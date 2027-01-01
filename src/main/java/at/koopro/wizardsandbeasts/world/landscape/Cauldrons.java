package at.koopro.wizardsandbeasts.world.landscape;

import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.at;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.lerp;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.random;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.smooth;

/** The mountain cauldrons: a ring of peaks around a green valley, whose only way in on foot is a cleft half blocked by a rock fall. */
final class Cauldrons {

    /** One at most in a cell this wide. */
    static final int CELL = 2600;
    /** Height of the lake and the brook in the valley. */
    static final int LEVEL = 112;
    /** The valley is longer than wide. */
    private static final double LONG = 1.55;
    private static final double WIDE = 0.92;
    private static final double CREST = 118;
    private static final double FOOT = 250;
    /** Side of the cells the fallen blocks lie in. */
    private static final int BLOCK = 7;

    private Cauldrons() {}

    /** Blocks from the middle to the foot along the valley, where the way in starts. */
    static double foot() {
        return FOOT * LONG;
    }

    /** One mountain; the way in leads out towards {@code outX, outZ}. {@code seed} is 0 for a cell without one. */
    record Cauldron(int cellX, int cellZ, double x, double z, double outX, double outZ, int seed) {

        static Cauldron none(int cellX, int cellZ) {
            return new Cauldron(cellX, cellZ, 0, 0, 1, 0, 0);
        }

        /** Where the way in starts at the foot, at the bend the cleft has there. */
        int startX() {
            return (int) (x + outX * foot() + outZ * middle(-foot()));
        }

        int startZ() {
            return (int) (z + outZ * foot() - outX * middle(-foot()));
        }

        boolean exists() {
            return seed != 0;
        }

        /** Blocks along the valley, away from the way in. */
        double along(double blockX, double blockZ) {
            return -(blockX - x) * outX - (blockZ - z) * outZ;
        }

        double across(double blockX, double blockZ) {
            return (blockX - x) * outZ - (blockZ - z) * outX;
        }

        double ring(double along, double across, double noiseX, double noiseZ) {
            double bentAlong = along + 20 * at(noiseX / 50, noiseZ / 50);
            double bentAcross = across + 20 * at(noiseX / 50 + 9, noiseZ / 50);
            return Math.hypot(bentAlong / LONG, bentAcross / WIDE);
        }

        double share(double ring, double noiseX, double noiseZ) {
            return 1 - smooth(165, FOOT, ring + 14 * at(noiseX / 42, noiseZ / 42));
        }
    }

    static CauldronColumn column(Cauldron cauldron, int x, int z, double noiseX, double noiseZ, double ring, double share, double vanilla) {
        double along = cauldron.along(x, z);
        double across = cauldron.across(x, z);
        double lake = Math.hypot((along - 66) / 25, (across + 4) / 16) + 0.35 * at(noiseX / 12, noiseZ / 12);
        double brook = along > -62 && along < 66 ? Math.abs(across - brook(along)) : CauldronColumn.NONE.cleft();
        // The meadow comes down to the water.
        double bank = Math.min(7 * Math.max(0, lake - 1), 0.45 * Math.max(0, brook - 2.5));
        double floor = LEVEL + 1 + Math.min(bank, 0.6 + 2.6 * at(noiseX / 26, noiseZ / 26) + Math.max(0, along) * 0.045);
        floor = Math.max(floor, LEVEL + 1);
        double wall = smooth(56, 112, ring);
        double spur = 0.6 * Highlands.fold(noiseX / 85 + 13, noiseZ / 85) + 0.4 * Highlands.fold(noiseX / 36, noiseZ / 36 + 21);
        double height = floor + wall * (66 + 46 * spur)
                + wall * wall * wall * (13 * at(noiseX / 25, noiseZ / 25) + 5 * at(noiseX / 9, noiseZ / 9))
                + wall * (1 - wall) * 24 * at(noiseX / 17, noiseZ / 17)
                - smooth(CREST, FOOT, ring) * (105 + 22 * spur);
        // Thick beds of rock step the walls.
        height += 3.9 * Math.sin((height + noiseX * 0.12 + noiseZ * 0.05 + 6 * at(noiseX / 45, noiseZ / 45 + 3)) / 4.6) * smooth(LEVEL + 10, LEVEL + 20, height)
                * (1 - 0.8 * smooth(165, 190, height));
        double cleft = Math.abs(across - middle(along));
        if (along < -70) {
            double bed = LEVEL + 1 - 26 * smooth(80, 225, -along) + fallen(cauldron.seed, along, across);
            double side = bed + Math.max(0, cleft - 6 - 2 * at(noiseX / 11, noiseZ / 11)) * (3.2 - 1.6 * smooth(100, 215, -along));
            height = Math.min(height, side);
        }
        int water = 0;
        // The brook leaves the lake and seeps away under the fallen rock.
        double pool = Math.hypot((along + 62) / 6, (across - brook(-62)) / 5);
        if (lake < 1 || pool < 1 || brook < 2) {
            height = LEVEL;
            water = lake < 1 ? 2 + (int) ((1 - lake) * 6) : pool < 0.5 || brook < 1 ? 2 : 1;
        }
        return new CauldronColumn(x, z, noiseX, noiseZ, share, vanilla, lerp(share, vanilla, height), ring, cleft, water);
    }

    /** The cleft winds. */
    private static double middle(double along) {
        return 14 + 16 * Math.sin(along / 36);
    }

    private static double brook(double along) {
        return -1 + 7 * Math.sin(along / 16);
    }

    /** The rock fall: a mound across the cleft and large blocks on it, between which a path stays open. */
    private static double fallen(int seed, double along, double across) {
        double mound = 9 * smooth(76, 94, -along) * (1 - smooth(112, 142, -along));
        if (along < -165) {
            return mound;
        }
        double path = Math.abs(across - middle(along) - 3.5 * Math.sin(along / 7));
        double top = 0;
        int i = (int) Math.floor(along / BLOCK);
        int j = (int) Math.floor(across / BLOCK);
        for (int a = i - 1; a <= i + 1; a++) {
            for (int b = j - 1; b <= j + 1; b++) {
                double radius = 2.5 + 3.5 * random(a + seed, 3, b);
                double awayX = along - (a + random(a + seed, 1, b)) * BLOCK;
                double awayZ = across - (b + random(a + seed, 2, b)) * BLOCK;
                double inside = radius * radius - awayX * awayX - awayZ * awayZ;
                if (inside > 0) {
                    top = Math.max(top, 1.3 * Math.sqrt(inside));
                }
            }
        }
        return mound + top * smooth(1.6, 2.4, path) * smooth(74, 80, -along) * (1 - smooth(140, 165, -along));
    }
}
