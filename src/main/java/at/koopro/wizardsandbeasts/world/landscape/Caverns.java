package at.koopro.wizardsandbeasts.world.landscape;

import static at.koopro.wizardsandbeasts.world.landscape.CliffColumn.SEA;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.at;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.lerp;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.random;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.smooth;

/**
 * The underground lakes: a hall of dripstone under a wooded hill, at the height of the sea, with an island in its middle. A
 * waterway leads in from the open water, a dry passage from the hillside, and light falls through a shaft.
 */
final class Caverns {

    /** One at most in a cell this wide. */
    static final int CELL = 2200;
    /** Half the hall's length, which points at the open water, and half its width. */
    static final double LONG = 112;
    static final double WIDE = 78;
    /** Ring at which the hill is back at vanilla's ground. */
    static final double HILL = 2.8;
    static final int FARTHEST_WATER = 440;
    private static final int DRIP_CELL = 13;
    static final double SHAFT_ALONG = -84;
    static final double SHAFT_ACROSS = -32;
    static final double LANDING = 64;

    private Caverns() {}

    /** One lake; open water lies towards {@code outX, outZ} after {@code water} blocks. {@code seed} is 0 for a cell without one. */
    record Cavern(int cellX, int cellZ, double x, double z, double outX, double outZ, int water, int seed) {

        static Cavern none(int cellX, int cellZ) {
            return new Cavern(cellX, cellZ, 0, 0, 1, 0, 0, 0);
        }

        boolean exists() {
            return seed != 0;
        }

        /** Blocks towards the open water. */
        double along(double blockX, double blockZ) {
            return (blockX - x) * outX + (blockZ - z) * outZ;
        }

        double across(double blockX, double blockZ) {
            return (blockZ - z) * outX - (blockX - x) * outZ;
        }

        double ring(double along, double across, double noiseX, double noiseZ) {
            return Math.hypot((along + 18 * at(noiseX / 40, noiseZ / 40)) / LONG, (across + 18 * at(noiseX / 40 + 8, noiseZ / 40)) / WIDE);
        }

        double share(double ring, double along, double across, double noiseX, double noiseZ, double ground) {
            if (ring > HILL + 0.6) {
                return 0;
            }
            double share = 1 - smooth(1.15, HILL, ring + 0.45 * at(noiseX / 75, noiseZ / 75) + 0.12 * at(noiseX / 30, noiseZ / 30));
            // It leaves rivers and the sea open, and a cove where the waterway comes out.
            double apart = Math.min(smooth(56, 67, ground), smooth(14, 80, Math.hypot(along - water, across) + 8 * at(noiseX / 20, noiseZ / 20)));
            return share * lerp(smooth(1.08, 1.35, ring), 1, apart);
        }
    }

    /** Middle of the dry passage at a distance from the hall's axis. */
    static double passage(double across) {
        return -6 + 34 * Math.sin(across / 24);
    }

    /** Ground of the dry passage. */
    private static double rise(double across) {
        return SEA + 1.5 + 0.42 * Math.max(0, across - LANDING);
    }

    private static double arm(double along, int water) {
        return 15 * Math.sin(along / 30) * smooth(60, 110, along) * (1 - smooth(water - 30, water, along));
    }

