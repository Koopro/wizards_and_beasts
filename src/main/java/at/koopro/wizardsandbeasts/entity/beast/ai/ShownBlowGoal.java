package at.koopro.wizardsandbeasts.entity.beast.ai;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import org.jspecify.annotations.NullMarked;

/**
 * Melee whose blow is seen before it lands: in reach, the creature starts its attack clip, and the hit falls when the
 * clip gets there. A target that has stepped out of reach by then is missed, so the draw-back is a warning worth
 * watching for. The bespoke creatures' counterpart of the combat profiles' windup.
 */
@NullMarked
public class ShownBlowGoal extends MeleeAttackGoal {

    /** How much further than its first reach a blow still lands: it lunges. */
    private static final double LUNGE = 1.5;

    private final int windup;
    private final Runnable show;
    private int landsIn = -1;

    /**
     * @param windup ticks from the start of the clip to the hit
     * @param show   starts the clip
     */
    public ShownBlowGoal(PathfinderMob mob, double speed, int windup, Runnable show) {
        super(mob, speed, true);
        this.windup = windup;
        this.show = show;
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        if (landsIn < 0) {
            if (canPerformAttack(target)) {
                landsIn = adjustedTickDelay(windup);
                show.run();
            }
            return;
        }
        if (--landsIn > 0) {
            return;
        }
        landsIn = -1;
        resetAttackCooldown();
        double reach = mob.getBbWidth() + target.getBbWidth() + LUNGE;
        if (mob.distanceToSqr(target) <= reach * reach && mob.getSensing().hasLineOfSight(target)) {
            mob.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            mob.doHurtTarget(getServerLevel(mob), target);
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        super.stop();
        landsIn = -1;
    }
}
