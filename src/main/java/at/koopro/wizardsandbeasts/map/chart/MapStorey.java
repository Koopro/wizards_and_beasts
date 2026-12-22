package at.koopro.wizardsandbeasts.map.chart;

/** The three floors the map tells apart: above the street, the street itself, and below it. */
public enum MapStorey {
    UPPER,
    GROUND,
    BELOW;

    /** Blocks above the ground a floor must lie to be an upper one: a raised shop floor is still the street's. */
    public static final int UPPER_FROM = 4;
    /** Blocks below the ground a floor must lie to be a cellar: three steps down to a door are not. */
    public static final int BELOW_FROM = 3;

    private static final MapStorey[] VALUES = values();

    public static MapStorey of(int y, int groundY) {
        if (y >= groundY + UPPER_FROM) {
            return UPPER;
        }
        return y <= groundY - BELOW_FROM ? BELOW : GROUND;
    }

    public static MapStorey byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : GROUND;
    }
}
