package at.koopro.wizardsandbeasts.world.landscape;

import static at.koopro.wizardsandbeasts.world.landscape.LandNoise.at;

/**
 * An underground lake, its hill and the three ways in, in one column of blocks.
 *
 * @param noiseX      the same place in the unseeded small noise
 * @param noiseZ      the same place in the unseeded small noise
 * @param share       how much of the ground above belongs to the hill, 0 to 1
 * @param vanilla     height of vanilla's land
 * @param top         height of the ground above
 * @param crag        1 on a crag, 0 beside it
 * @param ring        how far out: 1 is the wall of the hall
 * @param ceiling     the hall reaches up to here
 * @param floor       and down to here, lake bed, shore or island
 * @param hanging     length of a stalactite here
 * @param standing    height of a stalagmite here
 * @param pillar      blocks from the surface of a pillar's waist, 99 for none
 * @param island      blocks from the middle of the island
 * @param armLow      the waterway to the open water is open from here
 * @param armHigh     up to here
 * @param passageLow  the dry passage is open from here
 * @param passageHigh up to here
 * @param shaftX      blocks from the light shaft's middle at {@link #SHAFT_LEVEL}
 * @param shaftZ      blocks from the light shaft's middle at {@link #SHAFT_LEVEL}
 * @param leanX       how far the shaft leans for each block up
 * @param leanZ       how far the shaft leans for each block up
 */
public record CavernColumn(int x, int z, double noiseX, double noiseZ, double share, double vanilla, double top, double crag, double ring,
                           double ceiling, double floor, double hanging, double standing, double pillar, double island,
                           double armLow, double armHigh, double passageLow, double passageHigh,
                           double shaftX, double shaftZ, double leanX, double leanZ) {

    public static final CavernColumn NONE = new CavernColumn(0, 0, 0, 0, 0, 0, 0, 0, 99, 0, 0, 0, 0, 99, 99, 0, 0, 0, 0, 99, 99, 0, 0);
    static final int SHAFT_LEVEL = 92;
    private static final int WAIST = 82;
    private static final double OPEN = -0.4;
    private static final double ROCK = 0.15;

    /** What is left of vanilla's density at height {@code y}: above 0 is rock. */
    public double shape(int y, double density) {
        if (this == NONE) {
            return density;
        }
        if (open(y)) {
            return Math.min(density, OPEN);
        }
        double shaped = LandNoise.ground(y, density, share, vanilla, top);
        // No cave of vanilla's breaks into the hall.
        return ring < 1.14 && y > 40 && y < Math.max(ceiling + 8, 74) ? Math.max(shaped, ROCK) : shaped;
    }

    /** Whether the hall or one of its ways in is open here. */
    public boolean open(int y) {
        return y > armLow && y < armHigh || y > passageLow && y < passageHigh || hall(y) && !dripstone(y) || shaft(y);
    }

    /** Whether this is the lake's own biome: the hall and its covered ways in. */
    boolean inside(int y) {
        // Down past y 0, where the biome decides which caves are cut: none here.
        return ring < 1.25 && y > -12 && y < Math.max(ceiling + 2, 76)
                || y > armLow - 6 && y < armHigh + 2 && armHigh < 400 || y > passageLow - 3 && y < passageHigh + 2 && passageHigh < 400;
    }

    public boolean hall(int y) {
        return ring < 1 && y > floor && y < ceiling;
    }

    boolean dripstone(int y) {
        return y > ceiling - hanging || y < floor + standing || pillar < 1.8 * ((y - WAIST) / 22.0) * ((y - WAIST) / 22.0);
    }

    /** The light shaft, from the hall's ceiling up into the open. */
    public boolean shaft(int y) {
        double away = light(y);
        return away < 30 && y > CliffColumn.SEA + 6 && ring < 1.6
                && away < 6.5 + 2 * at(noiseX / 7, y / 7.0, noiseZ / 7) + Math.max(0, y - 106) * 0.5;
    }

    /** Blocks from the middle of the shaft at this height. */
    double light(int y) {
        return Math.hypot(shaftX - (y - SHAFT_LEVEL) * leanX, shaftZ - (y - SHAFT_LEVEL) * leanZ);
    }
}
