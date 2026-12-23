package at.koopro.wizardsandbeasts.azkaban.structure.blueprint;

import java.util.Random;

import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas.MAX;
import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas.MIN;
import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas.MIN_Y;
import static at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas.SEA;

/**
 * The bare rock in the North Sea: steep and broken on the two short sides, with a ledge before the long wall that holds
 * the prison's graves and the way down to the water. The rock goes on under the sea until it meets the bed.
 */
final class Island {

    /** Height of the ledge before the gate. */
    static final int LEDGE = -4;
    /** How far the ledge reaches from the long wall, and to each side of the gate, counted along the diagonals. */
    static final int LEDGE_END = 31;
    static final int LEDGE_SIDE = 26;

    private Island() {}

    static String rock(Random random) {
        return switch (random.nextInt(5)) {
            case 0 -> "deepslate";
            case 1, 2 -> "cobbled_deepslate";
            case 3 -> "blackstone";
            default -> "tuff";
        };
    }

    static void draw(Canvas canvas, Random random) {
        long salt = random.nextLong();
        for (int x = MIN; x <= MAX; x++) {
            for (int z = MIN; z <= MAX; z++) {
                int s = x + z - Tower.LEG;
                int k = x - z;
                double rough = (noise(x, z, 9, salt) - 0.45) * 11 + (noise(x, z, 4, salt) - 0.5) * 5;
                double height = 1.5 - 1.05 * outsideTower(x, z) + rough;
                // The ledge before the long wall and the rock that carries it.
                double past = Math.hypot(Math.max(0, s - LEDGE_END) / 1.41, Math.max(0, Math.abs(k) - LEDGE_SIDE) / 1.41);
                boolean ledge = s > 0 && past == 0;
                height = Math.max(height, s <= 0 ? -99 : LEDGE - 1.2 * past + rough * Math.min(1, past / 5) * 0.8);
                if (ledge) {
                    height = LEDGE;
                }
                if (height < SEA) {              // under water it falls away faster
                    height = SEA + (height - SEA) * 1.6;
                }
                int top = Math.min((int) Math.floor(height), 2);
                if (x >= 0 && z >= 0 && s <= 0) {
                    top = -1;
                }
                for (int y = MIN_Y; y <= top; y++) {
                    boolean skin = y >= top - 1;
                    canvas.put(x, y, z, ledge && y == top ? ground(x, z, salt)
                            : y < SEA - 12 ? "deepslate" : skin && y < SEA && random.nextInt(4) == 0 ? "gravel" : rock(random));
                }
            }
        }
    }

    private static String ground(int x, int z, long salt) {
        double patch = noise(x, z, 6, salt ^ 77);
        double grain = hash(x, z, salt ^ 5);
        return patch > 0.62 ? grain < 0.6 ? "mud" : grain < 0.75 ? "coarse_dirt" : "gravel" : grain < 0.6 ? "gravel" : grain < 0.85 ? "cobbled_deepslate" : "tuff";
    }

    /** Distance from the tower's footprint, near enough for a cliff. */
    private static double outsideTower(int x, int z) {
        double left = Math.max(0, -x);
        double back = Math.max(0, -z);
        double front = Math.max(0, (x + z - Tower.LEG) / 1.41);
        double corner = Math.max(Math.hypot(left, back), front);
        if (x < 0 && z > Tower.LEG) {
            corner = Math.max(corner, Math.hypot(left, z - Tower.LEG));
        }
        if (z < 0 && x > Tower.LEG) {
            corner = Math.max(corner, Math.hypot(back, x - Tower.LEG));
        }
        return corner;
    }

    private static double noise(int x, int z, int scale, long salt) {
        double fx = (double) x / scale;
        double fz = (double) z / scale;
        int i = (int) Math.floor(fx);
        int j = (int) Math.floor(fz);
        double u = fx - i;
        double v = fz - j;
        u = u * u * (3 - 2 * u);
        v = v * v * (3 - 2 * v);
        long s = salt + scale * 31L;
        return (hash(i, j, s) * (1 - u) + hash(i + 1, j, s) * u) * (1 - v)
                + (hash(i, j + 1, s) * (1 - u) + hash(i + 1, j + 1, s) * u) * v;
    }

    private static double hash(int i, int j, long salt) {
        long h = salt + i * 0x9E3779B97F4A7C15L + j * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 11) * 0x1.0p-53;
    }
}
