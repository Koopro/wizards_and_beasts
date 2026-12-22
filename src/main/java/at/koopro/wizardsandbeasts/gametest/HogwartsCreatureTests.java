package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.creature.ability.CreatureAbilityEvents;
import at.koopro.wizardsandbeasts.creature.ability.HoardGuard;
import at.koopro.wizardsandbeasts.creature.ability.HouseholdService;
import at.koopro.wizardsandbeasts.creature.ability.LakeKeeper;
import at.koopro.wizardsandbeasts.creature.ability.LulledByMusic;
import at.koopro.wizardsandbeasts.creature.ability.PoltergeistMischief;
import at.koopro.wizardsandbeasts.creature.profile.CreatureActivity;
import at.koopro.wizardsandbeasts.creature.wildlife.SignatureRules;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

import static at.koopro.wizardsandbeasts.gametest.CreatureWildlifeTests.max;
import static at.koopro.wizardsandbeasts.gametest.CreatureWildlifeTests.min;
import static at.koopro.wizardsandbeasts.gametest.CreatureWildlifeTests.place;
import static at.koopro.wizardsandbeasts.gametest.CreatureWildlifeTests.stage;
import static at.koopro.wizardsandbeasts.gametest.CreatureWildlifeTests.still;
import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** Hogwarts' own: the three-headed dog and its music, the squid in the lake, the house-elf and Peeves. */
public final class HogwartsCreatureTests {

    private static final int Y = 2;

