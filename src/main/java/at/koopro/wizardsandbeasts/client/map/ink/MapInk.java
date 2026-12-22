package at.koopro.wizardsandbeasts.client.map.ink;

/** The map's few colours: old paper in two close tones, and iron-gall ink in three strengths. */
public final class MapInk {

    public static final int PAPER = 0xFFE6D5AC;
    public static final int PAPER_SHADE = 0xFFE1CFA4;
    public static final int FOLD = 0xFFC9B380;
    public static final int EDGE = 0xFFA98E58;

    public static final int INK = 0xFF3A2416;
    public static final int THIN = 0xFF7A6040;
    public static final int FAINT = 0xFFAE9468;
    /** The Marauders' own hand. */
    public static final int GREEN = 0xFF2F5A2C;
    /** The holder, their marks, and the doors. */
    public static final int RED = 0xFF8E2A22;

    /** No ink: the paper of the sheet shows. */
    public static final int NONE = 0;

    private MapInk() {
    }
}
