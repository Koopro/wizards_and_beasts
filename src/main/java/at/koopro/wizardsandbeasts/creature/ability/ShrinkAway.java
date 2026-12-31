package at.koopro.wizardsandbeasts.creature.ability;

import at.koopro.wizardsandbeasts.creature.schedule.AiCadence;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.NonNull;

/**
 * Signature ability (Moke): it shrinks at will, which is why Muggles never noticed it (Fantastic Beasts). Startled by
 * someone walking up to it, or struck, it is a hand's breadth long in a moment, and grows again once it is left alone.
 * Hitbox and model shrink together ({@link GenericBeastEntity#applySizeScale}).
 *
 * @param minScale  how small, as a share of its size
 * @param radius    how near someone walking upright may come before it shrinks; creeping does not startle it
 * @param calmTicks how long it stays small after the last fright
 */
public record ShrinkAway(float minScale, double radius, int calmTicks) implements CreatureAbility {

    private static final String STARTLED = "shrunk";
    private static final int INTERVAL = 2;
    /** Share of its size lost, and gained back, per step: gone in half a second, back in five. */
    private static final float SHRINK_STEP = 0.16f;
    private static final float GROW_STEP = 0.016f;

    public static final MapCodec<ShrinkAway> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.floatRange(0.1f, 1.0f).optionalFieldOf("min_scale", 0.2f).forGetter(ShrinkAway::minScale),
            Codec.DOUBLE.optionalFieldOf("radius", 5.0).forGetter(ShrinkAway::radius),
            Codec.INT.optionalFieldOf("calm_ticks", 160).forGetter(ShrinkAway::calmTicks)
    ).apply(instance, ShrinkAway::new));

    @Override
    public CreatureAbility.Type type() {
        return CreatureAbility.Type.SHRINK_AWAY;
    }

    @Override
    public void tick(@NonNull GenericBeastEntity entity) {
        if (entity.level().isClientSide()) {
            return;
        }
        if (AiCadence.every(entity, 10) && entity.bondOwner() == null) {
            for (Player player : AbilitySupport.nearbyPlayers(entity, radius)) {
                if (!player.isCrouching()) {
                    entity.setCooldown(STARTLED, calmTicks);
                    break;
                }
            }
        }
        if (!AiCadence.every(entity, INTERVAL)) {
            return;
        }
        float now = entity.getSizeScale();
        float next = step(now, entity.getCooldown(STARTLED) > 0, minScale);
        if (next != now) {
            entity.applySizeScale(next);
        }
    }

    /** One step toward small (startled) or toward its full size. */
    static float step(float now, boolean startled, float minScale) {
        return startled ? Math.max(minScale, now - SHRINK_STEP) : Math.min(1.0f, now + GROW_STEP);
    }

    @Override
    public void onHurt(@NonNull GenericBeastEntity entity, @NonNull DamageSource source, float amount) {
        entity.setCooldown(STARTLED, calmTicks);
    }
}
