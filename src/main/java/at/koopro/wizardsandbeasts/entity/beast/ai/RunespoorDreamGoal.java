package at.koopro.wizardsandbeasts.entity.beast.ai;

import at.koopro.wizardsandbeasts.creature.profile.CreatureActivity;
import at.koopro.wizardsandbeasts.entity.beast.RunespoorEntity;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import net.minecraft.world.entity.ai.goal.Goal;
import org.jspecify.annotations.NullMarked;

import java.util.EnumSet;

/**
 * The middle head has its way: a Runespoor can stay where it is for days, lost in visions (Fantastic Beasts). Here
 * that is long spells of a minute or two in which it does not move at all, the dreamer up and swaying, the other two
 * lying bored on the ground. A blow, a fight, or an intruder on its ground ends the dream.
 */
@NullMarked
public class RunespoorDreamGoal extends Goal {

    /** One chance in this many, each time it is asked with nothing else to do. */
    private static final int ODDS = 60;
    static final int SHORTEST = 1200;
    static final int LONGEST = 3000;

    private final RunespoorEntity mob;
    private int left;

    public RunespoorDreamGoal(RunespoorEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return ModuleManager.isEnabled(Module.CREATURES) && calm() && mob.onGround() && !mob.isInWater()
                && mob.getRandom().nextInt(reducedTickDelay(ODDS)) == 0;
    }

    @Override
    public boolean canContinueToUse() {
        return left > 0 && calm() && !mob.isInWater();
    }

    private boolean calm() {
        return mob.getTarget() == null && mob.hurtTime == 0 && !mob.isOnFire();
    }

    @Override
    public void start() {
        left = adjustedTickDelay(SHORTEST + mob.getRandom().nextInt(LONGEST - SHORTEST));
        mob.getNavigation().stop();
        mob.setActivity(CreatureActivity.REST);
    }

    @Override
    public void tick() {
        left--;
    }

    @Override
    public void stop() {
        mob.setActivity(CreatureActivity.IDLE);
    }
}
