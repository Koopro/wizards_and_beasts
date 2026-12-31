package at.koopro.wizardsandbeasts.world.landscape;

import java.util.ArrayList;
import java.util.List;

/**
 * One group of rock islands: a large one with a passage through it, one or two arches that lead from it to its
 * neighbours, and smaller islands, needles and skerries around. Drawn once from its seed, then asked column by column.
 */
final class Isles {

    /** No rock of a group stands further from its middle. */
    static final int REACH = 215;
    static final Isles NONE = new Isles(0, 0, 0, 0);

    private static final int SEA = CliffColumn.SEA;

    final int cellX;
    final int cellZ;
    final double x;
    final double z;
    private final List<Rock> rocks = new ArrayList<>();
    private final List<Arch> arches = new ArrayList<>();
    private double passX;
    private double passZ;
    private int drawn;

    private Isles(int cellX, int cellZ, double x, double z) {
        this.cellX = cellX;
        this.cellZ = cellZ;
        this.x = x;
        this.z = z;
    }

    static Isles empty(int cellX, int cellZ) {
        return new Isles(cellX, cellZ, 0, 0);
    }

    boolean isEmpty() {
        return rocks.isEmpty();
    }

    /** @param seed the world's part of the draw, already mixed with the cell */
    static Isles draw(int cellX, int cellZ, double x, double z, int seed) {
        Isles isles = new Isles(cellX, cellZ, x, z);
        isles.fill(seed);
        return isles;
    }

    private void fill(int seed) {
        double towards = 2 * Math.PI * next(seed);
        double size = 44 + 18 * next(seed);
        Rock main = new Rock(x, z, size, 1.15 + 0.4 * next(seed), towards + 0.9 * (next(seed) - 0.5), 46 + 30 * next(seed), towards);
        rocks.add(main);
        double across = towards + Math.PI / 2 + 0.5 * (next(seed) - 0.5);
        passX = Math.cos(across);
        passZ = Math.sin(across);
        Rock mate = bridged(main, towards, 20 + 12 * next(seed), 34 + 22 * next(seed), seed);
        if (next(seed) < 0.6) {
            bridged(mate, towards + (next(seed) < 0.5 ? 1 : -1) * (0.7 + 0.6 * next(seed)), 14 + 9 * next(seed), 28 + 20 * next(seed), seed);
        }
        int smaller = 3 + (int) (3 * next(seed));
        for (int i = 0; i < smaller; i++) {
            lone(95 + 70 * next(seed), 13 + 16 * next(seed), 0.6 + 0.9 * next(seed), seed);
        }
        int needles = 1 + (int) (3 * next(seed));
        for (int i = 0; i < needles; i++) {
            lone(80 + 105 * next(seed), 7 + 3 * next(seed), 3.2 + 1.6 * next(seed), seed);
        }
        int skerries = 4 + (int) (5 * next(seed));
        for (int i = 0; i < skerries; i++) {
            lone(75 + 115 * next(seed), 6 + 6 * next(seed), 0.5 + 0.5 * next(seed), seed);
        }
    }

    private double next(int seed) {
        return LandNoise.random(seed, ++drawn, 77);
    }

    /** A rock on its own; {@code steep} is its height over its radius. */
    private void lone(double away, double radius, double steep, int seed) {
        double angle = 2 * Math.PI * next(seed);
        rocks.add(new Rock(x + away * Math.cos(angle), z + away * Math.sin(angle), radius, 1 + 0.6 * next(seed),
                Math.PI * next(seed), Math.max(5, radius * steep), 2 * Math.PI * next(seed)));
    }

