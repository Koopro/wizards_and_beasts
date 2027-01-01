package at.koopro.wizardsandbeasts.world.landscape;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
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
    /** Near a watershed the slope runs out and the river would seem endlessly far; the ridges would end in needles. */
    private static final double FLATTEST_RIDGE = 0.0036;
    private static final int CACHE = 4096;
    /** Side of the square of columns remembered at a time; several chunks are made at once. */
    private static final int WINDOW = 128;
    private static final int STACK_CELL = 58;
    private static final int CAVE_CELL = 130;
    private static final int ISLES_CELL = 640;
    /** Around a group the sea counts as shallow, so nothing that wants the deep is built into it. */
    private static final int ISLES_SHOAL = 330;
    private static final double ISLES_CHANCE = 0.9;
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
    private final CliffColumn[] columns = new CliffColumn[WINDOW * WINDOW];
    private final Cave[] caves = new Cave[64];
    private final Isles[] isles = new Isles[64];
    private final IsleColumn[] isleColumns = new IsleColumn[WINDOW * WINDOW];
    /** Columns known to hold no cliff and no island. The rock is asked for block by block, so finding out again is dear. */
    private final long[] noCliff = unknown();
    private final long[] noIsle = unknown();
    private final long[] noGlen = unknown();
    private final Highlands highlands;
    private final GlenNode[] glenNodes = new GlenNode[CACHE];
    private final GlenColumn[] glenColumns = new GlenColumn[WINDOW * WINDOW];
    private final long[] noGorge = unknown();
    private final GlenNode[] gorgeNodes = new GlenNode[CACHE];
    private final GorgeColumn[] gorgeColumns = new GorgeColumn[WINDOW * WINDOW];
    private final Gorges.Crossing[] crossings = new Gorges.Crossing[64];
    private final long[] noForest = unknown();
    private final GlenNode[] forestNodes = new GlenNode[CACHE];
    private final ForestColumn[] forestColumns = new ForestColumn[WINDOW * WINDOW];
    private final AncientForest.Glade[] glades = new AncientForest.Glade[64];
    private final long[] vanillaAt = unknown();
    private final double[] vanillaNodes = new double[CACHE];
    private final CavernColumn[] cavernColumns = new CavernColumn[WINDOW * WINDOW];
    private final long[] noCavern = unknown();
    private final Caverns.Cavern[] caverns = new Caverns.Cavern[64];
    private final CauldronColumn[] cauldronColumns = new CauldronColumn[WINDOW * WINDOW];
    private final Cauldrons.Cauldron[] cauldrons = new Cauldrons.Cauldron[16];
    private final Highlands.Corrie[] corries = new Highlands.Corrie[64];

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
        this.highlands = new Highlands(offsetX, offsetZ);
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
        int slot = slot(x, z);
        CliffColumn cached = columns[slot];
        if (cached != null && cached != CliffColumn.NONE && cached.x() == x && cached.z() == z) {
            return cached;
        }
        long key = key(x, z);
        if (noCliff[slot] == key) {
            return CliffColumn.NONE;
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
            noCliff[slot] = key;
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
        if (column == CliffColumn.NONE) {
            noCliff[slot] = key;
        } else {
            columns[slot] = column;
        }
        return column;
    }

    private static int slot(int x, int z) {
        return (x & WINDOW - 1) + (z & WINDOW - 1) * WINDOW;
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xffffffffL;
    }

    private static long[] unknown() {
        long[] keys = new long[WINDOW * WINDOW];
        Arrays.fill(keys, Long.MIN_VALUE);
        return keys;
    }

    /** The rock islands in this column. They lie out at sea, where no cliff reaches. */
    public IsleColumn isle(int x, int z) {
        Isles group = isles(Math.floorDiv(x, ISLES_CELL), Math.floorDiv(z, ISLES_CELL));
        if (group.isEmpty() || Math.abs(x - group.x) > Isles.REACH || Math.abs(z - group.z) > Isles.REACH) {
            return IsleColumn.NONE;
        }
        int slot = slot(x, z);
        if (noIsle[slot] == key(x, z)) {
            return IsleColumn.NONE;
        }
        IsleColumn cached = isleColumns[slot];
        if (cached == null || cached.x() != x || cached.z() != z) {
            cached = group.column(x, z, x + offsetX, z + offsetZ);
            if (cached == IsleColumn.NONE) {
                noIsle[slot] = key(x, z);
            } else {
                isleColumns[slot] = cached;
            }
        }
        return cached;
    }

    /** Whether a group of islands is near enough that the sea counts as shallow. */
    boolean shoal(int x, int z) {
        for (int i = Math.floorDiv(x - ISLES_SHOAL, ISLES_CELL); i <= Math.floorDiv(x + ISLES_SHOAL, ISLES_CELL); i++) {
            for (int j = Math.floorDiv(z - ISLES_SHOAL, ISLES_CELL); j <= Math.floorDiv(z + ISLES_SHOAL, ISLES_CELL); j++) {
                Isles group = isles(i, j);
                if (!group.isEmpty() && Math.hypot(x - group.x, z - group.z) < ISLES_SHOAL) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Middle of the island groups around a place, for tests and tools. */
    public List<BlockPos> islesNear(int x, int z, int range) {
        List<BlockPos> found = new ArrayList<>();
        for (int i = Math.floorDiv(x - range, ISLES_CELL); i <= Math.floorDiv(x + range, ISLES_CELL); i++) {
            for (int j = Math.floorDiv(z - range, ISLES_CELL); j <= Math.floorDiv(z + range, ISLES_CELL); j++) {
                Isles group = isles(i, j);
                if (!group.isEmpty()) {
                    found.add(BlockPos.containing(group.x, CliffColumn.SEA, group.z));
                }
            }
        }
        return found;
    }

    /** The group whose cell this place lies in, for the tools. */
    Isles islesAt(int x, int z) {
        return isles(Math.floorDiv(x, ISLES_CELL), Math.floorDiv(z, ISLES_CELL));
    }

    private Isles isles(int i, int j) {
        int slot = (i & 7) | (j & 7) << 3;
        Isles cached = isles[slot];
        if (cached == null || cached.cellX != i || cached.cellZ != j) {
            cached = findIsles(i, j);
            isles[slot] = cached;
        }
        return cached;
    }

    /** A cell holds a group if one of a few places in its middle has open, temperate sea all around. */
    private Isles findIsles(int i, int j) {
        int seed = LandNoise.hash(i + (int) offsetX, 21, j + (int) offsetZ);
        if (LandNoise.random(seed, 0, 21) < ISLES_CHANCE) {
            for (int attempt = 1; attempt < 12; attempt++) {
                double x = Math.floor((i + 0.35 + 0.3 * LandNoise.random(seed, attempt, 22)) * ISLES_CELL);
                double z = Math.floor((j + 0.35 + 0.3 * LandNoise.random(seed, attempt, 23)) * ISLES_CELL);
                if (openSea((int) x, (int) z)) {
                    return Isles.draw(i, j, x, z, seed);
                }
            }
        }
        return Isles.empty(i, j);
    }

    private boolean openSea(int x, int z) {
        double warmth = temperature.compute(new SinglePointContext(x, 0, z));
        if (warmth < -0.4 || warmth > 0.45) {
            return false;
        }
        for (int ring = 0; ring <= Isles.REACH; ring += 43) {
            for (int side = 0; side < (ring == 0 ? 1 : 12); side++) {
                SinglePointContext at = new SinglePointContext((int) (x + ring * Math.cos(side * Math.PI / 6)), 0,
                        (int) (z + ring * Math.sin(side * Math.PI / 6)));
                // Further out a rock may well stand before a shore, as long as it is no cliff.
                if (128 * depth.compute(at) > CliffColumn.SEA + (ring < 150 ? -10 : 6) || column(at.blockX(), at.blockZ()) != CliffColumn.NONE) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The highlands in this column. They lie far inland, where no cliff reaches. */
    public GlenColumn glen(int x, int z) {
        int slot = slot(x, z);
        long key = key(x, z);
        if (noGlen[slot] == key) {
            return GlenColumn.NONE;
        }
        GlenColumn cached = glenColumns[slot];
        if (cached != null && cached.x() == x && cached.z() == z) {
            return cached;
        }
        int left = x & ~3;
        int back = z & ~3;
        double tx = (x - left) / 4.0;
        double tz = (z - back) / 4.0;
        GlenNode a = glenNode(left, back);
        GlenNode b = glenNode(left + 4, back);
        GlenNode c = glenNode(left, back + 4);
        GlenNode d = glenNode(left + 4, back + 4);
        double share = mix(tx, tz, a.share, b.share, c.share, d.share);
        if (share <= 0) {
            noGlen[slot] = key;
            return GlenColumn.NONE;
        }
        a = whole(a, glenNodes);
        b = whole(b, glenNodes);
        c = whole(c, glenNodes);
        d = whole(d, glenNodes);
        GlenColumn column = highlands.column(x, z, x + offsetX, z + offsetZ, share,
                mix(tx, tz, a.river, b.river, c.river, d.river),
                mix(tx, tz, a.vanilla, b.vanilla, c.vanilla, d.vanilla), corrie(x, z));
        glenColumns[slot] = column;
        return column;
    }

    /** A point of the highlands' grid; {@code river} is the signed distance to the middle of vanilla's river. */
    private record GlenNode(int x, int z, double share, double river, double vanilla, boolean whole) {}

    private GlenNode glenNode(int x, int z) {
        int slot = (x >> 2 & 63) | (z >> 2 & 63) << 6;
        GlenNode cached = glenNodes[slot];
        if (cached == null || cached.x != x || cached.z != z) {
            double share = inland(Highlands.region(x + offsetX, z + offsetZ), x, z, 0.34, 0.5);
            cached = share > 0 ? measureGlen(x, z, share) : new GlenNode(x, z, 0, 0, 0, false);
            glenNodes[slot] = cached;
        }
        return cached;
    }

    /** What is left of a region's share after coast and climate. */
    private double inland(double share, int x, int z, double from, double to) {
        if (share <= 0) {
            return 0;
        }
        // A cauldron stands alone, and so does the hill over an underground lake.
        share *= (1 - LandNoise.smooth(0, 0.4, cauldronShare(x, z))) * (1 - LandNoise.smooth(0, 0.4, cavernShare(x, z)));
        if (share <= 0) {
            return 0;
        }
        SinglePointContext here = new SinglePointContext(x, 0, z);
        double warmth = temperature.compute(here);
        return share * LandNoise.smooth(from, to, continents.compute(here) - SHORE)
                * LandNoise.smooth(-0.55, -0.35, warmth) * (1 - LandNoise.smooth(0.2, 0.42, warmth));
    }

    /** The gorge in this column. Its region never touches the highlands'. */
    public GorgeColumn gorge(int x, int z) {
        int slot = slot(x, z);
        long key = key(x, z);
        if (noGorge[slot] == key) {
            return GorgeColumn.NONE;
        }
        GorgeColumn cached = gorgeColumns[slot];
        if (cached != null && cached.x() == x && cached.z() == z) {
            return cached;
        }
        int left = x & ~3;
        int back = z & ~3;
        double tx = (x - left) / 4.0;
        double tz = (z - back) / 4.0;
        GlenNode a = gorgeNode(left, back);
        GlenNode b = gorgeNode(left + 4, back);
        GlenNode c = gorgeNode(left, back + 4);
        GlenNode d = gorgeNode(left + 4, back + 4);
        double share = mix(tx, tz, a.share, b.share, c.share, d.share);
        if (share <= 0) {
            noGorge[slot] = key;
            return GorgeColumn.NONE;
        }
        a = whole(a, gorgeNodes);
        b = whole(b, gorgeNodes);
        c = whole(c, gorgeNodes);
        d = whole(d, gorgeNodes);
        double river = mix(tx, tz, a.river, b.river, c.river, d.river);
        GorgeColumn column = Gorges.column(x, z, x + offsetX, z + offsetZ, share, river,
                mix(tx, tz, a.vanilla, b.vanilla, c.vanilla, d.vanilla),
                Math.abs(river) < GorgeColumn.WIDEST + 8 ? crossing(x, z) : null);
        gorgeColumns[slot] = column;
        return column;
    }

    private GlenNode gorgeNode(int x, int z) {
        int slot = (x >> 2 & 63) | (z >> 2 & 63) << 6;
        GlenNode cached = gorgeNodes[slot];
        if (cached == null || cached.x != x || cached.z != z) {
            double share = inland(Gorges.region(x + offsetX, z + offsetZ), x, z, 0.34, 0.5);
            cached = share > 0 ? measureGlen(x, z, share) : new GlenNode(x, z, 0, 0, 0, false);
            if (share > 0) {
                cached = new GlenNode(x, z, share * Gorges.near(x + offsetX, z + offsetZ, cached.river), cached.river, cached.vanilla, true);
            }
            gorgeNodes[slot] = cached;
        }
        return cached;
    }

    /** The mountain cauldron in this column. */
    public CauldronColumn cauldron(int x, int z) {
        int slot = slot(x, z);
        CauldronColumn cached = cauldronColumns[slot];
        if (cached != null && cached.x() == x && cached.z() == z) {
            return cached;
        }
        Cauldrons.Cauldron cauldron = cauldronIn(Math.floorDiv(x, Cauldrons.CELL), Math.floorDiv(z, Cauldrons.CELL));
        if (!cauldron.exists() || Math.hypot(x - cauldron.x(), z - cauldron.z()) > Cauldrons.foot() + 50) {
            return CauldronColumn.NONE;
        }
        double noiseX = x + offsetX;
        double noiseZ = z + offsetZ;
        double ring = cauldron.ring(cauldron.along(x, z), cauldron.across(x, z), noiseX, noiseZ);
        double share = cauldron.share(ring, noiseX, noiseZ);
        if (share <= 0) {
            return CauldronColumn.NONE;
        }
        CauldronColumn column = Cauldrons.column(cauldron, x, z, noiseX, noiseZ, ring, share, vanilla(x, z));
        cauldronColumns[slot] = column;
        return column;
    }

    private double vanilla(int x, int z) {
        int left = x & ~3;
        int back = z & ~3;
        return mix((x - left) / 4.0, (z - back) / 4.0, vanillaNode(left, back), vanillaNode(left + 4, back),
                vanillaNode(left, back + 4), vanillaNode(left + 4, back + 4));
    }

    private double vanillaNode(int x, int z) {
        int slot = (x >> 2 & 63) | (z >> 2 & 63) << 6;
        long key = key(x, z);
        if (vanillaAt[slot] != key) {
            vanillaNodes[slot] = 128 * depth.compute(new SinglePointContext(x, 0, z));
            vanillaAt[slot] = key;
        }
        return vanillaNodes[slot];
    }

    private double cauldronShare(int x, int z) {
        Cauldrons.Cauldron cauldron = cauldronIn(Math.floorDiv(x, Cauldrons.CELL), Math.floorDiv(z, Cauldrons.CELL));
        if (!cauldron.exists() || Math.hypot(x - cauldron.x(), z - cauldron.z()) > Cauldrons.foot() + 50) {
            return 0;
        }
        return cauldron.share(cauldron.ring(cauldron.along(x, z), cauldron.across(x, z), x + offsetX, z + offsetZ), x + offsetX, z + offsetZ);
    }

    /** The cauldron of a cell, if one of some places in its middle is broad, dry land without a river. */
    private Cauldrons.Cauldron cauldronIn(int i, int j) {
        int slot = (i & 3) | (j & 3) << 2;
        Cauldrons.Cauldron cached = cauldrons[slot];
        if (cached != null && cached.cellX() == i && cached.cellZ() == j) {
            return cached;
        }
        Cauldrons.Cauldron found = Cauldrons.Cauldron.none(i, j);
        int seed = seedOf(i, j);
        for (int attempt = 0; attempt < 24 && !found.exists(); attempt++) {
            int x = (int) ((i + 0.2 + 0.6 * LandNoise.random(seed, attempt, 81)) * Cauldrons.CELL);
            int z = (int) ((j + 0.2 + 0.6 * LandNoise.random(seed, attempt, 82)) * Cauldrons.CELL);
            found = cauldronAt(i, j, x, z, seed | 1);
        }
        cauldrons[slot] = found;
        return found;
    }

    /** A mountain at this place, turned so that its way in starts on the lowest land around; none if no turn suits. */
    private Cauldrons.Cauldron cauldronAt(int i, int j, int x, int z, int seed) {
        Cauldrons.Cauldron best = Cauldrons.Cauldron.none(i, j);
        if (!firm(x, z)) {
            return best;
        }
        double lowest = 100;
        for (int turn = 0; turn < 12; turn++) {
            double outX = Math.cos(turn * Math.PI / 6);
            double outZ = Math.sin(turn * Math.PI / 6);
            Cauldrons.Cauldron turned = new Cauldrons.Cauldron(i, j, x, z, outX, outZ, seed);
            double start = vanilla(turned.startX(), turned.startZ());
            if (start < lowest && start > CliffColumn.SEA + 3 && firm(x, z, outX, outZ)) {
                lowest = start;
                best = turned;
            }
        }
        return best;
    }

    private boolean firm(int x, int z, double outX, double outZ) {
        for (int ring = 90; ring <= 180; ring += 90) {
            for (int k = 0; k < 12; k++) {
                double along = Math.cos(k * Math.PI / 6) * ring * 1.55;
                double across = Math.sin(k * Math.PI / 6) * ring * 0.92;
                if (!firm((int) (x + along * outX - across * outZ), (int) (z + along * outZ + across * outX))) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Temperate land well away from the coast, from a river and from vanilla's own high mountains. */
    private boolean firm(int x, int z) {
        SinglePointContext here = new SinglePointContext(x, 0, z);
        double warmth = temperature.compute(here);
        return continents.compute(here) - SHORE > 0.24 && warmth > -0.6 && warmth < 0.35 && Math.abs(ridge(x, z)) > 0.05
                && 128 * depth.compute(here) < 150;
    }

    /** Middle of the cauldrons around a place, for tests and tools. */
    public List<BlockPos> cauldronsNear(int x, int z, int range) {
        List<BlockPos> found = new ArrayList<>();
        for (int i = Math.floorDiv(x - range, Cauldrons.CELL); i <= Math.floorDiv(x + range, Cauldrons.CELL); i++) {
            for (int j = Math.floorDiv(z - range, Cauldrons.CELL); j <= Math.floorDiv(z + range, Cauldrons.CELL); j++) {
                Cauldrons.Cauldron cauldron = cauldronIn(i, j);
                if (cauldron.exists()) {
                    found.add(BlockPos.containing(cauldron.x(), Cauldrons.LEVEL + 1, cauldron.z()));
                }
            }
        }
        return found;
    }

    /** Where the way into the cauldron around a place starts, outside at the foot of the mountain. */
    public BlockPos wayIn(BlockPos middle) {
        Cauldrons.Cauldron cauldron = cauldronIn(Math.floorDiv(middle.getX(), Cauldrons.CELL), Math.floorDiv(middle.getZ(), Cauldrons.CELL));
        return new BlockPos(cauldron.startX(), (int) Math.floor(vanilla(cauldron.startX(), cauldron.startZ())), cauldron.startZ());
    }

    /** The underground lake in this column, with its hill and its ways in. */
    public CavernColumn cavern(int x, int z) {
        int slot = slot(x, z);
        CavernColumn cached = cavernColumns[slot];
        if (cached != null && cached.x() == x && cached.z() == z) {
            return cached;
        }
        Caverns.Cavern cavern = noCavern[slot] == key(x, z) ? null : cavernNear(x, z);
        if (cavern == null) {
            return CavernColumn.NONE;
        }
        double noiseX = x + offsetX;
        double noiseZ = z + offsetZ;
        double along = cavern.along(x, z);
        double across = cavern.across(x, z);
        double ring = cavern.ring(along, across, noiseX, noiseZ);
        double share = cavern.share(ring, along, across, noiseX, noiseZ, vanilla(x, z));
        if (share <= 0 && !(along > 0 && along < cavern.water() + 20 && Math.abs(across) < 40)) {
            noCavern[slot] = key(x, z);
            return CavernColumn.NONE;
        }
        CliffColumn cliff = column(x, z);
        // Where cliffs already stand higher than the hill, the lake lies under them.
        double ground = cliff == CliffColumn.NONE || cliff.inland() <= 0 ? vanilla(x, z) : LandNoise.lerp(cliff.share(), cliff.vanilla(), cliff.top());
        CavernColumn column = Caverns.column(cavern, x, z, noiseX, noiseZ, ring, share, ground);
        cavernColumns[slot] = column;
        return column;
    }

    private Caverns.@Nullable Cavern cavernNear(int x, int z) {
        Caverns.Cavern cavern = cavernIn(Math.floorDiv(x, Caverns.CELL), Math.floorDiv(z, Caverns.CELL));
        return cavern.exists() && Math.hypot(x - cavern.x(), z - cavern.z()) < Caverns.FARTHEST_WATER + 30 ? cavern : null;
    }

    private double cavernShare(int x, int z) {
        Caverns.Cavern cavern = cavernNear(x, z);
        if (cavern == null) {
            return 0;
        }
        double along = cavern.along(x, z);
        double across = cavern.across(x, z);
        double ring = cavern.ring(along, across, x + offsetX, z + offsetZ);
        return cavern.share(ring, along, across, x + offsetX, z + offsetZ, vanilla(x, z));
    }

    /** The lake of a cell, if one of some places in its middle is dry land with open water in reach. */
    private Caverns.Cavern cavernIn(int i, int j) {
        int slot = (i & 7) | (j & 7) << 3;
        Caverns.Cavern cached = caverns[slot];
        if (cached != null && cached.cellX() == i && cached.cellZ() == j) {
            return cached;
        }
        Caverns.Cavern found = Caverns.Cavern.none(i, j);
        int seed = seedOf(i, j);
        for (int attempt = 0; attempt < 24 && !found.exists(); attempt++) {
            int x = (int) ((i + 0.22 + 0.56 * LandNoise.random(seed, attempt, 91)) * Caverns.CELL);
            int z = (int) ((j + 0.22 + 0.56 * LandNoise.random(seed, attempt, 92)) * Caverns.CELL);
            if (LandNoise.random(seed, 0, 93) < 0.7) {
                found = cavernAt(i, j, x, z, seed | 1);
            }
        }
        caverns[slot] = found;
        return found;
    }

    /** A lake at this place, turned to the nearest open water that suits. */
    private Caverns.Cavern cavernAt(int i, int j, int x, int z, int seed) {
        Caverns.Cavern none = Caverns.Cavern.none(i, j);
        if (!dry(x, z) || besideCauldron(x, z)) {
            return none;
        }
        // Wide water first, a river will do.
        for (int wide = 60; wide >= 12; wide -= 48) {
            for (int away = 190; away < Caverns.FARTHEST_WATER - 20; away += 15) {
                for (int turn = 0; turn < 24; turn++) {
                    double outX = Math.cos(turn * Math.PI / 12);
                    double outZ = Math.sin(turn * Math.PI / 12);
                    if (vanilla((int) (x + outX * away), (int) (z + outZ * away)) < 55
                            && vanilla((int) (x + outX * (away + 12)), (int) (z + outZ * (away + 12))) < 56
                            && vanilla((int) (x + outX * (away + wide)), (int) (z + outZ * (away + wide))) < 56 && dryAround(x, z, outX, outZ)) {
                        return new Caverns.Cavern(i, j, x, z, outX, outZ, away, seed);
                    }
                }
            }
        }
        return none;
    }

    private boolean dryAround(int x, int z, double outX, double outZ) {
        for (int k = 0; k < 12; k++) {
            double along = Math.cos(k * Math.PI / 6) * Caverns.LONG;
            double across = Math.sin(k * Math.PI / 6) * Caverns.WIDE;
            double near = vanilla((int) (x + 1.25 * (along * outX - across * outZ)), (int) (z + 1.25 * (along * outZ + across * outX)));
            double far = vanilla((int) (x + 2.2 * (along * outX - across * outZ)), (int) (z + 2.2 * (along * outZ + across * outX)));
            if (near < 58 || near > 110 || far > 122) {
                return false;
            }
        }
        return true;
    }

    private boolean besideCauldron(int x, int z) {
        for (int k = 0; k < 9; k++) {
            int besideX = x + (k % 3 - 1) * 900;
            int besideZ = z + (k / 3 - 1) * 900;
            Cauldrons.Cauldron cauldron = cauldronIn(Math.floorDiv(besideX, Cauldrons.CELL), Math.floorDiv(besideZ, Cauldrons.CELL));
            if (cauldron.exists() && Math.hypot(cauldron.x() - x, cauldron.z() - z) < 900) {
                return true;
            }
        }
        return false;
    }

    private boolean dry(int x, int z) {
        double warmth = temperature.compute(new SinglePointContext(x, 0, z));
        double height = vanilla(x, z);
        return warmth > -0.5 && warmth < 0.4 && height > 64 && height < 108;
    }

    /** Middle of the underground lakes around a place, for tests and tools. */
    public List<BlockPos> cavernsNear(int x, int z, int range) {
        List<BlockPos> found = new ArrayList<>();
        for (int i = Math.floorDiv(x - range, Caverns.CELL); i <= Math.floorDiv(x + range, Caverns.CELL); i++) {
            for (int j = Math.floorDiv(z - range, Caverns.CELL); j <= Math.floorDiv(z + range, Caverns.CELL); j++) {
                Caverns.Cavern cavern = cavernIn(i, j);
                if (cavern.exists()) {
                    found.add(BlockPos.containing(cavern.x(), CliffColumn.SEA, cavern.z()));
                }
            }
        }
        return found;
    }

    /** Where water springs from the wall of the light shaft: three blocks side by side, in two lakes of three. */
    List<BlockPos> shaftSprings(int x, int z) {
        Caverns.Cavern cavern = cavernNear(x, z);
        if (cavern == null || LandNoise.random(cavern.seed(), 0, 94) > 0.67
                || Math.abs(cavern.along(x, z) - Caverns.SHAFT_ALONG) > 40 || Math.abs(cavern.across(x, z) - Caverns.SHAFT_ACROSS) > 40) {
            return List.of();
        }
        BlockPos middle = BlockPos.containing(cavern.x(), CliffColumn.SEA, cavern.z());
        int y = CavernColumn.SHAFT_LEVEL + 6;
        List<BlockPos> springs = new ArrayList<>();
        for (int side = -1; side <= 1; side++) {
            for (int out = 0; out < 18; out++) {
                BlockPos pos = inCavern(middle, (int) Caverns.SHAFT_ALONG + out, y, (int) Caverns.SHAFT_ACROSS + side);
                if (!cavern(pos.getX(), pos.getZ()).open(y)) {
                    springs.add(pos);
                    break;
                }
            }
        }
        return springs;
    }

    /** The open water the lake around a place is joined to. */
    public BlockPos openWater(BlockPos middle) {
        Caverns.Cavern cavern = cavernIn(Math.floorDiv(middle.getX(), Caverns.CELL), Math.floorDiv(middle.getZ(), Caverns.CELL));
        return BlockPos.containing(cavern.x() + cavern.outX() * cavern.water(), CliffColumn.SEA, cavern.z() + cavern.outZ() * cavern.water());
    }

    /** Dry ground in the hall, where the passage from the hillside comes in. */
    public BlockPos landing(BlockPos middle) {
        return inCavern(middle, (int) Caverns.passage(Caverns.LANDING), CliffColumn.SEA + 2, (int) Caverns.LANDING);
    }

    /** The middle of the light shaft. */
    public BlockPos shaft(BlockPos middle) {
        return inCavern(middle, (int) Caverns.SHAFT_ALONG, CavernColumn.SHAFT_LEVEL, (int) Caverns.SHAFT_ACROSS);
    }

    /** A block of the hall given along and across it, for tests and tools. */
    public BlockPos inCavern(BlockPos middle, int along, int y, int across) {
        Caverns.Cavern cavern = cavernIn(Math.floorDiv(middle.getX(), Caverns.CELL), Math.floorDiv(middle.getZ(), Caverns.CELL));
        return BlockPos.containing(cavern.x() + along * cavern.outX() - across * cavern.outZ(), y,
                cavern.z() + along * cavern.outZ() + across * cavern.outX());
    }

    /** The ancient forest in this column. It keeps to where neither highlands nor gorges lie, and off vanilla's rivers. */
    public ForestColumn forest(int x, int z) {
        int slot = slot(x, z);
        long key = key(x, z);
        if (noForest[slot] == key) {
            return ForestColumn.NONE;
        }
        ForestColumn cached = forestColumns[slot];
        if (cached != null && cached.x() == x && cached.z() == z) {
            return cached;
        }
        int left = x & ~3;
        int back = z & ~3;
        double tx = (x - left) / 4.0;
        double tz = (z - back) / 4.0;
        GlenNode a = forestNode(left, back);
        GlenNode b = forestNode(left + 4, back);
        GlenNode c = forestNode(left, back + 4);
        GlenNode d = forestNode(left + 4, back + 4);
        double share = mix(tx, tz, a.share, b.share, c.share, d.share);
        if (share <= 0) {
            noForest[slot] = key;
            return ForestColumn.NONE;
        }
        ForestColumn column = AncientForest.column(x, z, x + offsetX, z + offsetZ, share,
                mix(tx, tz, whole(a, forestNodes).vanilla, whole(b, forestNodes).vanilla, whole(c, forestNodes).vanilla,
                        whole(d, forestNodes).vanilla), glade(x, z));
        if (column.water() > 0 && !(banked(x + 1, z) && banked(x - 1, z) && banked(x, z + 1) && banked(x, z - 1))) {
            column = column.dry();
        }
        forestColumns[slot] = column;
        return column;
    }

    private boolean banked(int x, int z) {
        int left = x & ~3;
        int back = z & ~3;
        double share = mix((x - left) / 4.0, (z - back) / 4.0, forestNode(left, back).share, forestNode(left + 4, back).share,
                forestNode(left, back + 4).share, forestNode(left + 4, back + 4).share);
        return AncientForest.banked(share, AncientForest.brook(x + offsetX, z + offsetZ));
    }

    private GlenNode forestNode(int x, int z) {
        int slot = (x >> 2 & 63) | (z >> 2 & 63) << 6;
        GlenNode cached = forestNodes[slot];
        if (cached == null || cached.x != x || cached.z != z) {
            double share = inland(AncientForest.region(x + offsetX, z + offsetZ), x, z, 0.12, 0.24);
            if (share > 0) {
                share *= LandNoise.smooth(0.05, 0.14, Math.abs(ridge(x, z))) * (1 - LandNoise.smooth(0, 0.2, gorgeNode(x, z).share))
                        * (1 - LandNoise.smooth(0, 0.2, glenNode(x, z).share));
            }
            double vanilla = share > 0 ? 128 * depth.compute(new SinglePointContext(x, 0, z)) : 0;
            // No old wood high up on a mountain.
            share *= 1 - LandNoise.smooth(100, 165, vanilla);
            cached = new GlenNode(x, z, share, 0, vanilla, share > 0);
            forestNodes[slot] = cached;
        }
        return cached;
    }

    /** The glade near a place, or null. */
    AncientForest.@Nullable Glade glade(int x, int z) {
        int i = Math.floorDiv(x, AncientForest.GLADE_CELL);
        int j = Math.floorDiv(z, AncientForest.GLADE_CELL);
        int slot = (i & 7) | (j & 7) << 3;
        AncientForest.Glade cached = glades[slot];
        if (cached == null || cached.cellX() != i || cached.cellZ() != j) {
            cached = new AncientForest.Glade(i, j, 0, 0, 0);
            int seed = seedOf(i, j);
            for (int attempt = 0; attempt < 5 && cached.radius() == 0; attempt++) {
                int midX = (int) ((i + 0.4 + 0.2 * LandNoise.random(seed, attempt, 73)) * AncientForest.GLADE_CELL);
                int midZ = (int) ((j + 0.4 + 0.2 * LandNoise.random(seed, attempt, 74)) * AncientForest.GLADE_CELL);
                if (LandNoise.random(seed, 9, 75) < 0.75 && forestNode(midX & ~3, midZ & ~3).share > 0.95
                        && AncientForest.brook(midX + offsetX, midZ + offsetZ) > 30) {
                    cached = new AncientForest.Glade(i, j, midX, midZ, 15 + 11 * LandNoise.random(seed, 8, 75));
                }
            }
            glades[slot] = cached;
        }
        return cached.reaches(x, z) ? cached : null;
    }

    /** A number of its own for every cell of some grid in this world. */
    int seedOf(int i, int j) {
        return LandNoise.hash(i + (int) offsetX, 77, j + (int) offsetZ);
    }

    /** Middle of the glades around a place, for tests and tools. */
    public List<BlockPos> gladesNear(int x, int z, int range) {
        List<BlockPos> found = new ArrayList<>();
        for (int atX = x - range + AncientForest.GLADE_CELL / 2; atX < x + range; atX += AncientForest.GLADE_CELL) {
            for (int atZ = z - range + AncientForest.GLADE_CELL / 2; atZ < z + range; atZ += AncientForest.GLADE_CELL) {
                int midX = (Math.floorDiv(atX, AncientForest.GLADE_CELL) * 2 + 1) * AncientForest.GLADE_CELL / 2;
                int midZ = (Math.floorDiv(atZ, AncientForest.GLADE_CELL) * 2 + 1) * AncientForest.GLADE_CELL / 2;
                AncientForest.Glade glade = glade(midX, midZ);
                if (glade != null) {
                    found.add(BlockPos.containing(glade.x(), forest((int) glade.x(), (int) glade.z()).top(), glade.z()));
                }
            }
        }
        return found;
    }

    /** The nearest natural bridge whose stretch of river this place may lie on. */
    private Gorges.@Nullable Crossing crossing(int x, int z) {
        Gorges.Crossing nearest = null;
        double best = 60;
        int cellX = Math.floorDiv(x, Gorges.CELL);
        int cellZ = Math.floorDiv(z, Gorges.CELL);
        for (int i = cellX - 1; i <= cellX + 1; i++) {
            for (int j = cellZ - 1; j <= cellZ + 1; j++) {
                Gorges.Crossing crossing = crossingIn(i, j);
                double away = crossing.distance(x, z);
                if (away < best) {
                    best = away;
                    nearest = crossing;
                }
            }
        }
        return nearest;
    }

    private Gorges.Crossing crossingIn(int i, int j) {
        int slot = (i & 7) | (j & 7) << 3;
        Gorges.Crossing cached = crossings[slot];
        if (cached != null && cached.cellX() == i && cached.cellZ() == j) {
            return cached;
        }
        Gorges.Crossing found = Gorges.Crossing.none(i, j);
        int seedX = i + (int) offsetX;
        int seedZ = j + (int) offsetZ;
        for (int attempt = 0; attempt < 24 && found.line().length < 28; attempt++) {
            double[] at = {(i + Gorges.chance(seedX, seedZ, 2 * attempt)) * Gorges.CELL,
                    (j + Gorges.chance(seedX, seedZ, 2 * attempt + 1)) * Gorges.CELL};
            if (gorgeNode((int) at[0] & ~3, (int) at[1] & ~3).share <= 0 || !toRiver(at)) {
                continue;
            }
            // Bridges of two cells keep their distance.
            double inX = at[0] / Gorges.CELL - i;
            double inZ = at[1] / Gorges.CELL - j;
            if (inX < 0.15 || inX > 0.85 || inZ < 0.15 || inZ > 0.85) {
                continue;
            }
            double[] down = follow(at, 1);
            double[] up = follow(at, -1);
            double[] line = down.length > up.length ? down : up;
            // The longer the gorge goes on, the gentler the path down; a short one only does if there is no better.
            if (line.length > found.line().length) {
                found = new Gorges.Crossing(i, j, line, Gorges.chance(seedX, seedZ, 91) < 0.5 ? 1 : -1);
            }
        }
        crossings[slot] = found;
        return found;
    }

    /** Points along the river, the first one step behind the start, as far as the gorge is whole. */
    private double[] follow(double[] start, int way) {
        double[] line = new double[2 * 18];
        double[] at = start.clone();
        double[] slope = riverSlope(at[0], at[1]);
        double length = Math.hypot(slope[0], slope[1]);
        double headX = -slope[1] / length * way;
        double headZ = slope[0] / length * way;
        line[0] = at[0] - headX * Gorges.STEP;
        line[1] = at[1] - headZ * Gorges.STEP;
        line[2] = at[0];
        line[3] = at[1];
        int points = 2;
        while (points < 18) {
            double[] next = {at[0] + headX * Gorges.STEP, at[1] + headZ * Gorges.STEP};
            if (!toRiver(next) || Math.hypot(next[0] - at[0], next[1] - at[1]) > 2.2 * Gorges.STEP) {
                break;
            }
            if (points > 4 && Math.hypot(next[0] - line[2 * points - 8], next[1] - line[2 * points - 7]) < 2.4 * Gorges.STEP) {
                // The river turns back on itself.
                break;
            }
            double step = Math.hypot(next[0] - at[0], next[1] - at[1]);
            headX = (next[0] - at[0]) / step;
            headZ = (next[1] - at[1]) / step;
            at = next;
            line[2 * points] = at[0];
            line[2 * points + 1] = at[1];
            points++;
        }
        // Too short for a path down to the water.
        return points < 11 ? new double[0] : Arrays.copyOf(line, 2 * points);
    }

    /** Moves a place to the middle of the river next to it; false where the gorge is not whole. */
    private boolean toRiver(double[] at) {
        for (int i = 0; i < 6; i++) {
            double[] slope = riverSlope(at[0], at[1]);
            double steep = slope[0] * slope[0] + slope[1] * slope[1];
            if (steep < FLATTEST_RIDGE * FLATTEST_RIDGE) {
                return false;
            }
            double off = ridge((int) at[0], (int) at[1]);
            at[0] -= LandNoise.clamp(off * slope[0] / steep, -60, 60);
            at[1] -= LandNoise.clamp(off * slope[1] / steep, -60, 60);
        }
        GlenNode node = gorgeNode((int) at[0] & ~3, (int) at[1] & ~3);
        return node.share > 0.9 && Math.abs(node.river) < 8;
    }

    private double[] riverSlope(double x, double z) {
        int blockX = (int) x;
        int blockZ = (int) z;
        return new double[]{(ridge(blockX + 8, blockZ) - ridge(blockX - 8, blockZ)) / 16, (ridge(blockX, blockZ + 8) - ridge(blockX, blockZ - 8)) / 16};
    }

    /** The river's line from the bridge next to a place, for the tools; empty where there is none. */
    public double[] riverLine(int x, int z) {
        Gorges.Crossing crossing = crossing(x, z);
        return crossing == null ? new double[0] : crossing.line();
    }

    /** The natural bridges around a place, for tests and tools. */
    public List<BlockPos> bridgesNear(int x, int z, int range) {
        List<BlockPos> found = new ArrayList<>();
        for (int i = Math.floorDiv(x - range, Gorges.CELL); i <= Math.floorDiv(x + range, Gorges.CELL); i++) {
            for (int j = Math.floorDiv(z - range, Gorges.CELL); j <= Math.floorDiv(z + range, Gorges.CELL); j++) {
                Gorges.Crossing crossing = crossingIn(i, j);
                if (!crossing.isEmpty()) {
                    int atX = (int) Math.floor(crossing.line()[2]);
                    int atZ = (int) Math.floor(crossing.line()[3]);
                    found.add(new BlockPos(atX, (int) gorge(atX, atZ).top(), atZ));
                }
            }
        }
        return found;
    }

    private GlenNode whole(GlenNode node, GlenNode[] nodes) {
        if (node.whole) {
            return node;
        }
        GlenNode measured = measureGlen(node.x, node.z, 0);
        nodes[(node.x >> 2 & 63) | (node.z >> 2 & 63) << 6] = measured;
        return measured;
    }

    private GlenNode measureGlen(int x, int z, double share) {
        SinglePointContext here = new SinglePointContext(x, 0, z);
        double slope = Math.max(FLATTEST_RIDGE, Math.hypot(ridge(x + REACH, z) - ridge(x - REACH, z),
                ridge(x, z + REACH) - ridge(x, z - REACH)) / (2 * REACH));
        return new GlenNode(x, z, share, ridges.compute(here) / slope, 128 * depth.compute(here), true);
    }

    private double ridge(int x, int z) {
        return ridges.compute(new SinglePointContext(x, 0, z));
    }

    private Highlands.@Nullable Corrie corrie(int x, int z) {
        Highlands.Corrie corrie = corrieIn(Math.floorDiv(x, Highlands.CORRIE_CELL), Math.floorDiv(z, Highlands.CORRIE_CELL));
        return corrie.reaches(x, z) ? corrie : null;
    }

    /** The corrie of a cell, if one of a few places in its middle lies well up a flank. */
    private Highlands.Corrie corrieIn(int i, int j) {
        int slot = (i & 7) | (j & 7) << 3;
        Highlands.Corrie cached = corries[slot];
        if (cached != null && cached.cellX() == i && cached.cellZ() == j) {
            return cached;
        }
        Highlands.Corrie found = Highlands.Corrie.none(i, j);
        for (int attempt = 0; attempt < 8 && found.radius() == 0; attempt++) {
            double[] at = highlands.candidate(i, j, attempt);
            int x = (int) at[0] & ~3;
            int z = (int) at[1] & ~3;
            GlenNode node = glenNode(x, z);
            if (node.share < 1 || Math.abs(node.river) < 85 || Math.abs(node.river) > 240) {
                continue;
            }
            double downX = Math.abs(whole(glenNode(x - 20, z), glenNodes).river) - Math.abs(whole(glenNode(x + 20, z), glenNodes).river);
            double downZ = Math.abs(whole(glenNode(x, z - 20), glenNodes).river) - Math.abs(whole(glenNode(x, z + 20), glenNodes).river);
            double length = Math.hypot(downX, downZ);
            if (length > 8 && roomForTarn(x, z)) {
                double ground = highlands.column(x, z, x + offsetX, z + offsetZ, 1, node.river, node.vanilla, null).top();
                found = highlands.corrie(i, j, x, z, ground, downX / length, downZ / length);
            }
        }
        corries[slot] = found;
        return found;
    }

    /** Whether a tarn's banks would lie wholly in the highlands and clear of the glen's own water. */
    private boolean roomForTarn(int x, int z) {
        for (int i = 0; i < 8; i++) {
            int bankX = x + (int) Math.round(36 * Math.cos(i * Math.PI / 4)) & ~3;
            int bankZ = z + (int) Math.round(36 * Math.sin(i * Math.PI / 4)) & ~3;
            GlenNode bank = glenNode(bankX, bankZ);
            if (bank.share < 1 || highlands.column(bankX, bankZ, bankX + offsetX, bankZ + offsetZ, 1, bank.river, bank.vanilla, null).glen() < 34) {
                return false;
            }
        }
        return true;
    }

    /** Middle of the tarns around a place, for tests and tools. */
    public List<BlockPos> tarnsNear(int x, int z, int range) {
        List<BlockPos> found = new ArrayList<>();
        for (int i = Math.floorDiv(x - range, Highlands.CORRIE_CELL); i <= Math.floorDiv(x + range, Highlands.CORRIE_CELL); i++) {
            for (int j = Math.floorDiv(z - range, Highlands.CORRIE_CELL); j <= Math.floorDiv(z + range, Highlands.CORRIE_CELL); j++) {
                Highlands.Corrie corrie = corrieIn(i, j);
                if (corrie.radius() > 0) {
                    found.add(BlockPos.containing(corrie.x(), corrie.level(), corrie.z()));
                }
            }
        }
        return found;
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
        DensityFunction.NoiseHolder seeded = visitor.visitNoise(region);
        // Every chunk maps the router once more to hang its own caches in. They are no use here, and a fresh copy would
        // start with nothing worked out, so only a new seed makes a new landscape.
        return seeded == region ? this : visitor.apply(new Landscape(continents.mapAll(visitor), ridges.mapAll(visitor),
                depth.mapAll(visitor), temperature.mapAll(visitor), seeded));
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
