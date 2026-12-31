package at.koopro.wizardsandbeasts.azkaban.structure.blueprint;

import java.util.List;
import java.util.Random;

/**
 * The whole of Azkaban, drawn from one seed: the island with its landing and graves, the three-cornered tower of the
 * films with its rolled rooms, and under the shaft what is left of Ekrizdis' own fortress.
 *
 * <p>The same seed always draws the same prison, which is what lets every chunk be copied on its own.
 *
 * @param canvas  every block
 * @param levels  the room kinds of each level, for the reports and the tests
 * @param below   the room kinds of the old fortress
 * @param cells   every cell that can be locked, lowest first
 * @param caveMouth where the sailors' passage meets the open sea: x, y, z, just above the water
 */
public record AzkabanBlueprint(Canvas canvas, List<List<String>> levels, List<String> below, List<Cell> cells,
                               int[] caveMouth) {

    /** The middle of the shaft at floor height, in local coordinates: what the mod calls the fortress' centre. */
    public static final int CENTER_X = 23;
    public static final int CENTER_Y = Canvas.FLOOR;
    public static final int CENTER_Z = 23;

    /** Feet of somebody standing at the end of the pier. */
    public static final int PIER_X = 70;
    public static final int PIER_Y = Canvas.SEA + 2;
    public static final int PIER_Z = 52;

    /** The locker behind the gate desk, where a prisoner's belongings are kept: the two corners of its barrels. */
    public static final int[] LOCKER_FROM = {34, Canvas.FLOOR + 1, 17};
    public static final int[] LOCKER_TO = {34, Canvas.FLOOR + 3, 18};

    /** Where the warden stands: behind the gate desk, looking west at whoever comes in. */
    public static final int[] WARDEN = {32, Canvas.FLOOR + 1, 19};
    public static final float WARDEN_YAW = 90.0f;
    /** Where the warden stops on his rounds, a few steps inside the gate, and the way he looks there: out. */
    public static final int[] GATE_POST = {27, Canvas.FLOOR + 1, 27};
    public static final float GATE_YAW = -45.0f;

    /** The long wall runs along x + z = this; more is outside. */
    public static final int LONG_WALL = Tower.LEG;

    /**
     * A cell with a door that locks. All spots are x, y, z at foot height.
     *
     * @param level   gallery it opens onto, 0 at the bottom
     * @param feet    where a prisoner stands
     * @param door    the lower half of the door
     * @param outside on the gallery in front of the door
     * @param mirrored whether the cell lies on the wall along z; its door then looks east instead of south
     */
    public record Cell(int level, int[] feet, int[] door, int[] outside, boolean mirrored) {}

    /**
     * A room of the old fortress with a chest in it.
     *
     * @param room  its name, as in {@link #below}
     * @param east  rooms east of the one the stair comes down in, or west when negative
     * @param south the same southwards
     */
    public record ChestRoom(String room, int east, int south) {}

    public List<ChestRoom> chestRooms() {
        return OldFortress.withChests(canvas, below);
    }

    public static AzkabanBlueprint draw(long seed) {
        Canvas canvas = new Canvas();
        Island.draw(canvas, new Random(seed ^ 0x15AL));
        Tower tower = new Tower(canvas, new Random(seed ^ 0x70EE2L));
        List<List<String>> levels = tower.draw();
        List<String> below = new OldFortress(canvas, new Random(seed ^ 0xE4212D15L)).draw();
        Landing.draw(canvas, new Random(seed ^ 0x1A2DL));
        int[] mouth = SeaPassage.draw(canvas, new Random(seed ^ 0x5A110A5L));
        canvas.connect();
        return new AzkabanBlueprint(canvas, levels, below, tower.lockable(), mouth);
    }
}
