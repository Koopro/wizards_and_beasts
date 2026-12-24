package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.entity.spell.SpellProjectileEntity;
import at.koopro.wizardsandbeasts.entity.wizard.AurorEntity;
import at.koopro.wizardsandbeasts.entity.wizard.DarkWizardEntity;
import at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity;
import at.koopro.wizardsandbeasts.entity.wizard.PoacherEntity;
import at.koopro.wizardsandbeasts.entity.wizard.SnatcherEntity;
import at.koopro.wizardsandbeasts.entity.wizard.WizardNpcType;
import at.koopro.wizardsandbeasts.entity.wizard.WizardNpcTypes;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;

import java.util.List;
import java.util.Map;

import static at.koopro.wizardsandbeasts.gametest.WizardDuelTests.Y;
import static at.koopro.wizardsandbeasts.gametest.WizardDuelTests.around;
import static at.koopro.wizardsandbeasts.gametest.WizardDuelTests.auror;
import static at.koopro.wizardsandbeasts.gametest.WizardDuelTests.become;
import static at.koopro.wizardsandbeasts.gametest.WizardDuelTests.dark;
import static at.koopro.wizardsandbeasts.gametest.WizardDuelTests.id;
import static at.koopro.wizardsandbeasts.gametest.WizardDuelTests.lease;
import static at.koopro.wizardsandbeasts.gametest.WizardDuelTests.player;
import static at.koopro.wizardsandbeasts.gametest.WizardDuelTests.stage;
import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** Snatchers and poachers: whom they fight, whom they let be, and who of them runs. */
public final class OutlawTests {

    private static final int LONG = 900;
    /** Long enough for every target goal to have looked round several times. */
    private static final int PATIENCE = 120;

