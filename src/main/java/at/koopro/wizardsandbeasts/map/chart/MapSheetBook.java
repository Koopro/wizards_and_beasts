package at.koopro.wizardsandbeasts.map.chart;

import org.jspecify.annotations.Nullable;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The close-view sheets of one dimension, kept packed.
 *
 * <p>Packed because a world somebody has really walked has thousands of them and the save writes them all: holding the
 * bytes means a save copies arrays instead of compressing every sheet again. A sheet is unpacked for the moment it is
 * drawn on, which happens to a handful at a time.
 */
public final class MapSheetBook {

    /** Sheets kept for one dimension, a square of two kilometres. The ones longest untouched go first. */
    public static final int MAX_SHEETS = 16384;

    private final LinkedHashMap<Long, byte[]> sheets = new LinkedHashMap<>();

    public static long key(int chunkX, int chunkZ) {
        return (chunkX & 0xFFFFFFFFL) | ((long) chunkZ << 32);
    }

    public static int keyX(long key) {
        return (int) key;
    }

    public static int keyZ(long key) {
        return (int) (key >> 32);
    }

    public byte @Nullable [] packed(long key) {
        return sheets.get(key);
    }

    public boolean hasSurface(long key) {
        byte[] packed = sheets.get(key);
        return packed != null && MapSheet.packedHasSurface(packed);
    }

    /** The sheet to read or draw on, a new one when there is none. Nothing is kept until {@link #put}. */
    public MapSheet open(long key) {
        byte[] packed = sheets.get(key);
        MapSheet sheet = packed == null ? null : MapSheet.unpack(packed);
        return sheet == null ? new MapSheet() : sheet;
    }

    public void put(long key, MapSheet sheet) {
        putPacked(key, sheet.pack());
    }

    public void putPacked(long key, byte[] packed) {
        sheets.remove(key);
        sheets.put(key, packed);
        Iterator<Long> oldest = sheets.keySet().iterator();
        while (sheets.size() > MAX_SHEETS) {
            oldest.next();
            oldest.remove();
        }
    }

    public Map<Long, byte[]> all() {
        return java.util.Collections.unmodifiableMap(sheets);
    }

    public int size() {
        return sheets.size();
    }
}
