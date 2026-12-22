package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.client.map.ClientMapAtlas;
import at.koopro.wizardsandbeasts.client.map.MapTrails;
import at.koopro.wizardsandbeasts.map.MapGeometry;
import at.koopro.wizardsandbeasts.map.MapMarker;
import at.koopro.wizardsandbeasts.map.MapMarkerTypes;
import at.koopro.wizardsandbeasts.map.MapRegion;
import at.koopro.wizardsandbeasts.map.MapRelief;
import at.koopro.wizardsandbeasts.map.TrackedEntityEntry;
import at.koopro.wizardsandbeasts.map.chart.MapGlyph;
import at.koopro.wizardsandbeasts.map.chart.MapSheet;
import at.koopro.wizardsandbeasts.map.chart.MapSheetBook;
import at.koopro.wizardsandbeasts.map.chart.MapStorey;
import at.koopro.wizardsandbeasts.network.map.MapSheetsS2CPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Fills the open Marauder's Map with a made-up world for a picture: a street of shops, wild country with a river, and
 * the land for miles around. The real map is empty in a fresh world, and a picture of bare parchment shows nothing.
 */
final class MapCaptureScene {

    private static final List<Identifier> BIOMES = List.of(
            Identifier.withDefaultNamespace("plains"), Identifier.withDefaultNamespace("forest"),
            Identifier.withDefaultNamespace("taiga"), Identifier.withDefaultNamespace("swamp"));
    private static final int LAND = 90;

    private final Identifier dimension;
    private final BlockPos middle;
    private final Map<Long, MapSheet> sheets = new HashMap<>();

    private MapCaptureScene() {
        Minecraft mc = Minecraft.getInstance();
        dimension = mc.level.dimension().identifier();
        middle = mc.player.blockPosition();
        ClientMapAtlas.close();
        MapTrails.clear();
        ClientMapAtlas.open(UUID.randomUUID(), dimension, BIOMES);
    }

    // -- What is shown

    static void street() {
        MapCaptureScene scene = new MapCaptureScene();
        scene.fillStreet();
        scene.send();
        scene.places(MapMarkerTypes.DIAGON_ALLEY, "map.wizards_and_beasts.landmark.diagon_alley");
        scene.people(true);
    }

    static void wild() {
        MapCaptureScene scene = new MapCaptureScene();
        scene.fillCountryside();
        scene.send();
        ClientMapAtlas.acceptMarkers(List.of(scene.mark("Unicorn seen here", 24, -18)));
        scene.people(false);
    }

    static void country() {
        MapCaptureScene scene = new MapCaptureScene();
        scene.fillLand();
        List<MapMarker> markers = new ArrayList<>(List.of(
                scene.place(MapMarkerTypes.HOGWARTS, "map.wizards_and_beasts.landmark.hogwarts", -220, -140),
                scene.place(MapMarkerTypes.HOGSMEADE, "map.wizards_and_beasts.landmark.hogsmeade", 130, -190),
                scene.place(MapMarkerTypes.DIAGON_ALLEY, "map.wizards_and_beasts.landmark.diagon_alley", 40, 170),
                scene.place(MapMarkerTypes.VILLAGE, "map.wizards_and_beasts.landmark.village", -190, 160)));
        markers.add(scene.mark("Unicorn seen here", 260, 40));
        markers.add(scene.mark("My cellar", -40, 20));
        ClientMapAtlas.acceptMarkers(markers);
    }

    private void places(Identifier type, String name) {
        ClientMapAtlas.acceptMarkers(List.of(place(type, name, 0, 0), mark("Quills, half price", -30, 1)));
    }

    private MapMarker place(Identifier type, String name, int dx, int dz) {
        return MapMarker.discovered(type, dimension, middle.offset(dx, 0, dz), name, 0);
    }

    private MapMarker mark(String name, int dx, int dz) {
        return MapMarker.waypoint(MapMarkerTypes.WAYPOINT, dimension, middle.offset(dx, 0, dz), name,
                Minecraft.getInstance().player.getUUID(), 0);
    }

