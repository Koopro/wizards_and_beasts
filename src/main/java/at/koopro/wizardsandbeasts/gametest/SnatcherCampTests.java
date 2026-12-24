package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity;
import at.koopro.wizardsandbeasts.entity.wizard.PoacherEntity;
import at.koopro.wizardsandbeasts.entity.wizard.SnatcherEntity;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.snatcher.camp.CaptureRules;
import at.koopro.wizardsandbeasts.snatcher.camp.SnatcherCamp;
import at.koopro.wizardsandbeasts.snatcher.camp.SnatcherCampData;
import at.koopro.wizardsandbeasts.snatcher.camp.SnatcherCampPiece;
import at.koopro.wizardsandbeasts.snatcher.camp.SnatcherCaptives;
import at.koopro.wizardsandbeasts.snatcher.camp.blueprint.CampBlueprint;
import at.koopro.wizardsandbeasts.snatcher.camp.blueprint.CampRoster;
import at.koopro.wizardsandbeasts.util.WandHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** The Snatchers' camp: who is there, being carried off to its cage without losing a wand, and getting out again. */
@NullMarked
final class SnatcherCampTests {

    private static final int LONG = 900;
    private static final long SEED = 5L;
    private static final String PENNED = "wizards_and_beasts.penned";

    private record Later(long tick, Runnable what) {}

    /** What the running scenario has still to do, and the players it ticks. Alone scenarios run one after another. */
    private static final List<Later> LATER = new ArrayList<>();
    private static final List<ServerPlayer> PLAYERS = new ArrayList<>();

