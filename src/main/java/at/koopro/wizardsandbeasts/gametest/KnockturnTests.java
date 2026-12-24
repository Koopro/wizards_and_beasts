package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.entity.wizard.AurorEntity;
import at.koopro.wizardsandbeasts.entity.wizard.WagerWarlockEntity;
import at.koopro.wizardsandbeasts.entity.wizard.WizardCasting;
import at.koopro.wizardsandbeasts.knockturn.InkWard;
import at.koopro.wizardsandbeasts.knockturn.KnockturnAlley;
import at.koopro.wizardsandbeasts.knockturn.KnockturnData;
import at.koopro.wizardsandbeasts.knockturn.KnockturnPeople;
import at.koopro.wizardsandbeasts.knockturn.KnockturnShifts;
import at.koopro.wizardsandbeasts.knockturn.WagerDuels;
import at.koopro.wizardsandbeasts.location.LocationDefinition;
import at.koopro.wizardsandbeasts.location.LocationProgression;
import at.koopro.wizardsandbeasts.location.Locations;
import at.koopro.wizardsandbeasts.market.IllicitDealing;
import at.koopro.wizardsandbeasts.market.MarketBook;
import at.koopro.wizardsandbeasts.market.MarketLine;
import at.koopro.wizardsandbeasts.market.MarketTrade;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import at.koopro.wizardsandbeasts.util.WandHelper;
import at.koopro.wizardsandbeasts.wand.WandComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** Knockturn Alley's people: who stands there, what each deals in, and the warlock's duel. */
@NullMarked
final class KnockturnTests {

    private static final int LONG = 900;
    private static final long SEED = 77L;
    private static final long GALLEON = 493L;

    private record Later(long tick, Runnable what) {}

    /** What the running scenario has still to do, and the players it ticks. Alone scenarios run one after another. */
    private static final List<Later> LATER = new ArrayList<>();
    private static final List<ServerPlayer> PLAYERS = new ArrayList<>();

