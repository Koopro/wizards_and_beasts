package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.bestiary.BestiaryDataHelper;
import at.koopro.wizardsandbeasts.bestiary.DiscoveryTier;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.location.LocationDefinition;
import at.koopro.wizardsandbeasts.location.LocationProgression;
import at.koopro.wizardsandbeasts.location.Locations;
import at.koopro.wizardsandbeasts.market.MarketBook;
import at.koopro.wizardsandbeasts.market.MarketLine;
import at.koopro.wizardsandbeasts.market.MarketTrade;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.registry.MiscItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.road.Road;
import at.koopro.wizardsandbeasts.settlement.road.Road.Cell;
import at.koopro.wizardsandbeasts.settlement.road.TravellerData;
import at.koopro.wizardsandbeasts.settlement.road.TravellerPack;
import at.koopro.wizardsandbeasts.settlement.road.TravellerRecord;
import at.koopro.wizardsandbeasts.settlement.road.TravellerTalk;
import at.koopro.wizardsandbeasts.settlement.road.Travellers;
import at.koopro.wizardsandbeasts.settlement.street.Shifts;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.learning.SpellSource;
import at.koopro.wizardsandbeasts.spell.learning.tracing.SpellTraceService;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

/** The people met on the way: how they come and go, what is said of them, and what each of them does. */
@NullMarked
final class TravellerTests {

    private static final int LONG = 900;
    /** Half the side of a {@link #country}. */
    private static final int FIELD = 17;
    /** From the middle of a square to the middle of its field: well inside where somebody may come. */
    private static final int AWAY = 60;
    private static final int LOOKS = 4000;

    private record Later(long tick, Runnable what) {}

    private static final List<Later> LATER = new ArrayList<>();
    private static final List<ServerPlayer> PLAYERS = new ArrayList<>();
    /** What has to be true before the scenario goes on, the light over a new field above all. Its clock stands meanwhile. */
    private static final List<BooleanSupplier> WAITS = new ArrayList<>();
    private static long stood;

