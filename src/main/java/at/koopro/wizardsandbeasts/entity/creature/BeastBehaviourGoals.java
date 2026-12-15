package at.koopro.wizardsandbeasts.entity.creature;

import at.koopro.wizardsandbeasts.creature.Temperament;
import at.koopro.wizardsandbeasts.creature.Trait;
import at.koopro.wizardsandbeasts.creature.profile.CombatProfile;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.goal.GoalSelector;

/** Shared behaviour priorities for all locomotion types. */
final class BeastBehaviourGoals {
    private BeastBehaviourGoals() {}

    static void register(GenericBeastEntity beast, GoalSelector goalSelector, GoalSelector targetSelector) {
        Temperament temperament = beast.temperament();
        boolean canMelee = beast.definition() != null && beast.definition().attackDamage() > 0;
        boolean charge = beast.has(Trait.CHARGE);

        if (temperament == Temperament.PASSIVE || beast.has(Trait.FEARFUL)) {
            goalSelector.addGoal(1, new PanicGoal(beast, 1.4));
        }
        if (beast.has(Trait.FEARFUL)) {
            goalSelector.addGoal(2, new AvoidEntityGoal<>(beast, Player.class, 8.0f, 1.0, 1.3));
        }
        if (beast.has(Trait.FIRE_BREATH)) {
            goalSelector.addGoal(3, new at.koopro.wizardsandbeasts.entity.creature.ai.BreatheFireGoal(beast));
        }
        if (beast.has(Trait.DEATH_GAZE)) {
            goalSelector.addGoal(3, new at.koopro.wizardsandbeasts.entity.creature.ai.DeathGazeGoal(beast));
        }
        if (beast.has(Trait.COCKCROW_WEAKNESS)) {
            goalSelector.addGoal(3, new at.koopro.wizardsandbeasts.entity.creature.ai.RoosterCrowWeaknessGoal(beast));
        }
        if (canMelee && temperament != Temperament.PASSIVE) {
            // Approach speed comes from the combat profile, whose default is exactly the old figure,
            // so a creature that declares no profile closes at precisely the speed it always did.
            // CHARGE still wins, because it is a trait thirteen creatures already rely on.
            CombatProfile combat = beast.combatProfile();
            if (combat.isDefault()) {
                double approach = charge ? 1.45 : combat.approachSpeed();
                MeleeAttackGoal melee = new MeleeAttackGoal(beast, approach, true);
                // The body only, like CreatureCombatGoal. Vanilla's melee also claims the gaze, and the ranged and
                // breath goals above it hold the gaze whenever their target is in range, which locked melee out
                // for as long as the creature could shoot: a merperson or snallygaster never closed.
                melee.setFlags(java.util.EnumSet.of(net.minecraft.world.entity.ai.goal.Goal.Flag.MOVE));
                goalSelector.addGoal(4, melee);
            } else {
                // A declared profile is fought as declared: windup, recovery, range and retreat (BR-4).
                goalSelector.addGoal(4, new at.koopro.wizardsandbeasts.entity.creature.ai.CreatureCombatGoal(
                        beast, combat, charge ? 1.45 : 0.0));
            }
            HurtByTargetGoal retaliate = new HurtByTargetGoal(beast);
            if (beast.has(Trait.PACK)) {
                retaliate.setAlertOthers();
            }
            targetSelector.addGoal(1, retaliate);
            if (temperament == Temperament.HOSTILE) {
                // A hostile beast that has come to trust someone stops hunting them (it still answers a blow through
                // the retaliation goal above). Without this a bond profile on a hostile species would leave it
                // stalking the very person feeding it.
                targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(beast, Player.class, true,
                        (target, level) -> !beast.sparesAsBonded(target)));
            }
        }
    }
}
