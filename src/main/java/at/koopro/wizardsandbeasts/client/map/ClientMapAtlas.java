package at.koopro.wizardsandbeasts.client.map;

import at.koopro.wizardsandbeasts.client.map.ink.CountrySource;
import at.koopro.wizardsandbeasts.client.map.ink.DetailSource;
import at.koopro.wizardsandbeasts.client.map.ink.MapGrowth;
import at.koopro.wizardsandbeasts.client.map.style.MapStyles;
import at.koopro.wizardsandbeasts.map.MapGeometry;
import at.koopro.wizardsandbeasts.map.MapMarker;
import at.koopro.wizardsandbeasts.map.MapRegion;
import at.koopro.wizardsandbeasts.map.MapRelief;
import at.koopro.wizardsandbeasts.map.TrackedEntityEntry;
import at.koopro.wizardsandbeasts.map.chart.MapGlyph;
import at.koopro.wizardsandbeasts.map.chart.MapSheet;
import at.koopro.wizardsandbeasts.map.chart.MapSheetBook;
import at.koopro.wizardsandbeasts.map.chart.MapStorey;
import at.koopro.wizardsandbeasts.network.map.MapSheetsS2CPayload;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The client's copy of the open map: whatever parchment has arrived so far, plus the markers and
 * the live dots.
 *
 * <p>A separate class from the server's {@code MapAtlas} rather than a shared one, because the two
 * hold different things. The server's is authoritative, complete and persistent; this one is a
 * partial view of a single dimension that is thrown away when the screen closes, and it holds the
 * live entity sweep, which has no business in a saved object.
 *
 * <p>Static, not a field on the screen. Region packets can arrive between the screen being
 * constructed and being shown, and a dimension change re-opens the screen; hanging the cache off
 * the screen instance means both cases silently drop parchment.
 */
public final class ClientMapAtlas {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static @Nullable UUID mapId;
    private static Identifier dimension = Identifier.fromNamespaceAndPath("minecraft", "overworld");
    private static List<Identifier> palette = List.of();
    private static final Map<Long, MapRegion> REGIONS = new HashMap<>();
    private static List<MapMarker> markers = List.of();
    private static List<TrackedEntityEntry> entities = List.of();
    private static final Map<Long, MapSheet> SHEETS = new HashMap<>();
    private static int sheetsVersion;
    private static int groundY = Integer.MIN_VALUE;

    /** The close view as the painter reads it. */
    static final DetailSource DETAIL = new DetailSource() {
        private long lastKey;
        private int lastVersion = -1;
        private @Nullable MapSheet last;

        /** The painter reads along rows, so the next cell is nearly always on the sheet just used. */
        private @Nullable MapSheet sheet(int x, int z) {
            long key = MapSheetBook.key(x >> 4, z >> 4);
            if (key != lastKey || lastVersion != sheetsVersion) {
                lastKey = key;
                lastVersion = sheetsVersion;
                last = SHEETS.get(key);
            }
            return last;
        }

        @Override
        public byte surface(int x, int z) {
            MapSheet sheet = sheet(x, z);
            return sheet == null ? MapGlyph.UNKNOWN : sheet.surface(x, z);
        }

        @Override
        public byte plan(MapStorey storey, int x, int z) {
            MapSheet sheet = sheet(x, z);
            return sheet == null ? MapGlyph.UNKNOWN : sheet.plan(storey, x, z);
        }

        @Override
        public short height(int x, int z) {
            MapSheet sheet = sheet(x, z);
            return sheet == null ? MapSheet.NO_HEIGHT : sheet.height(x, z);
        }
    };

    private ClientMapAtlas() {
    }

    /**
     * Called on every open payload, which covers three cases: the map was just unfolded, the holder
     * changed dimension, or the palette grew.
     *
     * <p>Only clears the cached parchment when the identity actually changed. The palette-growth
     * case is by far the most common — a new biome charted — and throwing away every region the
     * client has for it would mean re-downloading the whole map every time the holder walked into a
     * biome they had not seen before.
     */
    public static void open(UUID newMapId, Identifier newDimension, List<Identifier> newPalette) {
        boolean identityChanged = !newMapId.equals(mapId) || !newDimension.equals(dimension);
        mapId = newMapId;
        dimension = newDimension;
        palette = List.copyOf(newPalette);
        MapPages.countryChanged();
        if (identityChanged) {
            REGIONS.clear();
            SHEETS.clear();
            sheetsVersion++;
            groundY = Integer.MIN_VALUE;
            MapPages.clear();
            markers = List.of();
            entities = List.of();
        }
    }

