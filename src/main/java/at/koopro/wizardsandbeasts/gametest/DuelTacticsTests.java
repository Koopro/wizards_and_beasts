package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.entity.spell.ProtegoShieldEntity;
import at.koopro.wizardsandbeasts.entity.spell.SpellProjectileEntity;
import at.koopro.wizardsandbeasts.entity.wizard.AurorEntity;
import at.koopro.wizardsandbeasts.entity.wizard.DarkWizardEntity;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.spell.cast.SpellExecutor;
import at.koopro.wizardsandbeasts.spell.control.ControlFatigue;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectContext;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectRunner;
import at.koopro.wizardsandbeasts.spell.protego.ProtegoRules;
import at.koopro.wizardsandbeasts.spell.protego.ProtegoTier;
import at.koopro.wizardsandbeasts.spell.protego.ProtegoWardManager;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/**
 * Fair duels: a second Stunner holds for less, a well-timed shield turns a spell back on whoever sent it, a hex can be
 * lifted from oneself in front of an opponent, friends wake each other, and Aurors take in whom they have beaten.
 */
public final class DuelTacticsTests {

    private static final String STUPEFY = WizardsAndBeastsMod.MODID + ":stupefy";

    private DuelTacticsTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("duel_tactics_the_second_stunner_holds_for_less",
                "duels: stunned again right away, a wizard is up in half the time; a villager is not",
                DuelTacticsTests::secondStunner, 100);
        tests.addAlone("duel_tactics_a_timed_shield_turns_the_spell_back",
                "duels: a fresh Shield Charm sends the spell back to its caster",
                helper -> turnedBack(helper, 0, true), 200);
        tests.addAlone("duel_tactics_an_old_shield_only_blocks",
                "duels: a shield that has stood for a while blocks the spell and sends nothing back",
                helper -> turnedBack(helper, ProtegoRules.TURN_BACK_TICKS + 12, false), 200);
        tests.addAlone("duel_tactics_finite_on_oneself",
                "duels: crouching, Finite Incantatem lifts one's own jinx although somebody stands in front of the wand",
                DuelTacticsTests::finiteOnOneself, 100);
        tests.addAlone("duel_tactics_friends_wake_each_other",
                "duels: a Dark wizard wakes a stunned friend with Rennervate",
                // The leader thinks of it six times in ten and only every ten seconds, so this leaves room for many tries.
                DuelTacticsTests::friendsWake, 3600);
        tests.addAlone("duel_tactics_aurors_take_in_the_beaten",
                "duels: an Auror leads away an outlaw who went down twice, not one who went down once",
                DuelTacticsTests::takenIn, 300);
        tests.addAlone("duel_tactics_nobody_is_taken_from_among_friends",
                "duels: while another outlaw stands by, the stunned one is not led away",
                DuelTacticsTests::notFromFriends, 300);
    }

    private static void secondStunner(GameTestHelper helper) {
        WizardDuelTests.stage(helper);
        WizardDuelTests.lease(helper, Module.WANDS_AND_SPELLS);
        AurorEntity auror = WizardDuelTests.auror(helper, "auror", 6, 12);
        auror.setNoAi(true);
        ServerPlayer player = WizardDuelTests.player(helper, "wandb-tactics-stunned", 10, 12, GameType.SURVIVAL);
        var villager = helper.spawn(EntityType.VILLAGER, new BlockPos(10, WizardDuelTests.Y, 16));
        villager.setNoAi(true);
        int first = stun(auror, player);
        int again = stun(auror, player);
        check(helper, first >= 40 && again <= first / 2 + 1 && again >= first / 2 - 1,
                () -> "stunned for " + first + " ticks, then for " + again);
        check(helper, ControlFatigue.recentFalls(player) == 2, () -> "falls: " + ControlFatigue.recentFalls(player));
        int beast = stun(auror, villager);
        int beastAgain = stun(auror, villager);
        check(helper, beast == beastAgain, () -> "a villager: " + beast + ", then " + beastAgain);
        helper.succeed();
    }

    /** Stuns {@code who} and lets them up again at once; how long it would have held. */
    private static int stun(LivingEntity by, LivingEntity who) {
        SpellEffectRunner.run(Spells.byId(STUPEFY), SpellEffectContext.ofTarget(by, who, (ServerLevel) by.level()));
        var effect = who.getEffect(ModEffects.STUPEFY);
        who.removeEffect(ModEffects.STUPEFY);
        return effect == null ? 0 : effect.getDuration();
    }

    private static void turnedBack(GameTestHelper helper, int shieldAge, boolean back) {
        WizardDuelTests.stage(helper);
        WizardDuelTests.lease(helper, Module.WANDS_AND_SPELLS);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = WizardDuelTests.player(helper, "wandb-tactics-timed-" + back, 6, 12, GameType.SURVIVAL);
        DarkWizardEntity dark = WizardDuelTests.dark(helper, "death_eater_masked", 14, 12);
        dark.setNoAi(true);
        ProtegoShieldEntity shield = ProtegoShieldEntity.raise(level, player, ProtegoTier.PROTEGO, false, 10, 120);
        level.addFreshEntity(shield);
        ProtegoWardManager.register(player.getUUID(), shield.getId());
        boolean[] struck = new boolean[1];
        helper.runAfterDelay(shieldAge + 1, () -> {
            SpellProjectileEntity bolt = new SpellProjectileEntity(level, dark, STUPEFY);
            var aim = player.getBoundingBox().getCenter().subtract(bolt.position());
            bolt.shoot(aim.x, aim.y, aim.z, 1.8f, 0.0f);
            level.addFreshEntity(bolt);
        });
        helper.onEachTick(() -> {
            struck[0] |= dark.hasEffect(ModEffects.STUPEFY);
            check(helper, !player.hasEffect(ModEffects.STUPEFY), () -> "the spell came through the shield");
        });
        helper.runAfterDelay(shieldAge + 40, () -> {
            check(helper, struck[0] == back, () -> back ? "the spell did not come back" : "an old shield sent it back");
            check(helper, WizardDuelTests.around(helper, SpellProjectileEntity.class).isEmpty() || !back,
                    () -> "the spell is still on its way");
            helper.succeed();
        });
    }

    private static void finiteOnOneself(GameTestHelper helper) {
        WizardDuelTests.stage(helper);
        WizardDuelTests.lease(helper, Module.WANDS_AND_SPELLS);
        ServerPlayer player = WizardDuelTests.player(helper, "wandb-tactics-finite", 6, 12, GameType.SURVIVAL);
        player.snapTo(player.getX(), player.getY(), player.getZ(), -90.0f, 0.0f);
        DarkWizardEntity dark = WizardDuelTests.dark(helper, "dark_recruit", 10, 12);
        dark.setNoAi(true);
        var wand = WizardTestSupport.giveBondedWand(player);
        var finite = Spells.byId(WizardsAndBeastsMod.MODID + ":finite_incantatem");
        player.addEffect(new MobEffectInstance(ModEffects.IMPEDIMENTA, 400));
        dark.addEffect(new MobEffectInstance(ModEffects.IMPEDIMENTA, 400));
        player.setShiftKeyDown(true);
        SpellExecutor.executeGeneric(finite, helper.getLevel(), player, wand);
        check(helper, !player.hasEffect(ModEffects.IMPEDIMENTA), () -> "crouching, the jinx stayed on the caster");
        check(helper, dark.hasEffect(ModEffects.IMPEDIMENTA), () -> "crouching, it was lifted from the opponent");
        helper.succeed();
    }

    private static void friendsWake(GameTestHelper helper) {
        WizardDuelTests.stage(helper);
        WizardDuelTests.lease(helper, Module.WANDS_AND_SPELLS, Module.DARK_ARTS);
        DarkWizardEntity fallen = WizardDuelTests.dark(helper, "death_eater_masked", 16, 9);
        DarkWizardEntity friend = WizardDuelTests.dark(helper, "death_eater_leader", 16, 14);
        ServerPlayer player = WizardDuelTests.player(helper, "wandb-tactics-foe", 4, 12, GameType.SURVIVAL);
        player.setInvulnerable(true);
        boolean[] woken = new boolean[1];
        helper.onEachTick(() -> {
            friend.setTarget(player);
            // Woken is up with most of a stun still to run; it never wears off by itself here.
            woken[0] |= helper.getTick() > 2 && !fallen.hasEffect(ModEffects.STUPEFY);
            if (!woken[0]) {
                fallen.addEffect(new MobEffectInstance(ModEffects.STUPEFY, 200));
            }
        });
        helper.succeedWhen(() -> check(helper, woken[0], () -> "nobody woke them"));
    }

    private static void takenIn(GameTestHelper helper) {
        WizardDuelTests.stage(helper);
        WizardDuelTests.lease(helper, Module.WANDS_AND_SPELLS, Module.DARK_ARTS);
        AurorEntity auror = WizardDuelTests.auror(helper, "auror_veteran", 10, 12);
        DarkWizardEntity dark = WizardDuelTests.dark(helper, "death_eater_masked", 12, 12);
        ControlFatigue.lay(dark, ModEffects.STUPEFY, 60);
        dark.addEffect(new MobEffectInstance(ModEffects.STUPEFY, 400));
        helper.onEachTick(() -> {
            auror.setTarget(dark);
            dark.setHealth(dark.getMaxHealth());
        });
        helper.runAfterDelay(60, () -> {
            check(helper, !dark.isRemoved(), () -> "led away after the first time down");
            dark.removeEffect(ModEffects.STUPEFY);
            ControlFatigue.lay(dark, ModEffects.STUPEFY, 60);
            dark.addEffect(new MobEffectInstance(ModEffects.STUPEFY, 400));
            helper.succeedWhen(() -> check(helper, dark.isRemoved() && !dark.isDeadOrDying(),
                    () -> "not led away, or dead; the Auror is " + auror.distanceTo(dark) + " blocks off"));
        });
    }

    private static void notFromFriends(GameTestHelper helper) {
        WizardDuelTests.stage(helper);
        WizardDuelTests.lease(helper, Module.WANDS_AND_SPELLS, Module.DARK_ARTS);
        AurorEntity auror = WizardDuelTests.auror(helper, "auror_veteran", 10, 12);
        DarkWizardEntity dark = WizardDuelTests.dark(helper, "death_eater_masked", 11, 12);
        DarkWizardEntity friend = WizardDuelTests.dark(helper, "dark_recruit", 18, 12);
        friend.setNoAi(true);
        ControlFatigue.lay(dark, ModEffects.STUPEFY, 1);
        ControlFatigue.lay(dark, ModEffects.STUPEFY, 1);
        dark.addEffect(new MobEffectInstance(ModEffects.STUPEFY, 800));
        helper.onEachTick(() -> {
            auror.setTarget(dark);
            dark.setHealth(dark.getMaxHealth());
            friend.setHealth(friend.getMaxHealth());
            friend.removeAllEffects();
        });
        helper.runAfterDelay(80, () -> {
            check(helper, !dark.isRemoved(), () -> "led away from beside a friend with a wand");
            friend.discard();
            helper.succeedWhen(() -> check(helper, dark.isRemoved(), () -> "alone at last, and still not led away"));
        });
    }
}