    private TravellerTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("traveller_comes_and_goes_unseen",
                "road: somebody comes into the open country out of sight, stays while watched, is gone after the shift, "
                        + "and is never saved",
                TravellerTests::comesAndGoes, LONG);
        tests.addAlone("traveller_needs_open_ground",
                "road: nobody comes out on a wall, in water, among a village's fields or on a slope",
                TravellerTests::openGround, LONG);
        tests.addAlone("traveller_no_more_than_three",
                "road: with somebody due in four squares, three are in the world",
                TravellerTests::threeAtMost, LONG);
        tests.addAlone("traveller_struck_is_gone_for_the_shift",
                "road: struck by a player, a traveller Disapparates and is back no sooner than the next shift; a zombie "
                        + "leaves them alone",
                TravellerTests::struck, LONG);
        tests.addAlone("traveller_keeper_tells_the_truth",
                "road: the innkeeper names who is on the road near by, and nobody once they are gone",
                TravellerTests::keeperIsRight, LONG);
        tests.addAlone("traveller_healer_heals",
                "road: the Healer takes two Sickles, nothing from somebody half dead, and turns away the well",
                TravellerTests::healer, LONG);
        tests.addAlone("traveller_notes_are_copied_once",
                "road: the Magizoologist pays once for a deep page and nothing for a sighting",
                TravellerTests::notes, LONG);
        tests.addAlone("traveller_chart_money_comes_back",
                "road: where there is no tomb to be found, the curse-breaker keeps no money",
                TravellerTests::chart, LONG);
        tests.addAlone("traveller_pedlar_sells_out",
                "road: the pedlar has six wares, and no more of one than he carries",
                TravellerTests::pedlar, LONG);
        tests.addAlone("traveller_hermit_notes_need_the_trace",
                "road: the hermit takes what he needs and gives a page once in seven days, and the page teaches nobody untraced",
                TravellerTests::hermit, LONG);
    }

    // ---- the scene

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
    }

    private static void scene(GameTestHelper helper) {
        WizardDuelTests.lease(helper, Module.SETTLEMENTS, Module.GRINGOTTS, Module.BESTIARY, Module.CREATURES,
                Module.WANDS_AND_SPELLS);
        clean(helper);
        WizardTestSupport.atEnd(helper, () -> clean(helper));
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

    private static void clean(GameTestHelper helper) {
        LATER.clear();
        PLAYERS.clear();
        WAITS.clear();
        stood = 0;
        Travellers.clear();
        MarketBook.get(helper.getLevel().getServer()).reset("");
        // Another shift, and the last one is forgotten.
        TravellerData.get(helper.getLevel().getServer()).sell(new Cell(0, 0), "nothing", 0, Long.MIN_VALUE + 1);
    }

    private static void after(GameTestHelper helper, int ticks, Runnable what) {
        LATER.add(new Later(helper.getTick() - stood + ticks, what));
    }

    /**
     * The square the scenario is in: four thousand blocks from where every other scenario builds. A square is cut from
     * the world's own grid, not from the scenario's, so the field in a near one can lie anywhere on their ground, and
     * what one of them left there, a chest or a roof high above, makes it somebody's land.
     */
    private static Cell own(GameTestHelper helper) {
        Cell here = Cell.of(helper.absolutePos(BlockPos.ZERO));
        return new Cell(here.x() + 8, here.z() + 8);
    }

    /** The middle of {@code cell} at the height the scenarios about duels are fought at. */
    private static BlockPos middle(GameTestHelper helper, Cell cell) {
        return cell.middle().atY(helper.absolutePos(new BlockPos(0, WizardDuelTests.Y, 0)).getY());
    }

    /** A field in the sky, {@link #AWAY} blocks east of the middle of {@code cell}; returns where to stand on it. */
    private static BlockPos country(GameTestHelper helper, Cell cell) {
        BlockPos middle = middle(helper, cell).east(AWAY);
        square(helper, middle, FIELD, Blocks.GRASS_BLOCK);
        ServerLevel level = helper.getLevel();
        WAITS.add(() -> level.canSeeSky(middle.above()) && level.canSeeSky(middle.offset(-FIELD, 1, -FIELD))
                && level.canSeeSky(middle.offset(FIELD, 1, FIELD)));
        return middle.above();
    }

    /** The bit of ground in the middle of {@code cell} a player stands on. */
    private static BlockPos lookout(GameTestHelper helper, Cell cell) {
        BlockPos middle = middle(helper, cell);
        square(helper, middle, 2, Blocks.STONE);
        return middle.above();
    }

    private static void square(GameTestHelper helper, BlockPos middle, int half, Block ground) {
        ServerLevel level = helper.getLevel();
        BlockPos from = middle.offset(-half, 0, -half);
        BlockPos to = middle.offset(half, 0, half);
        WizardTestSupport.forceChunksAt(level, from.offset(-16, 0, -16), to.offset(16, 0, 16));
        BlockPos.betweenClosed(from, to).forEach(pos -> level.setBlock(pos, ground.defaultBlockState(), 2 | 16));
        WizardTestSupport.atEnd(helper, () -> {
            BlockPos.betweenClosed(from, to.above(4)).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16));
            level.getEntities((Entity) null, new AABB(Vec3.atLowerCornerOf(from), Vec3.atLowerCornerOf(to)).inflate(24.0),
                    entity -> !(entity instanceof ServerPlayer)).forEach(Entity::discard);
        });
    }

    private static ServerPlayer walker(GameTestHelper helper, BlockPos feet, String name) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, UUID.randomUUID(), GameType.SURVIVAL);
        WizardTestSupport.atEnd(helper, () -> WizardTestSupport.retire(helper, player));
        stand(player, feet);
        player.getData(ModAttachments.VAULT_DATA.get()).depositGalleons(60);
        PLAYERS.add(player);
        return player;
    }

    private static void stand(ServerPlayer player, BlockPos feet) {
        player.teleportTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
    }

    /** {@code role} on a small floor of their own with a customer before them; the customer is at their counter. */
    private static ServerPlayer customer(GameTestHelper helper, String role) {
        BlockPos feet = lookout(helper, own(helper));
        ServerPlayer player = walker(helper, feet.south(2), "Wayfarer");
        LocationProgression.openAtHost(player, somebody(helper, role, feet));
        return player;
    }

    private static SettlementNpcEntity somebody(GameTestHelper helper, String role, BlockPos feet) {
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

    private static boolean use(ServerPlayer player, String service) {
        return LocationProgression.useService(player, Travellers.LOCATION, id(service)) == LocationProgression.Result.DONE;
    }

    private static TravellerRecord record(ServerPlayer player) {
        return player.getData(ModAttachments.TRAVELLER.get());
    }

    // ---- how they come and go

    /** The first shift from {@code from} on in which somebody is due in every one of {@code cells}. */
    private static long shiftWith(GameTestHelper helper, long from, Cell... cells) {
        for (long shift = from; shift < from + 5000; shift++) {
            long now = shift;
            if (java.util.Arrays.stream(cells).allMatch(cell -> Travellers.due(helper.getLevel(), cell, now) != null)) {
                return shift;
            }
        }
        throw helper.assertionException("nobody is ever due in " + List.of(cells));
    }

    private static SettlementNpcEntity meet(GameTestHelper helper, long shift) {
        for (int i = 0; i < LOOKS && Travellers.people().isEmpty(); i++) {
            Travellers.look(helper.getLevel(), shift, true);
        }
        check(helper, Travellers.people().size() == 1, () -> "on the road: " + Travellers.people());
        return Travellers.people().getFirst();
    }

    private static void comesAndGoes(GameTestHelper helper) {
        scene(helper);
        Cell cell = own(helper);
        BlockPos field = country(helper, cell);
        BlockPos lookout = lookout(helper, cell);
        ServerPlayer player = walker(helper, lookout, "Wayfarer");
        after(helper, 10, () -> {
            ServerLevel level = helper.getLevel();
            long shift = shiftWith(helper, 100, cell);
            check(helper, !at.koopro.wizardsandbeasts.travel.knightbus.KnightBus.runs(), () -> "the bus runs, and they are to come without it");
            SettlementNpcEntity npc = meet(helper, shift);
            double far = Math.sqrt(npc.blockPosition().distSqr(player.blockPosition()));
            check(helper, far >= 40.0 && far <= 81.0, () -> "came " + far + " blocks from the player");
            check(helper, npc.roleId().equals("wizards_and_beasts:" + Travellers.due(level, cell, shift)), () -> "due was "
                    + Travellers.due(level, cell, shift) + ", came " + npc.roleId());
            check(helper, npc.getY() == field.getY() && level.canSeeSky(npc.blockPosition()), () -> "came out at " + npc.position());
            check(helper, !npc.shouldBeSaved(), () -> "would be saved");
            for (int i = 0; i < 50; i++) {
                Travellers.look(level, shift, true);
            }
            check(helper, Travellers.people().equals(List.of(npc)), () -> "one square, and in it " + Travellers.people());
            after(helper, 200, () -> {
                check(helper, npc.isAlive() && Math.abs(npc.getY() - field.getY()) < 0.1, () -> "strolled off to " + npc.position());
                stand(player, npc.blockPosition().west(5));
                Travellers.look(level, shift + 1, true);
                check(helper, npc.isAlive(), () -> "went before a player's eyes");
                stand(player, lookout);
                Travellers.look(level, shift + 1, true);
                check(helper, npc.isRemoved(), () -> "stayed after the shift with nobody near");
                Travellers.clear();
                SettlementNpcEntity other = meet(helper, shift);
                Travellers.look(level, shift, false);
                check(helper, other.isRemoved() && Travellers.people().isEmpty(), () -> "stayed with the module off");
                helper.succeed();
            });
        });
    }

    private static void openGround(GameTestHelper helper) {
        scene(helper);
        BlockPos field = country(helper, own(helper));
        after(helper, 10, () -> {
            ServerLevel level = helper.getLevel();
            check(helper, Travellers.open(level, field), () -> "a meadow will not do: village " + level.isVillage(field) + ", structure "
                    + level.structureManager().hasAnyStructureAt(field) + ", block entities "
                    + level.getChunk(field).getBlockEntitiesPos() + ", surface " + level.getHeightmapPos(
                            net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, field) + " over " + field);
            level.setBlockAndUpdate(field.offset(4, 0, 4), Blocks.OAK_PLANKS.defaultBlockState());
            check(helper, !Travellers.open(level, field), () -> "beside a wall");
            level.setBlockAndUpdate(field.offset(4, 0, 4), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(field.offset(8, -1, 0), Blocks.WATER.defaultBlockState());
            check(helper, !Travellers.open(level, field), () -> "on a bank");
            level.setBlockAndUpdate(field.offset(8, -1, 0), Blocks.FARMLAND.defaultBlockState());
            check(helper, !Travellers.open(level, field), () -> "beside somebody's field");
            level.setBlockAndUpdate(field.offset(8, -1, 0), Blocks.GRASS_BLOCK.defaultBlockState());
            for (int y = 0; y < 4; y++) {
                level.setBlockAndUpdate(field.offset(-4, y, 0), Blocks.DIRT.defaultBlockState());
            }
            check(helper, !Travellers.open(level, field), () -> "at the foot of a cliff");
            for (int y = 0; y < 4; y++) {
                level.setBlockAndUpdate(field.offset(-4, y, 0), Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(field.offset(8, y, 8), Blocks.OAK_LOG.defaultBlockState());
            }
            check(helper, Travellers.open(level, field), () -> "a tree at the edge is no house");
            helper.succeed();
        });
    }

    private static void threeAtMost(GameTestHelper helper) {
        scene(helper);
        Cell own = own(helper);
        Cell[] cells = {own, new Cell(own.x() + 1, own.z()), new Cell(own.x(), own.z() + 1), new Cell(own.x() + 1, own.z() + 1)};
        for (Cell cell : cells) {
            country(helper, cell);
            walker(helper, lookout(helper, cell), "Wayfarer" + (cell.x() - own.x()) + (cell.z() - own.z()));
        }
        after(helper, 20, () -> {
            long shift = shiftWith(helper, 100, cells);
            for (int i = 0; i < LOOKS; i++) {
                Travellers.look(helper.getLevel(), shift, true);
            }
            check(helper, Travellers.people().size() == Travellers.MOST, () -> "in the world: " + Travellers.people());
            check(helper, Travellers.people().stream().map(npc -> Cell.of(npc.blockPosition())).distinct().count() == 3,
                    () -> "two in one square: " + Travellers.people());
            helper.succeed();
        });
    }

    private static void struck(GameTestHelper helper) {
        scene(helper);
        Cell cell = own(helper);
        country(helper, cell);
        BlockPos lookout = lookout(helper, cell);
        ServerPlayer player = walker(helper, lookout, "Ruffian");
        after(helper, 10, () -> {
            ServerLevel level = helper.getLevel();
            long shift = shiftWith(helper, 100, cell);
            SettlementNpcEntity npc = meet(helper, shift);
            var zombie = Objects.requireNonNull(EntityType.ZOMBIE.create(level, net.minecraft.world.entity.EntitySpawnReason.TRIGGERED));
            check(helper, !npc.canBeSeenAsEnemy() && !zombie.canAttack(npc), () -> "a zombie would go for them");
            check(helper, !npc.hurtServer(level, level.damageSources().lava(), 4.0f) && npc.isAlive(), () -> "lava hurt them");
            stand(player, npc.blockPosition().west(2));
            npc.hurtServer(level, level.damageSources().playerAttack(player), 1.0f);
            check(helper, npc.isRemoved(), () -> "stood there and took it");
            check(helper, Travellers.due(level, cell, shift) == null, () -> "is still said to be on the road");
            stand(player, lookout);
            for (int i = 0; i < LOOKS / 4; i++) {
                Travellers.look(level, shift, true);
            }
            check(helper, Travellers.people().isEmpty(), () -> "back in the same shift: " + Travellers.people());
            meet(helper, shiftWith(helper, shift + 1, cell));
            helper.succeed();
        });
    }

    private static void keeperIsRight(GameTestHelper helper) {
        scene(helper);
        ServerLevel level = helper.getLevel();
        Cell own = own(helper);
        BlockPos feet = lookout(helper, own);
        ServerPlayer player = walker(helper, feet.south(2), "Curious");
        after(helper, 5, () -> {
            SettlementNpcEntity keeper = somebody(helper, "keeper", feet);
            long now = Shifts.now(level.getServer());
            List<String> due = new ArrayList<>();
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    String role = Travellers.due(level, new Cell(own.x() + x, own.z() + z), now);
                    if (role != null) {
                        due.add(role);
                    }
                }
            }
            String said = Objects.requireNonNull(TravellerTalk.answer(keeper, player, "road")).toString();
            check(helper, due.isEmpty() == said.contains("road.nobody"), () -> "due " + due + ", he says " + said);
            long named = Road.EVERYBODY.stream().filter(role -> said.contains("road.who." + role)).peek(role ->
                    check(helper, due.contains(role), () -> "due " + due + ", he says " + said)).count();
            check(helper, due.isEmpty() || named >= 1, () -> "due " + due + ", he says " + said);
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    TravellerData.get(level.getServer()).leave(new Cell(own.x() + x, own.z() + z), now);
                }
            }
            String later = Objects.requireNonNull(TravellerTalk.answer(keeper, player, "road")).toString();
            check(helper, later.contains("road.nobody"), () -> "everybody has gone, he says " + later);
            check(helper, TravellerTalk.answer(keeper, player, "bank") == null, () -> "he has a new tale of the bank");
            helper.succeed();
        });
    }

    // ---- what they do

    private static void healer(GameTestHelper helper) {
        scene(helper);
        ServerPlayer player = customer(helper, Road.HEALER);
        after(helper, 5, () -> {
            check(helper, !use(player, "field_healing"), () -> "healed somebody who is well");
            player.setHealth(9.0f);
            player.addEffect(new MobEffectInstance(MobEffects.WITHER, 400));
            player.addEffect(new MobEffectInstance(ModEffects.SPLINCHED, 400));
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 400));
            long before = knuts(player);
            check(helper, use(player, "field_healing"), () -> "refused a patient");
            check(helper, before - knuts(player) == 58, () -> "took " + (before - knuts(player)));
            check(helper, player.getHealth() == player.getMaxHealth() && !player.hasEffect(MobEffects.WITHER)
                    && !player.hasEffect(ModEffects.SPLINCHED), () -> "left " + player.getHealth() + " " + player.getActiveEffects());
            check(helper, player.hasEffect(MobEffects.SPEED), () -> "took a good charm off as well");
            player.setHealth(5.0f);
            long left = knuts(player);
            check(helper, use(player, "field_healing") && knuts(player) == left, () -> "took money from somebody half dead");
            check(helper, MarketTrade.buy(player, Travellers.LOCATION, "dittany", 1) == MarketTrade.Result.DONE,
                    () -> "has no dittany");
            check(helper, MarketTrade.buy(player, Travellers.LOCATION, "quill", 1) != MarketTrade.Result.DONE,
                    () -> "sells the pedlar's goods");
            check(helper, !use(player, "hermit_notes") && !use(player, "site_chart"), () -> "does the others' work");
            helper.succeed();
        });
    }

    private static void notes(GameTestHelper helper) {
        scene(helper);
        ServerPlayer player = customer(helper, Road.MAGIZOOLOGIST);
        after(helper, 5, () -> {
            BestiaryDataHelper.forceSetTier(player, id("niffler"), DiscoveryTier.OBSERVED);
            check(helper, !use(player, "field_notes"), () -> "paid for a sighting");
            BestiaryDataHelper.forceSetTier(player, id("niffler"), DiscoveryTier.STUDIED);
            long before = knuts(player);
            check(helper, use(player, "field_notes"), () -> "did not want a studied page");
            long paid = knuts(player) - before;
            check(helper, paid > 0 && paid <= 145, () -> "paid " + paid);
            check(helper, record(player).copied().contains(id("niffler")), () -> "forgot which: " + record(player));
            check(helper, !use(player, "field_notes"), () -> "paid twice");
            BestiaryDataHelper.forceSetTier(player, id("niffler"), DiscoveryTier.KNOWN);
            check(helper, !use(player, "field_notes") && knuts(player) == before + paid, () -> "paid again for a deeper page");
            helper.succeed();
        });
    }

    private static void chart(GameTestHelper helper) {
        scene(helper);
        ServerPlayer player = customer(helper, Road.CURSE_BREAKER);
        after(helper, 5, () -> {
            long before = knuts(player);
            boolean sold = use(player, "site_chart");
            int charts = player.getInventory().countItem(Items.FILLED_MAP);
            // The test world is flat and has no tombs; should it ever have one, a chart to it is a galleon.
            check(helper, sold ? charts == 1 && before - knuts(player) == 493 : charts == 0 && knuts(player) == before,
                    () -> "sold " + sold + ", charts " + charts + ", paid " + (before - knuts(player)));
            TravellerData.get(helper.getLevel().getServer()).sell(Cell.of(player.blockPosition()), "chart", 1,
                    Shifts.now(helper.getLevel().getServer()));
            long left = knuts(player);
            check(helper, !use(player, "site_chart") && knuts(player) == left, () -> "a second chart in one shift");
            helper.succeed();
        });
    }

    private static void pedlar(GameTestHelper helper) {
        scene(helper);
        ServerPlayer player = customer(helper, Road.PEDLAR);
        after(helper, 5, () -> {
            LocationDefinition road = Objects.requireNonNull(Locations.open(Travellers.LOCATION));
            List<String> wares = MarketTrade.lines(player, Travellers.LOCATION, road).stream()
                    .filter(line -> road.market().orElseThrow().sells().stream().anyMatch(good -> good.id().equals(line.good())))
                    .map(MarketLine::good).distinct().toList();
            check(helper, wares.size() >= TravellerPack.WARES, () -> "his pack holds " + wares);
            var host = helper.getLevel().getEntitiesOfClass(SettlementNpcEntity.class, player.getBoundingBox().inflate(6.0)).getFirst();
            TravellerPack pack = Objects.requireNonNull(TravellerPack.at(host));
            check(helper, pack.wares().size() == TravellerPack.WARES, () -> "his pack holds " + pack.wares());
            String ware = pack.wares().getFirst();
            int stock = pack.left(ware);
            for (int i = 0; i < stock; i++) {
                check(helper, MarketTrade.buy(player, Travellers.LOCATION, ware, 1) == MarketTrade.Result.DONE, () -> "no " + ware);
            }
            long left = knuts(player);
            check(helper, MarketTrade.buy(player, Travellers.LOCATION, ware, 1) != MarketTrade.Result.DONE && knuts(player) == left,
                    () -> "sold more " + ware + " than he carries");
            String other = road.market().orElseThrow().sells().stream().filter(good ->
                    good.desks().contains("wizards_and_beasts:traveller_pedlar") && !pack.wares().contains(good.id())).findFirst().orElseThrow().id();
            check(helper, MarketTrade.buy(player, Travellers.LOCATION, other, 1) != MarketTrade.Result.DONE, () -> "sold " + other
                    + " out of a pack with " + pack.wares());
            helper.succeed();
        });
    }

    private static void hermit(GameTestHelper helper) {
        scene(helper);
        ServerPlayer player = customer(helper, Road.HERMIT);
        after(helper, 5, () -> {
            WizardTestSupport.makeWandkind(player);
            WizardTestSupport.giveBondedWand(player);
            long before = knuts(player);
            check(helper, !use(player, "hermit_notes"), () -> "gave his notes for nothing");
            // One of these is what he needs.
            List<ItemStack> gifts = List.of(new ItemStack(Items.BREAD, 6), new ItemStack(Items.RED_CANDLE, 4),
                    new ItemStack(Items.WHITE_WOOL, 4), new ItemStack(Items.SPRUCE_LOG, 16));
            gifts.forEach(gift -> player.getInventory().add(gift.copy()));
            check(helper, use(player, "hermit_notes"), () -> "wanted none of it");
            long taken = gifts.stream().filter(gift -> player.getInventory().countItem(gift.getItem()) == 0).count();
            check(helper, taken == 1 && knuts(player) == before, () -> taken + " gifts taken, " + (before - knuts(player)) + " Knuts");
            int slot = player.getInventory().findSlotMatchingItem(page(player));
            ItemStack page = player.getInventory().getItem(slot);
            Spell spell = Objects.requireNonNull(SpellSource.spellOf(page));
            check(helper, spell.isImplemented() && !WizardTestSupport.spellData(player).knowsSpell(spell.getId()),
                    () -> "a page on " + spell.getId());
            player.getInventory().setItem(slot, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.MAIN_HAND, page);
            check(helper, SpellTraceService.openFromBook(player, InteractionHand.MAIN_HAND) != null, () -> spell.getId()
                    + " cannot be traced from his page");
            check(helper, !WizardTestSupport.spellData(player).knowsSpell(spell.getId()), () -> spell.getId() + " learned untraced");
            SpellTraceService.cancel(player);
            gifts.forEach(gift -> player.getInventory().add(gift.copy()));
            check(helper, !use(player, "hermit_notes"), () -> "a second page in one week");
            long day = helper.getLevel().getServer().overworld().getGameTime() / 24000L;
            check(helper, record(player).hermitWait(day) == TravellerRecord.HERMIT_DAYS, () -> "remembers " + record(player));
            player.setData(ModAttachments.TRAVELLER.get(), record(player).taught(day - TravellerRecord.HERMIT_DAYS));
            check(helper, use(player, "hermit_notes"), () -> "nothing after a week");
            helper.succeed();
        });
    }

    private static ItemStack page(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(MiscItemRegistry.TORN_SPELL_PAGE.get())) {
                return player.getInventory().getItem(slot);
            }
        }
        throw new IllegalStateException("he gave no page");
    }
}
