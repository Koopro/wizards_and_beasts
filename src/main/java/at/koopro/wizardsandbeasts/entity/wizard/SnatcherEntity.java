package at.koopro.wizardsandbeasts.entity.wizard;

import at.koopro.wizardsandbeasts.entity.inferius.InferiusRising;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NullMarked;

/**
 * A Snatcher: "gangs trying to earn gold by rounding up Muggle-borns and blood traitors" (<i>Deathly Hallows</i> ch. 19,
 * 23). They want people alive, since the Ministry pays for them, so what they cast stuns, slows and binds.
 *
 * <p>They leave Death Eaters and poachers alone, and any wizard as deep in the Dark Arts as a Death Eater. The red
 * armband is the films'. They have no spawn of their own in the world.
 */
@NullMarked
public class SnatcherEntity extends DuellingWizardEntity implements Enemy {

    /** How long a pack leader's bite or claws slow somebody. */
    private static final int WOUND_TICKS = 80;

    public SnatcherEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    public WizardNpcType.Side side() {
        return WizardNpcType.Side.SNATCHER;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, AurorEntity.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true,
                (player, level) -> !(player instanceof ServerPlayer wizard) || !InferiusRising.isDarkWizard(wizard)));
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !belongsToSomebody(target) && super.canAttack(target);
    }

    /**
     * Bitten by a werewolf in human shape, Bill Weasley kept scars and some wolfish habits but did not turn
     * (<i>Half-Blood Prince</i> ch. 29). So a wound that slows, and no infection.
     */
    @Override
    protected void wound(LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, WOUND_TICKS, 1), this);
    }
}
