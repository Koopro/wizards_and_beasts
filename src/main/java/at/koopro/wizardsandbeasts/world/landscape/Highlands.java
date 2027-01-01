package at.koopro.wizardsandbeasts.world.landscape;

import org.jspecify.annotations.Nullable;

import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.at;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.clamp;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.lerp;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.random;
import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.smooth;

/**
 * The shape of the highlands, given how far a column lies from the river vanilla would have run there: that river's bed
 * becomes a glen as ice leaves one, wide floor and steep flanks, and swells into lochs. Ridges with spurs and gullies
 * stand between two glens, and now and then a corrie is scooped out of a flank with a tarn in it.
 */
final class Highlands {

    private static final int SEA = CliffColumn.SEA;
    static final int CORRIE_CELL = 340;
    /** Least height of a tarn over the sea. */
    private static final int HANGING = 36;

    private final int seedX;
    private final int seedZ;

    Highlands(double offsetX, double offsetZ) {
        this.seedX = (int) offsetX;
        this.seedZ = (int) offsetZ;
    }

    /** Whose land it is before climate and coast have their say: wide regions with ragged borders. */
    static double region(double noiseX, double noiseZ) {
        return smooth(-0.12, 0.04, lie(noiseX, noiseZ));
    }

    static double lie(double noiseX, double noiseZ) {
        return at(noiseX / 1150 + 31, noiseZ / 1150) + 0.22 * at(noiseX / 260, noiseZ / 260 + 7);
    }

    /** Half the width of the water: a river here, a loch there. */
    static double water(double noiseX, double noiseZ) {
        return 7 + 34 * smooth(-0.08, 0.3, at(noiseX / 310, noiseZ / 310 + 19)) + 4 * at(noiseX / 33, noiseZ / 33);
    }

    private static double fold(double x, double z) {
        double off = at(x, z);
        // Rounded at the crest, or the ridges would end in needles.
        return clamp(1.15 - 2.4 * Math.sqrt(off * off + 0.006), 0, 1);
    }

    GlenColumn column(int x, int z, double noiseX, double noiseZ, double share, double river, double vanilla, @Nullable Corrie corrie) {
        double wobble = 9 * at(noiseX / 46, noiseZ / 46) + 3 * at(noiseX / 15, noiseZ / 15);
        double shore = Math.abs(river) + wobble * smooth(0, 40, Math.abs(river)) - water(noiseX, noiseZ);
        double height = height(noiseX, noiseZ, shore);
        int tarn = 0;
        if (corrie != null && shore > 30) {
            double away = Math.hypot(x - corrie.x, z - corrie.z) + 9 * at(noiseX / 19, noiseZ / 19) + 4 * at(noiseX / 8, noiseZ / 8);
            double bowl = corrie.level + 1.5 + 95 * Math.pow(smooth(0.5, 1.7, away / corrie.radius), 1.3) + 2 * at(noiseX / 14, noiseZ / 14);
            height = Math.min(height, Math.max(corrie.level + 1, bowl));
            double pool = corrie.radius * 0.36 - away;
            if (pool > -7) {
                // The bank holds the water in, but for a gap it leaves by.
                height = Math.max(height, corrie.level + 1);
                double along = (x - corrie.x) * corrie.outX + (z - corrie.z) * corrie.outZ;
                double beside = Math.abs((x - corrie.x) * corrie.outZ - (z - corrie.z) * corrie.outX);
                if (pool > 0) {
                    height = corrie.level;
                    tarn = 1 + (int) Math.min(4, pool / 2.5);
                } else if (along > 0 && beside < 1.6) {
                    height = corrie.level - 1;
                }
            }
        }
        if (share < 1) {
            height = lerp(share, vanilla, height);
            tarn = share > 0.98 ? tarn : 0;
        }
        return new GlenColumn(x, z, noiseX, noiseZ, share, vanilla, height, shore, tarn);
    }

    private double height(double noiseX, double noiseZ, double shore) {
        if (shore < 0) {
            double deep = SEA - 1.5 - 13 * smooth(0, 26, -shore) + 1.5 * at(noiseX / 12, noiseZ / 12);
            double islet = 85 * (at(noiseX / 27, noiseZ / 27) - 0.44) * smooth(8, 16, -shore);
            return Math.max(deep, Math.min(SEA + 5, deep + Math.max(0, islet)));
        }
        double flat = 5 + 26 * smooth(0, 0.35, at(noiseX / 230 + 11, noiseZ / 230));
        double floor = SEA + 1 + Math.min(shore, flat) * 0.12 + 1.6 * at(noiseX / 19, noiseZ / 19) * smooth(2, 12, shore);
        double up = shore - flat;
        if (up <= 0) {
            return floor;
        }
        double flank = smooth(-18, 165, up) - smooth(-18, 165, 0);
        double spur = 0.65 * fold(noiseX / 165 + 3, noiseZ / 165) + 0.35 * fold(noiseX / 62, noiseZ / 62 + 5);
        double rise = 1 + 0.25 * at(noiseX / 420, noiseZ / 420);
        double height = floor + flank * rise * (46 + 84 * spur) + clamp(up - 150, 0, 90) * 0.1;
        double gully = fold(noiseX / 47 + 9, noiseZ / 40);
        height -= flank * (1 - flank) * 46 * smooth(0.55, 1, gully);
        height += flank * (5 * at(noiseX / 24, noiseZ / 24) + 2 * at(noiseX / 9, noiseZ / 9));
        // Thick beds of rock step the upper flanks.
        return height + 2.2 * Math.sin((height + noiseX * 0.08) / 4.2) * smooth(SEA + 22, SEA + 45, height);
    }

    /** Where a corrie may lie in a cell; the landscape decides whether the ground there suits it. */
    double[] candidate(int cellX, int cellZ, int attempt) {
        // Far enough from the cell's border that no corrie crosses it.
        return new double[]{(cellX + 0.33 + 0.34 * random(cellX + seedX, 30 + attempt, cellZ + seedZ)) * CORRIE_CELL,
                (cellZ + 0.33 + 0.34 * random(cellX + seedX, 40 + attempt, cellZ + seedZ)) * CORRIE_CELL};
    }

    /** @param ground height of the flank the bowl is scooped out of */
    Corrie corrie(int cellX, int cellZ, double x, double z, double ground, double outX, double outZ) {
        int level = (int) (ground - 12 - 12 * random(cellX + seedX, 51, cellZ + seedZ));
        return level < SEA + HANGING ? Corrie.none(cellX, cellZ)
                : new Corrie(cellX, cellZ, x, z, 40 + 16 * random(cellX + seedX, 50, cellZ + seedZ), level, outX, outZ);
    }

    /** A bowl in a flank; {@code out} points downhill. */
    record Corrie(int cellX, int cellZ, double x, double z, double radius, int level, double outX, double outZ) {
        static Corrie none(int cellX, int cellZ) {
            return new Corrie(cellX, cellZ, 0, 0, 0, 0, 0, 0);
        }

        boolean reaches(int blockX, int blockZ) {
            return radius > 0 && Math.hypot(blockX - x, blockZ - z) < radius * 1.8 + 8;
        }
    }
}
