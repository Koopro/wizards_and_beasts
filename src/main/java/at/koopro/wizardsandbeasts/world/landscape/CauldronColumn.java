package at.koopro.wizardsandbeasts.world.landscape;

/**
 * A mountain cauldron in one column of blocks.
 *
 * @param noiseX  the same place in the unseeded small noise
 * @param noiseZ  the same place in the unseeded small noise
 * @param share   how much of this column the mountain owns, 0 to 1
 * @param vanilla height of vanilla's land
 * @param top     height of the ground, or of the water in the valley
 * @param ring    how far out: below 56 the valley, 118 the crest, 240 the foot
 * @param cleft   blocks from the middle of the way in
 * @param water   depth of the valley's water here, 0 for none
 */
public record CauldronColumn(int x, int z, double noiseX, double noiseZ, double share, double vanilla, double top,
                             double ring, double cleft, int water) {

    public static final CauldronColumn NONE = new CauldronColumn(0, 0, 0, 0, 0, 0, 0, 999, 999, 0);

    /** What is left of vanilla's density at height {@code y}: above 0 is rock. */
    public double shape(int y, double density) {
        return LandNoise.ground(y, density, share, vanilla, top);
    }

    /** The floor of the cauldron, where the meadow is. */
    public boolean valley() {
        return ring < 72 && top < Cauldrons.LEVEL + 12;
    }
}
