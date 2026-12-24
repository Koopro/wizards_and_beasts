package at.koopro.wizardsandbeasts.entity.wizard;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NullMarked;

/**
 * A poacher. They want no trouble: whoever keeps {@link #KEEP_AWAY} blocks away is let be. Nearer than that, or once
 * struck, they duel. Aurors hunt them, and they know it.
 */
@NullMarked
public class PoacherEntity extends DuellingWizardEntity {

    /** Nearer than this a wizard is somebody who has seen too much. */
    public static final double KEEP_AWAY = 10.0;

    public PoacherEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    public WizardNpcType.Side side() {
        return WizardNpcType.Side.POACHER;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, AurorEntity.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true,
                (player, level) -> player.distanceToSqr(this) < KEEP_AWAY * KEEP_AWAY));
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !belongsToSomebody(target) && super.canAttack(target);
    }
}