    /** Another island at the end of an arch, its high side turned to it. */
    private Rock bridged(Rock from, double angle, double radius, double height, int seed) {
        double span = 22 + 9 * next(seed);
        double start = from.edge(angle);
        double away = start + span + radius;
        Rock to = new Rock(from.x + away * Math.cos(angle), from.z + away * Math.sin(angle), radius, 1.1, angle, height, angle + Math.PI);
        rocks.add(to);
        double middle = start + span / 2;
        arches.add(new Arch(from.x + middle * Math.cos(angle), from.z + middle * Math.sin(angle), Math.cos(angle), Math.sin(angle),
                span / 2, 24 + 13 * next(seed), 5.5 + 2 * next(seed)));
        return to;
    }

    /** Middle and direction of the ways a boat can take, the passage first and then the arches, for the tools. */
    List<double[]> ways() {
        List<double[]> ways = new ArrayList<>();
        ways.add(new double[]{x, z, passX, passZ});
        arches.forEach(arch -> ways.add(new double[]{arch.x, arch.z, -arch.dirZ, arch.dirX}));
        return ways;
    }

    IsleColumn column(int blockX, int blockZ, double noiseX, double noiseZ) {
        List<IsleColumn.Slice> slices = new ArrayList<>(3);
        double clear = 99;
        for (Arch arch : arches) {
            clear = Math.min(clear, arch.clear(blockX, blockZ, noiseX, noiseZ));
        }
        for (Rock rock : rocks) {
            rock.add(slices, clear, blockX, blockZ, noiseX, noiseZ);
        }
        IsleColumn.Hole under = IsleColumn.Hole.NONE;
        for (Arch arch : arches) {
            under = arch.add(slices, under, blockX, blockZ, noiseX, noiseZ);
        }
        if (slices.isEmpty()) {
            return IsleColumn.NONE;
        }
        return new IsleColumn(blockX, blockZ, noiseX, noiseZ, List.copyOf(slices), under, passage(blockX, blockZ, noiseX, noiseZ));
    }

    /** A winding way for boats right through the large island, with a hall and a dry bank in the middle of it. */
    private IsleColumn.Hole passage(int blockX, int blockZ, double noiseX, double noiseZ) {
        double dx = blockX - x;
        double dz = blockZ - z;
        double along = dx * passX + dz * passZ;
        double side = dx * passZ - dz * passX + 7 * Math.sin(along / 17);
        if (Math.abs(along) > 80 || Math.abs(side) > 26) {
            return IsleColumn.Hole.NONE;
        }
        double rough = LandNoise.at(noiseX / 8, noiseZ / 8);
        double open = 1 - Math.abs(side) / (5 + 1.4 * rough + 0.03 * Math.abs(along));
        double low = 1;
        double high = 0;
        if (open > 0) {
            low = SEA - 7;
            high = SEA + 4 + (6 + 0.09 * Math.abs(along)) * Math.sqrt(open);
        }
        double hall = 1 - (along * along / 260 + (side - 6) * (side - 6) / 200) - 0.25 * rough;
        if (hall > 0) {
            high = Math.max(high, SEA + 3 + 13 * Math.sqrt(hall));
            if (open <= 0) {
                low = side > 0 ? SEA + 1 + LandNoise.clamp((side - 9) / 4, 0, 2) : SEA - 4;
            }
        }
        return high > low ? new IsleColumn.Hole(low, high) : IsleColumn.Hole.NONE;
    }

    /**
     * An island: an ellipse with a bitten outline and a top that slopes from the high side, {@code high}, down to where
     * one can land.
     */
    private record Rock(double x, double z, double radius, double squash, double turn, double height, double high) {

        double edge(double angle) {
            return radius / Math.hypot(Math.cos(angle - turn), squash * Math.sin(angle - turn));
        }

