package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.entity.inferius.InferiusEntity;
import at.koopro.wizardsandbeasts.entity.inferius.InferiusRising;
import at.koopro.wizardsandbeasts.entity.inferius.goal.DragUnderGoal;
import at.koopro.wizardsandbeasts.entity.inferius.goal.ShrinkFromFireGoal;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** The dead who are put to use: who rises, whose they are, what they fear and how they drown somebody. */
public final class InferiusTests {

    private InferiusTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("inferius_raises_whom_it_kills",
                "inferius: a player killed by one rises as one, with their own name and the same master, and only once",
                InferiusTests::raisesWhomItKills);
        tests.addAlone("inferius_dark_wizard_makes_one",
                "inferius: a Dark wizard's victim rises and obeys them; an ordinary wizard's stays down",
                InferiusTests::darkWizardMakesOne);
        tests.addAlone("inferius_stays_down_otherwise",
                "inferius: a fall, a zombie or one's own hand raises nobody", InferiusTests::staysDownOtherwise);
        tests.addAlone("inferius_survives_saving",
                "inferius: whose body it is and whom it obeys are still known after a save and load",
                InferiusTests::survivesSaving);
        tests.addAlone("inferius_fears_fire",
                "inferius: fire hurts it more than a blade, and it will not stay beside a flame",
                InferiusTests::fearsFire);
        tests.addAlone("inferius_drags_under",
                "inferius: in water it takes hold and the breath runs out; a hard blow breaks the hold",
                InferiusTests::dragsUnder);
        tests.addAlone("inferius_gets_up", "inferius: a risen body lies still, then gets up", InferiusTests::getsUp, 160);
    }

    /** The scene may lie across a chunk border, and over there nothing ticks or is found until its chunk is up. */
    private static void bringUp(GameTestHelper helper) {
        WizardTestSupport.forceChunks(helper, BlockPos.ZERO, new BlockPos(4, 5, 4));
    }

    private static InferiusEntity spawn(GameTestHelper helper, double x, double z) {
        InferiusEntity inferius = helper.spawn(ModEntities.INFERIUS.get(), new BlockPos(1, 2, 1));
        inferius.setNoAi(true);
        inferius.setNoGravity(true);
        inferius.snapTo(helper.absoluteVec(new Vec3(x, 2, z)));
        return inferius;
    }

    private static ServerPlayer player(GameTestHelper helper, String name, double x, double z) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, GameType.SURVIVAL);
        player.snapTo(helper.absoluteVec(new Vec3(x, 2, z)));
        return player;
    }

    private static List<InferiusEntity> bodiesOf(GameTestHelper helper, ServerPlayer player) {
        return helper.getLevel().getEntitiesOfClass(InferiusEntity.class, player.getBoundingBox().inflate(16),
                body -> player.getUUID().equals(body.corpseOf()));
    }

    private static void raisesWhomItKills(GameTestHelper helper) {
        bringUp(helper);
        Runnable release = WizardTestSupport.leaseModule(Module.CREATURES);
        ServerLevel level = helper.getLevel();
        InferiusEntity killer = spawn(helper, 1.5, 1.5);
        UUID master = UUID.randomUUID();
        killer.setMaster(master);
        ServerPlayer victim = player(helper, "InfVictim", 3.5, 1.5);
        try {
            victim.hurtServer(level, level.damageSources().mobAttack(killer), 1000);
            check(helper, victim.isDeadOrDying(), () -> "the blow did not kill");
            List<InferiusEntity> bodies = bodiesOf(helper, victim);
            check(helper, bodies.size() == 1, () -> bodies.size() + " bodies rose");
            InferiusEntity body = bodies.getFirst();
            check(helper, body.isRising(), () -> "the body did not start on the ground");
            check(helper, "InfVictim".equals(body.corpseName()) && body.getName().getString().contains("InfVictim"),
                    () -> "nobody could tell who it was: " + body.getName().getString());
            check(helper, master.equals(body.master()), () -> "the new one serves " + body.master());
            check(helper, body.isPersistenceRequired(), () -> "somebody's body may despawn");
            check(helper, InferiusRising.raise(victim, level.damageSources().mobAttack(killer)) == null,
                    () -> "a second body of the same player rose beside the first");
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, victim);
            release.run();
        }
    }

    private static void darkWizardMakesOne(GameTestHelper helper) {
        Runnable release = WizardTestSupport.leaseModule(Module.CREATURES);
        ServerLevel level = helper.getLevel();
        ServerPlayer wizard = player(helper, "InfWizard", 1.5, 1.5);
        ServerPlayer victim = player(helper, "InfTarget", 3.5, 1.5);
        try {
            var blow = level.damageSources().playerAttack(wizard);
            wizard.setData(ModAttachments.DARK_CORRUPTION.get(), Config.standingStrongThresholdPercent - 1.0f);
            check(helper, InferiusRising.raise(victim, blow) == null, () -> "an ordinary wizard raised the dead");
            wizard.setData(ModAttachments.DARK_CORRUPTION.get(), (float) Config.standingStrongThresholdPercent);
            InferiusEntity body = InferiusRising.raise(victim, blow);
            check(helper, body != null, () -> "a Dark wizard's victim stayed down");
            check(helper, wizard.getUUID().equals(body.master()), () -> "it does not know its maker");
            check(helper, !body.canAttack(wizard), () -> "it would turn on its maker");
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, wizard);
            WizardTestSupport.retire(helper, victim);
            release.run();
        }
    }

    private static void staysDownOtherwise(GameTestHelper helper) {
        Runnable release = WizardTestSupport.leaseModule(Module.CREATURES);
        ServerLevel level = helper.getLevel();
        ServerPlayer victim = player(helper, "InfFallen", 3.5, 1.5);
        var zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        zombie.setNoAi(true);
        try {
            victim.setData(ModAttachments.DARK_CORRUPTION.get(), 100.0f);
            check(helper, InferiusRising.raise(victim, level.damageSources().fall()) == null, () -> "a fall raised somebody");
            check(helper, InferiusRising.raise(victim, level.damageSources().mobAttack(zombie)) == null,
                    () -> "a zombie raised somebody");
            check(helper, InferiusRising.raise(victim, level.damageSources().playerAttack(victim)) == null,
                    () -> "a Dark wizard raised himself");
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, victim);
            release.run();
        }
    }

    private static void survivesSaving(GameTestHelper helper) {
        InferiusEntity before = spawn(helper, 1.5, 1.5);
        UUID owner = UUID.randomUUID();
        UUID master = UUID.randomUUID();
        before.ofPlayer(owner, "InfSaved");
        before.setMaster(master);
        InferiusEntity after = spawn(helper, 3.5, 1.5);
        try (var reporter = new net.minecraft.util.ProblemReporter.ScopedCollector(before.problemPath(),
                com.mojang.logging.LogUtils.getLogger())) {
            var output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(reporter,
                    helper.getLevel().registryAccess());
            before.saveWithoutId(output);
            var tag = output.buildResult();
            tag.remove("UUID");
            after.load(net.minecraft.world.level.storage.TagValueInput.create(reporter,
                    helper.getLevel().registryAccess(), tag));
        }
        check(helper, owner.equals(after.corpseOf()) && "InfSaved".equals(after.corpseName()),
                () -> "after loading it was " + after.corpseOf() + " / " + after.corpseName());
        check(helper, master.equals(after.master()), () -> "after loading it served " + after.master());
        helper.succeed();
    }

    private static void fearsFire(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        InferiusEntity inferius = spawn(helper, 1.5, 1.5);
        float full = inferius.getHealth();
        inferius.hurtServer(level, level.damageSources().generic(), 5);
        float blow = full - inferius.getHealth();
        inferius.setHealth(full);
        inferius.invulnerableTime = 0;
        inferius.hurtServer(level, level.damageSources().inFire(), 5);
        float burn = full - inferius.getHealth();
        check(helper, blow > 0 && burn > blow * 2, () -> "a blow of 5 cost " + blow + ", fire " + burn);

        inferius.clearFire();
        check(helper, !new ShrinkFromFireGoal(inferius).canUse(), () -> "it shrank from nothing at all");
        BlockPos hearth = new BlockPos(3, 2, 1);
        helper.setBlock(hearth, Blocks.CAMPFIRE);
        check(helper, new ShrinkFromFireGoal(inferius).canUse(), () -> "it stood calmly beside a lit campfire");
        helper.setBlock(hearth, Blocks.TORCH);
        check(helper, !new ShrinkFromFireGoal(inferius).canUse(), () -> "it fled a torch");
        helper.setBlock(hearth, Blocks.AIR);
        helper.succeed();
    }

    private static void dragsUnder(GameTestHelper helper) {
        bringUp(helper);
        ServerLevel level = helper.getLevel();
        for (int y = 1; y <= 5; y++) {
            for (int x = 0; x <= 4; x++) {
                for (int z = 0; z <= 4; z++) {
                    boolean wall = y == 1 || x == 0 || x == 4 || z == 0 || z == 4;
                    helper.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE : Blocks.WATER);
                }
            }
        }
        InferiusEntity inferius = spawn(helper, 1.6, 2.5);
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(2, 2, 2));
        cow.setNoAi(true);
        LivingEntity victim = cow;
        helper.runAfterDelay(5, () -> {
            check(helper, inferius.isInWater() && victim.isInWater(), () -> "the pool holds no water");
            inferius.setTarget(victim);
            DragUnderGoal grip = new DragUnderGoal(inferius);
            check(helper, grip.canUse(), () -> "it did not take hold of somebody in reach");
            grip.start();
            int air = victim.getAirSupply();
            for (int i = 0; i < 10; i++) {
                grip.tick();
            }
            check(helper, inferius.state() == InferiusEntity.State.DRAGGING, () -> "it is " + inferius.state());
            check(helper, victim.getAirSupply() < air, () -> "a victim held under kept their breath");
            check(helper, victim.getDeltaMovement().y < 0, () -> "nobody was pulled down");
            check(helper, victim.getLastHurtByMob() == inferius, () -> "the drowning would name no killer");
            check(helper, grip.canContinueToUse(), () -> "it let go for no reason");
            inferius.hurtServer(level, level.damageSources().generic(), 15);
            check(helper, !grip.canContinueToUse(), () -> "a hard blow did not break the hold");
            grip.stop();
            check(helper, inferius.state() == InferiusEntity.State.NONE && !grip.canUse(),
                    () -> "it took hold again at once");
            for (int y = 5; y >= 1; y--) {
                for (int x = 0; x <= 4; x++) {
                    for (int z = 0; z <= 4; z++) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                    }
                }
            }
            helper.succeed();
        });
    }

    private static void getsUp(GameTestHelper helper) {
        bringUp(helper);
        InferiusEntity inferius = spawn(helper, 1.5, 1.5);
        inferius.startRising();
        check(helper, inferius.isImmobile(), () -> "it could move while still on the ground");
        helper.runAfterDelay(InferiusEntity.RISE_TICKS / 2, () ->
                check(helper, inferius.isRising(), () -> "it was up in half the time the clip takes"));
        helper.runAfterDelay(InferiusEntity.RISE_TICKS + 10, () -> {
            check(helper, !inferius.isRising(), () -> "it never got up");
            helper.succeed();
        });
    }
}