    public static void close() {
        mapId = null;
        REGIONS.clear();
        SHEETS.clear();
        sheetsVersion++;
        groundY = Integer.MIN_VALUE;
        MapPages.clear();
        palette = List.of();
        markers = List.of();
        entities = List.of();
    }

    public static boolean isOpen() {
        return mapId != null;
    }

    public static Identifier dimension() {
        return dimension;
    }

    /** Merges an arriving region, discarding one addressed to a dimension the holder has left. */
    public static void acceptRegion(Identifier regionDimension, long key, byte[] runs) {
        if (!regionDimension.equals(dimension)) {
            return;
        }
        MapRegion.decode(runs)
                .resultOrPartial(err -> LOGGER.warn(
                        "[WizardsAndBeasts] Discarding malformed map region {}: {}", key, err))
                .ifPresent(region -> REGIONS.merge(key, region, (existing, incoming) -> {
                    existing.mergeFrom(incoming);
                    return existing;
                }));
        MapPages.countryChanged();
    }

    /** Takes in close-view sheets, unless they were drawn in a world the holder has left. */
    public static void acceptSheets(Identifier sheetDimension, List<MapSheetsS2CPayload.Packed> incoming) {
        if (!sheetDimension.equals(dimension)) {
            return;
        }
        sheetsVersion++;
        for (MapSheetsS2CPayload.Packed packed : incoming) {
            MapSheet sheet = MapSheet.unpack(packed.bytes());
            if (sheet == null) {
                LOGGER.warn("[WizardsAndBeasts] Discarding malformed map sheet {}", packed.key());
                continue;
            }
            SHEETS.put(packed.key(), sheet);
            MapPages.sheetChanged(packed.key());
        }
    }

    static Map<Long, MapSheet> sheets() {
        return SHEETS;
    }

    /** What the country painter reads, with the places the screen has laid out for this distance. */
    static CountrySource country(List<CountrySource.Place> places) {
        return new CountrySource() {
            @Override
            public @Nullable MapRelief relief(int chunkX, int chunkZ) {
                return reliefAt(chunkX, chunkZ);
            }

            @Override
            public MapGrowth growth(int chunkX, int chunkZ) {
                Identifier biome = biomeAt(chunkX, chunkZ);
                return biome == null ? MapGrowth.BARE : MapStyles.biome(biome).growth();
            }

            @Override
            public List<Place> places() {
                return places;
            }
        };
    }

    public static void acceptMarkers(Collection<MapMarker> incoming) {
        List<MapMarker> visible = new ArrayList<>(incoming.size());
        for (MapMarker marker : incoming) {
            if (marker.dimension().equals(dimension)) {
                visible.add(marker);
            }
        }
        markers = List.copyOf(visible);
        MapPages.countryChanged();
    }

    public static void acceptEntities(List<TrackedEntityEntry> incoming, int holderGroundY) {
        entities = List.copyOf(incoming);
        groundY = holderGroundY;
    }

    /** The floor something at this height is on, counted from the ground where the holder is. */
    public static MapStorey storeyOf(double y) {
        return groundY == Integer.MIN_VALUE ? MapStorey.GROUND : MapStorey.of((int) Math.floor(y), groundY);
    }

    public static List<MapMarker> markers() {
        return markers;
    }

    public static List<TrackedEntityEntry> entities() {
        return entities;
    }

    /** Biome id behind a palette index, or {@code null} for an index this client has no name for. */
    public static @Nullable Identifier biomeOf(short index) {
        return index >= 0 && index < palette.size() ? palette.get(index) : null;
    }

    /** The region containing a tile, or {@code null} when it has not arrived (or is uncharted). */
    public static @Nullable MapRegion region(int tileX, int tileZ) {
        return REGIONS.get(MapGeometry.regionKey(
                MapGeometry.tileToRegion(tileX), MapGeometry.tileToRegion(tileZ)));
    }

    /** Biome of a tile, or {@code null} when uncharted. */
    public static @Nullable Identifier biomeAt(int tileX, int tileZ) {
        MapRegion region = region(tileX, tileZ);
        return region == null ? null : biomeOf(region.biomeAt(tileX, tileZ));
    }

    /** Relief of a tile, or {@code null} when uncharted. */
    public static @Nullable MapRelief reliefAt(int tileX, int tileZ) {
        MapRegion region = region(tileX, tileZ);
        return region == null ? null : region.reliefAt(tileX, tileZ);
    }
}
