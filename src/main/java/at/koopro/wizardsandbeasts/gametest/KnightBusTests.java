package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.azkaban.prison.PrisonerState;
import at.koopro.wizardsandbeasts.location.LocationProgression;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleDefaults;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.module.ModuleState;
import at.koopro.wizardsandbeasts.network.travel.BusRideS2CPayload;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.WandItemRegistry;
import at.koopro.wizardsandbeasts.snatcher.camp.SnatcherCampData;
import at.koopro.wizardsandbeasts.travel.knightbus.BusFare;
import at.koopro.wizardsandbeasts.travel.knightbus.BusPass;
import at.koopro.wizardsandbeasts.travel.knightbus.BusStop;
import at.koopro.wizardsandbeasts.travel.knightbus.KnightBus;
import at.koopro.wizardsandbeasts.travel.knightbus.KnightBusEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** The Knight Bus: who it comes for, what it costs, that it brings everybody somewhere, and that it leaves nothing behind. */
@NullMarked
final class KnightBusTests {

    private static final int LONG = 900;
    private static final int FIELD = 17;
    /** From one stop to the other. */
    private static final int ROAD = 112;
    /** Hailed, come and standing. */
    private static final int HERE = 85;

    private record Later(long tick, Runnable what) {}

    private static final List<Later> LATER = new ArrayList<>();
    private static final List<ServerPlayer> PLAYERS = new ArrayList<>();
    /** What has to be true before the scenario goes on, the light over a new field above all. Its clock stands meanwhile. */
    private static final List<BooleanSupplier> WAITS = new ArrayList<>();
    private static long stood;