    private HogwartsCreatureTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("hogwarts_dog_sleeps_to_music",
                "three-headed dog: a note puts it to sleep, silence or a blow wakes it, and a struck one will not listen",
                HogwartsCreatureTests::dogSleepsToMusic, 400);
        tests.addAlone("hogwarts_dog_guards_a_trapdoor",
                "three-headed dog: finds a trapdoor, warns a stranger, then attacks", HogwartsCreatureTests::dogGuardsATrapdoor);
        tests.addAlone("hogwarts_squid_lifts_the_drowning",
                "giant squid: lifts somebody out of air, leaves a swimmer with breath alone", HogwartsCreatureTests::squidLifts);
        tests.addAlone("hogwarts_squid_remembers_bread",
                "giant squid: eats bread, forgives its feeder one blow, and inks the water", HogwartsCreatureTests::squidAndBread);
        tests.addAlone("hogwarts_elf_serves_and_is_freed",
                "house-elf: an empty hand binds it, only its master commands it, a garment frees it for good",
                HogwartsCreatureTests::elfServes);
        tests.addAlone("hogwarts_elf_keeps_house",
                "house-elf: cooks what it is handed, tidies old litter into a chest, throws off its master's attacker",
                HogwartsCreatureTests::elfKeepsHouse);
        tests.addAlone("hogwarts_peeves_cannot_be_killed",
                "peeves: a killing blow only drives him off, /kill still works", HogwartsCreatureTests::peevesSurvives);
        tests.addAlone("hogwarts_peeves_throws_and_fears_the_baron",
                "peeves: what he throws hurts nobody, and somebody unseen is the Bloody Baron", HogwartsCreatureTests::peevesPlays);
    }

    /** Runs {@code body} once the stage's chunks tick; everybody named is taken back whether it passes or not. */
    private static void once(GameTestHelper helper, Runnable body, ServerPlayer... people) {
        for (ServerPlayer person : people) {
            WizardTestSupport.atEnd(helper, () -> WizardTestSupport.retire(helper, person));
        }
        helper.startSequence()
                .thenWaitUntil(() -> WizardTestSupport.checkChunksTick(helper, min(Y), max(Y)))
                .thenExecute(body)
                .thenSucceed();
    }

    private static ServerPlayer person(GameTestHelper helper, String name, int x, int z) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, GameType.SURVIVAL);
        place(helper, player, Y, x, z);
        return player;
    }

    private static ItemEntity drop(GameTestHelper helper, Item item, int count, int x, int z) {
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(x, Y, z)));
        ItemEntity entity = new ItemEntity(helper.getLevel(), at.x, at.y, at.z, new ItemStack(item, count));
        entity.setDeltaMovement(Vec3.ZERO);
        helper.getLevel().addFreshEntity(entity);
        return entity;
    }

    // ── the three-headed dog ──────────────────────────────────────────────────────────────────────

    private static void dogSleepsToMusic(GameTestHelper helper) {
        stage(helper, Y);
        ServerLevel level = helper.getLevel();
        GenericBeastEntity dog = still(helper, "three_headed_dog", Y, 3, 4);
        dog.setNoAi(false);
        dog.setNoGravity(true);
        helper.startSequence()
                .thenWaitUntil(() -> WizardTestSupport.checkChunksTick(helper, min(Y), max(Y)))
                // through vanilla's own event, as a note block raises it
                .thenExecute(() -> {
                    level.gameEvent(null, GameEvent.NOTE_BLOCK_PLAY, dog.blockPosition().offset(4, 0, 0));
                    LulledByMusic ear = dog.abilityOf(LulledByMusic.class);
                    check(helper, ear != null && ear.asleep(dog), () -> "a note did not put the dog to sleep");
                })
                .thenIdle(20)
                .thenExecute(() -> check(helper, dog.activity() == CreatureActivity.SLEEP && dog.getTarget() == null,
                        () -> "a lulled dog is " + dog.activity()))
                .thenIdle(160)
                .thenExecute(() -> {
                    LulledByMusic ear = dog.abilityOf(LulledByMusic.class);
                    check(helper, !ear.asleep(dog) && dog.activity() != CreatureActivity.SLEEP,
                            () -> "it slept on after the music stopped: " + dog.activity());
                    CreatureAbilityEvents.music(level, dog.position());
                    check(helper, ear.asleep(dog), () -> "it did not sleep a second time");
                    dog.hurtServer(level, level.damageSources().generic(), 1.0f);
                    check(helper, !ear.asleep(dog), () -> "it slept through a blow");
                    CreatureAbilityEvents.music(level, dog.position());
                    check(helper, !ear.asleep(dog), () -> "it listened to music right after a blow");
                })
                .thenSucceed();
    }

    private static void dogGuardsATrapdoor(GameTestHelper helper) {
        stage(helper, Y);
        BlockPos door = new BlockPos(3, Y, 6);
        helper.setBlock(door, Blocks.OAK_TRAPDOOR);
        ServerPlayer stranger = person(helper, "HogStranger", 2, 3);
        GenericBeastEntity dog = still(helper, "three_headed_dog", Y, 3, 4);
        once(helper, () -> {
            ServerLevel level = helper.getLevel();
            HoardGuard guard = dog.abilityOf(HoardGuard.class);
            BlockPos found = guard.findHoard(level, dog.blockPosition());
            check(helper, helper.absolutePos(door).equals(found), () -> "the dog did not find the trapdoor: " + found);
            dog.setHomeTo(found, 8);
            String warned = "hoard_warned:" + stranger.getUUID();
            dog.setCooldown(warned, 0);
            dog.setTarget(null);
            guard.guard(dog, level);
            check(helper, dog.getCooldown(warned) > 0 && dog.getTarget() == null, () -> "the dog gave no warning");
            dog.setCooldown(warned, SignatureRules.HOARD_WARNING_TICKS - 60);
            guard.guard(dog, level);
            check(helper, dog.getTarget() == stranger, () -> "a stranger who stayed was not attacked");
        }, stranger);
    }

    // ── the giant squid ───────────────────────────────────────────────────────────────────────────

    /** Four blocks of water inside glass, over the whole stage. */
    private static void lake(GameTestHelper helper) {
        stage(helper, Y);
        for (int x = -1; x <= 7; x++) {
            for (int z = -1; z <= 8; z++) {
                boolean wall = x == -1 || x == 7 || z == -1 || z == 8;
                for (int dy = 0; dy < 4; dy++) {
                    helper.setBlock(new BlockPos(x, Y + dy, z), wall ? Blocks.GLASS : Blocks.WATER);
                }
            }
        }
        WizardTestSupport.atEnd(helper, () -> {
            for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(-1, Y, -1), new BlockPos(7, Y + 3, 8))) {
                helper.setBlock(pos, Blocks.AIR);
            }
        });
    }

    private static void squidLifts(GameTestHelper helper) {
        lake(helper);
        ServerPlayer swimmer = person(helper, "HogSwimmer", 2, 2);
        GenericBeastEntity squid = still(helper, "giant_squid", Y + 1, 3, 5);
        once(helper, () -> {
            swimmer.baseTick();   // so the player knows its eyes are under water; the game learns that a tick late
            swimmer.baseTick();
            LakeKeeper keeper = squid.abilityOf(LakeKeeper.class);
            check(helper, swimmer.isUnderWater(), () -> "the test's swimmer is not under water");
            swimmer.setAirSupply(200);
            check(helper, keeper.drowning(squid) == null, () -> "it laid hold of somebody with breath to spare");
            swimmer.setAirSupply(20);
            check(helper, keeper.drowning(squid) == swimmer, () -> "it did not notice somebody drowning");
            check(helper, keeper.rescue(squid, swimmer) && swimmer.getDeltaMovement().y > 0.2,
                    () -> "it did not lift them: " + swimmer.getDeltaMovement());
            swimmer.setAirSupply(200);
            check(helper, keeper.drowning(squid) == swimmer, () -> "it let go under water at the first gulp of air");
            squid.setTarget(swimmer);
            check(helper, keeper.drowning(squid) == null, () -> "it rescued the one it was fighting");
        }, swimmer);
    }

    private static void squidAndBread(GameTestHelper helper) {
        lake(helper);
        ServerPlayer feeder = person(helper, "HogFeeder", 2, 3);
        GenericBeastEntity squid = still(helper, "giant_squid", Y + 1, 3, 5);
        once(helper, () -> {
            ServerLevel level = helper.getLevel();
            LakeKeeper keeper = squid.abilityOf(LakeKeeper.class);
            ItemEntity bread = drop(helper, Items.BREAD, 2, 3, 4);
            bread.setThrower(feeder);
            keeper.eat(squid, level, bread);
            check(helper, bread.isAlive() && bread.getItem().getCount() == 1 && keeper.remembers(squid, feeder),
                    () -> "one piece of bread was not eaten, or its giver forgotten");
            squid.baseTick();   // so it knows it is in water
            squid.hurtServer(level, level.damageSources().playerAttack(feeder), 1.0f);
            check(helper, squid.getLastHurtByMob() == null && !keeper.remembers(squid, feeder),
                    () -> "the first blow of the one who fed it was not forgiven, or every blow is");
            feeder.baseTick();
            check(helper, squid.getCooldown("ink") > 0, () -> "struck in water it gave no ink");
        }, feeder);
    }

    // ── the house-elf ─────────────────────────────────────────────────────────────────────────────

    private static void elfServes(GameTestHelper helper) {
        stage(helper, Y);
        ServerPlayer master = person(helper, "HogMaster", 2, 2);
        ServerPlayer other = person(helper, "HogOther", 5, 2);
        GenericBeastEntity elf = still(helper, "household_elf", Y, 3, 4);
        once(helper, () -> {
            HouseholdService service = elf.abilityOf(HouseholdService.class);
            check(helper, service.onInteract(elf, master, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS
                            && service.serves(elf, master) && service.master(elf) == master && elf.isPersistenceRequired(),
                    () -> "an empty hand did not take the elf into service");
            check(helper, !service.enterService(elf, other), () -> "an elf in service took a second master");
            master.setShiftKeyDown(true);
            service.onInteract(elf, master, InteractionHand.MAIN_HAND);
            check(helper, service.toldToStay(elf), () -> "it did not stay when told");
            service.onInteract(elf, master, InteractionHand.MAIN_HAND);
            check(helper, !service.toldToStay(elf), () -> "it did not follow again when told");
            master.setShiftKeyDown(false);

            GenericBeastEntity saved = CreatureWildlifeTests.roundTrip(helper, elf);
            check(helper, saved != null && service.serves(saved, master), () -> "a saved elf forgot its master");

            other.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LEATHER_BOOTS));
            service.onInteract(elf, other, InteractionHand.MAIN_HAND);
            check(helper, service.serves(elf, master), () -> "a stranger's boots freed the elf");
            master.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LEATHER_BOOTS));
            service.onInteract(elf, master, InteractionHand.MAIN_HAND);
            check(helper, service.isFree(elf) && !service.inService(elf) && master.getMainHandItem().isEmpty(),
                    () -> "its master's boots did not free the elf");
            check(helper, !service.enterService(elf, master) && !service.enterService(elf, other),
                    () -> "a free elf was bound again");
        }, master, other);
    }

    private static void elfKeepsHouse(GameTestHelper helper) {
        stage(helper, Y);
        ServerPlayer master = person(helper, "HogCook", 2, 2);
        GenericBeastEntity elf = still(helper, "household_elf", Y, 3, 4);
        BlockPos chest = new BlockPos(5, Y, 5);
        helper.setBlock(chest, Blocks.CHEST);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(4, Y, 2));
        zombie.setNoAi(true);
        once(helper, () -> {
            ServerLevel level = helper.getLevel();
            HouseholdService service = elf.abilityOf(HouseholdService.class);
            service.enterService(elf, master);
            master.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BEEF, 10));
            service.onInteract(elf, master, InteractionHand.MAIN_HAND);
            check(helper, master.getMainHandItem().getCount() == 2 && master.getInventory().countItem(Items.COOKED_BEEF) == 8,
                    () -> "ten raw beef became " + master.getInventory().countItem(Items.COOKED_BEEF) + " cooked");

            ItemEntity litter = drop(helper, Items.STICK, 5, 4, 6);
            litter.setOnGround(true);
            check(helper, !service.tidy(elf, level) && litter.isAlive(), () -> "it took what had only just been dropped");
            HouseholdService tidyNow = new HouseholdService(service.tidyRadius(), 0);
            check(helper, tidyNow.tidy(elf, level) && !litter.isAlive(), () -> "old litter was left lying");
            ChestBlockEntity box = helper.getBlockEntity(chest, ChestBlockEntity.class);
            check(helper, box.countItem(Items.STICK) == 5, () -> "the chest holds " + box.countItem(Items.STICK) + " sticks");

            check(helper, !service.protect(elf, level, master), () -> "it struck somebody who had done nothing");
            master.setLastHurtByMob(zombie);
            check(helper, service.protect(elf, level, master) && zombie.getDeltaMovement().horizontalDistance() > 0.5,
                    () -> "its master's attacker was not thrown off: " + zombie.getDeltaMovement());
        }, master);
    }

    // ── Peeves ────────────────────────────────────────────────────────────────────────────────────

    private static void peevesSurvives(GameTestHelper helper) {
        stage(helper, Y);
        GenericBeastEntity peeves = still(helper, "peeves", Y, 3, 4);
        once(helper, () -> {
            ServerLevel level = helper.getLevel();
            peeves.hurtServer(level, level.damageSources().generic(), 1000.0f);
            check(helper, peeves.isAlive() && !peeves.isRemoved() && peeves.getHealth() == peeves.getMaxHealth(),
                    () -> "Peeves was killed");
            check(helper, peeves.getCooldown("vanishing") > 0, () -> "he took the blow and stayed");
            peeves.abilityOf(PoltergeistMischief.class).turnUpElsewhere(peeves);
            check(helper, peeves.hasEffect(MobEffects.INVISIBILITY), () -> "he went, and could still be seen");
            peeves.kill(level);
            check(helper, !peeves.isAlive(), () -> "/kill no longer removes him");
        });
    }

    private static void peevesPlays(GameTestHelper helper) {
        stage(helper, Y);
        ServerPlayer victim = person(helper, "HogVictim", 3, 1);
        GenericBeastEntity peeves = still(helper, "peeves", Y + 1, 3, 6);
        once(helper, () -> {
            ServerLevel level = helper.getLevel();
            PoltergeistMischief mischief = peeves.abilityOf(PoltergeistMischief.class);
            mischief.throwAt(peeves, victim);
            var thrown = level.getEntitiesOfClass(Snowball.class, peeves.getBoundingBox().inflate(4));
            check(helper, thrown.size() == 1 && !thrown.getFirst().getItem().is(Items.SNOWBALL),
                    () -> "he threw " + thrown.size() + " things");
            float before = victim.getHealth();
            victim.hurtServer(level, level.damageSources().thrown(thrown.getFirst(), peeves), 0.0f);
            check(helper, victim.getHealth() == before, () -> "his missile wounded");
            victim.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 200));
            check(helper, mischief.mistakesForTheBaron(peeves, victim) && peeves.getCooldown("vanishing") > 0,
                    () -> "a voice out of the empty air did not frighten him");
            check(helper, !mischief.mistakesForTheBaron(peeves, victim), () -> "he was frightened twice at once");
        }, victim);
    }
}
