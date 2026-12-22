package at.koopro.wizardsandbeasts.entity.creature.ai;

import at.koopro.wizardsandbeasts.creature.ability.LulledByMusic;
import at.koopro.wizardsandbeasts.creature.profile.CreatureActivity;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Holds a creature asleep while {@link LulledByMusic} says so: above every other goal, so it neither walks nor bites. */
public final class LulledSleepGoal extends Goal {

    private final GenericBeastEntity beast;
    private final LulledByMusic lull;

    public LulledSleepGoal(GenericBeastEntity beast, LulledByMusic lull) {
        this.beast = beast;
        this.lull = lull;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return ModuleManager.isEnabled(Module.CREATURES) && lull.asleep(beast);
    }

    @Override
    public void start() {
        beast.getNavigation().stop();
        beast.setTarget(null);
        beast.setActivity(CreatureActivity.SLEEP);
    }

    @Override
    public void tick() {
        beast.setTarget(null);   // the target goals run beside this one and would keep offering somebody
    }

    @Override
    public void stop() {
        beast.setActivity(CreatureActivity.IDLE);
    }
}
