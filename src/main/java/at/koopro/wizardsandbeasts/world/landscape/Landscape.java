package at.koopro.wizardsandbeasts.world.landscape;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the mod's own land lies and what it looks like, read from the same noises vanilla shapes its world with. As a
 * density function its value is the landscape's share of a column; the wrappers in {@link LandscapeFunctions} ask it for
 * the rest.
 *
 * <p>Vanilla seeds a density function only through the noises it holds, so the seed arrives in {@link #region} and
 * nowhere else. One instance may serve several threads: the caches hold immutable records and a lost race only means
 * computing one again.
 */
public final class Landscape implements DensityFunction, CliffColumn.Features {

    public static final MapCodec<Landscape> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("continents").forGetter(l -> l.continents),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ridges").forGetter(l -> l.ridges),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("depth").forGetter(l -> l.depth),
            DensityFunction.HOLDER_HELPER_CODEC.fieldOf("temperature").forGetter(l -> l.temperature),
            DensityFunction.NoiseHolder.CODEC.fieldOf("region").forGetter(l -> l.region)
    ).apply(instance, Landscape::new));
    private static final KeyDispatchDataCodec<Landscape> KEY_CODEC = KeyDispatchDataCodec.of(CODEC);

    /** Continentalness at which vanilla's land climbs out of the sea. */
    private static final double SHORE = -0.17;
    /** Half the span the shore's direction is read over; wider than the noise's own small wiggles. */
    private static final int REACH = 28;
    /** A gentler slope than this counts as this one, or the distance to the shore would leap on level ground. */
    private static final double FLATTEST = 0.0014;
    private static final int CACHE = 4096;
    private static final int STACK_CELL = 58;
    private static final int CAVE_CELL = 130;
    private static final double[] NO_STACK = {-1, 0};
    private static final double[] NO_CAVE = {1, 0};

    private final DensityFunction continents;
    private final DensityFunction ridges;
    private final DensityFunction depth;
    private final DensityFunction temperature;
    private final DensityFunction.NoiseHolder region;
    private final double offsetX;
    private final double offsetZ;
    private final Node[] nodes = new Node[CACHE];
    private final CliffColumn[] columns = new CliffColumn[CACHE];
    private final Cave[] caves = new Cave[64];

    public Landscape(DensityFunction continents, DensityFunction ridges, DensityFunction depth,
                     DensityFunction temperature, DensityFunction.NoiseHolder region) {
        this.continents = continents;
        this.ridges = ridges;
        this.depth = depth;
        this.temperature = temperature;
        this.region = region;
        // Two samples no player will ever stand near, blown up into an offset for the unseeded small noise.
        this.offsetX = Math.floor(region.getValue(1.5e7, 0, 3.3e6) * 1.0e6);
        this.offsetZ = Math.floor(region.getValue(-2.1e6, 0, 1.7e7) * 1.0e6);
    }

    /** The landscape behind a density function this mod wrapped, or null in a world that has none. */
    public static @Nullable Landscape of(DensityFunction function) {
        DensityFunction inner = function;
        while (inner instanceof DensityFunctions.HolderHolder holder) {
            inner = holder.function().value();
        }
        return switch (inner) {
            case Landscape landscape -> landscape;
            case LandscapeFunctions.Wrapper wrapper -> of(wrapper.landscape());
            default -> null;
        };
    }

    public CliffColumn column(int x, int z) {
        int slot = (x & 63) | (z & 63) << 6;
        CliffColumn cached = columns[slot];
        if (cached != null && cached != CliffColumn.NONE && cached.x() == x && cached.z() == z) {
            return cached;
        }
        int left = x & ~3;
        int back = z & ~3;
        double tx = (x - left) / 4.0;
        double tz = (z - back) / 4.0;
        Node a = node(left, back);
        Node b = node(left + 4, back);
        Node c = node(left, back + 4);
        Node d = node(left + 4, back + 4);
        if (a.share + b.share + c.share + d.share <= 0) {
            return CliffColumn.NONE;
        }
        a = whole(a);
        b = whole(b);
        c = whole(c);
        d = whole(d);
        CliffColumn column = CliffColumn.of(x, z, x + offsetX, z + offsetZ,
                mix(tx, tz, a.share, b.share, c.share, d.share),
                mix(tx, tz, a.coast, b.coast, c.coast, d.coast),
                mix(tx, tz, a.vanilla, b.vanilla, c.vanilla, d.vanilla), this);
        columns[slot] = column;
        return column;
    }

    private static double mix(double tx, double tz, double a, double b, double c, double d) {
        return LandNoise.lerp(tz, LandNoise.lerp(tx, a, b), LandNoise.lerp(tx, c, d));
    }

    private Node node(int x, int z) {
        int slot = (x >> 2 & 63) | (z >> 2 & 63) << 6;
        Node cached = nodes[slot];
        if (cached == null || cached.x != x || cached.z != z) {
            cached = measure(x, z);
            nodes[slot] = cached;
        }
        return cached;
    }

    private Node measure(int x, int z) {
        SinglePointContext here = new SinglePointContext(x, 0, z);
        double land = continents.compute(here) - SHORE;
        // Where the land rises fast, a place may be few blocks from the shore and yet deep inland by vanilla's measure.
        double near = 1 - LandNoise.smooth(0.14, 0.34, Math.abs(land));
        double share = near <= 0 ? 0 : near * LandNoise.smooth(-0.12, 0.12, region.getValue(x, 0, z));
        if (share > 0) {
            // Temperate climates only: no heath over a desert or a frozen sea.
            double warmth = temperature.compute(here);
            share *= LandNoise.smooth(-0.52, -0.3, warmth) * (1 - LandNoise.smooth(0.34, 0.56, warmth));
        }
        if (share > 0) {
            // Rivers keep their valleys: the cliffs step aside and the river reaches the sea.
            share *= LandNoise.smooth(0.02, 0.36, Math.abs(ridges.compute(here))
                    + 0.07 * LandNoise.at((x + offsetX) / 47, (z + offsetZ) / 47));
        }
        if (share <= 0) {
            return new Node(x, z, 0, 0, 0, 0, 0, false);
        }
        return measure(x, z, share);
    }

    /** A point without a share is not measured further, unless a neighbour has one and the blocks between are mixed. */
    private Node whole(Node node) {
        if (node.whole) {
            return node;
        }
        Node measured = measure(node.x, node.z, 0);
        nodes[(node.x >> 2 & 63) | (node.z >> 2 & 63) << 6] = measured;
        return measured;
    }

    private Node measure(int x, int z, double share) {
        SinglePointContext here = new SinglePointContext(x, 0, z);
        double land = continents.compute(here) - SHORE;
        double slopeX = (continents.compute(new SinglePointContext(x + REACH, 0, z))
                - continents.compute(new SinglePointContext(x - REACH, 0, z))) / (2 * REACH);
        double slopeZ = (continents.compute(new SinglePointContext(x, 0, z + REACH))
                - continents.compute(new SinglePointContext(x, 0, z - REACH))) / (2 * REACH);
        double slope = Math.max(FLATTEST, Math.hypot(slopeX, slopeZ));
        return new Node(x, z, share, land / slope, 128 * depth.compute(here), slopeX / slope, slopeZ / slope,
                true);
    }

    /** A point of the four-block grid; blocks between are mixed from the points around them. */
    private record Node(int x, int z, double share, double coast, double vanilla, double inlandX, double inlandZ,
                        boolean whole) {}

    @Override
    public double[] stackAt(int x, int z, double inland) {
        if (inland > 4 || inland < -75) {
            return NO_STACK;
        }
        int cellX = Math.floorDiv(x, STACK_CELL);
        int cellZ = Math.floorDiv(z, STACK_CELL);
        double best = -1;
        double height = 0;
        int seedX = (int) offsetX;
        int seedZ = (int) offsetZ;
        for (int i = cellX - 1; i <= cellX + 1; i++) {
            for (int j = cellZ - 1; j <= cellZ + 1; j++) {
                if (LandNoise.random(i + seedX, 1, j + seedZ) > 0.5) {
                    continue;
                }
                double centreX = (i + 0.15 + 0.7 * LandNoise.random(i + seedX, 2, j + seedZ)) * STACK_CELL;
                double centreZ = (j + 0.15 + 0.7 * LandNoise.random(i + seedX, 3, j + seedZ)) * STACK_CELL;
                double radius = 6 + 7 * LandNoise.random(i + seedX, 4, j + seedZ);
                double turn = Math.PI * LandNoise.random(i + seedX, 6, j + seedZ);
                double dx = x - centreX;
                double dz = z - centreZ;
                double left = radius + 3 - Math.hypot(dx * Math.cos(turn) + dz * Math.sin(turn),
                        1.7 * (dz * Math.cos(turn) - dx * Math.sin(turn)))
                        + 5 * LandNoise.at((x + offsetX) / 11, (z + offsetZ) / 11);
                if (left <= best) {
                    continue;
                }
                Node node = node((int) centreX & ~3, (int) centreZ & ~3);
                double out = CliffColumn.edge(centreX + offsetX, centreZ + offsetZ, node.coast);
                if (node.share > 0.6 && out < -radius - 3 && out > -52) {
                    best = left;
                    height = CliffColumn.SEA + (0.35 + 0.6 * LandNoise.random(i + seedX, 5, j + seedZ)) * (radius * 5.5 + 8);
                }
            }
        }
        return best > -1 ? new double[]{best, height} : NO_STACK;
    }

    @Override
    public double[] caveAt(int x, int z) {
        int cellX = Math.floorDiv(x, CAVE_CELL);
        int cellZ = Math.floorDiv(z, CAVE_CELL);
        for (int i = cellX - 1; i <= cellX + 1; i++) {
            for (int j = cellZ - 1; j <= cellZ + 1; j++) {
                Cave cave = cave(i, j);
                if (cave.length > 0) {
                    double[] room = cave.at(x, z, LandNoise.at((x + offsetX) / 8, (z + offsetZ) / 8));
                    if (room != NO_CAVE) {
                        return room;
                    }
                }
            }
        }
        return NO_CAVE;
    }

    /** Middle of the sea caves around a place, for the tools that look at them. */
    List<BlockPos> cavesNear(int x, int z, int range) {
        List<BlockPos> found = new ArrayList<>();
        for (int i = Math.floorDiv(x - range, CAVE_CELL); i <= Math.floorDiv(x + range, CAVE_CELL); i++) {
            for (int j = Math.floorDiv(z - range, CAVE_CELL); j <= Math.floorDiv(z + range, CAVE_CELL); j++) {
                Cave cave = cave(i, j);
                if (cave.length > 0) {
                    found.add(BlockPos.containing(cave.x, CliffColumn.SEA + 3, cave.z));
                }
            }
        }
        return found;
    }

    private Cave cave(int i, int j) {
        int slot = (i & 7) | (j & 7) << 3;
        Cave cached = caves[slot];
        if (cached != null && cached.i == i && cached.j == j) {
            return cached;
        }
        int seedX = (int) offsetX;
        int seedZ = (int) offsetZ;
        double x = (i + LandNoise.random(i + seedX, 11, j + seedZ)) * CAVE_CELL;
        double z = (j + LandNoise.random(i + seedX, 12, j + seedZ)) * CAVE_CELL;
        Node node = node((int) x & ~3, (int) z & ~3);
        Cave cave = new Cave(i, j, 0, 0, 0, 0, 0);
        // Wherever the point falls in the strip along the coast, the room moves to a fixed depth behind the wall.
        if (node.share > 0.6 && Math.abs(node.coast) < 110) {
            double deep = 30 + 14 * LandNoise.random(i + seedX, 13, j + seedZ);
            x += node.inlandX * (deep - node.coast);
            z += node.inlandZ * (deep - node.coast);
            Node room = node((int) x & ~3, (int) z & ~3);
            if (room.share > 0.7 && room.coast > 22 && room.coast < 60) {
                double way = wayOut(x, z, -room.inlandX, -room.inlandZ);
                if (way > 0) {
                    cave = new Cave(i, j, x, z, -room.inlandX, -room.inlandZ, way);
                }
            }
        }
        caves[slot] = cave;
        return cave;
    }

    /** Blocks from a room straight out to open water, or -1 if headlands lie across the way. */
    private double wayOut(double x, double z, double seawardX, double seawardZ) {
        for (int way = 12; way < 100; way += 4) {
            double outX = x + seawardX * way;
            double outZ = z + seawardZ * way;
            Node node = node((int) outX & ~3, (int) outZ & ~3);
            if (node.share <= 0) {
                return -1;
            }
            if (CliffColumn.edge(outX + offsetX, outZ + offsetZ, node.coast) < -14) {
                return way;
            }
        }
        return -1;
    }

    /** A sea cave: a room behind the wall, half of it dry, and a cleft that lets the sea and a boat in. */
    private record Cave(int i, int j, double x, double z, double seawardX, double seawardZ, double length) {
        private static final double ROOM = 15;

        double[] at(int blockX, int blockZ, double rough) {
            double dx = blockX - x;
            double dz = blockZ - z;
            double along = dx * seawardX + dz * seawardZ;
            double across = Math.abs(dx * seawardZ - dz * seawardX + 5 * Math.sin(along / 13)) + 1.6 * rough;
            int sea = CliffColumn.SEA;
            double floor = 1;
            double roof = 0;
            double inRoom = 1 - (dx * dx + dz * dz) / (ROOM * ROOM) - 0.25 * rough;
            if (inRoom > 0) {
                roof = sea + 3 + 13 * Math.sqrt(inRoom);
                floor = along < -1 + 4 * rough ? sea + 1 + LandNoise.clamp(-along / 6, 0, 2) : sea - 5 * inRoom;
            }
            if (along > 0 && along < length) {
                double open = 1 - across / (4.4 + 2.4 * along / length);
                if (open > 0) {
                    roof = Math.max(roof, sea + 4 + (9 + 14 * along / length) * Math.sqrt(open));
                    floor = roof > 1 && floor != 1 ? Math.min(floor, sea - 6) : sea - 6;
                }
            }
            return roof > floor ? new double[]{floor, roof} : NO_CAVE;
        }
    }

    @Override
    public double compute(FunctionContext context) {
        return column(context.blockX(), context.blockZ()).share();
    }

    @Override
    public void fillArray(double[] values, ContextProvider provider) {
        provider.fillAllDirectly(values, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new Landscape(continents.mapAll(visitor), ridges.mapAll(visitor), depth.mapAll(visitor),
                temperature.mapAll(visitor), visitor.visitNoise(region)));
    }

    @Override
    public double minValue() {
        return 0;
    }

    @Override
    public double maxValue() {
        return 1;
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        return KEY_CODEC;
    }
}
