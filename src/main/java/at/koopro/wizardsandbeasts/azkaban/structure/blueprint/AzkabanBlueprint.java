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
 */
public record AzkabanBlueprint(Canvas canvas, List<List<String>> levels, List<String> below) {

    /** The middle of the shaft at floor height, in local coordinates: what the mod calls the fortress' centre. */
    public static final int CENTER_X = 23;
    public static final int CENTER_Y = Canvas.FLOOR;
    public static final int CENTER_Z = 23;

    /** Feet of somebody standing at the end of the pier. */
    public static final int PIER_X = 70;
    public static final int PIER_Y = Canvas.SEA + 2;
    public static final int PIER_Z = 52;

    public static AzkabanBlueprint draw(long seed) {
        Canvas canvas = new Canvas();
        Island.draw(canvas, new Random(seed ^ 0x15AL));
        Tower tower = new Tower(canvas, new Random(seed ^ 0x70EE2L));
        List<List<String>> levels = tower.draw();
        List<String> below = new OldFortress(canvas, new Random(seed ^ 0xE4212D15L)).draw();
        Landing.draw(canvas, new Random(seed ^ 0x1A2DL));
        canvas.connect();
        return new AzkabanBlueprint(canvas, levels, below);
    }
}