    /** Everybody walks a few steps, so there are footprints behind them. */
    private void people(boolean inTown) {
        UUID[] who = {UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()};
        List<TrackedEntityEntry> entries = List.of();
        for (int step = 0; step <= 12; step++) {
            double walked = step * 1.3;
            entries = inTown
                    ? List.of(entry(who[0], -26 + walked, 2, 0, "Hannah Abbott", TrackedEntityEntry.PLAYER),
                    entry(who[1], 18 - walked, -1, 0, "Ernie Macmillan", TrackedEntityEntry.PLAYER),
                    entry(who[2], 13, -12, 8, "Garrick Ollivander", TrackedEntityEntry.PLAYER),
                    entry(who[3], -12 + walked / 4, 11, 0, "Kneazle", TrackedEntityEntry.PASSIVE))
                    : List.of(entry(who[0], -30 + walked, 8 + walked / 3, 0, "Luna Lovegood", TrackedEntityEntry.PLAYER),
                    entry(who[1], 26, -20 + walked / 2, 0, "Unicorn", TrackedEntityEntry.PASSIVE),
                    entry(who[2], 8 + walked / 2, 22, 0, "Bowtruckle", TrackedEntityEntry.PASSIVE));
            MapTrails.record(entries);
        }
        ClientMapAtlas.acceptEntities(entries, MapStorey.GROUND);
    }

    private TrackedEntityEntry entry(UUID who, double dx, double dz, double up, String name, byte category) {
        return new TrackedEntityEntry(who, middle.getX() + dx, middle.getY() + up, middle.getZ() + dz, 0, name, category,
                MapStorey.of(middle.getY() + (int) up, middle.getY()));
    }

    // -- Rooms

    private void fillStreet() {
        for (int x = -46; x <= 46; x++) {
            for (int z = -4; z <= 4; z++) {
                room(x, z, MapGlyph.FLOOR);
            }
            room(x, -5, MapGlyph.WALL);
            room(x, 5, MapGlyph.WALL);
        }
        String[] north = {"Flourish and Blotts", "Eeylops Owl Emporium", "Ollivanders", "Potage's Cauldrons"};
        String[] south = {"Quality Quidditch Supplies", "Madam Malkin's", "Magical Menagerie", "The Leaky Cauldron"};
        for (int i = 0; i < 4; i++) {
            shop(-44 + i * 22, -5, 14 + i % 3 * 2, -(9 + i % 2 * 4), north[i]);
            shop(-42 + i * 21, 5, 13 + i % 2 * 3, 10 + i % 3 * 2, south[i]);
        }
    }

    /** A shop whose front stands on the line {@code front} and which runs {@code deep} blocks away from the street. */
    private void shop(int left, int front, int wide, int deep, String name) {
        int away = Integer.signum(deep);
        for (int d = 0; d <= Math.abs(deep); d++) {
            for (int x = left; x <= left + wide; x++) {
                boolean wall = d == 0 || d == Math.abs(deep) || x == left || x == left + wide;
                boolean counter = d == 4 && x > left + 1 && x < left + wide - 3;
                room(x, front + d * away, wall ? MapGlyph.WALL : counter ? MapGlyph.FURNITURE : MapGlyph.FLOOR);
            }
        }
        room(left + wide / 2, front, MapGlyph.DOOR);
        room(left + wide - 1, front + (Math.abs(deep) - 1) * away, MapGlyph.STAIRS);
        room(left + wide - 1, front + (Math.abs(deep) - 2) * away, MapGlyph.STAIRS);
        int x = middle.getX() + left + wide / 2;
        int z = middle.getZ() + front + deep;
        sheet(x, z).addLabel(new MapSheet.Label(MapStorey.GROUND, x, z, away > 0, name));
    }

    private void room(int dx, int dz, byte glyph) {
        int x = middle.getX() + dx;
        int z = middle.getZ() + dz;
        MapSheet sheet = sheet(x, z);
        sheet.openPlan(MapStorey.GROUND, middle.getY(), 256);
        sheet.setPlan(MapStorey.GROUND, x, z, glyph);
    }

    private MapSheet sheet(int x, int z) {
        return sheets.computeIfAbsent(MapSheetBook.key(x >> 4, z >> 4), key -> new MapSheet());
    }

    // -- Country

