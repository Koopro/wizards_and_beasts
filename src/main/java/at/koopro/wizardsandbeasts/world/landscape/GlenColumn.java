package at.koopro.wizardsandbeasts.world.landscape;

/**
 * The highlands in one column of blocks: a height, and where there is one a tarn, a small lake far above the valley.
 *
 * @param x       block
 * @param z       block
 * @param noiseX  the same place in the unseeded small noise
 * @param noiseZ  the same place in the unseeded small noise
 * @param share   how much of this column the highlands own, 0 to 1
 * @param vanilla height of vanilla's land
 * @param top     height of the ground, or of the water where a tarn lies
 * @param glen    blocks from the water's edge of the loch or river in the valley, negative in the water
 * @param tarn    depth of a tarn's water, 0 for none
 */
public record GlenColumn(int x, int z, double noiseX, double noiseZ, double share, double vanilla, double top, double glen, int tarn) {

    public static final GlenColumn NONE = new GlenColumn(0, 0, 0, 0, 0, 0, 0, 0, 0);


    /** What is left of vanilla's density at height {@code y}: above 0 is rock. */
    public double shape(int y, double density) {
        return LandNoise.ground(y, density, share, vanilla, top);
    }
}
