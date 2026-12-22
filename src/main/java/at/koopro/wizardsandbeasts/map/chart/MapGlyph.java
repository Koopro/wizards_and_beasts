package at.koopro.wizardsandbeasts.map.chart;

/**
 * What one block column is on the Marauder's Map, as one byte.
 *
 * <p>Bytes and not an enum because a sheet holds up to a thousand of them and is written to disk, sent and painted
 * as whole arrays. The numbers are the save format: append, never renumber.
 */
public final class MapGlyph {

    /** Never seen. Drawn as bare parchment. */
    public static final byte UNKNOWN = 0;

    // -- Seen from above

    public static final byte GROUND = 1;
    public static final byte WATER = 2;
    /** The trunk of a round-crowned tree; its crown is drawn, the leaves around it are ground. */
    public static final byte TREE = 3;
    public static final byte PINE = 4;
    public static final byte PATH = 5;
    /** A roof. Only an outline until somebody goes in with the map. */
    public static final byte BUILDING = 6;
    public static final byte FENCE = 7;
    public static final byte BRIDGE = 8;
    /** Where the holder walked from under the sky into the hillside. */
    public static final byte CAVE = 9;

    // -- Seen from inside

    public static final byte FLOOR = 20;
    public static final byte WALL = 21;
    public static final byte DOOR = 22;
    /** A counter, a shelf, a shop window: in the way at knee height, not a wall. */
    public static final byte FURNITURE = 23;
    public static final byte STAIRS = 24;
    public static final byte POOL = 25;

    private MapGlyph() {
    }

    /** True for a cell of a room that a person can stand in, which is what a wall is drawn against. */
    public static boolean isRoom(byte glyph) {
        return glyph == FLOOR || glyph == DOOR || glyph == FURNITURE || glyph == STAIRS || glyph == POOL;
    }
}