    private void fillCountryside() {
        for (int cz = (middle.getZ() >> 4) - 7; cz <= (middle.getZ() >> 4) + 7; cz++) {
            for (int cx = (middle.getX() >> 4) - 8; cx <= (middle.getX() >> 4) + 8; cx++) {
                byte[] glyphs = new byte[MapSheet.CELLS];
                short[] heights = new short[MapSheet.HEIGHT_SIDE * MapSheet.HEIGHT_SIDE];
                for (int i = 0; i < MapSheet.CELLS; i++) {
                    int dx = (cx << 4) + (i & 15) - middle.getX();
                    int dz = (cz << 4) + (i >> 4) - middle.getZ();
                    glyphs[i] = countryside(dx, dz);
                    heights[(i >> 6) * MapSheet.HEIGHT_SIDE + ((i & 15) >> 2)] = (short) height(dx, dz);
                }
                MapSheet sheet = new MapSheet();
                sheet.setSurface(glyphs, heights);
                sheets.put(MapSheetBook.key(cx, cz), sheet);
            }
        }
    }

    private static double height(int dx, int dz) {
        return 70 + 9 * Math.sin(dx / 23.0) * Math.cos(dz / 19.0) + 6 * Math.sin((dx + dz) / 31.0);
    }

    private static byte countryside(int dx, int dz) {
        boolean river = Math.abs(dx + 38 - 9 * Math.sin(dz / 13.0)) < 3.5;
        boolean path = Math.abs(dz - 5 * Math.sin(dx / 11.0)) < 1.2;
        if (river) {
            return path ? MapGlyph.BRIDGE : MapGlyph.WATER;
        }
        if (path) {
            return MapGlyph.PATH;
        }
        if (dx > 30 && dx < 44 && dz > 14 && dz < 25) {
            return MapGlyph.BUILDING;
        }
        if (dx == 12 && dz == -26) {
            return MapGlyph.CAVE;
        }
        double wood = Math.sin(dx / 17.0 + 1) + Math.cos(dz / 14.0) + Math.sin((dx - dz) / 9.0) * 0.4;
        // One trunk in every 3x3 patch at most, somewhere within it.
        int seed = Math.floorDiv(dx, 3) * 73428767 ^ Math.floorDiv(dz, 3) * 912931;
        seed ^= seed >>> 13;
        boolean trunk = Math.floorMod(dx, 3) == (seed & 1) && Math.floorMod(dz, 3) == (seed >> 1 & 1);
        return trunk && wood > 0.3 ? height(dx, dz) > 76 ? MapGlyph.PINE : MapGlyph.TREE : MapGlyph.GROUND;
    }

    private void send() {
        List<MapSheetsS2CPayload.Packed> packed = new ArrayList<>();
        sheets.forEach((key, sheet) -> packed.add(new MapSheetsS2CPayload.Packed(key, sheet.pack())));
        ClientMapAtlas.acceptSheets(dimension, packed);
    }

    /** The land as the country view knows it, one tile a chunk. */
    private void fillLand() {
        Map<Long, MapRegion> regions = new HashMap<>();
        int tileX = middle.getX() >> MapGeometry.TILE_SHIFT;
        int tileZ = middle.getZ() >> MapGeometry.TILE_SHIFT;
        for (int dz = -LAND; dz <= LAND; dz++) {
            for (int dx = -LAND; dx <= LAND; dx++) {
                double ragged = 1 + 0.12 * Math.sin(Math.atan2(dz, dx) * 5) + 0.06 * Math.sin(Math.atan2(dz, dx) * 13);
                if (Math.hypot(dx, dz * 1.2) > (LAND - 24) * ragged) {
                    continue;
                }
                double rise = Math.sin(dx / 13.0 + 0.6) + Math.cos(dz / 11.0) + 0.5 * Math.sin((dx + dz) / 7.0);
                boolean river = Math.abs(dx - 9 - 6 * Math.sin(dz / 8.0)) < 0.8;
                MapRelief relief = rise < -1.6 ? MapRelief.DEEP_WATER : rise < -1.2 || river ? MapRelief.WATER
                        : rise < -1.0 ? MapRelief.SHORE : rise < 0.7 ? MapRelief.LOWLAND
                        : rise < 1.3 ? MapRelief.HILL : rise < 1.8 ? MapRelief.MOUNTAIN : MapRelief.PEAK;
                short biome = (short) Math.floorMod((int) Math.floor(2 * Math.sin(dx / 15.0) + 2 * Math.cos(dz / 17.0)), 4);
                int x = tileX + dx;
                int z = tileZ + dz;
                regions.computeIfAbsent(MapGeometry.regionKey(MapGeometry.tileToRegion(x), MapGeometry.tileToRegion(z)),
                        key -> new MapRegion()).set(x, z, biome, relief);
            }
        }
        regions.forEach((key, region) -> ClientMapAtlas.acceptRegion(dimension, key, region.encode()));
    }
}
