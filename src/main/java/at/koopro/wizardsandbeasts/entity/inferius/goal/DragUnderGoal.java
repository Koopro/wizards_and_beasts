package at.koopro.wizardsandbeasts.entity.inferius.goal;

import at.koopro.wizardsandbeasts.entity.creature.KelpieEntity;
import at.koopro.wizardsandbeasts.entity.inferius.InferiusEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * Takes hold of somebody in the water and sinks with them (Half-Blood Prince ch. 26).
 *
 * <p>Bounded: at most {@link #HOLD_TICKS}, broken by {@link #BREAK_FREE_DAMAGE} dealt to it, by getting out of reach or
 * by getting out of the water, and then {@link #COOLDOWN} before the next. Vanilla does the drowning; the hold only
 * makes the breath run out faster, as the Kelpie's does.
 */
public final class DragUnderGoal extends Goal {

    public static final int HOLD_TICKS = 100;
    public static final float BREAK_FREE_DAMAGE = 5.0f;
    public static final int COOLDOWN = 80;
    private static final double REACH = 2.0;
    private static final double SINK = 0.12;

    private final InferiusEntity inferius;
    private @Nullable LivingEntity victim;
    private int ticks;
    private int readyAt;
    private float healthAtGrab;

    public DragUnderGoal(InferiusEntity inferius) {
        this.inferius = inferius;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private boolean canHold(@Nullable LivingEntity target) {
        return target != null && target.isAlive() && target.isInWater() && inferius.isInWater()
                && !(target instanceof Player player && player.getAbilities().invulnerable)
                && inferius.distanceToSqr(target) <= REACH * REACH;
    }

    @Override
    public boolean canUse() {
        return inferius.tickCount >= readyAt && canHold(inferius.getTarget());
    }

    @Override
    public boolean canContinueToUse() {
        return ticks < HOLD_TICKS && canHold(victim) && healthAtGrab - inferius.getHealth() < BREAK_FREE_DAMAGE;
    }

    @Override
    public void start() {
        victim = inferius.getTarget();
        ticks = 0;
        healthAtGrab = inferius.getHealth();
        inferius.getNavigation().stop();
        inferius.setState(InferiusEntity.State.DRAGGING);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (victim == null) {
            return;
        }
        ticks++;
        inferius.getLookControl().setLookAt(victim, 30, 30);
        Vec3 pull = inferius.position().subtract(victim.position()).multiply(1, 0, 1).scale(0.08);
        victim.setDeltaMovement(pull.x, Math.min(victim.getDeltaMovement().y, -SINK), pull.z);
        victim.hurtMarked = true;
        inferius.setDeltaMovement(inferius.getDeltaMovement().multiply(0.5, 0, 0.5).add(0, -SINK, 0));
        // Whoever drowns in its hands was killed by it: vanilla's drowning names nobody.
        victim.setLastHurtByMob(inferius);
        KelpieEntity.drown(victim);
    }

    @Override
    public void stop() {
        victim = null;
        readyAt = inferius.tickCount + COOLDOWN;
        inferius.clearState(InferiusEntity.State.DRAGGING);
    }
}
