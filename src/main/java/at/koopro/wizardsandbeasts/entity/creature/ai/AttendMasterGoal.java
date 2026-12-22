package at.koopro.wizardsandbeasts.entity.creature.ai;

import at.koopro.wizardsandbeasts.creature.ability.HouseholdService;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/** A house-elf at its master's heels, unless told to stay: it comes when they are six blocks off and stops at three. */
public final class AttendMasterGoal extends Goal {

    private static final double COME = 6.0;
    private static final double CLOSE_ENOUGH = 3.0;

    private final GenericBeastEntity elf;
    private final HouseholdService service;
    private @Nullable Player master;
    private int repath;

    public AttendMasterGoal(GenericBeastEntity elf, HouseholdService service) {
        this.elf = elf;
        this.service = service;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!ModuleManager.isEnabled(Module.CREATURES) || !service.inService(elf) || service.toldToStay(elf)) {
            return false;
        }
        master = service.master(elf);
        return master != null && elf.distanceTo(master) > COME;
    }

    @Override
    public boolean canContinueToUse() {
        return master != null && master.isAlive() && ModuleManager.isEnabled(Module.CREATURES)
                && service.serves(elf, master) && !service.toldToStay(elf) && elf.distanceTo(master) > CLOSE_ENOUGH;
    }

    @Override
    public void start() {
        repath = 0;
    }

    @Override
    public void tick() {
        if (master == null) {
            return;
        }
        elf.getLookControl().setLookAt(master, 10.0f, elf.getMaxHeadXRot());
        if (--repath <= 0) {
            repath = adjustedTickDelay(10);
            elf.getNavigation().moveTo(master, 1.35);
        }
    }

    @Override
    public void stop() {
        master = null;
        elf.getNavigation().stop();
    }
}
