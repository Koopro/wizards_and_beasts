package at.koopro.wizardsandbeasts.creature.ability;

import at.koopro.wizardsandbeasts.creature.profile.CreatureActivity;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumSet;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;

/**
 * Common ability: struck, it runs for it, much faster than it ever walks, kicking up what it stands on. For the small
 * quick creatures (Gnome, Imp, Jarvey, Nogtail…) that no source credits with disappearing; those that do vanish have
 * {@link BlinkAway}.
 *
 * @param speed         how much faster than its walk, as a factor
 * @param durationTicks how long the bolt lasts
 * @param cooldownTicks from one bolt to the next
 */
public record BoltAway(double speed, int durationTicks, int cooldownTicks) implements CreatureAbility {

    /** Counts down while it bolts. */
    static final String BOLTING = "bolting";
    private static final String COOLDOWN_KEY = "bolt";

    public static final MapCodec<BoltAway> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.DOUBLE.optionalFieldOf("speed", 1.9).forGetter(BoltAway::speed),
            Codec.INT.optionalFieldOf("duration_ticks", 50).forGetter(BoltAway::durationTicks),
            Codec.INT.optionalFieldOf("cooldown_ticks", 100).forGetter(BoltAway::cooldownTicks)
    ).apply(instance, BoltAway::new));

    @Override
    public CreatureAbility.Type type() {
        return CreatureAbility.Type.BOLT_AWAY;
    }

    @Override
    public void onHurt(@NonNull GenericBeastEntity entity, @NonNull DamageSource source, float amount) {
        if (entity.isAlive() && source.getEntity() != null && entity.getCooldown(COOLDOWN_KEY) <= 0) {
            entity.setCooldown(COOLDOWN_KEY, cooldownTicks);
            entity.setCooldown(BOLTING, durationTicks);
        }
    }

    @Override
    public void registerGoals(@NonNull GenericBeastEntity entity, @NonNull GoalSelector goalSelector) {
        goalSelector.addGoal(1, new BoltGoal(entity, speed));
    }

    /** Away from whoever struck it, and again from there, until the fright is over. */
    static final class BoltGoal extends Goal {
        private final GenericBeastEntity mob;
        private final double speed;
        private Vec3 from = Vec3.ZERO;

        BoltGoal(GenericBeastEntity mob, double speed) {
            this.mob = mob;
            this.speed = speed;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return ModuleManager.isEnabled(Module.CREATURES) && mob.getCooldown(BOLTING) > 0;
        }

        @Override
        public void start() {
            from = mob.getLastHurtByMob() != null ? mob.getLastHurtByMob().position() : mob.position();
            mob.getNavigation().stop();
            mob.setActivity(CreatureActivity.FLEE);
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (mob.getNavigation().isDone()) {
                Vec3 away = LandRandomPos.getPosAway(mob, 14, 6, from);
                if (away == null) {
                    // In a pen or a room most of the far spots are no ground at all, and it stood still in mid-flight.
                    away = LandRandomPos.getPosAway(mob, 7, 1, from);
                }
                if (away != null) {
                    mob.getNavigation().moveTo(away.x, away.y, away.z, speed);
                }
            }
            if (mob.tickCount % 3 == 0 && mob.onGround() && mob.level() instanceof ServerLevel level) {
                BlockState ground = mob.getBlockStateOn();
                if (!ground.isAir()) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
                            mob.getX(), mob.getY() + 0.05, mob.getZ(), 3, 0.15, 0.02, 0.15, 0.02);
                }
            }
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
            mob.setActivity(CreatureActivity.IDLE);
        }
    }
}