    private SnatcherCampTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("camp_everybody_is_at_their_post",
                "Snatcher camp: it stands with its people, traders and penned beasts, and they stay where they belong",
                SnatcherCampTests::everybodyAtTheirPost, LONG);
        tests.addAlone("camp_overpowered_wizard_wakes_in_the_cage",
                "Snatcher camp: whoever is stunned beside a Snatcher wakes in the cage, every wand unchanged in the chest",
                SnatcherCampTests::overpowered, LONG);
        tests.addAlone("camp_deadly_blow_carries_off_instead",
                "Snatcher camp: a Snatcher's blow that would kill carries off, with the wand that was struck away as well",
                SnatcherCampTests::deadlyBlow, LONG);
        tests.addAlone("camp_full_chest_takes_no_wand",
                "Snatcher camp: a wand the chest has no room for, or a chest that is gone, stays with its owner",
                SnatcherCampTests::fullChest, LONG);
        tests.addAlone("camp_loose_bars_come_out_unheard",
                "Snatcher camp: crouched work on the loose bars frees a prisoner in five seconds and nobody turns round",
                SnatcherCampTests::looseBarsQuietly, LONG);
        tests.addAlone("camp_loud_bars_are_heard",
                "Snatcher camp: standing it takes two seconds, and the nearest guard looks; so does breaking a bar",
                SnatcherCampTests::looseBarsLoudly, LONG);
        tests.addAlone("camp_prisoner_is_left_alone_until_seen",
                "Snatcher camp: nobody attacks somebody in the cage; outside, whoever sees them does",
                SnatcherCampTests::leftAloneUntilSeen, LONG);
        tests.addAlone("camp_no_capture_without_a_camp",
                "Snatchers without a camp only fight, a creative player is not taken, nor anybody when the cage is broken",
                SnatcherCampTests::noCapture, LONG);
        tests.addAlone("camp_getting_away_ends_it",
                "Snatcher camp: sixty-four blocks away it is over, and the gang carries nobody off for a while",
                SnatcherCampTests::away, LONG);
        tests.addAlone("camp_prisoner_survives_a_reload",
                "Snatcher camp: a prisoner who logs out wakes where they were, still a prisoner, with no wand doubled",
                SnatcherCampTests::reload, LONG);
        tests.addAlone("camp_gate_frees_the_beast",
                "Snatcher camp: a penned beast stays until its gate is opened, then runs, and poachers who see it mind",
                SnatcherCampTests::gateFrees, LONG);
        tests.addAlone("camp_traders_do_not_duel",
                "Snatcher camp: a trader struck by a player Disapparates, and has no time for one the gang is after",
                SnatcherCampTests::traders, LONG);
    }

    // ---- the scene

    private static SnatcherCamp camp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WizardDuelTests.lease(helper, Module.CREATURES, Module.WANDS_AND_SPELLS);
        BlockPos origin = helper.absolutePos(new BlockPos(0, WizardDuelTests.Y - 1, 0));
        BlockPos far = origin.offset(CampBlueprint.SIZE, CampBlueprint.HEIGHT, CampBlueprint.SIZE);
        WizardTestSupport.forceChunksAt(level, origin.offset(-10, 0, -10), far.offset(10, 0, 10));
        LATER.clear();
        PLAYERS.clear();
        helper.onEachTick(() -> tick(helper));
        WizardTestSupport.atEnd(helper, () -> {
            LATER.clear();
            PLAYERS.clear();
            SnatcherCampData.get(level).forget(origin);
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-1, -11, -1), far)) {
                if (!level.getBlockState(pos).isAir()) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(),
                            Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
            level.getEntities((Entity) null, new AABB(Vec3.atLowerCornerOf(origin), Vec3.atLowerCornerOf(far)).inflate(24.0),
                    entity -> !(entity instanceof ServerPlayer)).forEach(Entity::discard);
        });
        BoundingBox everything = BoundingBox.fromCorners(origin.offset(-20, -20, -20), far.offset(20, 0, 20));
        new SnatcherCampPiece(origin, SEED).postProcess(level, level.structureManager(),
                level.getChunkSource().getGenerator(), level.getRandom(), everything, new ChunkPos(origin), origin);
        SnatcherCampData.get(level).remember(origin, SEED);
        SnatcherCamp camp = SnatcherCamp.of(level, origin);
        if (camp == null) {
            throw helper.assertionException("the level does not know the camp");
        }
        return camp;
    }

    /** Runs what is due. A step may plan the next one, which the helper's own delays do not allow from inside one. */
    private static void tick(GameTestHelper helper) {
        // Nobody reads a mock player's connection, which is what ticks a real one.
        for (ServerPlayer player : List.copyOf(PLAYERS)) {
            if (!player.isRemoved()) {
                player.doTick();
            }
        }
        List<Later> due = LATER.stream().filter(later -> later.tick() <= helper.getTick()).toList();
        LATER.removeAll(due);
        due.forEach(later -> later.what().run());
    }

    private static void after(GameTestHelper helper, int ticks, Runnable what) {
        LATER.add(new Later(helper.getTick() + ticks, what));
    }

    private static <T extends Entity> List<T> of(GameTestHelper helper, SnatcherCamp camp, Class<T> type) {
        return helper.getLevel().getEntitiesOfClass(type, new AABB(camp.origin()).expandTowards(
                CampBlueprint.SIZE, CampBlueprint.HEIGHT, CampBlueprint.SIZE).inflate(4.0), Entity::isAlive);
    }

    /** Nobody moves or looks by themselves, so that a scenario decides who does what. */
    private static void still(GameTestHelper helper, SnatcherCamp camp) {
        of(helper, camp, DuellingWizardEntity.class).forEach(one -> one.setNoAi(true));
    }

    private static SnatcherEntity chief(GameTestHelper helper, SnatcherCamp camp) {
        return of(helper, camp, SnatcherEntity.class).stream()
                .filter(one -> one.distanceToSqr(Vec3.atBottomCenterOf(camp.at(camp.plan().chief()))) < 4.0)
                .findFirst().orElseThrow(() -> helper.assertionException("no chief in front of the tent"));
    }

    private static ServerPlayer wizard(GameTestHelper helper, SnatcherCamp camp, String name, UUID id, GameType mode) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, id, mode);
        WizardTestSupport.atEnd(helper, () -> WizardTestSupport.retire(helper, player));
        PLAYERS.add(player);
        return player;
    }

    private static ServerPlayer wizard(GameTestHelper helper, SnatcherCamp camp, String name) {
        ServerPlayer player = wizard(helper, camp, name, UUID.randomUUID(), GameType.SURVIVAL);
        stand(player, beside(chief(helper, camp)));
        return player;
    }

    private static Vec3 beside(Entity one) {
        return one.position().add(0.0, 0.0, 1.5);
    }

    private static void stand(ServerPlayer player, Vec3 at) {
        player.teleportTo(at.x, at.y, at.z);
    }

    private static void struckDown(GameTestHelper helper, ServerPlayer player, SnatcherEntity by) {
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().indirectMagic(by, by), 1000.0f);
    }

    private static boolean inCage(GameTestHelper helper, SnatcherCamp camp, ServerPlayer player) {
        return camp.inCage(player.blockPosition()) && captive(helper, player) != null;
    }

    private static SnatcherCampData.@org.jspecify.annotations.Nullable Captive captive(GameTestHelper helper, ServerPlayer player) {
        return SnatcherCampData.get(helper.getLevel()).captive(player.getUUID());
    }

    private static List<ItemStack> wandsIn(GameTestHelper helper, SnatcherCamp camp) {
        List<ItemStack> wands = new ArrayList<>();
        Container box = camp.strongbox(helper.getLevel());
        for (int slot = 0; box != null && slot < box.getContainerSize(); slot++) {
            if (WandHelper.isWand(box.getItem(slot))) {
                wands.add(box.getItem(slot));
            }
        }
        return wands;
    }

    private static int wandsOn(ServerPlayer player) {
        int wands = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            wands += WandHelper.isWand(player.getInventory().getItem(slot)) ? 1 : 0;
        }
        return wands;
    }

    /** A deadly blow, and then the next thing once they are awake in the cage and no longer spared by the waking. */
    private static void caged(GameTestHelper helper, SnatcherCamp camp, ServerPlayer player, int after,
                              Runnable then) {
        struckDown(helper, player, chief(helper, camp));
        after(helper, CaptureRules.BLACK_TICKS + 3, () -> {
            check(helper, inCage(helper, camp, player), () -> "not in the cage but at " + player.position());
            after(helper, after, then);
        });
    }

    private static void hand(GameTestHelper helper, ServerPlayer player, BlockPos on) {
        player.gameMode.useItemOn(player, helper.getLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(on), Direction.WEST, on, false));
    }

    // ---- scenarios

    private static void everybodyAtTheirPost(GameTestHelper helper) {
        SnatcherCamp camp = camp(helper);
        Consumer<String> look = when -> {
            List<SnatcherEntity> snatchers = of(helper, camp, SnatcherEntity.class);
            List<PoacherEntity> poachers = of(helper, camp, PoacherEntity.class);
            List<SettlementNpcEntity> traders = of(helper, camp, SettlementNpcEntity.class);
            List<Mob> beasts = of(helper, camp, Mob.class).stream().filter(one -> one.getTags().contains(PENNED)).toList();
            check(helper, snatchers.size() == 1 + camp.plan().guards().size() && poachers.size() == camp.plan().poachers().size(),
                    () -> when + ": " + snatchers.size() + " Snatchers and " + poachers.size() + " poachers");
            check(helper, traders.size() == 2, () -> when + ": traders " + traders);
            check(helper, beasts.size() == camp.plan().pens().size(), () -> when + ": penned beasts " + beasts);
            for (CampBlueprint.Pen pen : camp.plan().pens()) {
                check(helper, beasts.stream().anyMatch(one ->
                                one.distanceToSqr(Vec3.atBottomCenterOf(camp.at(pen.beast()))) < 4.5),
                        () -> when + ": nothing in the pen at " + pen.beast() + ", beasts at "
                                + beasts.stream().map(one -> one.blockPosition().subtract(camp.origin())).toList());
            }
            for (DuellingWizardEntity one : of(helper, camp, DuellingWizardEntity.class)) {
                check(helper, camp.origin().equals(one.camp()) && one.isPersistenceRequired(),
                        () -> when + ": one of them does not belong here or will vanish: " + one);
                double away = Math.sqrt(one.getHomePosition().distToCenterSqr(one.position()));
                check(helper, away < 12.0 && one.getY() > camp.origin().getY() + 0.4, () -> when + ": " + one.kind() + " is "
                        + away + " from their post, at " + one.blockPosition().subtract(camp.origin()));
            }
        };
        List<String> kinds = CampRoster.guards(SEED, camp.plan().guards().size());
        check(helper, kinds.contains("snatcher_tracker") || kinds.contains("snatcher_brute"), () -> "guards: " + kinds);
        check(helper, camp.cageHolds(helper.getLevel()), () -> "the cage as built holds nobody");
        check(helper, camp.strongbox(helper.getLevel()) != null, () -> "no chest in the chief's tent");
        check(helper, of(helper, camp, net.minecraft.world.entity.item.ItemEntity.class).isEmpty(), () -> "blocks that did not hold: "
                + of(helper, camp, net.minecraft.world.entity.item.ItemEntity.class).stream().map(item -> item.getItem() + " "
                        + item.blockPosition().subtract(camp.origin()).toShortString()).toList());
        look.accept("at first");
        after(helper, 400, () -> {
            look.accept("after twenty seconds");
            helper.succeed();
        });
    }

    private static void overpowered(GameTestHelper helper) {
        SnatcherCamp camp = camp(helper);
        SnatcherEntity chief = chief(helper, camp);
        of(helper, camp, DuellingWizardEntity.class).stream().filter(one -> one != chief).forEach(Entity::discard);
        ServerPlayer player = wizard(helper, camp, "wandb-camp-stunned");
        ItemStack first = WizardTestSupport.giveBondedWand(player).copy();
        ItemStack second = first.copy();
        second.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("spare"));
        player.setItemInHand(InteractionHand.OFF_HAND, second.copy());
        player.getInventory().setItem(20, new ItemStack(Items.BREAD, 7));
        // Stunned for good, with the hearts kept up, so that it is the three seconds that count and no blow.
        int[] taken = new int[1];
        helper.onEachTick(() -> {
            if (captive(helper, player) == null) {
                taken[0]++;
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        at.koopro.wizardsandbeasts.effect.ModEffects.STUPEFY, 40));
                player.setHealth(player.getMaxHealth());
                chief.setTarget(player);
            }
        });
        helper.succeedWhen(() -> {
            check(helper, inCage(helper, camp, player), () -> "not carried off yet");
            check(helper, taken[0] >= CaptureRules.HOLD_TICKS && taken[0] < 2 * CaptureRules.HOLD_TICKS,
                    () -> "carried off after " + taken[0] + " ticks");
            check(helper, player.isAlive() && player.getHealth() <= CaptureRules.WAKING_HEALTH,
                    () -> "woke with " + player.getHealth());
            check(helper, wandsOn(player) == 0, () -> "a wand is still in the pockets");
            List<ItemStack> kept = wandsIn(helper, camp);
            check(helper, kept.size() == 2 && kept.stream().anyMatch(one -> ItemStack.matches(one, first))
                    && kept.stream().anyMatch(one -> ItemStack.matches(one, second)), () -> "in the chest: " + kept);
            check(helper, player.getInventory().getItem(20).getCount() == 7, () -> "they took the bread");
        });
    }

    private static void deadlyBlow(GameTestHelper helper) {
        SnatcherCamp camp = camp(helper);
        still(helper, camp);
        ServerPlayer player = wizard(helper, camp, "wandb-camp-struck");
        ItemStack wand = WizardTestSupport.giveBondedWand(player).copy();
        // On the ground, as after Expelliarmus.
        ItemStack held = player.getMainHandItem().copy();
        check(helper, ItemStack.matches(held, wand), () -> "setup: the wand is not in the hand");
        at.koopro.wizardsandbeasts.event.spell.SpellCombatControlHandler.applyExpelliarmusDisarm(helper.getLevel(), player, null);
        List<net.minecraft.world.entity.item.ItemEntity> fallen = of(helper, camp, net.minecraft.world.entity.item.ItemEntity.class);
        check(helper, fallen.size() == 1 && wandsOn(player) == 0, () -> "setup: the wand did not fall");
        fallen.getFirst().setNeverPickUp();
        struckDown(helper, player, chief(helper, camp));
        check(helper, player.isAlive(), () -> "the blow killed");
        player.hurtServer(helper.getLevel(), helper.getLevel().damageSources().lava(), 100.0f);
        check(helper, player.isAlive(), () -> "somebody being carried off can be hurt");
        after(helper, CaptureRules.BLACK_TICKS + 3, () -> {
            check(helper, inCage(helper, camp, player), () -> "not in the cage but at " + player.position());
            List<ItemStack> kept = wandsIn(helper, camp);
            check(helper, kept.size() == 1 && ItemStack.matches(kept.getFirst(), wand), () -> "in the chest: " + kept);
            check(helper, of(helper, camp, net.minecraft.world.entity.item.ItemEntity.class).stream()
                    .noneMatch(item -> WandHelper.isWand(item.getItem())), () -> "the wand lies on the ground as well");
            helper.succeed();
        });
    }

    private static void fullChest(GameTestHelper helper) {
        SnatcherCamp camp = camp(helper);
        still(helper, camp);
        Container box = camp.strongbox(helper.getLevel());
        for (int slot = 0; box != null && slot < box.getContainerSize(); slot++) {
            box.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        ServerPlayer player = wizard(helper, camp, "wandb-camp-full");
        ItemStack wand = WizardTestSupport.giveBondedWand(player).copy();
        caged(helper, camp, player, CaptureRules.SAFE_TICKS, () -> {
            check(helper, wandsOn(player) == 1 && ItemStack.matches(player.getMainHandItem(), wand),
                    () -> "a full chest swallowed the wand");
            helper.getLevel().setBlockAndUpdate(camp.at(camp.plan().strongbox()), Blocks.AIR.defaultBlockState());
            stand(player, beside(chief(helper, camp)));
            caged(helper, camp, player, 1, () -> {
                check(helper, wandsOn(player) == 1, () -> "a missing chest swallowed the wand");
                helper.succeed();
            });
        });
    }

    private static void work(GameTestHelper helper, SnatcherCamp camp, ServerPlayer player, boolean crouched, int ticks,
                             Runnable then) {
        BlockPos bar = camp.at(camp.plan().looseBars().getFirst());
        player.setShiftKeyDown(crouched);
        player.setPose(crouched ? Pose.CROUCHING : Pose.STANDING);
        for (int at = 0; at <= ticks; at += 4) {
            after(helper, at + 1, () -> hand(helper, player, bar));
        }
        after(helper, ticks / 2, () -> check(helper, !helper.getLevel().getBlockState(bar).isAir(),
                () -> "the bar was out after " + ticks / 2 + " ticks"));
        after(helper, ticks + 3, () -> {
            check(helper, camp.plan().looseBars().stream().allMatch(one -> helper.getLevel().getBlockState(camp.at(one)).isAir()),
                    () -> "the bars still hold after " + ticks + " ticks");
            then.run();
        });
    }

    private static boolean[] anybodyListens(GameTestHelper helper, SnatcherCamp camp) {
        boolean[] heard = new boolean[1];
        helper.onEachTick(() -> heard[0] |= of(helper, camp, DuellingWizardEntity.class).stream()
                .anyMatch(DuellingWizardEntity::isListening));
        return heard;
    }

    private static void looseBarsQuietly(GameTestHelper helper) {
        SnatcherCamp camp = camp(helper);
        still(helper, camp);
        ServerPlayer player = wizard(helper, camp, "wandb-camp-quiet");
        boolean[] heard = anybodyListens(helper, camp);
        caged(helper, camp, player, 5, () -> work(helper, camp, player, true, CaptureRules.QUIET_WORK, () -> {
            check(helper, !heard[0], () -> "somebody heard crouched work");
            helper.succeed();
        }));
    }

    private static void looseBarsLoudly(GameTestHelper helper) {
        SnatcherCamp camp = camp(helper);
        still(helper, camp);
        ServerPlayer player = wizard(helper, camp, "wandb-camp-loud");
        boolean[] heard = anybodyListens(helper, camp);
        caged(helper, camp, player, 5, () -> work(helper, camp, player, false, CaptureRules.LOUD_WORK, () -> {
            check(helper, heard[0], () -> "nobody heard it");
            // Any other bar, broken the ordinary way.
            of(helper, camp, DuellingWizardEntity.class).forEach(Entity::discard);
            SnatcherEntity guard = ModEntities.SNATCHER.get().create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            guard.setNoAi(true);
            guard.setPos(Vec3.atBottomCenterOf(camp.at(camp.plan().guards().get(3))));
            guard.joinCamp(camp.origin(), guard.blockPosition());
            helper.getLevel().addFreshEntity(guard);
            BlockPos corner = camp.origin().offset(CampBlueprint.CAGE_X, 2, CampBlueprint.CAGE_Z);
            player.gameMode.destroyBlock(corner);
            check(helper, helper.getLevel().getBlockState(corner).isAir(), () -> "the corner post did not break");
            check(helper, guard.isListening(), () -> "nobody heard a post break");
            helper.succeed();
        }));
    }

    private static void leftAloneUntilSeen(GameTestHelper helper) {
        SnatcherCamp camp = camp(helper);
        still(helper, camp);
        ServerPlayer player = wizard(helper, camp, "wandb-camp-seen");
        SnatcherEntity chief = chief(helper, camp);
        caged(helper, camp, player, CaptureRules.SAFE_TICKS + 5, () -> {
            check(helper, of(helper, camp, DuellingWizardEntity.class).stream().noneMatch(one -> one.canAttack(player)),
                    () -> "somebody attacks a prisoner in the cage");
            // Behind the cage, out of everybody's sight: still nobody knows.
            of(helper, camp, DuellingWizardEntity.class).stream().filter(one -> one != chief).forEach(Entity::discard);
            stand(player, beside(chief).add(0.0, 0.0, 3.0));
            chief.setYRot(180.0f);
            chief.setYHeadRot(180.0f);
            after(helper, 12, () -> {
                check(helper, captive(helper, player) != null && !captive(helper, player).seen() && !chief.canAttack(player),
                        () -> "seen through the back of a head");
                chief.setYRot(0.0f);
                chief.setYHeadRot(0.0f);
                after(helper, 12, () -> {
                    check(helper, captive(helper, player) != null && captive(helper, player).seen(),
                            () -> "the chief looks straight at them and sees nobody");
                    check(helper, chief.canAttack(player) && chief.getTarget() == player, () -> "seen, and let go");
                    helper.succeed();
                });
            });
        });
    }

    private static void noCapture(GameTestHelper helper) {
        SnatcherCamp camp = camp(helper);
        still(helper, camp);
        SnatcherEntity chief = chief(helper, camp);
        ServerPlayer creative = wizard(helper, camp, "wandb-camp-creative", UUID.randomUUID(), GameType.CREATIVE);
        stand(creative, beside(chief));
        check(helper, !SnatcherCaptives.mayTake(chief, creative), () -> "a creative player may be carried off");

        ServerPlayer player = wizard(helper, camp, "wandb-camp-plain");
        check(helper, SnatcherCaptives.mayTake(chief, player), () -> "setup: this one should be taken");
        BlockPos post = camp.origin().offset(CampBlueprint.CAGE_X, 2, CampBlueprint.CAGE_Z);
        var before = helper.getLevel().getBlockState(post);
        helper.getLevel().setBlockAndUpdate(post, Blocks.AIR.defaultBlockState());
        check(helper, !SnatcherCaptives.mayTake(chief, player), () -> "taken to a cage with a hole in it");
        helper.getLevel().setBlockAndUpdate(post, before);

        SnatcherEntity stranger = ModEntities.SNATCHER.get().create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        stranger.setPos(beside(player));
        stranger.setNoAi(true);
        helper.getLevel().addFreshEntity(stranger);
        struckDown(helper, player, stranger);
        check(helper, player.isDeadOrDying() && captive(helper, player) == null,
                () -> "a Snatcher without a camp carried somebody off");
        helper.succeed();
    }

    private static void away(GameTestHelper helper) {
        SnatcherCamp camp = camp(helper);
        still(helper, camp);
        SnatcherEntity chief = chief(helper, camp);
        ServerPlayer player = wizard(helper, camp, "wandb-camp-away");
        caged(helper, camp, player, 5, () -> {
            player.setNoGravity(true);
            stand(player, camp.middle().add(0.0, 0.0, CaptureRules.AWAY + 4));
            after(helper, 12, () -> {
                check(helper, captive(helper, player) == null, () -> "still a prisoner sixty-eight blocks away");
                stand(player, beside(chief));
                check(helper, !SnatcherCaptives.mayTake(chief, player), () -> "carried off again at once");
                helper.succeed();
            });
        });
    }

    private static void reload(GameTestHelper helper) {
        SnatcherCamp camp = camp(helper);
        still(helper, camp);
        UUID id = UUID.randomUUID();
        ServerPlayer before = wizard(helper, camp, "wandb-camp-back", id, GameType.SURVIVAL);
        stand(before, beside(chief(helper, camp)));
        WizardTestSupport.giveBondedWand(before);
        caged(helper, camp, before, 5, () -> {
            WizardTestSupport.retire(helper, before);
            after(helper, 5, () -> {
                ServerPlayer after = wizard(helper, camp, "wandb-camp-back", id, GameType.SURVIVAL);
                after(helper, 10, () -> {
                    check(helper, inCage(helper, camp, after), () -> "came back at " + after.position());
                    check(helper, wandsOn(after) == 0 && wandsIn(helper, camp).size() == 1,
                            () -> "wands after a reload: " + wandsOn(after) + " and " + wandsIn(helper, camp));
                    check(helper, !chief(helper, camp).canAttack(after), () -> "attacked in the cage after a reload");
                    helper.succeed();
                });
            });
        });
    }

    private static void gateFrees(GameTestHelper helper) {
        SnatcherCamp camp = camp(helper);
        still(helper, camp);
        CampBlueprint.Pen pen = camp.plan().pens().getFirst();
        Vec3 inside = Vec3.atBottomCenterOf(camp.at(pen.beast()));
        Mob beast = of(helper, camp, Mob.class).stream().filter(one -> one.getTags().contains(PENNED)
                && one.distanceToSqr(inside) < 4.5).findFirst().orElseThrow(() -> helper.assertionException("empty pen"));
        PoacherEntity witness = of(helper, camp, PoacherEntity.class).getFirst();
        ServerPlayer player = wizard(helper, camp, "wandb-camp-frees", UUID.randomUUID(), GameType.SURVIVAL);
        BlockPos gate = camp.at(pen.gate());
        int dx = Integer.signum(pen.gate().x() - pen.beast().x());
        int dz = Integer.signum(pen.gate().z() - pen.beast().z());
        Vec3 before = Vec3.atBottomCenterOf(gate.offset(dx * 2 + dz, 0, dz * 2 + dx));
        stand(player, before);
        Vec3 look = before.add(dx * 2, 0, dz * 2);
        witness.setPos(look);
        after(helper, 100, () -> {
            check(helper, beast.distanceToSqr(inside) < 4.5 && beast.getTags().contains(PENNED),
                    () -> "the beast got out by itself, to " + beast.blockPosition().subtract(camp.origin()));
            hand(helper, player, gate);
            check(helper, !beast.getTags().contains(PENNED), () -> "still penned with the gate open");
            check(helper, witness.getTarget() == player, () -> "the poacher watches and does nothing");
        });
        after(helper, 160, () -> { check(helper, beast.distanceToSqr(inside) > 16.0,
                () -> beast.getType() + " is still at " + beast.blockPosition().subtract(camp.origin()));
            helper.succeed();
        });
    }

    private static void traders(GameTestHelper helper) {
        SnatcherCamp camp = camp(helper);
        WizardDuelTests.lease(helper, Module.MINISTRY);
        still(helper, camp);
        ServerPlayer player = wizard(helper, camp, "wandb-camp-buys");
        SnatcherEntity chief = chief(helper, camp);
        List<SettlementNpcEntity> traders = of(helper, camp, SettlementNpcEntity.class);
        check(helper, traders.size() == 2 && traders.stream().allMatch(one -> one.role() != null && one.role().shady()),
                () -> "traders: " + traders);
        SettlementNpcEntity trader = traders.getFirst();
        chief.setTarget(player);
        check(helper, SnatcherCaptives.fighting(player, trader.position()), () -> "nobody notices the fight");
        WizardTestSupport.drainClientbound(player);
        trader.interact(player, InteractionHand.MAIN_HAND);
        check(helper, WizardTestSupport.drainClientbound(player).lines().contains("npc." + WizardsAndBeastsMod.MODID + ".shady.busy"),
                () -> "the trader deals with somebody the gang is fighting");
        trader.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1.0f);
        check(helper, trader.isRemoved(), () -> "a struck trader stayed");
        helper.succeed();
    }
}