    private KnightBusTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("knight_bus_comes_to_the_wand_hand",
                "knight bus: two seconds of a held out wand hand bring it, a moment does not; it stands with the platform to "
                        + "the caller, hurts nobody, changes nothing, is not saved and goes after a minute",
                KnightBusTests::comes, 1700);
        tests.addAlone("knight_bus_refuses_with_a_reason",
                "knight bus: no wand, a roof, a fight, a captor, a mount, a lead, a ride just had, no ground, no module",
                KnightBusTests::refuses, LONG);
        tests.addAlone("knight_bus_takes_the_fare_and_brings",
                "knight bus: pays when it leaves, is out of harm's way, and is at the stop rested",
                KnightBusTests::brings, LONG);
        tests.addAlone("knight_bus_two_riders",
                "knight bus: two riders pay their own fares and get off at their own stops",
                KnightBusTests::twoRiders, LONG);
        tests.addAlone("knight_bus_gives_the_money_back",
                "knight bus: off again before it leaves costs nothing; a stop that is gone gives the fare back",
                KnightBusTests::refunds, LONG);
        tests.addAlone("knight_bus_logout_on_the_way",
                "knight bus: cut off on the way, a rider is where they got on, with their money",
                KnightBusTests::logout, LONG);
        tests.addAlone("knight_bus_is_free_without_gringotts",
                "knight bus: with the bank closed nobody pays",
                KnightBusTests::free, LONG);
        tests.addAlone("knight_bus_ships_off",
                "knight bus: as shipped, with the settlements on, the wand hand brings no bus and says that none runs",
                KnightBusTests::shipsOff, LONG);
        tests.addAlone("knight_bus_switched_off_meanwhile",
                "knight bus: switched off, a standing bus takes nobody and leaves; who has a seat still arrives and has paid",
                KnightBusTests::switchedOff, LONG);
    }

    // ---- the scene

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
    }

    private static void scene(GameTestHelper helper, Module... modules) {
        WizardDuelTests.lease(helper, modules);
        LATER.clear();
        PLAYERS.clear();
        WAITS.clear();
        stood = 0;
        WizardTestSupport.atEnd(helper, () -> {
            LATER.clear();
            PLAYERS.clear();
            WAITS.clear();
        });
        helper.onEachTick(() -> {
            for (ServerPlayer player : List.copyOf(PLAYERS)) {
                if (!player.isRemoved()) {
                    player.doTick();
                }
            }
            WAITS.removeIf(BooleanSupplier::getAsBoolean);
            if (!WizardTestSupport.readyOrRest(WAITS.isEmpty())) {
                stood++;
                return;
            }
            List<Later> due = LATER.stream().filter(later -> later.tick() <= helper.getTick() - stood).toList();
            LATER.removeAll(due);
            due.forEach(later -> later.what().run());
        });
    }

    private static void scene(GameTestHelper helper) {
        scene(helper, Module.SETTLEMENTS, Module.KNIGHT_BUS, Module.GRINGOTTS, Module.WANDS_AND_SPELLS);
    }

    private static void after(GameTestHelper helper, int ticks, Runnable what) {
        LATER.add(new Later(helper.getTick() - stood + ticks, what));
    }

    /** A meadow in the sky, {@code east} blocks along; returns where to stand in the middle of it. */
    private static BlockPos meadow(GameTestHelper helper, int east) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = helper.absolutePos(new BlockPos(east, WizardDuelTests.Y, 0));
        BlockPos from = middle.offset(-FIELD, 0, -FIELD);
        BlockPos to = middle.offset(FIELD, 0, FIELD);
        WizardTestSupport.forceChunksAt(level, from.offset(-16, 0, -16), to.offset(16, 0, 16));
        fill(level, from, to, Blocks.GRASS_BLOCK);
        WizardTestSupport.atEnd(helper, () -> {
            fill(level, from, to.above(6), Blocks.AIR);
            level.getEntities((Entity) null, new AABB(Vec3.atLowerCornerOf(from), Vec3.atLowerCornerOf(to)).inflate(32.0),
                    entity -> !(entity instanceof ServerPlayer)).forEach(Entity::discard);
        });
        WAITS.add(() -> level.canSeeSky(middle.above()) && level.canSeeSky(from.above()) && level.canSeeSky(to.above()));
        return middle.above();
    }

    private static void fill(ServerLevel level, BlockPos from, BlockPos to, Block block) {
        BlockPos.betweenClosed(from, to).forEach(pos -> level.setBlock(pos, block.defaultBlockState(), 2 | 16));
    }

    private static ServerPlayer witch(GameTestHelper helper, BlockPos feet, String name) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, UUID.randomUUID(), GameType.SURVIVAL);
        WizardTestSupport.atEnd(helper, () -> WizardTestSupport.retire(helper, player));
        player.teleportTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        player.getData(ModAttachments.VAULT_DATA.get()).depositGalleons(10);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(WandItemRegistry.WAND.get()));
        PLAYERS.add(player);
        return player;
    }

    private static void knows(ServerPlayer player, BusStop stop, BlockPos where) {
        player.setData(ModAttachments.BUS_PASS.get(), player.getData(ModAttachments.BUS_PASS.get()).been(stop, where));
    }

    private static long knuts(ServerPlayer player) {
        return player.getData(ModAttachments.VAULT_DATA.get()).getTotalInKnuts();
    }

    private static List<KnightBusEntity> buses(GameTestHelper helper, BlockPos around) {
        return helper.getLevel().getEntitiesOfClass(KnightBusEntity.class, new AABB(around).inflate(40.0));
    }

    private static KnightBusEntity theBus(GameTestHelper helper, BlockPos around) {
        List<KnightBusEntity> buses = buses(helper, around);
        check(helper, buses.size() == 1, () -> "one bus was called, there are " + buses);
        return buses.getFirst();
    }

    /** The bus stands by {@code player}, who has the conductor's board open. */
    private static KnightBusEntity called(GameTestHelper helper, ServerPlayer player) {
        KnightBusEntity bus = theBus(helper, player.blockPosition());
        check(helper, bus.phase() == KnightBusEntity.Phase.STANDING, () -> "still " + bus.phase());
        LocationProgression.openAtHost(player, Objects.requireNonNull(bus.conductor(), "no conductor"));
        return bus;
    }

    private static boolean press(ServerPlayer player, String button) {
        return LocationProgression.useService(player, KnightBus.LOCATION, id("bus_" + button)) == LocationProgression.Result.DONE;
    }

    private static double flat(Vec3 a, BlockPos b) {
        return a.subtract(Vec3.atBottomCenterOf(b)).horizontalDistance();
    }

    // ---- the scenarios

    private static void comes(GameTestHelper helper) {
        scene(helper);
        BlockPos feet = meadow(helper, 0);
        ServerPlayer player = witch(helper, feet, "Stranded");
        ServerLevel level = helper.getLevel();
        after(helper, 5, () -> KnightBus.hail(player, true));
        after(helper, 25, () -> KnightBus.hail(player, false));
        after(helper, 70, () -> {
            check(helper, buses(helper, feet).isEmpty(), () -> "came for an arm held out for one second");
            KnightBus.hail(player, true);
        });
        after(helper, 113, () -> {
            KnightBusEntity bus = theBus(helper, feet);
            check(helper, flat(bus.position(), feet) > 12.0, () -> "it is there at " + bus.position() + " at once");
            Mob pig = Objects.requireNonNull(EntityType.PIG.create(level, EntitySpawnReason.COMMAND));
            Vec3 way = bus.position().add(Vec3.directionFromRotation(0.0f, bus.getYRot()).scale(10.0));
            pig.setPos(way.x, feet.getY(), way.z);
            pig.setNoAi(false);
            level.addFreshEntity(pig);
            check(helper, !bus.save(net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(net.minecraft.util.ProblemReporter.DISCARDING)), () -> "a rider's save would hold it");
            check(helper, !bus.shouldBeSaved() && !Objects.requireNonNull(bus.conductor()).shouldBeSaved(), () -> "would be saved");
            after(helper, 45, () -> {
                check(helper, bus.phase() == KnightBusEntity.Phase.STANDING && bus.getY() == feet.getY(),
                        () -> "it is " + bus.phase() + " at " + bus.position());
                Vec3 way2 = player.position().subtract(bus.position());
                Vec3 left = Vec3.directionFromRotation(0.0f, bus.getYRot() - 90.0f);
                check(helper, way2.dot(left) > 1.35 && way2.dot(left) < 6.0, () -> "the kerb side is not to the caller: " + way2);
                check(helper, Objects.requireNonNull(bus.conductor()).distanceTo(player) < 5.0f,
                        () -> "the platform is " + bus.conductor().distanceTo(player) + " off");
                check(helper, pig.isAlive() && pig.getHealth() == pig.getMaxHealth(), () -> "it ran over a pig");
                check(helper, player.getHealth() == player.getMaxHealth(), () -> "it hurt the caller");
                BlockPos.betweenClosed(feet.offset(-FIELD, -1, -FIELD), feet.offset(FIELD, -1, FIELD)).forEach(pos ->
                        check(helper, level.getBlockState(pos).is(Blocks.GRASS_BLOCK), () -> "it changed the ground at " + pos));
                KnightBus.hail(player, true);
                after(helper, 60, () -> check(helper, buses(helper, feet).size() == 1, () -> "a second one came"));
                after(helper, 1260, () -> {
                    check(helper, buses(helper, feet).isEmpty() && bus.isRemoved(), () -> "it waited for more than a minute");
                    check(helper, Objects.requireNonNull(bus.conductor()).isRemoved(), () -> "it forgot its conductor");
                    helper.succeed();
                });
            });
        });
    }

    private static void refused(GameTestHelper helper, ServerPlayer player, String reason) {
        Component why = KnightBus.notHere(player);
        String key = why != null && why.getContents() instanceof TranslatableContents text ? text.getKey() : String.valueOf(why);
        check(helper, key.equals("knight_bus.wizards_and_beasts.refuse." + reason), () -> "for " + reason + " it says " + key);
    }

    private static void comesNow(GameTestHelper helper, ServerPlayer player, String then) {
        Component why = KnightBus.notHere(player);
        check(helper, why == null, () -> then + ": " + why);
    }

    private static void refuses(GameTestHelper helper) {
        scene(helper);
        BlockPos feet = meadow(helper, 0);
        ServerPlayer player = witch(helper, feet, "Refused");
        ServerLevel level = helper.getLevel();
        after(helper, 5, () -> {
            fill(level, feet.offset(-3, 3, -3), feet.offset(3, 3, 3), Blocks.STONE);
            WAITS.add(() -> !level.canSeeSky(feet));
        });
        after(helper, 40, () -> {
            refused(helper, player, "roof");
            fill(level, feet.offset(-3, 3, -3), feet.offset(3, 3, 3), Blocks.AIR);
            WAITS.add(() -> level.canSeeSky(feet));
        });
        after(helper, 70, () -> {
            comesNow(helper, player, "at first");
            ItemStack wand = player.getMainHandItem();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            refused(helper, player, "wand");
            player.setItemInHand(InteractionHand.MAIN_HAND, wand);
            SnatcherCampData.get(level).hold(player.getUUID(), feet, true);
            refused(helper, player, "captive");
            SnatcherCampData.get(level).release(player.getUUID());
            PrisonerState free = player.getData(ModAttachments.PRISONER_STATE.get());
            player.setData(ModAttachments.PRISONER_STATE.get(), new PrisonerState(PrisonerState.Phase.CELL, free.cell(), free.term(),
                    free.since(), free.doorStrokes(), free.chore(), free.choreStrokes(), free.choreFrom(), free.alarmUntil(),
                    free.home(), free.belongings(), free.worn()));
            refused(helper, player, "captive");
            player.setData(ModAttachments.PRISONER_STATE.get(), free);

            Mob horse = Objects.requireNonNull(EntityType.HORSE.create(level, EntitySpawnReason.COMMAND));
            horse.setPos(player.position());
            level.addFreshEntity(horse);
            horse.setLeashedTo(player, false);
            refused(helper, player, "lead");
            horse.dropLeash();
            player.startRiding(horse, true, false);
            refused(helper, player, "mount");
            player.stopRiding();
            horse.discard();

            player.setData(ModAttachments.BUS_PASS.get(), BusPass.EMPTY.rode(level.getGameTime() - 100));
            refused(helper, player, "wait");
            player.setData(ModAttachments.BUS_PASS.get(), BusPass.EMPTY.rode(level.getGameTime() - BusPass.REST_TICKS));
            comesNow(helper, player, "after five minutes");

            Mob zombie = Objects.requireNonNull(EntityType.HUSK.create(level, EntitySpawnReason.COMMAND));
            zombie.setPos(player.position().add(2, 0, 0));
            player.hurtServer(level, level.damageSources().mobAttack(zombie), 1.0f);
            refused(helper, player, "fight");
            // A lake as far as a bus reaches: it does not come, and says so.
            fill(level, feet.offset(-FIELD, -1, -FIELD), feet.offset(FIELD, -1, FIELD), Blocks.STONE);
            fill(level, feet.offset(-FIELD, 0, -FIELD), feet.offset(FIELD, 0, FIELD), Blocks.WATER);
            WizardTestSupport.drainClientbound(player);
            check(helper, KnightBus.summon(player) == null && buses(helper, feet).isEmpty(), () -> "it came on the water");
            fill(level, feet.offset(-FIELD, 0, -FIELD), feet.offset(FIELD, 0, FIELD), Blocks.AIR);
            after(helper, 190, () -> refused(helper, player, "fight"));
            after(helper, 215, () -> {
                comesNow(helper, player, "ten seconds after the fight");
                helper.succeed();
            });
        });
    }

    private static void brings(GameTestHelper helper) {
        scene(helper);
        BlockPos here = meadow(helper, 0);
        BlockPos there = meadow(helper, ROAD);
        ServerPlayer player = witch(helper, here, "Rider");
        ServerLevel level = helper.getLevel();
        long purse = knuts(player);
        after(helper, 10, () -> {
            check(helper, KnightBus.summon(player) != null, () -> "no ground on a meadow");
            player.getStats().setValue(player, Stats.CUSTOM.get(Stats.TIME_SINCE_REST), 90_000);
        });
        after(helper, 10 + HERE, () -> {
            KnightBusEntity bus = called(helper, player);
            check(helper, !press(player, "hogsmeade"), () -> "it goes where nobody has been");
            knows(player, BusStop.HOGSMEADE, there);
            check(helper, press(player, "ticket") && press(player, "ticket") && KnightBus.fare(player) == BusFare.BED,
                    () -> "the ticket is " + KnightBus.fare(player));
            Vec3 kerb = player.position();
            check(helper, press(player, "hogsmeade") && player.getVehicle() == bus, () -> "no seat");
            check(helper, knuts(player) == purse, () -> "paid before it left");
            WizardTestSupport.drainClientbound(player);
            after(helper, 55, () -> {
                check(helper, knuts(player) == purse - 435, () -> "fifteen Sickles are not " + (purse - knuts(player)));
                check(helper, KnightBus.underWay(player), () -> "not on the way");
                float health = player.getHealth();
                player.hurtServer(level, level.damageSources().cactus(), 4.0f);
                check(helper, player.getHealth() == health, () -> "hurt on the way");
            });
            after(helper, 90, () -> check(helper, bus.isRemoved() && player.isInvisible() && player.position().distanceTo(kerb) < 0.5,
                    () -> "between two stops they are at " + player.position() + ", seen: " + !player.isInvisible()));
            after(helper, 260, () -> {
                check(helper, flat(player.position(), there) < 12.0 && player.getY() == there.getY(),
                        () -> "it brought them to " + player.position() + ", not " + there);
                check(helper, !player.isInvisible() && !player.isPassenger(), () -> "still under way");
                int tired = player.getStats().getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
                check(helper, tired < 1000, () -> "as tired as before: " + tired);
                check(helper, buses(helper, there).size() == 1, () -> "it stands at the stop as " + buses(helper, there));
                List<BusRideS2CPayload.Part> seen = WizardTestSupport.drainClientboundPayloads(player).stream()
                        .filter(BusRideS2CPayload.class::isInstance).map(one -> ((BusRideS2CPayload) one).part()).toList();
                check(helper, seen.equals(List.of(BusRideS2CPayload.Part.DARK, BusRideS2CPayload.Part.THERE)), () -> "the screen: " + seen);
                refused(helper, player, "wait");
            });
            after(helper, 420, () -> {
                check(helper, buses(helper, there).isEmpty(), () -> "it is still at the stop");
                helper.succeed();
            });
        });
    }

    private static void twoRiders(GameTestHelper helper) {
        scene(helper);
        BlockPos here = meadow(helper, 0);
        BlockPos there = meadow(helper, ROAD);
        BlockPos elsewhere = meadow(helper, -ROAD);
        ServerPlayer one = witch(helper, here, "RiderOne");
        ServerPlayer two = witch(helper, here.east(), "RiderTwo");
        long purse = knuts(one);
        after(helper, 10, () -> KnightBus.summon(one));
        after(helper, 10 + HERE, () -> {
            KnightBusEntity bus = called(helper, one);
            called(helper, two);
            knows(one, BusStop.HOGSMEADE, there);
            knows(two, BusStop.TELEPHONE_BOX, elsewhere);
            check(helper, press(two, "ticket"), () -> "no ticket");
            check(helper, press(one, "hogsmeade") && press(two, "telephone_box"), () -> "no two seats");
            check(helper, bus.getPassengers().size() == 2 && one.position().distanceTo(two.position()) > 0.5, () -> "in one seat");
            after(helper, 260, () -> {
                check(helper, flat(one.position(), there) < 12.0 && flat(two.position(), elsewhere) < 12.0,
                        () -> "off at " + one.position() + " and " + two.position());
                check(helper, knuts(one) == purse - 319 && knuts(two) == purse - 377,
                        () -> "paid " + (purse - knuts(one)) + " and " + (purse - knuts(two)));
                check(helper, two.hasEffect(MobEffects.REGENERATION) && !one.hasEffect(MobEffects.REGENERATION),
                        () -> "the hot chocolate went to the wrong seat");
                helper.succeed();
            });
        });
    }

    private static void refunds(GameTestHelper helper) {
        scene(helper);
        BlockPos here = meadow(helper, 0);
        ServerPlayer player = witch(helper, here, "Unlucky");
        long purse = knuts(player);
        after(helper, 10, () -> KnightBus.summon(player));
        after(helper, 10 + HERE, () -> {
            called(helper, player);
            knows(player, BusStop.HOGSMEADE, here.east(ROAD));
            check(helper, press(player, "hogsmeade"), () -> "no seat");
            player.stopRiding();
            after(helper, 20, () -> {
                check(helper, knuts(player) == purse && !KnightBus.underWay(player), () -> "off again, and paid");
                called(helper, player);
                check(helper, press(player, "hogsmeade"), () -> "no seat the second time");
                after(helper, 80, () -> {
                    check(helper, knuts(player) == purse - 319, () -> "it left for " + (purse - knuts(player)));
                    // The place is not there any more.
                    player.setData(ModAttachments.BUS_PASS.get(), BusPass.EMPTY);
                    after(helper, 10, () -> {
                        check(helper, knuts(player) == purse, () -> "it kept " + (purse - knuts(player)));
                        check(helper, !player.isInvisible() && !KnightBus.underWay(player) && flat(player.position(), here) < 8.0,
                                () -> "left at " + player.position());
                        comesNow(helper, player, "a ride that failed is no ride");
                        helper.succeed();
                    });
                });
            });
        });
    }

    private static void logout(GameTestHelper helper) {
        scene(helper);
        BlockPos here = meadow(helper, 0);
        BlockPos there = meadow(helper, ROAD);
        ServerPlayer seated = witch(helper, here, "GoneSeated");
        ServerPlayer dark = witch(helper, here.east(), "GoneDark");
        long purse = knuts(dark);
        after(helper, 10, () -> KnightBus.summon(dark));
        after(helper, 10 + HERE, () -> {
            KnightBusEntity bus = called(helper, dark);
            called(helper, seated);
            knows(dark, BusStop.HOGSMEADE, there);
            knows(seated, BusStop.HOGSMEADE, there);
            Vec3 kerb = dark.position();
            Vec3 other = seated.position();
            check(helper, press(dark, "hogsmeade") && press(seated, "hogsmeade"), () -> "no seats");
            after(helper, 10, () -> {
                leave(helper, seated);
                check(helper, seated.position().distanceTo(other) < 0.1 && knuts(seated) == purse && !seated.isPassenger(),
                        () -> "from their seat they are at " + seated.position() + " with " + knuts(seated));
                check(helper, bus.isAlive() && dark.getVehicle() == bus, () -> "it took the bus along");
            });
            after(helper, 90, () -> {
                check(helper, KnightBus.underWay(dark) && knuts(dark) == purse - 319, () -> "not on the way");
                leave(helper, dark);
                check(helper, dark.position().distanceTo(kerb) < 0.1 && knuts(dark) == purse && !KnightBus.underWay(dark),
                        () -> "they are at " + dark.position() + " with " + knuts(dark));
                helper.succeed();
            });
        });
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        PLAYERS.remove(player);
        WizardTestSupport.retire(helper, player);
    }

    private static void free(GameTestHelper helper) {
        scene(helper, Module.SETTLEMENTS, Module.KNIGHT_BUS, Module.WANDS_AND_SPELLS);
        ModuleState bank = ModuleManager.state(Module.GRINGOTTS);
        ModuleManager.overrideCached(Module.GRINGOTTS, ModuleState.DISABLED);
        WizardTestSupport.atEnd(helper, () -> ModuleManager.overrideCached(Module.GRINGOTTS, bank));
        BlockPos here = meadow(helper, 0);
        BlockPos there = meadow(helper, ROAD);
        ServerPlayer player = witch(helper, here, "Penniless");
        long purse = knuts(player);
        after(helper, 10, () -> KnightBus.summon(player));
        after(helper, 10 + HERE, () -> {
            called(helper, player);
            knows(player, BusStop.HOGSMEADE, there);
            check(helper, press(player, "hogsmeade"), () -> "no seat");
            after(helper, 260, () -> {
                check(helper, flat(player.position(), there) < 12.0 && knuts(player) == purse,
                        () -> "at " + player.position() + ", paid " + (purse - knuts(player)));
                helper.succeed();
            });
        });
    }

    private static void shipsOff(GameTestHelper helper) {
        scene(helper, Module.SETTLEMENTS, Module.WANDS_AND_SPELLS);
        BlockPos feet = meadow(helper, 0);
        ServerPlayer player = witch(helper, feet, "Waiting");
        after(helper, 5, () -> {
            check(helper, ModuleDefaults.shipped(Module.KNIGHT_BUS) == ModuleState.DISABLED
                    && ModuleManager.state(Module.KNIGHT_BUS) == ModuleState.DISABLED,
                    () -> "a new world has it " + ModuleManager.state(Module.KNIGHT_BUS));
            refused(helper, player, "closed");
            KnightBus.hail(player, true);
        });
        after(helper, 80, () -> {
            check(helper, buses(helper, feet).isEmpty(), () -> "it came all the same");
            helper.succeed();
        });
    }

    private static void switchedOff(GameTestHelper helper) {
        // Not leased: a lease would put the module back on at once.
        scene(helper, Module.SETTLEMENTS, Module.GRINGOTTS, Module.WANDS_AND_SPELLS);
        WizardTestSupport.atEnd(helper, () -> ModuleManager.overrideCached(Module.KNIGHT_BUS, ModuleState.DISABLED));
        ModuleManager.overrideCached(Module.KNIGHT_BUS, ModuleState.ENABLED);
        BlockPos here = meadow(helper, 0);
        BlockPos there = meadow(helper, ROAD);
        ServerPlayer player = witch(helper, here, "Latecomer");
        long purse = knuts(player);
        after(helper, 10, () -> KnightBus.summon(player));
        after(helper, 10 + HERE, () -> {
            KnightBusEntity bus = called(helper, player);
            knows(player, BusStop.HOGSMEADE, there);
            ModuleManager.overrideCached(Module.KNIGHT_BUS, ModuleState.DISABLED);
            check(helper, !press(player, "hogsmeade") && player.getVehicle() == null, () -> "it still takes riders");
            after(helper, 60, () -> {
                check(helper, bus.isRemoved() && knuts(player) == purse, () -> "it is still " + bus.phase());
                ModuleManager.overrideCached(Module.KNIGHT_BUS, ModuleState.ENABLED);
                KnightBus.summon(player);
                after(helper, HERE, () -> {
                    called(helper, player);
                    check(helper, press(player, "hogsmeade"), () -> "no seat");
                    ModuleManager.overrideCached(Module.KNIGHT_BUS, ModuleState.DISABLED);
                    after(helper, 260, () -> {
                        check(helper, flat(player.position(), there) < 12.0 && knuts(player) < purse,
                                () -> "at " + player.position() + ", paid " + (purse - knuts(player)));
                        helper.succeed();
                    });
                });
            });
        });
    }
}
