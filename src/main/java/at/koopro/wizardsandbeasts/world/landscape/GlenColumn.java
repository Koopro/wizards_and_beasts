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

    /** How far vanilla's own bumps may stick out of the target where the highlands have little share. */
    private static final double TOLERANCE = 30;
    /** Below this under the ground vanilla's caves are left alone. */
    private static final double SKIN = 24;
    private static final double SOFT = 16;

    /** What is left of vanilla's density at height {@code y}: above 0 is rock. */
    public double shape(int y, double density) {
        if (share <= 0) {
            return density;
        }
        double rock = top - y;
        double tolerance = TOLERANCE * (1 - LandNoise.smooth(0, 0.6, share));
        if (rock < -tolerance) {
            return Math.min(density, LandNoise.clamp((rock + tolerance) / SOFT, -0.4, -0.01));
        }
        if (rock > tolerance && y > Math.min(vanilla, top) - SKIN) {
            return Math.max(density, LandNoise.clamp((rock - tolerance) / SOFT, 0.01, 0.4));
        }
        return density;
    }
}