    private OutlawTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("outlaws_every_kind_comes_dressed_and_armed",
                "Snatchers and poachers: each kind stands there with everything its file names",
                OutlawTests::dressed, LONG);
        tests.addAlone("outlaws_aurors_duel_both",
                "Snatchers and poachers: an Auror and either of them trade spells",
                OutlawTests::aurorsDuelBoth, LONG);
        tests.addAlone("outlaws_leave_each_other_and_death_eaters_alone",
                "Snatchers and poachers: no duel among themselves, none between Snatchers and Death Eaters",
                OutlawTests::peace, LONG);
        tests.addAlone("outlaws_poacher_lets_a_distant_wizard_be",
                "poachers: ten blocks away is let be; nearer is not, and neither is whoever strikes first",
                OutlawTests::keepingAway, LONG);
        tests.addAlone("outlaws_novice_runs_once_alone",
                "Snatchers: the novice stands while another is there and runs when they are gone",
                OutlawTests::noviceRuns, LONG);
        tests.addAlone("outlaws_egg_thief_keeps_running",
                "poachers: the egg thief gets away from whoever comes near",
                OutlawTests::thiefRuns, LONG);
        tests.addAlone("outlaws_pack_leader_wounds_and_infects_nobody",
                "Snatchers: the pack leader walks up and strikes; the wound slows and makes no werewolf",
                OutlawTests::packLeader, LONG);
        tests.addAlone("outlaws_never_turn_on_a_pet",
                "Snatchers and poachers: somebody's wolf is no target, even one that has bitten them",
                OutlawTests::pets, LONG);
    }

    private static void dressed(GameTestHelper helper) {
        stage(helper);
        int seen = 0;
        for (Map.Entry<Identifier, WizardNpcType> entry : WizardNpcTypes.all().entrySet()) {
            WizardNpcType kind = entry.getValue();
            if (kind.side() != WizardNpcType.Side.SNATCHER && kind.side() != WizardNpcType.Side.POACHER) {
                continue;
            }
            seen++;
            String name = entry.getKey().getPath();
            DuellingWizardEntity wizard = kind.side() == WizardNpcType.Side.SNATCHER
                    ? snatcher(helper, name, 12, 12) : poacher(helper, name, 12, 12);
            check(helper, wizard.side() == kind.side() && wizard.armed(), () -> name + " has no wand");
            check(helper, wizard.worn().size() == kind.outfit().size(), () -> name + " wears only " + wizard.worn());
            check(helper, kind.faces().isEmpty() || kind.faces().contains(wizard.face()),
                    () -> name + " has the face " + wizard.face());
            check(helper, wizard.getMaxHealth() == kind.health()
                            && wizard.getAttributeValue(Attributes.FOLLOW_RANGE) == kind.manner().followRange(),
                    () -> name + " is not as its file says");
            wizard.discard();
        }
        int kinds = seen;
        check(helper, kinds == 12, () -> "kinds loaded: " + kinds);
        helper.succeed();
    }

    private static void aurorsDuelBoth(GameTestHelper helper) {
        stage(helper);
        lease(helper, Module.WANDS_AND_SPELLS);
        AurorEntity auror = auror(helper, "auror", 12, 12);
        SnatcherEntity snatcher = snatcher(helper, "snatcher_1", 4, 12);
        PoacherEntity poacher = poacher(helper, "poacher", 20, 12);
        boolean[] cast = new boolean[2];
        boolean[] sought = new boolean[2];
        helper.onEachTick(() -> {
            // Nobody drops out of it before all have had their say.
            for (DuellingWizardEntity wizard : List.of(auror, snatcher, poacher)) {
                wizard.setHealth(wizard.getMaxHealth());
            }
            sought[0] |= auror.getTarget() == snatcher;
            sought[1] |= auror.getTarget() == poacher;
            if (sought[0] && !sought[1]) {
                auror.setLastHurtByMob(poacher);
            } else if (sought[1] && !sought[0]) {
                auror.setLastHurtByMob(snatcher);
            }
            for (SpellProjectileEntity bolt : around(helper, SpellProjectileEntity.class)) {
                cast[0] |= bolt.getOwner() == snatcher && snatcher.getTarget() == auror;
                cast[1] |= bolt.getOwner() == poacher && poacher.getTarget() == auror;
            }
        });
        helper.succeedWhen(() -> check(helper, cast[0] && cast[1] && sought[0] && sought[1],
                () -> "Snatcher cast " + cast[0] + ", poacher cast " + cast[1] + ", Auror went for them " + sought[0]
                        + "/" + sought[1]));
    }

    private static void peace(GameTestHelper helper) {
        stage(helper);
        lease(helper, Module.WANDS_AND_SPELLS, Module.DARK_ARTS);
        SnatcherEntity snatcher = snatcher(helper, "snatcher_chief", 10, 12);
        DarkWizardEntity dark = dark(helper, "death_eater_masked", 14, 12);
        PoacherEntity poacher = poacher(helper, "poacher", 12, 9);
        List<DuellingWizardEntity> all = List.of(snatcher, dark, poacher);
        ServerLevel level = helper.getLevel();
        check(helper, !snatcher.hurtServer(level, level.damageSources().indirectMagic(dark, dark), 4.0f)
                        && !dark.hurtServer(level, level.damageSources().indirectMagic(snatcher, snatcher), 4.0f)
                        && !poacher.hurtServer(level, level.damageSources().indirectMagic(snatcher, snatcher), 4.0f),
                () -> "a stray spell between friends hurt");
        AurorEntity auror = auror(helper, "auror", 4, 4);
        check(helper, all.stream().noneMatch(auror::isAlliedTo), () -> "an Auror counts one of them as a friend");
        auror.discard();
        helper.onEachTick(() -> {
            for (DuellingWizardEntity wizard : all) {
                check(helper, wizard.getTarget() == null || !all.contains(wizard.getTarget()),
                        () -> wizard.kindId() + " went for " + wizard.getTarget());
            }
        });
        helper.runAfterDelay(PATIENCE, helper::succeed);
    }

    private static void keepingAway(GameTestHelper helper) {
        stage(helper);
        lease(helper, Module.WANDS_AND_SPELLS);
        ServerPlayer wizard = player(helper, "wandb-outlaw-passer", 4, 12, GameType.SURVIVAL);
        PoacherEntity poacher = poacher(helper, "poacher", 18, 12);
        still(poacher);
        int[] step = new int[1];
        long[] since = {helper.getTick()};
        helper.onEachTick(() -> {
            wizard.setHealth(wizard.getMaxHealth());
            long waited = helper.getTick() - since[0];
            if (step[0] == 0) {
                check(helper, poacher.getTarget() == null, () -> "went for somebody fourteen blocks off");
                if (waited > PATIENCE) {
                    step[0] = 1;
                    BlockPos near = helper.absolutePos(new BlockPos(11, Y, 12));
                    wizard.snapTo(near.getX() + 0.5, near.getY(), near.getZ() + 0.5, 0.0f, 0.0f);
                }
            } else if (step[0] == 1 && poacher.getTarget() == wizard) {
                poacher.discard();
                PoacherEntity other = poacher(helper, "poacher", 22, 12);
                still(other);
                check(helper, other.distanceTo(wizard) > PoacherEntity.KEEP_AWAY, () -> "setup: too near");
                // Not on its first tick: a blow is only noticed when its tick differs from the last one's, 0.
                helper.runAfterDelay(10, () -> {
                    check(helper, other.getTarget() == null, () -> "went for somebody more than ten blocks off");
                    other.struckBy(wizard);
                });
                helper.succeedWhen(() -> check(helper, other.getTarget() == wizard,
                        () -> "somebody who struck first was let go"));
                step[0] = 2;
            } else if (step[0] == 1) {
                check(helper, waited < PATIENCE * 3, () -> "let somebody seven blocks off be");
            }
        });
    }

    /** Rooted to the spot, so the distance is the test's to set. */
    private static void still(DuellingWizardEntity wizard) {
        wizard.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
    }

    private static void noviceRuns(GameTestHelper helper) {
        stage(helper);
        lease(helper, Module.WANDS_AND_SPELLS);
        ServerPlayer wizard = player(helper, "wandb-outlaw-novice", 8, 12, GameType.SURVIVAL);
        SnatcherEntity novice = snatcher(helper, "snatcher_novice", 12, 12);
        SnatcherEntity friend = snatcher(helper, "snatcher_2", 14, 14);
        friend.setNoAi(true);
        check(helper, !novice.runs(), () -> "the novice runs with a friend beside them");
        double[] when = new double[1];
        helper.onEachTick(() -> wizard.setHealth(wizard.getMaxHealth()));
        helper.runAfterDelay(20, () -> {
            friend.discard();
            novice.setTarget(wizard);
            when[0] = novice.distanceTo(wizard);
            check(helper, novice.runs(), () -> "the novice stands alone");
        });
        helper.succeedWhen(() -> check(helper, when[0] > 0.0 && novice.distanceTo(wizard) > when[0] + 3.0,
                () -> "was " + when[0] + " away, now " + novice.distanceTo(wizard)));
    }

    private static void thiefRuns(GameTestHelper helper) {
        stage(helper);
        lease(helper, Module.WANDS_AND_SPELLS);
        ServerPlayer wizard = player(helper, "wandb-outlaw-thief", 8, 12, GameType.SURVIVAL);
        PoacherEntity thief = poacher(helper, "poacher_egg_thief", 11, 12);
        helper.onEachTick(() -> wizard.setHealth(wizard.getMaxHealth()));
        helper.succeedWhen(() -> check(helper, thief.distanceTo(wizard) > 8.0,
                () -> "still only " + thief.distanceTo(wizard) + " away"));
    }

    private static void packLeader(GameTestHelper helper) {
        stage(helper);
        lease(helper, Module.WANDS_AND_SPELLS);
        ServerPlayer wizard = player(helper, "wandb-outlaw-bitten", 5, 12, GameType.SURVIVAL);
        HeritageAPI.commit(wizard, Heritage.WIZARDKIND, HeritageVariant.HALF_BLOOD);
        SnatcherEntity leader = snatcher(helper, "snatcher_werewolf", 16, 12);
        boolean[] wounded = new boolean[1];
        helper.onEachTick(() -> {
            leader.setTarget(wizard);
            wounded[0] |= wizard.hasEffect(MobEffects.SLOWNESS) && wizard.getLastHurtByMob() == leader
                    && leader.distanceTo(wizard) < 3.0;
            wizard.setHealth(wizard.getMaxHealth());
        });
        helper.succeedWhen(() -> {
            check(helper, wounded[0], () -> "no blow has landed; " + leader.distanceTo(wizard) + " away");
            check(helper, HeritageAPI.getData(wizard).getSelectedHeritage() == Heritage.WIZARDKIND,
                    () -> "the bite made them " + HeritageAPI.getData(wizard).getSelectedHeritage());
        });
    }

    private static void pets(GameTestHelper helper) {
        stage(helper);
        lease(helper, Module.WANDS_AND_SPELLS);
        ServerPlayer owner = player(helper, "wandb-outlaw-owner", 2, 2, GameType.CREATIVE);
        SnatcherEntity snatcher = snatcher(helper, "snatcher_1", 10, 12);
        PoacherEntity poacher = poacher(helper, "poacher", 14, 12);
        var wolf = helper.spawn(EntityType.WOLF, new BlockPos(12, Y, 12));
        wolf.setNoAi(true);
        check(helper, snatcher.canAttack(wolf) && poacher.canAttack(wolf), () -> "setup: a wild wolf is spared too");
        wolf.tame(owner);
        for (DuellingWizardEntity wizard : List.of(snatcher, poacher)) {
            wizard.struckBy(wolf);
            wizard.setLastHurtByMob(wolf);
        }
        helper.onEachTick(() -> check(helper, snatcher.getTarget() != wolf && poacher.getTarget() != wolf,
                () -> "somebody's wolf became a target"));
        helper.runAfterDelay(PATIENCE, helper::succeed);
    }

    private static SnatcherEntity snatcher(GameTestHelper helper, String kind, int x, int z) {
        return become(helper.spawn(ModEntities.SNATCHER.get(), new BlockPos(x, Y, z)), kind);
    }

    private static PoacherEntity poacher(GameTestHelper helper, String kind, int x, int z) {
        return become(helper.spawn(ModEntities.POACHER.get(), new BlockPos(x, Y, z)), kind);
    }
}