    static CavernColumn column(Cavern cavern, int x, int z, double noiseX, double noiseZ, double ring, double share, double vanilla) {
        double along = cavern.along(x, z);
        double across = cavern.across(x, z);
        // Knolls and hollows, and crags that stand out of them.
        double crag = smooth(0.22, 0.4, at(noiseX / 27, noiseZ / 27) + 0.25 * at(noiseX / 9, noiseZ / 9)) * smooth(0.2, 0.5, share);
        double hill = 107 + 17 * at(noiseX / 95, noiseZ / 95) + 10 * at(noiseX / 41, noiseZ / 41) + 2 * at(noiseX / 13, noiseZ / 13);
        double top = lerp(share, vanilla, Math.max(vanilla, hill)) + crag * (7 + 9 * at(noiseX / 50, noiseZ / 50));

        double ceiling = 0;
        double floor = 999;
        double hanging = 0;
        double standing = 0;
        double pillar = 99;
        double island = Math.hypot((along + 14) / 1.2, across) + 2 * at(noiseX / 6, noiseZ / 6);
        if (ring < 1) {
            ceiling = SEA + 4 + 32 * Math.pow(1 - ring * ring, 0.31) + 3.5 * at(noiseX / 11, noiseZ / 11);
            floor = SEA - 13 + 4 * at(noiseX / 18, noiseZ / 18) + 11 * smooth(0.72, 0.98, ring)
                    + smooth(0.82, 0.9, ring) * (7 * at(noiseX / 9, noiseZ / 9) + 2);
            if (island < 24) {
                // The island rises in steps.
                floor = Math.max(floor, Math.floor((SEA + 11 - island * 0.55) / 3) * 3 + 0.5);
            }
            // Dry ground where the passage comes in and where the light falls.
            floor = Math.max(floor, SEA + 2.5 - 0.5 * Math.max(0, Math.hypot(along - passage(LANDING), across - LANDING) - 10));
            floor = Math.max(floor, SEA + 1.5 + 1.5 * at(noiseX / 6, noiseZ / 6)
                    - 0.5 * Math.max(0, Math.hypot(along - SHAFT_ALONG - 6, across - SHAFT_ACROSS) - 9));
            // and up to the passage.
            floor = Math.max(floor, rise(across) - 0.9 * Math.max(0, Math.abs(along - passage(across)) - 5) - 1.5 * Math.max(0, LANDING - across));
            top = Math.max(top, ceiling + 9);
            // The waterway comes in at the far end: no stones there.
            boolean fairway = along > 30 && Math.abs(across - arm(along, cavern.water)) < 13;
            int i = (int) Math.floor(along / DRIP_CELL);
            int j = (int) Math.floor(across / DRIP_CELL);
            for (int a = i - 1; a <= i + 1; a++) {
                for (int b = j - 1; b <= j + 1; b++) {
                    int seed = cavern.seed + 31 * a;
                    if (random(seed, 1, b) > 0.28 + 0.52 * smooth(0.45, 0.85, ring)) {
                        continue;
                    }
                    double away = Math.hypot(along - (a + random(seed, 2, b)) * DRIP_CELL, across - (b + random(seed, 3, b)) * DRIP_CELL);
                    double wide = 1.2 + 2.4 * random(seed, 4, b) * random(seed, 7, b);
                    double length = (5 + 18 * random(seed, 5, b)) * (0.6 + 0.4 * smooth(0.5, 0.8, ring));
                    double in = 1 - (away - 0.35) / wide;
                    if (in > 0 && island > 14) {
                        hanging = Math.max(hanging, length * Math.min(1, in));
                    }
                    if (!fairway && floor > SEA - 6 && island > 26 && random(seed, 6, b) > 0.45) {
                        if (random(seed, 6, b) > 0.8) {
                            pillar = Math.min(pillar, away - wide * 0.8);
                        } else if (in > 0) {
                            standing = Math.max(standing, 0.55 * length * Math.min(1, in));
                        }
                    }
                }
            }
        }

        double armLow = 999;
        double armHigh = 0;
        double beside = Math.abs(across - arm(along, cavern.water)) / (6.5 + 2 * at(noiseX / 13, noiseZ / 13));
        if (along > 75 && along < cavern.water + 14 && beside < 1.9) {
            double round = Math.sqrt(Math.max(0, 1 - beside * beside));
            boolean sky = top < SEA + 15;
            if (beside < 1) {
                armLow = SEA - 1 - 5.5 * round;
                armHigh = sky ? 400 : SEA + 3 + (7 + 3 * at(noiseX / 15, noiseZ / 15)) * round;
            } else if (sky) {
                // A cutting with sloping banks where no rock is left above.
                armLow = SEA + 1 + (beside - 1) * 15;
                armHigh = 400;
            }
        }

        double passageLow = 999;
        double passageHigh = 0;
        double aside = Math.abs(along - passage(across)) / (4 + at(noiseX / 9, noiseZ / 9));
        if (across > LANDING - 8 && across < 250 && aside < 1) {
            double ground = rise(across);
            if (ground < top + 1) {
                passageLow = ground;
                double roof = ground + 2.5 + 3.5 * Math.sqrt(1 - aside * aside);
                passageHigh = top < roof + 3 ? 400 : roof;
            }
        }
        return new CavernColumn(x, z, noiseX, noiseZ, share, vanilla, top, crag, ring, ceiling, floor, hanging, standing, pillar, island,
                armLow, armHigh, passageLow, passageHigh, along - SHAFT_ALONG, across - SHAFT_ACROSS, -0.35, 0);
    }
}
