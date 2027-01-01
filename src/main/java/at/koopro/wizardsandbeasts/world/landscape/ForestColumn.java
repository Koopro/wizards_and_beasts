package at.koopro.wizardsandbeasts.world.landscape;

/**
 * The floor of the ancient forest in one column of blocks.
 *
 * @param x       block
 * @param z       block
 * @param noiseX  the same place in the unseeded small noise
 * @param noiseZ  the same place in the unseeded small noise
 * @param share   how much of this column the forest owns, 0 to 1
 * @param vanilla height of vanilla's land
 * @param top     height of the ground, or of the water where the brook runs
 * @param glade   blocks from the edge of the nearest glade, negative inside
 * @param brook   blocks from the middle of the brook
 * @param water   depth of the brook here, 0 for none
 */
public record ForestColumn(int x, int z, double noiseX, double noiseZ, double share, double vanilla, double top,
                           double glade, double brook, int water) {

    static final double FAR = 999;
    public static final ForestColumn NONE = new ForestColumn(0, 0, 0, 0, 0, 0, 0, FAR, FAR, 0);

    /** The same column with the brook run dry. */
    ForestColumn dry() {
        return new ForestColumn(x, z, noiseX, noiseZ, share, vanilla, AncientForest.BROOK + 1, glade, brook, 0);
    }

    /** What is left of vanilla's density at height {@code y}: above 0 is rock. */
    public double shape(int y, double density) {
        return LandNoise.ground(y, density, share, vanilla, top);
    }
}
