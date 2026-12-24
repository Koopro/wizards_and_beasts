package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.ability.AbilityIds;
import at.koopro.wizardsandbeasts.ability.AbilityProficiency;
import at.koopro.wizardsandbeasts.ability.PlayerAbilityHelper;
import at.koopro.wizardsandbeasts.apparition.ApparitionServerLogic;
import at.koopro.wizardsandbeasts.apparition.ApparitionStartResult;
import at.koopro.wizardsandbeasts.apparition.ApparitionTier;
import at.koopro.wizardsandbeasts.apparition.charge.ApparitionCharge;
import at.koopro.wizardsandbeasts.apparition.charge.Destabilization;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.ministry.MinistryRecords;
import at.koopro.wizardsandbeasts.ministry.law.MagicalOffence;
import at.koopro.wizardsandbeasts.ministry.licence.MinistryLicenceTags;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace;
import at.koopro.wizardsandbeasts.ministry.trace.WizardingAge;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;
import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.retire;

/**
 * Apparating without a licence is illegal, not impossible (GoF ch. 6; the trio in <i>Deathly Hallows</i>): with the
 * Ministry on, the jump goes through, teaches as much as any other, and is only filed when somebody has a way of
 * knowing about it.
 */
public final class UnlicensedApparitionTests {

    /** Out of an official's sight, and far enough that the jump counts as practice. */
    private static final double AWAY = 40.0;

    private UnlicensedApparitionTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        // Alone: "nobody watching" must be true, see PoachingTests.
        tests.addAlone("apparition_unlicensed_is_illegal_not_impossible",
                "apparition: without a licence the jump starts and teaches; it is filed for a splinch, for the Trace on "
                        + "an underage wizard and in an official's sight, and otherwise not at all",
                UnlicensedApparitionTests::illegalNotImpossible);
    }

    private static void illegalNotImpossible(GameTestHelper helper) {
        Runnable ministry = WizardTestSupport.leaseModule(Module.MINISTRY);
        Runnable apparition = WizardTestSupport.leaseModule(Module.APPARITION);
        Runnable abilities = WizardTestSupport.leaseModule(Module.PLAYER_ABILITIES);
        ServerPlayer learner = WizardTestSupport.placeMockPlayer(helper, "Unlicensed", GameType.SURVIVAL);
        WizardTestSupport.parkAtOrigin(helper, learner);
        Mob official = null;
        try {
            helper.getLevel().getEntitiesOfClass(LivingEntity.class, learner.getBoundingBox().inflate(AWAY + 24.0),
                    e -> !(e instanceof Player) && e.getType().is(MinistryLicenceTags.MINISTRY_OFFICIALS))
                    .forEach(Entity::discard);
            HeritageAPI.commit(learner, Heritage.WIZARDKIND, HeritageVariant.HALF_BLOOD);
            PlayerAbilityHelper.setApparitionUnlocked(learner, true);
            PlayerAbilityHelper.setApparitionLicensed(learner, false);
            MinistryTrace.setAge(learner, WizardingAge.COMING_OF_AGE);
            Vec3 home = learner.position();
            Vec3 away = home.add(0.0, AWAY, 0.0);

            ApparitionStartResult gate = ApparitionServerLogic.evaluateStart(learner);
            check(helper, gate == ApparitionStartResult.STARTED, () -> "an unlicensed wizard was refused: " + gate);

            // A clean jump nobody sees: they arrive, they learn, nothing is filed.
            float before = AbilityProficiency.get(learner, AbilityIds.APPARITION);
            jump(learner, away, 0);
            check(helper, learner.position().distanceTo(away) < 1.0, () -> "the jump did not arrive");
            check(helper, AbilityProficiency.get(learner, AbilityIds.APPARITION) > before,
                    () -> "a clean unlicensed jump taught nothing, so nobody could ever qualify for the test");
            expectFiled(helper, learner, 0, "an unseen, clean jump was filed");

            // An official at the near end sees them arrive, and sees them leave again.
            official = (Mob) ModEntities.GOBLIN_TELLER.get().spawn(helper.getLevel(),
                    helper.absolutePos(new BlockPos(2, 1, 2)), EntitySpawnReason.COMMAND);
            check(helper, official != null, () -> "setup: no official to watch");
            official.setNoAi(true);
            jump(learner, home, 0);
            expectFiled(helper, learner, 1, "an official saw them arrive and it was not filed once");
            jump(learner, away, 0);
            expectFiled(helper, learner, 2, "an official saw them leave and it was not filed once");
            official.discard();

            // Nobody watching: the Trace tells on somebody underage, and on nobody else.
            MinistryTrace.setAge(learner, WizardingAge.COMING_OF_AGE - 1);
            jump(learner, home, 0);
            expectFiled(helper, learner, 3, "the Trace missed an underage wizard");
            MinistryTrace.setAge(learner, WizardingAge.COMING_OF_AGE);

            // A splinch is always found out, and only once per jump.
            jump(learner, away, 5);
            check(helper, ApparitionServerLogic.isSplinched(learner), () -> "setup: the late release did not splinch");
            expectFiled(helper, learner, 4, "a splinched wizard was not filed once");

            // Licensed, even in front of the Trace: nothing.
            PlayerAbilityHelper.setApparitionLicensed(learner, true);
            jump(learner, home, 5);
            expectFiled(helper, learner, 4, "a licensed wizard was filed");
            helper.succeed();
        } finally {
            if (official != null) {
                official.discard();
            }
            retire(helper, learner);
            abilities.run();
            apparition.run();
            ministry.run();
        }
    }

    /** One finished attempt, let go {@code missTicks} off the window, with nothing else against the wizard. */
    private static void jump(ServerPlayer wizard, Vec3 destination, int missTicks) {
        ApparitionCharge charge = new ApparitionCharge(ApparitionTier.BLINK, 0.0f,
                ApparitionServerLogic.windowFloorTicks(wizard), null, wizard.position());
        charge.setDestination(destination);
        wizard.setHealth(wizard.getMaxHealth());
        ApparitionServerLogic.completeAttempt(wizard, charge, missTicks, new Destabilization(0, false, false, false,
                false, false, ApparitionServerLogic.isLicensed(wizard)));
    }

    private static void expectFiled(GameTestHelper helper, ServerPlayer wizard, int expected, String failure) {
        int filed = MinistryRecords.get(wizard).offenceCount(MagicalOffence.UNLICENSED_APPARITION);
        check(helper, filed == expected, () -> failure + " (on file: " + filed + ", expected " + expected + ")");
    }
}
