package at.koopro.wizardsandbeasts.world.landscape;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.IntStream;

/**
 * Looks at landscapes the real world generator made, on a headless dedicated server, without the wait for a client.
 *
 * <p>Development only, and inert unless {@code WB_LANDSCAPE_PROBE} is set. The {@code landscapeProbe} run configuration
 * gives it its own directory; seed and world type come from the {@code server.properties} there. It finds cliff coasts,
 * generates the land around them, times that, and writes a map, a cross-section and a rough view from the sea for each
 * into {@code landscape_probe/}. In a world without landscapes, {@code WB_LANDSCAPE_AT} ("x,z;x,z") names the places,
 * which is how vanilla's time for the same land is measured.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class LandscapeWorldProbe {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String MODE = FMLEnvironment.isProduction() ? null : System.getenv("WB_LANDSCAPE_PROBE");
    private static final int SITES = Integer.parseInt(System.getenv().getOrDefault("WB_LANDSCAPE_SITES", "3"));
    private static final int RADIUS = Integer.parseInt(System.getenv().getOrDefault("WB_LANDSCAPE_RADIUS", "9"));
    private static final int SCAN = 5000;
    private static final Path OUT = Path.of("landscape_probe");

    private LandscapeWorldProbe() {}

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        if (MODE == null) {
            return;
        }
        try {
            Files.createDirectories(OUT);
            ServerLevel level = event.getServer().overworld();
            if (MODE.equals("structures")) {
                structures(level);
            } else {
                run(level);
            }
            if (MODE.equals("ticks")) {
                ticksLeft = 700;
                return;
            }
        } catch (Exception e) {
            LOGGER.error("Landscape probe failed", e);
        }
        event.getServer().halt(false);
    }

    private static final List<int[]> VISITED = new ArrayList<>();
    private static int ticksLeft = -1;

    /** With {@code WB_LANDSCAPE_PROBE=ticks}: what the land just made costs the server once it is loaded and alive. */
    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (ticksLeft < 0) {
            return;
        }
        ServerLevel level = event.getServer().overworld();
        if (ticksLeft == 700) {
            for (int[] site : VISITED) {
                for (int i = -6; i <= 6; i++) {
                    for (int j = -6; j <= 6; j++) {
                        level.setChunkForced((site[0] >> 4) + i, (site[1] >> 4) + j, true);
                    }
                }
            }
        }
        if (ticksLeft-- == 0) {
            LOGGER.info("Landscape probe: {} ms a tick over the last 100, {} chunks held", String.format(Locale.ROOT, "%.2f",
                    event.getServer().getAverageTickTimeNanos() / 1e6), VISITED.size() * 169);
            event.getServer().halt(false);
        }
    }

    /** Where the mod's structures come to stand in this world, and whether a landscape lies under them. */
    private static void structures(ServerLevel level) {
        Landscape landscape = Landscape.of(level.getChunkSource().randomState().router().finalDensity());
        level.registryAccess().lookupOrThrow(Registries.STRUCTURE).listElements()
                .filter(s -> s.key().identifier().getNamespace().equals(WizardsAndBeastsMod.MODID)).forEach(structure -> {
            var state = level.getChunkSource().getGeneratorState();
            int seen = 0;
            for (var placement : state.getPlacementsForStructure(structure)) {
                if (!(placement instanceof RandomSpreadStructurePlacement spread)) {
                    var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(structure), BlockPos.ZERO, 60, false);
                    if (found != null) {
                        stands(level, landscape, structure, found.getFirst());
                        seen++;
                    }
                    continue;
                }
                int cells = 6000 / 16 / spread.spacing();
                for (int i = -cells; i <= cells && seen < 12; i++) {
                    for (int j = -cells; j <= cells && seen < 12; j++) {
                        ChunkPos at = spread.getPotentialStructureChunk(level.getSeed(), i * spread.spacing(), j * spread.spacing());
                        if (!spread.isStructureChunk(state, at.x, at.z)
                                || landscape != null && landscape.column(at.getMiddleBlockX(), at.getMiddleBlockZ()).share() < 0.3) {
                            continue;
                        }
                        seen += stands(level, landscape, structure, new BlockPos(at.getMinBlockX(), 0, at.getMinBlockZ())) ? 1 : 0;
                    }
                }
            }
            LOGGER.info("Landscape probe: {} of {} looked at", seen, structure.key().identifier().getPath());
        });
    }

    private static boolean stands(ServerLevel level, @Nullable Landscape landscape, Holder.Reference<Structure> structure, BlockPos pos) {
        StructureStart start = level.getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS).getStartForStructure(structure.value());
        if (start == null || !start.isValid()) {
            return false;
        }
        BoundingBox box = start.getBoundingBox();
        int low = 999;
        int high = -99;
        for (int x = box.minX() - 6; x <= box.maxX() + 6; x += 6) {
            for (int z = box.minZ() - 6; z <= box.maxZ() + 6; z += 6) {
                int ground = level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState());
                low = Math.min(low, ground);
                high = Math.max(high, ground);
            }
        }
        LOGGER.info("Landscape probe: {} at {} {}, share {}, box {} {} to {} {}, y {} to {}, land around it {} to {}, biome {}", structure.key().identifier().getPath(),
                pos.getX(), pos.getZ(), landscape == null ? "-" : String.format(Locale.ROOT, "%.2f", landscape.column(pos.getX(), pos.getZ()).share()),
                box.minX(), box.minZ(), box.maxX(), box.maxZ(), box.minY(), box.maxY(), low, high,
                level.getChunkSource().getGenerator().getBiomeSource().getNoiseBiome(box.getCenter().getX() >> 2, box.maxY() >> 2, box.getCenter().getZ() >> 2, level.getChunkSource().randomState().sampler()).getRegisteredName());
        return true;
    }

    private static void run(ServerLevel level) throws IOException {
        Landscape landscape = Landscape.of(level.getChunkSource().randomState().router().finalDensity());
        List<int[]> sites = new ArrayList<>();
        String at = System.getenv("WB_LANDSCAPE_AT");
        if (at != null && !at.isEmpty() && !at.equals("isles") && !at.equals("glens") && !at.equals("gorges") && !at.equals("glades") && !at.equals("cauldrons") && !at.equals("caverns")) {
            for (String place : at.split(";")) {
                String[] xz = place.split(",");
                sites.add(new int[]{Integer.parseInt(xz[0]), Integer.parseInt(xz[1])});
            }
        } else if (landscape != null && at == null) {
            sites.addAll(findCoasts(landscape));
            seams(landscape);
        }
        if (landscape != null) {
            List<BlockPos> isles = landscape.islesNear(0, 0, SCAN);
            isles.sort(Comparator.comparingDouble(pos -> pos.distSqr(BlockPos.ZERO)));
            LOGGER.info("Landscape probe: {} groups of islands within {} blocks: {}", isles.size(), SCAN,
                    isles.stream().limit(12).map(pos -> pos.getX() + "," + pos.getZ()).toList());
            if ("isles".equals(at)) {
                isles.forEach(pos -> sites.add(new int[]{pos.getX(), pos.getZ()}));
            }
        }
        if (landscape != null && !"caverns".equals(at)) {
            List<int[]> glens = findGlens(landscape);
            LOGGER.info("Landscape probe: {} stretches of highland loch within {} blocks: {}", glens.size(), SCAN,
                    glens.stream().map(p -> p[0] + "," + p[1]).toList());
            List<BlockPos> bridges = landscape.bridgesNear(0, 0, SCAN);
            bridges.sort(Comparator.comparingDouble(pos -> pos.distSqr(BlockPos.ZERO)));
            LOGGER.info("Landscape probe: {} natural bridges within {} blocks: {}", bridges.size(), SCAN,
                    bridges.stream().limit(12).map(pos -> pos.getX() + "," + pos.getY() + "," + pos.getZ()).toList());
            List<BlockPos> glades = landscape.gladesNear(0, 0, SCAN);
            glades.sort(Comparator.comparingDouble(pos -> pos.distSqr(BlockPos.ZERO)));
            LOGGER.info("Landscape probe: {} glades of the ancient forest within {} blocks: {}", glades.size(), SCAN,
                    glades.stream().limit(12).map(pos -> pos.getX() + "," + pos.getY() + "," + pos.getZ()).toList());
            List<BlockPos> cauldrons = landscape.cauldronsNear(0, 0, SCAN);
            cauldrons.sort(Comparator.comparingDouble(pos -> pos.distSqr(BlockPos.ZERO)));
            LOGGER.info("Landscape probe: {} cauldrons within {} blocks: {}", cauldrons.size(), SCAN,
                    cauldrons.stream().map(pos -> pos.getX() + "," + pos.getZ() + " way in " + landscape.wayIn(pos).toShortString()).toList());
            if ("cauldrons".equals(at)) {
                cauldrons.forEach(pos -> sites.add(new int[]{pos.getX(), pos.getZ()}));
            }
            if ("glades".equals(at)) {
                glades.forEach(pos -> sites.add(new int[]{pos.getX(), pos.getZ()}));
            }
            if ("gorges".equals(at)) {
                bridges.forEach(pos -> sites.add(new int[]{pos.getX(), pos.getZ()}));
            }
            if ("glens".equals(at)) {
                sites.addAll(glens);
            }
        }
        if (landscape != null) {
            List<BlockPos> caverns = landscape.cavernsNear(0, 0, SCAN);
            caverns.sort(Comparator.comparingDouble(pos -> pos.distSqr(BlockPos.ZERO)));
            LOGGER.info("Landscape probe: {} underground lakes within {} blocks: {}", caverns.size(), SCAN,
                    caverns.stream().map(pos -> pos.getX() + "," + pos.getZ() + " water " + landscape.openWater(pos).toShortString()).toList());
            if ("caverns".equals(at)) {
                caverns.forEach(pos -> sites.add(new int[]{pos.getX(), pos.getZ()}));
            }
        }
        long total = 0;
        int chunks = 0;
        for (int[] site : sites.subList(0, Math.min(SITES, sites.size()))) {
            int cx = site[0] >> 4;
            int cz = site[1] >> 4;
            long start = System.nanoTime();
            for (int i = -RADIUS; i <= RADIUS; i++) {
                for (int j = -RADIUS; j <= RADIUS; j++) {
                    level.getChunk(cx + i, cz + j);
                }
            }
            long took = System.nanoTime() - start;
            int count = (2 * RADIUS + 1) * (2 * RADIUS + 1);
            total += took;
            chunks += count;
            LOGGER.info("Landscape probe: site {} {}: {} ms a chunk", site[0], site[1], String.format(Locale.ROOT, "%.1f", took / 1e6 / count));
            VISITED.add(site);
            draw(level, landscape, site[0], site[1]);
        }
        LOGGER.info("Landscape probe: done, {} chunks, {} ms a chunk", chunks, String.format(Locale.ROOT, "%.1f", total / 1e6 / Math.max(1, chunks)));
    }

    private static List<int[]> findGlens(Landscape landscape) {
        List<int[]> found = new ArrayList<>();
        int land = 0;
        int cut = 0;
        int wood = 0;
        int all = 0;
        for (int ring = 0; ring <= SCAN; ring += 32) {
            for (int side = -ring; side <= ring; side += 32) {
                for (int[] p : new int[][]{{side, -ring}, {side, ring}, {-ring, side}, {ring, side}}) {
                    GlenColumn glen = landscape.glen(p[0], p[1]);
                    all++;
                    land += glen.share() > 0.5 ? 1 : 0;
                    wood += landscape.forest(p[0], p[1]).share() > 0.5 ? 1 : 0;
                    cut += landscape.gorge(p[0], p[1]).share() > 0.5 ? 1 : 0;
                    if (glen.share() == 1 && glen.glen() < -22 && landscape.glen(p[0] + 220, p[1]).share() == 1
                            && landscape.glen(p[0] - 220, p[1]).share() == 1 && landscape.glen(p[0], p[1] + 220).share() == 1 && found.stream().noneMatch(q -> Math.hypot(q[0] - p[0], q[1] - p[1]) < 700)) {
                        found.add(p);
                    }
                }
            }
        }
        LOGGER.info("Landscape probe: highlands cover {} %, gorges {} %, ancient forest {} %", 100 * land / Math.max(1, all), 100 * cut / Math.max(1, all), 100 * wood / Math.max(1, all));
        return found;
    }

    private static List<int[]> findCoasts(Landscape landscape) {
        List<int[]> found = new ArrayList<>();
        int shore = 0;
        for (int ring = 0; ring <= SCAN; ring += 48) {
            for (int side = -ring; side <= ring; side += 48) {
                for (int[] p : new int[][]{{side, -ring}, {side, ring}, {-ring, side}, {ring, side}}) {
                    CliffColumn column = landscape.column(p[0], p[1]);
                    if (column.share() > 0.9 && Math.abs(column.inland()) < 20 && openSea(landscape, p[0], p[1])) {
                        shore++;
                        if (found.stream().noneMatch(q -> Math.hypot(q[0] - p[0], q[1] - p[1]) < 900)) {
                            found.add(p);
                        }
                    }
                }
            }
        }
        LOGGER.info("Landscape probe: {} coast points in {} stretches within {} blocks: {}", shore, found.size(), SCAN,
                found.stream().map(p -> p[0] + "," + p[1]).toList());
        return found;
    }

    /** The sharpest step between neighbouring columns on land's side, where the landscape hands over to vanilla. */
    private static void seams(Landscape landscape) {
        int[] steps = new int[8];
        double worst = 0;
        String where = "";
        for (int x = -SCAN; x < SCAN; x += 7) {
            for (int z = -SCAN; z < SCAN; z += 7) {
                CliffColumn a = landscape.column(x, z);
                CliffColumn b = landscape.column(x + 1, z);
                if (a.inland() < 60 && b.inland() < 60 || a == CliffColumn.NONE && b == CliffColumn.NONE) {
                    continue;
                }
                double lift = a == CliffColumn.NONE || b == CliffColumn.NONE ? 0 : Math.abs(a.top() - b.top());
                steps[(int) Math.min(7, lift)]++;
                if (lift > worst) {
                    worst = lift;
                    where = x + " " + z;
                }
            }
        }
        LOGGER.info("Landscape probe: steps of the added height between neighbours, by blocks {}; worst {} at {}", steps,
                String.format(Locale.ROOT, "%.1f", worst), where);
    }

    private static boolean openSea(Landscape landscape, int x, int z) {
        for (int i = 0; i < 8; i++) {
            CliffColumn out = landscape.column((int) (x + 130 * Math.cos(i * Math.PI / 4)), (int) (z + 130 * Math.sin(i * Math.PI / 4)));
            if (out != CliffColumn.NONE && out.inland() < -95) {
                return true;
            }
        }
        return false;
    }

    /** Colours of a cube of the world, 0 for air. */
    private record Cut(int minX, int minZ, int size, int minY, int height, int[] colours) {
        int at(int x, int y, int z) {
            int i = x - minX;
            int j = z - minZ;
            int k = y - minY;
            return i < 0 || j < 0 || k < 0 || i >= size || j >= size || k >= height ? 0 : colours[(i * size + j) * height + k];
        }
    }

    private static Cut cut(ServerLevel level, int x, int z) {
        int size = (2 * RADIUS + 1) * 16;
        int minX = ((x >> 4) - RADIUS) << 4;
        int minZ = ((z >> 4) - RADIUS) << 4;
        Cut cut = new Cut(minX, minZ, size, -10, 260, new int[size * size * 260]);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                LevelChunk chunk = level.getChunk((minX + i) >> 4, (minZ + j) >> 4);
                int top = Math.min(249, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, i & 15, j & 15));
                for (int y = -10; y <= top; y++) {
                    BlockState state = chunk.getBlockState(pos.set(minX + i, y, minZ + j));
                    if (!state.isAir()) {
                        MapColor colour = state.getMapColor(level, pos);
                        int rgb = state.is(Blocks.GRASS_BLOCK) ? 0x7f9a5a : colour.col;
                        cut.colours[(i * size + j) * 260 + y + 10] = (ground(state) ? 0xff000000 : 0xfe000000) | rgb;
                    }
                }
            }
        }
        return cut;
    }

    /** Blocks a boat travels from open water to the room, over the water's surface, or "cut off". */
    private static String reach(Cut cut, Landscape landscape, BlockPos cave) {
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        for (int i = -12; i <= 12; i++) {
            for (int j = -12; j <= 12; j++) {
                if (boat(cut, cave.getX() + i, cave.getZ() + j)) {
                    queue.add(new int[]{cave.getX() + i, cave.getZ() + j, 0});
                    seen.add(BlockPos.asLong(cave.getX() + i, 0, cave.getZ() + j));
                }
            }
        }
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            if (landscape.column(at[0], at[1]).inland() < -25 || at[2] > 20 && isolated(landscape, at[0], at[1])) {
                return at[2] + " blocks";
            }
            for (int[] step : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int bx = at[0] + step[0];
                int bz = at[1] + step[1];
                if (boat(cut, bx, bz) && seen.add(BlockPos.asLong(bx, 0, bz))) {
                    queue.add(new int[]{bx, bz, at[2] + 1});
                }
            }
        }
        return "cut off";
    }

    private static boolean isolated(Landscape landscape, int x, int z) {
        return landscape.islesAt(x, z).column(x, z, x, z) == IsleColumn.NONE && landscape.column(x, z) == CliffColumn.NONE;
    }

    /** Water with room for a boat and the player in it. */
    private static boolean boat(Cut cut, int x, int z) {
        return cut.at(x, 62, z) != 0 && !solid(cut.at(x, 62, z)) && !solid(cut.at(x, 63, z)) && !solid(cut.at(x, 64, z))
                && !solid(cut.at(x + 1, 63, z)) && !solid(cut.at(x, 63, z + 1));
    }

    private static int dry(Cut cut, BlockPos cave) {
        int count = 0;
        for (int i = -15; i <= 15; i++) {
            for (int j = -15; j <= 15; j++) {
                for (int y = 63; y < 68; y++) {
                    int bx = cave.getX() + i;
                    int bz = cave.getZ() + j;
                    if (solid(cut.at(bx, y - 1, bz)) && cut.at(bx, y, bz) == 0 && cut.at(bx, y + 1, bz) == 0) {
                        count++;
                        break;
                    }
                }
            }
        }
        return count;
    }

    private static void draw(ServerLevel level, Landscape landscape, int x, int z) throws IOException {
        Cut cut = cut(level, x, z);
        String name = level.getSeed() + "_" + x + "_" + z;
        int size = cut.size;
        LOGGER.info("Landscape probe: {} loose blocks at {} {}", loose(cut, landscape), x, z);
        Map<String, Integer> biomes = new TreeMap<>();
        for (int i = 0; i < cut.size; i += 8) {
            for (int j = 0; j < cut.size; j += 8) {
                BlockPos ground = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, new BlockPos(cut.minX + i, 0, cut.minZ + j));
                biomes.merge(level.getBiome(ground).getRegisteredName(), 1, Integer::sum);
            }
        }
        LOGGER.info("Landscape probe: biomes {}", biomes);
        if (landscape != null && !landscape.islesAt(x, z).isEmpty()) {
            for (double[] way : landscape.islesAt(x, z).ways()) {
                BlockPos middle = BlockPos.containing(way[0], 65, way[1]);
                LOGGER.info("Landscape probe: way {} heading {}: {} from the open sea by boat, {} on foot", middle.toShortString(),
                        String.format(Locale.ROOT, "%.0f", Math.toDegrees(Math.atan2(-way[2], way[3]))), reach(cut, landscape, middle), dry(cut, middle));
            }
        }
        if (landscape != null) {
            LOGGER.info("Landscape probe: tarns at {}", landscape.tarnsNear(x, z, 240).stream().map(BlockPos::toShortString).toList());
            for (BlockPos cave : landscape.cavesNear(x, z, 140)) {
                LOGGER.info("Landscape probe: cave at {}: {} from the open sea by boat, {} on foot inside", cave.toShortString(),
                        reach(cut, landscape, cave), dry(cut, cave));
            }
        }
        String column = System.getenv("WB_LANDSCAPE_COLUMN");
        if (column != null && landscape != null) {
            String[] xz = column.split(",");
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(Integer.parseInt(xz[0]), 0, Integer.parseInt(xz[1]));
            LOGGER.info("Landscape probe: {}", landscape.column(at.getX(), at.getZ()));
            StringBuilder blocks = new StringBuilder();
            for (int y = 60; y < 170; y++) {
                blocks.append(y).append(' ').append(level.getBlockState(at.setY(y)).getBlock().getDescriptionId().replace("block.minecraft.", "")).append(", ");
            }
            LOGGER.info("Landscape probe: {}", blocks);
        }
        BufferedImage map = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        int[] heights = new int[size * size];
        for (int i = 0; i < size; i++) {
            for (int j = 0; j < size; j++) {
                int y = 249;
                while (y > -10 && cut.at(cut.minX + i, y, cut.minZ + j) == 0) {
                    y--;
                }
                heights[i * size + j] = y;
                int light = i > 0 && j > 0 ? y * 2 - heights[(i - 1) * size + j] - heights[i * size + j - 1] : 0;
                map.setRGB(i, j, shade(cut.at(cut.minX + i, y, cut.minZ + j), LandNoise.clamp(0.75 + light * 0.06 + (y - 62) * 0.002, 0.25, 1.3)));
            }
        }
        ImageIO.write(map, "png", OUT.resolve(name + "_map.png").toFile());
        double seaX = 0;
        double seaZ = 0;
        for (int i = 0; i < size; i += 4) {
            for (int j = 0; j < size; j += 4) {
                int sign = heights[i * size + j] <= 62 ? 1 : -1;
                seaX += sign * (i - size / 2.0);
                seaZ += sign * (j - size / 2.0);
            }
        }
        double length = Math.max(1, Math.hypot(seaX, seaZ));
        seaX /= length;
        seaZ /= length;
        BufferedImage section = new BufferedImage(size, 200, BufferedImage.TYPE_INT_RGB);
        for (int s = 0; s < size; s++) {
            int bx = (int) (x - seaX * (s - size / 2.0));
            int bz = (int) (z - seaZ * (s - size / 2.0));
            for (int y = 0; y < 200; y++) {
                int colour = cut.at(bx, y, bz);
                section.setRGB(s, 199 - y, colour == 0 ? 0xbcd4ee : colour);
            }
        }
        ImageIO.write(section, "png", OUT.resolve(name + "_section.png").toFile());
        double px = -seaZ;
        double pz = seaX;
        String cams = cam(x + seaX * 85 + px * 90, 72, z + seaZ * 85 + pz * 90, x - px * 10, 100, z - pz * 10)
                + cam(x + seaX * 55 + px * 130, 165, z + seaZ * 55 + pz * 130, x, 100, z)
                + cam(x + seaX * 170, 100, z + seaZ * 170, x, 95, z);
        Files.writeString(OUT.resolve(name + "_cams.txt"), cams);
        BlockPos lake = landscape == null ? null : landscape.cavernsNear(x, z, 10).stream().filter(pos -> pos.getX() == x && pos.getZ() == z).findFirst().orElse(null);
        if (lake != null) {
            cavern(cut, landscape, lake, name);
            return;
        }
        double[] river = landscape == null ? new double[0] : landscape.riverLine((int) x, (int) z);
        if (river.length > 14) {
            LOGGER.info("Landscape probe: river from the bridge on {}", Arrays.stream(river).mapToInt(d -> (int) d).boxed().toList());
            view(cut, river[12], 70, river[13], river[2], 92, river[3], name + "_sea.png");
            view(cut, x + seaX * 60 + seaZ * 120, 175, z + seaZ * 60 - seaX * 120, x - seaX * 20, 95, z - seaZ * 20, name + "_air.png");
            return;
        }
        view(cut, x + seaX * 105 - seaZ * 70, 84, z + seaZ * 105 + seaX * 70, x, 92, z, name + "_sea.png");
        view(cut, x + seaX * 60 + seaZ * 120, 175, z + seaZ * 60 - seaX * 120, x - seaX * 20, 95, z - seaZ * 20, name + "_air.png");
    }

    /** An underground lake: cuts along and across, a view inside, one from above, and whether its three ways in are open. */
    private static void cavern(Cut cut, Landscape landscape, BlockPos lake, String name) throws IOException {
        int size = cut.size;
        BufferedImage section = new BufferedImage(size, 200, BufferedImage.TYPE_INT_RGB);
        BufferedImage across = new BufferedImage(size, 200, BufferedImage.TYPE_INT_RGB);
        for (int s = 0; s < size; s++) {
            BlockPos along = landscape.inCavern(lake, s - size / 2, 0, -14);
            BlockPos aside = landscape.inCavern(lake, (int) Math.round(Caverns.passage(s - size / 2.0)), 0, s - size / 2);
            for (int y = 0; y < 200; y++) {
                int first = cut.at(along.getX(), y, along.getZ());
                int second = cut.at(aside.getX(), y, aside.getZ());
                section.setRGB(s, 199 - y, first == 0 ? 0xbcd4ee : first);
                across.setRGB(s, 199 - y, second == 0 ? 0xbcd4ee : second);
            }
        }
        ImageIO.write(section, "png", OUT.resolve(name + "_section.png").toFile());
        ImageIO.write(across, "png", OUT.resolve(name + "_across.png").toFile());
        BlockPos eye = landscape.inCavern(lake, 84, 74, 22);
        BlockPos to = landscape.inCavern(lake, -40, 74, -14);
        view(cut, eye.getX(), 74, eye.getZ(), to.getX(), 74, to.getZ(), name + "_sea.png");
        BlockPos high = landscape.inCavern(lake, 150, 200, 190);
        view(cut, high.getX(), 200, high.getZ(), lake.getX(), 85, lake.getZ(), name + "_air.png");
        Files.writeString(OUT.resolve(name + "_cams.txt"), cam(eye.getX(), 74, eye.getZ(), to.getX(), 74, to.getZ())
                + cam(high.getX(), 200, high.getZ(), lake.getX(), 85, lake.getZ()));
        BlockPos landing = landscape.landing(lake);
        LOGGER.info("Landscape probe: lake at {}, open water {}, landing {}, shaft {}: by boat {}, on foot {}, by broom {}", lake.toShortString(),
                landscape.openWater(lake).toShortString(), landing.toShortString(), landscape.shaft(lake).toShortString(),
                way(cut, landscape, landscape.inCavern(lake, 40, 62, 0), 0), way(cut, landscape, landing, 1), way(cut, landscape, landscape.inCavern(lake, -70, 80, -25), 2));
    }

    /** Steps from the hall into the open: by boat (0) to the open water, on foot (1) under the sky, by broom (2) up the shaft. */
    private static String way(Cut cut, Landscape landscape, BlockPos from, int how) {
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        BlockPos water = landscape.openWater(from);
        int reach = how == 0 ? 2 : 10;
        for (BlockPos pos : BlockPos.betweenClosed(from.offset(-reach, how == 0 ? 0 : -6, -reach), from.offset(reach, how == 0 ? 0 : 6, reach))) {
            if (free(cut, pos.getX(), pos.getY(), pos.getZ(), how)) {
                queue.add(new int[]{pos.getX(), pos.getY(), pos.getZ(), 0});
                seen.add(pos.asLong());
            }
        }
        int high = 0;
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            high = Math.max(high, at[1]);
            CavernColumn column = landscape.cavern(at[0], at[2]);
            if (how == 0 && Math.hypot(at[0] - from.getX(), at[2] - from.getZ()) > Math.hypot(water.getX() - from.getX(), water.getZ() - from.getZ()) + 30 && IntStream.range(63, 249).noneMatch(y -> solid(cut.at(at[0], y, at[2]))) || how == 2 && at[1] > column.top() + 4
                    || how == 1 && column.ring() > 1.05 && IntStream.range(at[1], 249).noneMatch(y -> solid(cut.at(at[0], y, at[2])))) {
                return at[3] + " blocks to " + at[0] + " " + at[1] + " " + at[2];
            }
            for (int[] step : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}}) {
                if (how < 2 && step[1] != 0) {
                    continue;
                }
                for (int lift = how == 1 ? 1 : 0; lift >= (how == 1 ? -3 : 0); lift--) {
                    int bx = at[0] + step[0];
                    int by = at[1] + step[1] + lift;
                    int bz = at[2] + step[2];
                    if (free(cut, bx, by, bz, how) && (how != 2 || by > 70 && landscape.cavern(bx, bz).ring() < 1.6)) {
                        if (seen.add(BlockPos.asLong(bx, by, bz))) {
                            queue.add(new int[]{bx, by, bz, at[3] + 1});
                        }
                        break;
                    }
                }
            }
        }
        return "CUT OFF after " + seen.size() + " up to y " + high;
    }

    private static boolean free(Cut cut, int x, int y, int z, int how) {
        if (how == 0) {
            return boat(cut, x, z);
        }
        if (how == 1) {
            return solid(cut.at(x, y - 1, z)) && !solid(cut.at(x, y, z)) && !solid(cut.at(x, y + 1, z)) && cut.at(x, y + 1, z) == 0;
        }
        for (BlockPos pos : BlockPos.betweenClosed(x - 1, y, z - 1, x + 1, y + 1, z + 1)) {
            if (solid(cut.at(pos.getX(), pos.getY(), pos.getZ()))) {
                return false;
            }
        }
        return true;
    }

    /** Ground above the sea that hangs on nothing: everything a flood fill from below does not reach. */
    private static String loose(Cut cut, Landscape landscape) {
        int size = cut.size;
        boolean[] held = new boolean[cut.colours.length];
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int i = 0; i < size * size; i++) {
            held[i * 260] = true;
            queue.add(i * 260);
        }
        int count = 0;
        int example = -1;
        Map<Integer, Integer> heights = new TreeMap<>();
        int[] steps = {1, -1, 260, -260, size * 260, -size * 260};
        while (!queue.isEmpty()) {
                int at = queue.poll();
                for (int step : steps) {
                    int to = at + step;
                    if (to >= 0 && to < held.length && !held[to] && solid(cut.colours[to])
                            && Math.abs(to % 260 - at % 260) <= 1) {
                        held[to] = true;
                        queue.add(to);
                    }
                }
        }
        for (int i = 0; i < held.length; i++) {
            if (!held[i] && solid(cut.colours[i]) && i % 260 > 72) {
                count++;
                example = i;
                if (count % 60 == 59) {
                    int bx = cut.minX + i / 260 / size;
                    int bz = cut.minZ + i / 260 % size;
                    LOGGER.info("Landscape probe: loose {} {} {} in {}", bx, i % 260 - 10, bz, landscape == null ? "" : landscape.column(bx, bz).toString().replaceAll("wall=.*", "") + landscape.gorge(bx, bz));
                }
                heights.merge((i % 260 - 10) / 10 * 10, 1, Integer::sum);
            }
        }
        return count + (example < 0 ? "" : " " + heights + " (e.g. " + (cut.minX + example / 260 / size) + " " + (example % 260 - 10) + " "
                + (cut.minZ + example / 260 % size) + ")");
    }

    private static boolean solid(int colour) {
        return colour >>> 24 == 0xff;
    }

    /** Rock and soil, not what grows on it. */
    private static boolean ground(BlockState state) {
        return state.blocksMotion() && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES);
    }

    /** A line for a client's camera script: position, then yaw and pitch towards a point. */
    private static String cam(double x, double y, double z, double tx, double ty, double tz) {
        double yaw = Math.toDegrees(Math.atan2(-(tx - x), tz - z));
        double pitch = -Math.toDegrees(Math.atan2(ty - y, Math.hypot(tx - x, tz - z)));
        return String.format(Locale.ROOT, "cam %.0f %.0f %.0f %.0f %.0f%n", x, y, z, yaw, pitch);
    }

    private static int shade(int colour, double light) {
        int r = (int) Math.min(255, (colour >> 16 & 255) * light);
        int g = (int) Math.min(255, (colour >> 8 & 255) * light);
        int b = (int) Math.min(255, (colour & 255) * light);
        return r << 16 | g << 8 | b;
    }

    private static void view(Cut cut, double ex, double ey, double ez, double tx, double ty, double tz, String name) throws IOException {
        int w = 960;
        int h = 540;
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        double yaw = Math.atan2(tz - ez, tx - ex);
        double pitch = Math.atan2(ty - ey, Math.hypot(tx - ex, tz - ez));
        for (int px = 0; px < w; px++) {
            for (int py = 0; py < h; py++) {
                double a = (px - w / 2.0) / h * 1.4;
                double b = (h / 2.0 - py) / h * 1.4;
                double f = Math.cos(pitch) - b * Math.sin(pitch);
                double up = Math.sin(pitch) + b * Math.cos(pitch);
                image.setRGB(px, py, trace(cut, ex, ey, ez, f * Math.cos(yaw) - a * Math.sin(yaw), up, f * Math.sin(yaw) + a * Math.cos(yaw)));
            }
        }
        ImageIO.write(image, "png", OUT.resolve(name).toFile());
    }

    private static int trace(Cut cut, double ex, double ey, double ez, double dx, double dy, double dz) {
        double n = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double[] d = {dx / n, dy / n, dz / n};
        double[] e = {ex, ey, ez};
        int[] cell = new int[3];
        double[] next = new double[3];
        double[] step = new double[3];
        for (int i = 0; i < 3; i++) {
            cell[i] = (int) Math.floor(e[i]);
            step[i] = Math.abs(1 / d[i]);
            next[i] = (d[i] > 0 ? cell[i] + 1 - e[i] : e[i] - cell[i]) * step[i];
        }
        double t = 0;
        int axis = 0;
        while (t < 420) {
            int colour = cut.at(cell[0], cell[1], cell[2]);
            if (colour != 0) {
                double light = axis == 1 ? 1.0 : axis == 0 ? 0.72 : 0.58;
                double fog = Math.min(0.6, t / 700);
                int lit = shade(colour, light);
                return shade(lit, 1 - fog) + shade(0xbcd4ee, fog);
            }
            axis = next[0] < next[1] ? (next[0] < next[2] ? 0 : 2) : (next[1] < next[2] ? 1 : 2);
            t = next[axis];
            next[axis] += step[axis];
            cell[axis] += d[axis] > 0 ? 1 : -1;
        }
        return 0xbcd4ee;
    }
}