        void add(List<IsleColumn.Slice> slices, double clear, int blockX, int blockZ, double noiseX, double noiseZ) {
            double dx = blockX - x;
            double dz = blockZ - z;
            double limit = radius * 1.4 + 45;
            if (Math.abs(dx) > limit || Math.abs(dz) > limit) {
                return;
            }
            // No noise can bring the outline here from further away than this.
            if (radius * 1.4 + 43 < Math.hypot(dx, dz)) {
                return;
            }
            double u = dx * Math.cos(turn) + dz * Math.sin(turn);
            double v = dz * Math.cos(turn) - dx * Math.sin(turn);
            double lump = Math.max(12, radius * 0.7);
            double inside = radius - Math.hypot(u, v * squash) + 0.3 * radius * LandNoise.at(noiseX / lump, noiseZ / lump)
                    + Math.min(4, radius * 0.25) * LandNoise.at(noiseX / 11, noiseZ / 11);
            inside = Math.min(inside, clear);
            if (inside < -38) {
                return;
            }
            double up = LandNoise.clamp((dx * Math.cos(high) + dz * Math.sin(high)) / radius, -1, 0.7);
            double rise = LandNoise.clamp(0.62 + 0.5 * up + 0.3 * LandNoise.at(noiseX / 31, noiseZ / 31), 0.03, 1.12);
            // The shoulders are worn round, or a sloping top would end in a blade.
            double worn = 0.62 + 0.38 * LandNoise.smooth(-2, 0.42 * radius, inside + 3 * LandNoise.at(noiseX / 15, noiseZ / 15));
            double top = SEA + 2 + height * rise * worn + 1.2 * LandNoise.at(noiseX / 9, noiseZ / 9);
            double gully = 0.3 * radius * Math.max(0, LandNoise.at(noiseX / 24, noiseZ / 24) - 0.12);
            slices.add(new IsleColumn.Slice(inside, top, new CliffColumn.Wall(noiseX, noiseZ, top, Math.min(16, gully))));
        }
    }

    /** A rock bridge between two islands; {@code half} is half the width of the opening, {@code height} its back's height. */
    private record Arch(double x, double z, double dirX, double dirZ, double half, double height, double width) {

        /** Blocks outside the bay an arch stands over. No island reaches in: it would hang over the opening. */
        double clear(int blockX, int blockZ, double noiseX, double noiseZ) {
            double dx = blockX - x;
            double dz = blockZ - z;
            double along = (dx * dirX + dz * dirZ) / (half + 1);
            double side = (dx * dirZ - dz * dirX) / (width + 30);
            return (Math.hypot(along, side) - 1) * half + 3 * LandNoise.at(noiseX / 10, noiseZ / 10);
        }

        IsleColumn.Hole add(List<IsleColumn.Slice> slices, IsleColumn.Hole before, int blockX, int blockZ, double noiseX, double noiseZ) {
            double dx = blockX - x + 3 * LandNoise.at(noiseX / 14, noiseZ / 14);
            double dz = blockZ - z + 3 * LandNoise.at(noiseZ / 14, noiseX / 14);
            double along = dx * dirX + dz * dirZ;
            double side = Math.abs(dx * dirZ - dz * dirX);
            if (Math.abs(along) > half + 24 || side > width + 34) {
                return before;
            }
            double out = Math.abs(along) / half;
            // Past the opening the feet run on into the islands without growing further.
            double foot = Math.min(1.3, out * out);
            double end = Math.max(0, Math.abs(along) - half - 4);
            double inside = width * (1 + 0.5 * foot) - Math.hypot(side, 0.7 * end);
            double top = SEA + height * (1 + 0.12 * foot) + 1.5 * LandNoise.at(noiseX / 9, noiseZ / 9);
            slices.add(new IsleColumn.Slice(inside, top, new CliffColumn.Wall(noiseX, noiseZ, SEA + 14, 0)));
            double open = 1 - out * out;
            if (open <= 0 || side > width + 9) {
                return before;
            }
            double roof = SEA + (height - 7 - 1.5 * LandNoise.at(noiseX / 6, noiseZ / 6)) * Math.sqrt(open);
            return new IsleColumn.Hole(SEA - 9 * Math.sqrt(open), roof);
        }
    }
}