    private KnockturnTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("knockturn_shift_stands_and_changes",
                "Knockturn Alley: a shift stands on its places, the next one replaces it, and nobody is there twice",
                KnockturnTests::shiftChanges, LONG);
        tests.addAlone("knockturn_nobody_vanishes_in_front_of_a_player",
                "Knockturn Alley: a shift does not change while a player is near enough to see it",
                KnockturnTests::notInFrontOfAPlayer, LONG);
        tests.addAlone("knockturn_each_keeps_their_own_trade",
                "Knockturn Alley: every trader shows and sells only what is theirs",
                KnockturnTests::ownTrade, LONG);
        tests.addAlone("knockturn_stranger_has_one_ware",
                "Knockturn Alley: the hooded stranger has one thing a shift, and once it is sold there is nothing",
                KnockturnTests::stranger, LONG);
        tests.addAlone("knockturn_wand_dealer_has_one_wand",
                "Knockturn Alley: the wand dealer sells one wand a shift, and it is somebody else's",
                KnockturnTests::secondHandWand, LONG);
        tests.addAlone("knockturn_fortune_once_a_day",
                "Knockturn Alley: the seer takes money once a day",
                KnockturnTests::fortune, LONG);
        tests.addAlone("knockturn_ink_takes_one_spell_a_day",
                "Knockturn Alley: the rune stops the first hostile spell of a day, not the second, and no Unforgivable",
                KnockturnTests::inkWard, LONG);
        tests.addAlone("knockturn_chart_costs_nothing_without_a_camp",
                "Knockturn Alley: a chart that cannot be found is not paid for, nor one the server never finished",
                KnockturnTests::chart, LONG);
        tests.addAlone("knockturn_duel_won_pays_double",
                "Knockturn Alley: the warlock yields instead of dying, pays double and stands on his place again",
                KnockturnTests::duelWon, LONG);
        tests.addAlone("knockturn_duel_lost_kills_nobody",
                "Knockturn Alley: the warlock's spells win the stake and leave the customer alive",
                KnockturnTests::duelLost, LONG);
        tests.addAlone("knockturn_duel_left_is_forfeited",
                "Knockturn Alley: walking away or an Unforgivable Curse forfeits the stake; a stopped server returns it",
                KnockturnTests::duelForfeited, LONG);
    }

    // ---- the scene

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
    }

    private static void scene(GameTestHelper helper) {
        WizardDuelTests.lease(helper, Module.MINISTRY, Module.SETTLEMENTS, Module.WANDS_AND_SPELLS);
        LATER.clear();
        PLAYERS.clear();
        MinecraftServer server = helper.getLevel().getServer();
        MarketBook.get(server).reset("");
        IllicitDealing.setTestOutcome(false);
        WizardTestSupport.atEnd(helper, () -> {
            LATER.clear();
            PLAYERS.clear();
            IllicitDealing.setTestOutcome(null);
        });
        helper.onEachTick(() -> {
            for (ServerPlayer player : List.copyOf(PLAYERS)) {
                if (!player.isRemoved()) {
                    player.doTick();
                }
            }
            List<Later> due = LATER.stream().filter(later -> later.tick() <= helper.getTick()).toList();
            LATER.removeAll(due);
            due.forEach(later -> later.what().run());
        });
    }

    private static void after(GameTestHelper helper, int ticks, Runnable what) {
        LATER.add(new Later(helper.getTick() + ticks, what));
    }

    /** A floor in the sky, {@code size} blocks square, with its corner at the scenario's own. */
    private static BlockPos floor(GameTestHelper helper, int size) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(0, WizardDuelTests.Y, 0));
        BlockPos far = corner.offset(size - 1, 0, size - 1);
        WizardTestSupport.forceChunksAt(level, corner.offset(-16, 0, -16), far.offset(16, 0, 16));
        BlockPos.betweenClosed(corner, far).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        WizardTestSupport.atEnd(helper, () -> {
            BlockPos.betweenClosed(corner, far).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
            level.getEntities((Entity) null, new AABB(Vec3.atLowerCornerOf(corner), Vec3.atLowerCornerOf(far)).inflate(24.0),
                    entity -> !(entity instanceof ServerPlayer)).forEach(Entity::discard);
        });
        return corner.above();
    }

    private static ServerPlayer customer(GameTestHelper helper, BlockPos feet, String name) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, UUID.randomUUID(), GameType.SURVIVAL);
        WizardTestSupport.atEnd(helper, () -> WizardTestSupport.retire(helper, player));
        player.teleportTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        player.getData(ModAttachments.VAULT_DATA.get()).depositGalleons(60);
        PLAYERS.add(player);
        return player;
    }

    private static SettlementNpcEntity trader(GameTestHelper helper, String role, BlockPos feet) {
        SettlementNpcEntity npc = SettlementNpcEntity.visitor(helper.getLevel(), WizardsAndBeastsMod.MODID + ":" + role,
                feet, 0.0f, null);
        if (npc == null || !helper.getLevel().addFreshEntity(npc)) {
            throw helper.assertionException("nobody came for " + role);
        }
        return npc;
    }

    private static long knuts(ServerPlayer player) {
        return player.getData(ModAttachments.VAULT_DATA.get()).getTotalInKnuts();
    }

    private static List<MarketLine> lines(ServerPlayer player) {
        LocationDefinition alley = Objects.requireNonNull(Locations.open(KnockturnAlley.LOCATION));
        return MarketTrade.lines(player, KnockturnAlley.LOCATION, alley);
    }

    private static LocationProgression.Result use(ServerPlayer player, String service) {
        return LocationProgression.useService(player, KnockturnAlley.LOCATION, id(service));
    }

    // ---- who is there

    /** A lane of the scenario's own, laid so that the alley's places lie on its floor. */
    private static KnockturnPeople lane(GameTestHelper helper, BlockPos floor) {
        KnockturnPeople lane = new KnockturnPeople(helper.getLevel(), floor.offset(-47, -7, -41));
        WizardTestSupport.atEnd(helper, lane::close);
        return lane;
    }

    private static Set<String> roles(KnockturnShifts.Shift shift) {
        Set<String> roles = new HashSet<>(shift.passers());
        shift.traders().stream().filter(Objects::nonNull).forEach(roles::add);
        return roles;
    }

    /** The roles of everybody really in the world around the lane, one entry to a person. */
    private static List<String> present(GameTestHelper helper, BlockPos floor) {
        return helper.getLevel().getEntitiesOfClass(SettlementNpcEntity.class, new AABB(floor).expandTowards(28, 4, 28)
                .inflate(8.0), Entity::isAlive).stream().map(npc -> npc.roleId().replace("wizards_and_beasts:", "")).toList();
    }

    private static void expect(GameTestHelper helper, BlockPos floor, KnockturnShifts.Shift shift) {
        List<String> present = present(helper, floor);
        check(helper, present.size() == roles(shift).size() && roles(shift).equals(new HashSet<>(present)),
                () -> "expected " + roles(shift) + ", found " + present);
    }

    private static void shiftChanges(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 28);
        KnockturnPeople lane = lane(helper, floor);
        after(helper, 5, () -> {
            // Forty shifts: with eleven traders some of them stay from one to the next, on another place.
            for (long index = 0; index < 40; index++) {
                KnockturnShifts.Shift shift = KnockturnShifts.draw(SEED, index);
                lane.settle(shift);
                lane.settle(shift);
                expect(helper, floor, shift);
            }
            check(helper, lane.people().stream().noneMatch(Entity::shouldBeSaved), () -> "somebody would be saved");
            // A chunk that unloads takes them with it; loaded again it brings nobody, and they are put back once.
            KnockturnShifts.Shift last = KnockturnShifts.draw(SEED, 39);
            lane.people().subList(0, 3).forEach(npc -> npc.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK));
            lane.settle(last);
            expect(helper, floor, last);
            after(helper, 200, () -> {
                expect(helper, floor, last);
                for (SettlementNpcEntity npc : lane.people()) {
                    int place = last.traders().indexOf(npc.roleId().replace("wizards_and_beasts:", ""));
                    Vec3 feet = place < 0 ? npc.position() : Vec3.atBottomCenterOf(floor.offset(-47, -7, -41)
                            .offset(KnockturnPeople.PLACES.get(place).feet()));
                    check(helper, npc.position().closerThan(feet, 1.0), () -> npc.roleId() + " left their place");
                    check(helper, npc.getY() > floor.getY() - 0.5, () -> npc.roleId() + " walked off the lane");
                }
                lane.clear();
                check(helper, present(helper, floor).isEmpty(), () -> "the lane was cleared and somebody stayed");
                helper.succeed();
            });
        });
    }

    private static void notInFrontOfAPlayer(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 28);
        KnockturnPeople lane = lane(helper, floor);
        KnockturnShifts.Shift one = KnockturnShifts.draw(SEED, 4);
        KnockturnShifts.Shift next = KnockturnShifts.draw(SEED, 5);
        after(helper, 5, () -> {
            lane.settle(one);
            ServerPlayer watcher = customer(helper, floor.offset(2, 0, 13), "Watcher");
            Set<Integer> before = new HashSet<>(lane.people().stream().map(Entity::getId).toList());
            lane.settle(next);
            check(helper, before.equals(new HashSet<>(lane.people().stream().map(Entity::getId).toList())),
                    () -> "the lane changed in front of a player");
            expect(helper, floor, one);
            WizardTestSupport.retire(helper, watcher);
            PLAYERS.clear();
            lane.settle(next);
            expect(helper, floor, next);
            helper.succeed();
        });
    }

    // ---- what they deal in

    private static void ownTrade(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 7);
        after(helper, 5, () -> {
            ServerPlayer player = customer(helper, floor.offset(3, 0, 1), "Shopper");
            SettlementNpcEntity hag = trader(helper, KnockturnShifts.HAG, floor.offset(1, 0, 3));
            SettlementNpcEntity poisoner = trader(helper, KnockturnShifts.POISONER, floor.offset(5, 0, 3));
            check(helper, LocationProgression.openAtHost(player, hag), () -> "the hag opened no board");
            check(helper, lines(player).stream().anyMatch(line -> line.good().equals("leech"))
                    && lines(player).stream().noneMatch(line -> line.good().equals("boomslang_skin")),
                    () -> "the hag's tray: " + lines(player));
            check(helper, MarketTrade.buy(player, KnockturnAlley.LOCATION, "boomslang_skin", 1)
                    == MarketTrade.Result.NOT_THERE, () -> "the hag sold the poisoner's goods");
            check(helper, MarketTrade.buy(player, KnockturnAlley.LOCATION, "leech", 2) == MarketTrade.Result.DONE,
                    () -> "the hag would not sell a leech");
            check(helper, use(player, "fortune") != LocationProgression.Result.DONE, () -> "the hag told a fortune");
            LocationProgression.openAtHost(player, poisoner);
            check(helper, MarketTrade.buy(player, KnockturnAlley.LOCATION, "boomslang_skin", 1) == MarketTrade.Result.DONE,
                    () -> "the poisoner asked for papers");
            helper.succeed();
        });
    }

    private static void stranger(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 7);
        after(helper, 5, () -> {
            ServerPlayer player = customer(helper, floor.offset(3, 0, 1), "Collector");
            LocationProgression.openAtHost(player, trader(helper, KnockturnShifts.STRANGER, floor.offset(3, 0, 3)));
            List<MarketLine> wares = lines(player);
            check(helper, wares.size() == 1, () -> "the stranger shows " + wares);
            String ware = wares.getFirst().good();
            check(helper, MarketTrade.buy(player, KnockturnAlley.LOCATION, ware, 1) == MarketTrade.Result.DONE,
                    () -> "could not buy " + ware);
            long left = knuts(player);
            check(helper, MarketTrade.buy(player, KnockturnAlley.LOCATION, ware, 1) != MarketTrade.Result.DONE
                    && knuts(player) == left, () -> "a second " + ware + " in one shift");
            ServerPlayer other = customer(helper, floor.offset(2, 0, 1), "Latecomer");
            LocationProgression.openAtHost(other, helper.getLevel().getEntitiesOfClass(SettlementNpcEntity.class,
                    new AABB(floor).inflate(9.0)).getFirst());
            check(helper, MarketTrade.buy(other, KnockturnAlley.LOCATION, ware, 1) != MarketTrade.Result.DONE,
                    () -> "somebody else got a second one");
            KnockturnData.get(helper.getLevel().getServer()).sell(KnockturnShifts.STRANGER, Long.MIN_VALUE + 1);
            helper.succeed();
        });
    }

    private static void secondHandWand(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 7);
        after(helper, 5, () -> {
            ServerPlayer player = customer(helper, floor.offset(3, 0, 1), "Wandless");
            LocationProgression.openAtHost(player, trader(helper, KnockturnShifts.WAND_FENCE, floor.offset(3, 0, 3)));
            long before = knuts(player);
            check(helper, use(player, "second_hand_wand") == LocationProgression.Result.DONE, () -> "no wand was sold");
            check(helper, before - knuts(player) >= 1233, () -> "it cost " + (before - knuts(player)));
            ItemStack wand = player.getInventory().getNonEquipmentItems().stream().filter(WandHelper::isWand).findFirst()
                    .orElse(ItemStack.EMPTY);
            check(helper, !wand.isEmpty() && wand.get(WandComponents.WAND_MASTER.get()) != null
                    && wand.get(WandComponents.WAND_MASTER.get()).filter(master -> !master.equals(player.getUUID())).isPresent(),
                    () -> "the wand " + wand + " has no other master");
            long left = knuts(player);
            check(helper, use(player, "second_hand_wand") != LocationProgression.Result.DONE && knuts(player) == left,
                    () -> "a second wand in one shift");
            KnockturnData.get(helper.getLevel().getServer()).sell(KnockturnShifts.WAND_FENCE, Long.MIN_VALUE + 1);
            helper.succeed();
        });
    }

    private static void fortune(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 7);
        after(helper, 5, () -> {
            ServerPlayer player = customer(helper, floor.offset(3, 0, 1), "Curious");
            LocationProgression.openAtHost(player, trader(helper, KnockturnShifts.SEER, floor.offset(3, 0, 3)));
            long before = knuts(player);
            check(helper, use(player, "fortune") == LocationProgression.Result.DONE, () -> "no fortune was told");
            long paid = before - knuts(player);
            check(helper, paid == 87, () -> "it cost " + paid);
            check(helper, use(player, "fortune") != LocationProgression.Result.DONE && before - knuts(player) == paid,
                    () -> "a second fortune in one day");
            helper.succeed();
        });
    }

    private static void inkWard(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 9);
        after(helper, 5, () -> {
            ServerPlayer player = customer(helper, floor.offset(4, 0, 1), "Inked");
            LocationProgression.openAtHost(player, trader(helper, KnockturnShifts.TATTOOIST, floor.offset(2, 0, 2)));
            check(helper, use(player, "ink_ward") == LocationProgression.Result.DONE, () -> "no rune was set");
            long left = knuts(player);
            check(helper, use(player, "ink_ward") != LocationProgression.Result.DONE && knuts(player) == left,
                    () -> "a second rune beside the first");
            AurorEntity caster = ModEntities.AUROR.get().create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
            check(helper, caster != null, () -> "nobody to cast");
            Spell curse = Objects.requireNonNull(Spells.byId("avada_kedavra"));
            check(helper, !InkWard.fizzles(player, caster, curse), () -> "ink stopped the Killing Curse");
            caster.setNoAi(true);
            caster.snapTo(floor.getX() + 4.5, floor.getY(), floor.getZ() + 5.5, 180.0f, 0.0f);
            helper.getLevel().addFreshEntity(caster);
            Spell spell = Objects.requireNonNull(Spells.byId("wizards_and_beasts:flipendo"));
            float health = player.getHealth();
            WizardCasting.cast(helper.getLevel(), caster, player, spell, 1.0f);
            after(helper, 30, () -> {
                check(helper, player.getHealth() == health
                        && player.getData(ModAttachments.KNOCKTURN.get()).wardDay() >= 0, () -> "the first spell was not taken: "
                        + player.getHealth() + " of " + health);
                WizardCasting.cast(helper.getLevel(), caster, player, spell, 1.0f);
                after(helper, 30, () -> {
                    check(helper, player.getHealth() < health, () -> "the second spell of the day was taken as well");
                    helper.succeed();
                });
            });
        });
    }

    private static void chart(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 7);
        after(helper, 5, () -> {
            ServerPlayer player = customer(helper, floor.offset(3, 0, 1), "Hunter");
            LocationProgression.openAtHost(player, trader(helper, KnockturnShifts.FENCE, floor.offset(3, 0, 3)));
            long before = knuts(player);
            // The test world has no structures, so there is no camp to find.
            use(player, "camp_chart");
            after(helper, 100, () -> {
                check(helper, knuts(player) == before, () -> "paid " + (before - knuts(player)) + " for no chart");
                player.setData(ModAttachments.KNOCKTURN.get(), player.getData(ModAttachments.KNOCKTURN.get()).chartOwed(GALLEON));
                NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
                check(helper, knuts(player) == before + GALLEON, () -> "a search the server broke off was not paid back");
                NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
                check(helper, knuts(player) == before + GALLEON, () -> "paid back twice");
                helper.succeed();
            });
        });
    }

    // ---- the duel

    private static ServerPlayer challenger(GameTestHelper helper, BlockPos floor, String name) {
        ServerPlayer player = customer(helper, floor.offset(8, 0, 4), name);
        WizardTestSupport.giveBondedWand(player);
        challenge(helper, floor, player);
        return player;
    }

    private static void challenge(GameTestHelper helper, BlockPos floor, ServerPlayer player) {
        LocationProgression.openAtHost(player, trader(helper, KnockturnShifts.WARLOCK, floor.offset(8, 0, 8)));
        long before = knuts(player);
        check(helper, use(player, "wager_duel") == LocationProgression.Result.DONE && WagerDuels.duelling(player),
                () -> "the warlock would not duel");
        check(helper, before - knuts(player) == GALLEON, () -> "the stake was " + (before - knuts(player)));
        check(helper, helper.getLevel().getEntitiesOfClass(SettlementNpcEntity.class, new AABB(floor).inflate(24.0)).isEmpty(),
                () -> "the warlock stands there twice");
    }

    /** The duel is over: he is a trader again, once, and nobody duels. */
    private static void over(GameTestHelper helper, BlockPos floor, ServerPlayer player) {
        check(helper, !WagerDuels.duelling(player) && player.isAlive(), () -> "the duel goes on, or somebody died");
        List<SettlementNpcEntity> back = helper.getLevel().getEntitiesOfClass(SettlementNpcEntity.class,
                new AABB(floor).inflate(24.0), Entity::isAlive);
        check(helper, back.size() == 1 && back.getFirst().blockPosition().closerThan(floor.offset(8, 0, 8), 2.0)
                && helper.getLevel().getEntitiesOfClass(WagerWarlockEntity.class, new AABB(floor).inflate(24.0),
                Entity::isAlive).isEmpty(), () -> "after the duel stand " + back);
        check(helper, player.getData(ModAttachments.KNOCKTURN.get()).stake() == 0L, () -> "the stake is still owed");
    }

    private static void duelWon(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 17);
        after(helper, 5, () -> {
            ServerPlayer player = challenger(helper, floor, "Champion");
            long staked = knuts(player);
            WagerWarlockEntity warlock = Objects.requireNonNull(WagerDuels.opponent(player));
            check(helper, !warlock.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 5.0f),
                    () -> "the warlock was hurt by somebody else");
            check(helper, !warlock.shouldBeSaved(), () -> "a duelling warlock would be saved");
            after(helper, 80, () -> {
                warlock.setNoAi(true);
                warlock.invulnerableTime = 0;
                warlock.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 500.0f);
                after(helper, 3, () -> {
                    over(helper, floor, player);
                    check(helper, knuts(player) == staked + 2 * GALLEON,
                            () -> "won " + (knuts(player) - staked) + " Knuts");
                    LocationProgression.openAtHost(player, helper.getLevel().getEntitiesOfClass(SettlementNpcEntity.class,
                            new AABB(floor).inflate(24.0)).getFirst());
                    check(helper, use(player, "wager_duel") != LocationProgression.Result.DONE,
                            () -> "a second duel on one day");
                    helper.succeed();
                });
            });
        });
    }

    private static void duelLost(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 17);
        after(helper, 5, () -> {
            ServerPlayer player = challenger(helper, floor, "Challenger");
            player.getFoodData().setFoodLevel(10); // hungry: what he does is not healed again while the customer stands there
            long staked = knuts(player);
            float[] lowest = {player.getHealth()};
            Runnable[] watch = new Runnable[1];
            watch[0] = () -> {
                lowest[0] = Math.min(lowest[0], player.getHealth());
                if (WagerDuels.duelling(player)) {
                    // He does the work himself; standing still is all the customer does, and never off the floor.
                    player.teleportTo(floor.getX() + 8.5, floor.getY(), floor.getZ() + 4.5);
                    after(helper, 1, watch[0]);
                    return;
                }
                over(helper, floor, player);
                check(helper, player.getHealth() <= WagerDuels.BEATEN && lowest[0] >= 1.0f,
                        () -> "beaten at " + lowest[0]);
                check(helper, knuts(player) == staked, () -> "a lost duel moved " + (knuts(player) - staked));
                helper.succeed();
            };
            after(helper, 1, watch[0]);
        });
    }

    private static void duelForfeited(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 17);
        after(helper, 5, () -> {
            ServerPlayer runner = challenger(helper, floor, "Runner");
            long staked = knuts(runner);
            Objects.requireNonNull(WagerDuels.opponent(runner)).setNoAi(true);
            runner.setNoGravity(true);
            runner.teleportTo(floor.getX() + 8.5, floor.getY(), floor.getZ() + 40.5);
            after(helper, 50, () -> {
                over(helper, floor, runner);
                check(helper, knuts(runner) == staked, () -> "running away moved money");
                clearTraders(helper, floor);

                ServerPlayer killer = challenger(helper, floor, "Killer");
                WagerWarlockEntity victim = Objects.requireNonNull(WagerDuels.opponent(killer));
                victim.setNoAi(true);
                long before = knuts(killer);
                MinistryTrace.onUnforgivableUse(killer, "wizards_and_beasts:crucio", null, victim);
                after(helper, 3, () -> {
                    over(helper, floor, killer);
                    check(helper, knuts(killer) <= before, () -> "an Unforgivable Curse won money");
                    clearTraders(helper, floor);

                    ServerPlayer owed = customer(helper, floor.offset(8, 0, 4), "Owed");
                    long held = knuts(owed);
                    owed.setData(ModAttachments.KNOCKTURN.get(),
                            owed.getData(ModAttachments.KNOCKTURN.get()).duelling(1, GALLEON));
                    NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(owed));
                    check(helper, knuts(owed) == held + GALLEON
                            && owed.getData(ModAttachments.KNOCKTURN.get()).stake() == 0L, () -> "the stake was not paid back");
                    helper.succeed();
                });
            });
        });
    }

    private static void clearTraders(GameTestHelper helper, BlockPos floor) {
        helper.getLevel().getEntitiesOfClass(SettlementNpcEntity.class, new AABB(floor).inflate(24.0)).forEach(Entity::discard);
    }
}
