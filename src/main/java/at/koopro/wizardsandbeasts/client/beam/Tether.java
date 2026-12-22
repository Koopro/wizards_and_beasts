package at.koopro.wizardsandbeasts.client.beam;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A line held between the wand and what it carries: {@code segments} straight pieces along a curve that sags
 * {@code sag} pixels below the straight line at its middle and sways a little with the tick. Wingardium Leviosa and
 * Accio draw it: the thing is being held, not hit, so the line hangs instead of driving straight.
 *
 * <p>Interpretation: Hogwarts Legacy draws a line from the wand to a levitated or summoned object. The books and the
 * films give these charms no visible line at all, which is why the tether is faint and thin.
 *
 * @param segments pieces of the curve (1..32); more is smoother
 * @param sag      how far the middle hangs below the straight line, in pixels
 * @param swayTicks one slow sway of the middle takes this many ticks
 */
public record Tether(int segments, float sag, int swayTicks) implements BeamShape {

    private static final float PX = 1f / 16f;

    public static final MapCodec<Tether> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(1, 32).optionalFieldOf("segments", 10).forGetter(Tether::segments),
            Codec.FLOAT.optionalFieldOf("sag", 8f).forGetter(Tether::sag),
            Codec.intRange(1, 80).optionalFieldOf("sway_ticks", 40).forGetter(Tether::swayTicks)
    ).apply(instance, Tether::new));

    @Override
    public MapCodec<? extends BeamShape> codec() {
        return CODEC;
    }

    @Override
    public void render(BeamStyle style, Vec3 origin, Vec3 target, float progress, int seed,
                       PoseStack poseStack, SubmitNodeCollector collector, int ticks, float partialTick) {
        BeamGeometry.submitPath(style, joints(origin, target, ticks, partialTick), progress, seed, poseStack,
                collector, ticks, partialTick);
    }

    /**
     * The curve's joints: both ends exactly on {@code origin} and {@code target}, the middle lowest. The sag is a
     * parabola ({@code 4t(1-t)}), scaled by a slow sway between 70 and 100 per cent so a held line breathes.
     */
    Vec3[] joints(Vec3 origin, Vec3 target, int ticks, float partialTick) {
        int pieces = Math.max(1, segments);
        float sway = 0.85f + 0.15f * Mth.sin((ticks + partialTick) / Math.max(1, swayTicks) * (float) (Math.PI * 2.0));
        double drop = sag * PX * sway;
        Vec3[] path = new Vec3[pieces + 1];
        for (int i = 0; i <= pieces; i++) {
            double t = (double) i / pieces;
            path[i] = origin.lerp(target, t).subtract(0.0, drop * 4.0 * t * (1.0 - t), 0.0);
        }
        path[0] = origin;
        path[pieces] = target;
        return path;
    }
}
