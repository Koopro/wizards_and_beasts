package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.settlement.street.NifflerHunt;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.location.LocationDefinition;
import at.koopro.wizardsandbeasts.location.LocationProgression;
import at.koopro.wizardsandbeasts.location.Locations;
import at.koopro.wizardsandbeasts.market.MarketBook;
import at.koopro.wizardsandbeasts.market.MarketDefinition;
import at.koopro.wizardsandbeasts.market.MarketLine;
import at.koopro.wizardsandbeasts.market.MarketTrade;
import at.koopro.wizardsandbeasts.ministry.MinistryRecords;
import at.koopro.wizardsandbeasts.ministry.trace.CastSurvey;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.registry.CanonItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.street.ShiftSales;
import at.koopro.wizardsandbeasts.settlement.street.Shifts;
import at.koopro.wizardsandbeasts.settlement.street.Street;
import at.koopro.wizardsandbeasts.settlement.street.StreetPeople;
import at.koopro.wizardsandbeasts.settlement.street.StreetPlan;
import at.koopro.wizardsandbeasts.settlement.street.StreetRecord;
import at.koopro.wizardsandbeasts.settlement.street.StreetShifts;
import at.koopro.wizardsandbeasts.settlement.street.StreetTalk;
import at.koopro.wizardsandbeasts.settlement.street.Streets;
import at.koopro.wizardsandbeasts.standing.StandingAxis;
import at.koopro.wizardsandbeasts.standing.StandingService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** The people in the streets of Diagon Alley and Hogsmeade: who is there, and what each of them does. */
@NullMarked
final class StreetTests {

    private static final int LONG = 900;
    private static final long SEED = 77L;

    private record Later(long tick, Runnable what) {}

    /** What the running scenario has still to do, and the players it ticks. Alone scenarios run one after another. */
    private static final List<Later> LATER = new ArrayList<>();
    private static final List<ServerPlayer> PLAYERS = new ArrayList<>();

    private StreetTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("street_a_niffler_is_loose",
                "street: a Niffler from Gringotts robs a passer-by, is caught over gold thrown down for it, gives the gold back, "
                        + "and the goblin pays for it",
                StreetTests::nifflerLoose, 2400);
        tests.addAlone("street_fills_and_empties",
                "streets: a shift comes, the next one replaces it, rain keeps half of them in, and nobody is there twice",
                StreetTests::fillsAndEmpties, LONG);
        tests.addAlone("street_nobody_changes_in_front_of_a_player",
                "streets: nobody comes or goes while a player is near enough to see it, not even somebody struck down",
                StreetTests::notInFrontOfAPlayer, LONG);
        tests.addAlone("street_turned_hogsmeade",
                "streets: in a Hogsmeade that lies turned, people are on the street and in the open",
                StreetTests::turnedHogsmeade, LONG);
        tests.addAlone("street_children_are_small",
                "streets: a first-year is as small as the file says, and the reporter holds her quill",
                StreetTests::sizeAndHands, LONG);
        tests.addAlone("street_amulet_is_handed_in_once_a_day",
                "streets: the amulet does nothing, and the Ministry takes one a day for less than it cost",
                StreetTests::amulet, LONG);
        tests.addAlone("street_interview_once_a_day",
                "streets: one interview a day, printed with the next shift, and no more fame than a day allows",
                StreetTests::interview, LONG);
        tests.addAlone("street_errand_once_a_shift",
                "streets: the first-year takes one thing a shift, and pays less than it costs",
                StreetTests::errand, LONG);
        tests.addAlone("street_grandmother_knits_one_piece",
                "streets: the grandmother has one piece a shift",
                StreetTests::grandmother, LONG);
        tests.addAlone("street_busker_plays_one_tune",
                "streets: the busker takes a coin for a tune, and none while playing",
                StreetTests::busker, LONG);
        tests.addAlone("street_muggle_father_is_no_witness",
                "streets: magic before the parents of a Muggle-born is no breach",
                StreetTests::muggleFather, LONG);
        tests.addAlone("street_gossip_is_true",
                "streets: the shopping witch is cross about a price that really is higher",
                StreetTests::gossip, LONG);
    }

    // ---- the scene

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
    }

    private static void scene(GameTestHelper helper) {
        WizardDuelTests.lease(helper, Module.MINISTRY, Module.SETTLEMENTS, Module.GRINGOTTS);
        LATER.clear();
        PLAYERS.clear();
        MarketBook.get(helper.getLevel().getServer()).reset("");
        WizardTestSupport.atEnd(helper, () -> {
            LATER.clear();
            PLAYERS.clear();
            MarketBook.get(helper.getLevel().getServer()).reset("");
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

    /** A floor in the sky with its corner at the scenario's own; returns the corner somebody can stand on. */
    private static BlockPos floor(GameTestHelper helper, int wide, int deep) {
        ServerLevel level = helper.getLevel();
        BlockPos corner = helper.absolutePos(new BlockPos(0, WizardDuelTests.Y, 0));
        BlockPos far = corner.offset(wide - 1, 0, deep - 1);
        WizardTestSupport.forceChunksAt(level, corner.offset(-16, 0, -16), far.offset(16, 0, 16));
        BlockPos.betweenClosed(corner, far).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        WizardTestSupport.atEnd(helper, () -> {
            BlockPos.betweenClosed(corner, far).forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
            sweep(level, new AABB(Vec3.atLowerCornerOf(corner), Vec3.atLowerCornerOf(far)));
        });
        return corner.above();
    }

    private static void sweep(ServerLevel level, AABB box) {
        level.getEntities((Entity) null, box.inflate(24.0), entity -> !(entity instanceof ServerPlayer)).forEach(Entity::discard);
    }

    private static ServerPlayer passer(GameTestHelper helper, BlockPos feet, String name) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, UUID.randomUUID(), GameType.SURVIVAL);
        WizardTestSupport.atEnd(helper, () -> WizardTestSupport.retire(helper, player));
        player.teleportTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
        player.getData(ModAttachments.VAULT_DATA.get()).depositGalleons(60);
        PLAYERS.add(player);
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

    private static boolean use(ServerPlayer player, Identifier location, String service) {
        return LocationProgression.useService(player, location, id(service)) == LocationProgression.Result.DONE;
    }

    private static StreetRecord record(ServerPlayer player) {
        return player.getData(ModAttachments.STREET.get());
    }

    // ---- who is there

    /** Hogsmeade's street, unturned, laid so that its walk and its places lie on a {@link #street} floor. */
    private static StreetPlan plan(BlockPos floor) {
        return new StreetPlan(Street.HOGSMEADE, floor.offset(0, -2, -12), Rotation.NONE, SEED);
    }

    private static BlockPos street(GameTestHelper helper) {
        return floor(helper, 54, 12);
    }

    private static StreetPeople people(GameTestHelper helper) {
        StreetPeople people = new StreetPeople(helper.getLevel(), null, Street.HOGSMEADE.crowd(false));
        WizardTestSupport.atEnd(helper, people::close);
        return people;
    }

    private static List<String> present(GameTestHelper helper, BlockPos floor) {
        return helper.getLevel().getEntitiesOfClass(SettlementNpcEntity.class, new AABB(floor).expandTowards(54, 4, 12)
                .inflate(8.0), Entity::isAlive).stream().map(npc -> npc.roleId().replace("wizards_and_beasts:", "")).sorted()
                .toList();
    }

    private static List<String> come(GameTestHelper helper, StreetPeople people, StreetPlan plan, long index, boolean rain) {
        List<StreetShifts.Visitor> visitors = plan.visitors(SEED, index);
        people.settle(plan.wanted(helper.getLevel(), visitors, index, rain));
        return visitors.stream().limit(StreetShifts.outside(visitors.size(), rain)).map(StreetShifts.Visitor::role).sorted().toList();
    }

    private static void fillsAndEmpties(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = street(helper);
        StreetPeople people = people(helper);
        after(helper, 5, () -> {
            for (long index = 0; index < 40; index++) {
                StreetPlan plan = plan(floor);
                come(helper, people, plan, index, false);
                List<String> dry = come(helper, people, plan, index, false);
                check(helper, dry.equals(present(helper, floor)) && dry.size() == Street.HOGSMEADE.crowd(Shifts.night(index)),
                        () -> "expected " + dry + ", found " + present(helper, floor));
                List<String> wet = come(helper, people, plan, index, true);
                check(helper, wet.equals(present(helper, floor)) && wet.size() == (dry.size() + 1) / 2,
                        () -> "in the rain expected " + wet + ", found " + present(helper, floor));
            }
            check(helper, people.people().stream().noneMatch(Entity::shouldBeSaved), () -> "somebody would be saved");
            // A chunk that unloads takes them with it; loaded again it brings nobody, and they are put back once.
            List<String> last = come(helper, people, plan(floor), 38, false);
            people.people().subList(0, 2).forEach(npc -> npc.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK));
            come(helper, people, plan(floor), 38, false);
            check(helper, last.equals(present(helper, floor)), () -> "reloaded: " + last + ", found " + present(helper, floor));
            after(helper, 200, () -> {
                check(helper, last.equals(present(helper, floor)), () -> "later: " + last + ", found " + present(helper, floor));
                people.people().forEach(npc -> check(helper, npc.getY() > floor.getY() - 0.5, () -> npc.roleId() + " walked off"));
                people.clear();
                check(helper, present(helper, floor).isEmpty(), () -> "the street was cleared and somebody stayed");
                helper.succeed();
            });
        });
    }

    private static void notInFrontOfAPlayer(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = street(helper);
        StreetPeople people = people(helper);
        after(helper, 5, () -> {
            // Two people at one end, so that one player sees all there is to see.
            List<StreetPeople.Wanted> one = List.of(
                    new StreetPeople.Wanted("street_father", floor.offset(3, 0, 3), 0.0f, null),
                    new StreetPeople.Wanted("street_busker", floor.offset(7, 0, 3), 0.0f, null));
            List<StreetPeople.Wanted> next = List.of(
                    new StreetPeople.Wanted("street_student", floor.offset(3, 0, 3), 0.0f, null),
                    new StreetPeople.Wanted("street_old_wizard", floor.offset(7, 0, 3), 0.0f, null));
            people.settle(List.copyOf(one));
            ServerPlayer watcher = passer(helper, floor.offset(5, 0, 6), "Watcher");
            people.settle(List.copyOf(next));
            check(helper, present(helper, floor).equals(List.of("street_busker", "street_father")),
                    () -> "the street changed in front of a player: " + present(helper, floor));
            people.people().getFirst().discard();
            people.settle(List.copyOf(one));
            people.settle(List.copyOf(one));
            check(helper, present(helper, floor).equals(List.of("street_busker")),
                    () -> "somebody gone was back before a player's eyes: " + present(helper, floor));
            WizardTestSupport.retire(helper, watcher);
            PLAYERS.clear();
            people.settle(List.copyOf(next));
            check(helper, present(helper, floor).equals(List.of("street_old_wizard", "street_student")),
                    () -> "nobody watched, and the street stayed as it was: " + present(helper, floor));
            helper.succeed();
        });
    }

    private static void nifflerLoose(GameTestHelper helper) {
        scene(helper);
        ServerLevel level = helper.getLevel();
        BlockPos corner = floor(helper, 28, 9);
        SettlementNpcEntity purse = somebody(helper, "street_shopping_witch", corner.offset(20, 0, 4));
        ServerPlayer player = passer(helper, corner.offset(14, 0, 4), "Catcher");
        WizardTestSupport.atEnd(helper, NifflerHunt::stop);
        NifflerHunt hunt = NifflerHunt.begin(level, corner.offset(2, 0, 4),
                List.of(BoundingBox.fromCorners(corner.offset(2, 0, 2), corner.offset(25, 0, 6))));
        check(helper, level.getEntitiesOfClass(at.koopro.wizardsandbeasts.entity.niffler.BabyNifflerEntity.class,
                hunt.niffler().getBoundingBox().inflate(6.0)).isEmpty(), () -> "it brought a litter, which the street would keep");
        ItemEntity[] gold = new ItemEntity[1];
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(hunt.niffler().isHoarding() && hunt.niffler().distanceToSqr(purse) < 9.0,
                        "nobody was robbed; the Niffler is at " + hunt.niffler().position()))
                .thenExecute(() -> {
                    Vec3 at = Vec3.atBottomCenterOf(corner.offset(8, 0, 4)); // out of the player's own reach
                    gold[0] = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.GOLD_INGOT));
                    gold[0].setDeltaMovement(Vec3.ZERO);
                    level.addFreshEntity(gold[0]);
                })
                .thenWaitUntil(() -> helper.assertTrue(gold[0].isRemoved() && hunt.niffler().isHoarding(), "the gold did not draw it"))
                .thenExecute(() -> {
                    hunt.niffler().interact(player, InteractionHand.MAIN_HAND);
                    check(helper, hunt.niffler().isRemoved(), () -> "it got away from over its loot");
                    check(helper, level.getEntitiesOfClass(ItemEntity.class, new AABB(hunt.niffler().blockPosition()).inflate(4.0)).stream()
                            .anyMatch(item -> item.getItem().is(Items.GOLD_INGOT)) || player.getInventory().contains(new ItemStack(Items.GOLD_INGOT)),
                            () -> "the gold it took is gone with it; taken by " + gold[0].getRemovalReason() + " at " + gold[0].position()
                                    + ", Niffler at " + hunt.niffler().position() + ", player at " + player.position()
                                    + ", near: " + level.getEntities((Entity) null, new AABB(gold[0].blockPosition()).inflate(12.0)));
                })
                .thenWaitUntil(() -> helper.assertTrue(player.getInventory().countItem(
                        at.koopro.wizardsandbeasts.registry.CurrencyItemRegistry.GALLEON.get()) == 5, "the goblin has not paid"))
                .thenExecute(() -> {
                    NifflerHunt.stop();
                    check(helper, hunt.goblin().isRemoved(), () -> "the goblin stayed behind");
                })
                .thenSucceed();
    }

    private static void turnedHogsmeade(GameTestHelper helper) {
        scene(helper);
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(0, WizardDuelTests.Y - 60, 0));
        StructureTemplate template = level.getStructureManager().getOrCreate(id("hogsmeade/high_street/a"));
        StructurePlaceSettings settings = new StructurePlaceSettings().setRotation(Rotation.CLOCKWISE_90);
        BoundingBox box = template.getBoundingBox(settings, origin);
        WizardTestSupport.forceChunksAt(level, new BlockPos(box.minX(), box.minY(), box.minZ()).offset(-16, 0, -16),
                new BlockPos(box.maxX(), box.maxY(), box.maxZ()).offset(16, 0, 16));
        WizardTestSupport.atEnd(helper, () -> {
            BlockPos.betweenClosedStream(box).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16));
            sweep(level, AABB.of(box));
        });
        after(helper, 5, () -> {
            template.placeInWorld(level, origin, origin, settings, level.getRandom(), 2);
            StreetPlan plan = new StreetPlan(Street.HOGSMEADE, origin, Rotation.CLOCKWISE_90, SEED);
            StreetPeople people = people(helper);
            for (long index = 0; index < 60; index += 2) {
                List<StreetShifts.Visitor> visitors = plan.visitors(SEED, index);
                people.clear();
                people.settle(plan.wanted(level, visitors, index, false));
                check(helper, people.people().size() == visitors.size(), () -> "wanted " + visitors + ", came "
                        + people.people().stream().map(SettlementNpcEntity::roleId).toList());
                for (SettlementNpcEntity npc : people.people()) {
                    BlockPos feet = npc.blockPosition();
                    check(helper, box.isInside(feet), () -> npc.roleId() + " is outside the village at " + feet);
                    check(helper, level.noCollision(npc), () -> npc.roleId() + " stands in a wall at " + feet);
                    check(helper, !level.getBlockState(feet.below()).isAir(), () -> npc.roleId() + " stands on air at " + feet);
                    check(helper, underTheSky(level, feet, npc.facing(), box.maxY()), () -> npc.roleId() + " is indoors at " + feet);
                }
            }
            helper.succeed();
        });
    }

    /** Upper storeys lean out over the street, so somebody may have one overhead; three free steps ahead there is sky. */
    private static boolean underTheSky(ServerLevel level, BlockPos feet, float yaw, int top) {
        BlockPos at = feet;
        for (int step = 0; step <= 3; step++) {
            BlockPos here = at;
            if (step > 0 && !(level.getBlockState(here).getCollisionShape(level, here).isEmpty()
                    && level.getBlockState(here.above()).getCollisionShape(level, here.above()).isEmpty())) {
                return false;
            }
            if (java.util.stream.IntStream.rangeClosed(2, top - here.getY()).allMatch(up -> level.getBlockState(here.above(up)).isAir())) {
                return true;
            }
            at = at.relative(net.minecraft.core.Direction.fromYRot(yaw));
        }
        return false;
    }

    private static void sizeAndHands(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 7, 7);
        after(helper, 5, () -> {
            SettlementNpcEntity child = somebody(helper, "street_first_year", floor.offset(1, 0, 1));
            SettlementNpcEntity reporter = somebody(helper, "street_reporter", floor.offset(4, 0, 1));
            check(helper, Math.abs(child.getAttributeValue(Attributes.SCALE) - 0.72) < 0.001, () -> "scale "
                    + child.getAttributeValue(Attributes.SCALE));
            after(helper, 5, () -> {
                check(helper, child.getEyeHeight() < 0.75 * reporter.getEyeHeight() && child.getBbHeight() < 0.75 * reporter.getBbHeight(),
                        () -> "the child's eyes are at " + child.getEyeHeight() + ", hers at " + reporter.getEyeHeight());
                check(helper, reporter.getMainHandItem().is(CanonItemRegistry.QUICK_QUOTES_QUILL.get()),
                        () -> "she holds " + reporter.getMainHandItem());
                reporter.setRoleId("wizards_and_beasts:street_father");
                check(helper, reporter.getMainHandItem().isEmpty(), () -> "somebody else kept her quill");
                helper.succeed();
            });
        });
    }

    // ---- what they do

    private static void amulet(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 7, 7);
        after(helper, 5, () -> {
            ServerPlayer player = passer(helper, floor.offset(3, 0, 1), "Believer");
            SettlementNpcEntity seller = somebody(helper, "street_amulet_seller", floor.offset(2, 0, 3));
            check(helper, StreetTalk.news(seller, player, 1L) == null, () -> "he is careful with nobody near");
            LocationProgression.openAtHost(player, seller);
            long before = knuts(player);
            check(helper, MarketTrade.buy(player, Streets.LOCATION, "street_amulet", 2) == MarketTrade.Result.DONE,
                    () -> "he sold no amulet");
            long paid = (before - knuts(player)) / 2;
            check(helper, paid >= 130, () -> "an amulet cost " + paid);
            check(helper, player.getActiveEffects().isEmpty(), () -> "the amulet does " + player.getActiveEffects());
            LocationProgression.openAtHost(player, somebody(helper, "ministry_trading_standards", floor.offset(4, 0, 3)));
            int conduct = MinistryRecords.get(player).conduct();
            before = knuts(player);
            check(helper, use(player, id("ministry"), "counterfeit_amulet"), () -> "the officer did not want it");
            long got = knuts(player) - before;
            check(helper, got > 0 && got < paid, () -> "bought for " + paid + ", handed in for " + got);
            check(helper, MinistryRecords.get(player).conduct() == conduct + 1, () -> "conduct "
                    + MinistryRecords.get(player).conduct() + " after " + conduct);
            check(helper, !use(player, id("ministry"), "counterfeit_amulet")
                    && player.getInventory().countItem(CanonItemRegistry.STREET_AMULET.get()) == 1,
                    () -> "a second one in one day");
            var auror = Objects.requireNonNull(ModEntities.AUROR.get().create(helper.getLevel(),
                    net.minecraft.world.entity.EntitySpawnReason.TRIGGERED));
            auror.setNoAi(true);
            auror.snapTo(floor.getX() + 5.5, floor.getY(), floor.getZ() + 5.5, 0.0f, 0.0f);
            helper.getLevel().addFreshEntity(auror);
            check(helper, StreetTalk.news(seller, player, 1L) != null, () -> "he cries his wares before an Auror");
            helper.succeed();
        });
    }

    private static void interview(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 7, 7);
        after(helper, 5, () -> {
            ServerPlayer player = passer(helper, floor.offset(3, 0, 1), "Famous");
            SettlementNpcEntity reporter = somebody(helper, "street_reporter", floor.offset(3, 0, 3));
            LocationProgression.openAtHost(player, reporter);
            float before = StandingService.valueOf(player, StandingAxis.PUBLIC);
            check(helper, use(player, Streets.LOCATION, "interview_modest"), () -> "she asked nothing");
            check(helper, !use(player, Streets.LOCATION, "interview_boast"), () -> "a second interview in one day");
            check(helper, StreetTalk.news(reporter, player, 1L) == null, () -> "she quotes what is not printed yet");
            after(helper, 45, () -> {
                check(helper, StandingService.valueOf(player, StandingAxis.PUBLIC) == before, () -> "printed in the same shift");
                overnight(player, false);
                after(helper, 45, () -> {
                    float modest = StandingService.valueOf(player, StandingAxis.PUBLIC) - before;
                    check(helper, modest > 0.0f && modest <= 1.0f, () -> "modesty gave " + modest);
                    check(helper, StreetTalk.news(reporter, player, 1L) != null, () -> "she has nothing to show for it");
                    overnight(player, true);
                    after(helper, 45, () -> {
                        float boast = StandingService.valueOf(player, StandingAxis.PUBLIC) - before - modest;
                        check(helper, boast != 0.0f && Math.abs(boast) <= 2.0f, () -> "boasting gave " + boast);
                        check(helper, record(player).fame() <= StreetRecord.FAME_A_DAY, () -> "fame " + record(player).fame());
                        helper.succeed();
                    });
                });
            });
        });
    }

    /** An interview given in the shift before this one. */
    private static void overnight(ServerPlayer player, boolean boast) {
        player.setData(ModAttachments.STREET.get(), record(player).interviewed(record(player).interviewDay(),
                new StreetRecord.Article(1, boast, Shifts.now(player.level().getServer()) - 1, StreetRecord.Outcome.UNPRINTED)));
    }

    private static void errand(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 7, 7);
        after(helper, 5, () -> {
            ServerPlayer player = passer(helper, floor.offset(3, 0, 1), "Helpful");
            LocationProgression.openAtHost(player, somebody(helper, "street_first_year", floor.offset(3, 0, 3)));
            long before = knuts(player);
            check(helper, !use(player, Streets.LOCATION, "first_year_errand"), () -> "the child took nothing for something");
            for (String item : List.of("parchment", "ink_bottle", "quill")) {
                player.getInventory().add(new ItemStack(BuiltInRegistries.ITEM.getValue(id(item)), 2));
            }
            float fame = StandingService.valueOf(player, StandingAxis.PUBLIC);
            check(helper, use(player, Streets.LOCATION, "first_year_errand"), () -> "the child did not want any of it");
            check(helper, knuts(player) - before > 0 && knuts(player) - before <= 58, () -> "paid " + (knuts(player) - before));
            check(helper, StandingService.valueOf(player, StandingAxis.PUBLIC) > fame, () -> "nobody noticed");
            long left = knuts(player);
            check(helper, !use(player, Streets.LOCATION, "first_year_errand") && knuts(player) == left,
                    () -> "a second errand in one shift");
            helper.succeed();
        });
    }

    private static void grandmother(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 7, 7);
        after(helper, 5, () -> {
            ServerPlayer player = passer(helper, floor.offset(3, 0, 1), "Freezing");
            LocationProgression.openAtHost(player, somebody(helper, "street_grandmother", floor.offset(3, 0, 3)));
            LocationDefinition street = Objects.requireNonNull(Locations.open(Streets.LOCATION));
            List<MarketLine> basket = MarketTrade.lines(player, Streets.LOCATION, street);
            check(helper, basket.size() == 1, () -> "her basket holds " + basket);
            String piece = basket.getFirst().good();
            check(helper, MarketTrade.buy(player, Streets.LOCATION, piece, 1) == MarketTrade.Result.DONE,
                    () -> "could not buy " + piece);
            long left = knuts(player);
            check(helper, MarketTrade.buy(player, Streets.LOCATION, piece, 1) != MarketTrade.Result.DONE && knuts(player) == left,
                    () -> "a second " + piece + " in one shift");
            check(helper, MarketTrade.buy(player, Streets.LOCATION, "street_amulet", 1) != MarketTrade.Result.DONE,
                    () -> "she sells amulets");
            ShiftSales.get(helper.getLevel().getServer()).sell("street_grandmother", Long.MIN_VALUE + 1);
            helper.succeed();
        });
    }

    private static void busker(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 7, 7);
        after(helper, 5, () -> {
            ServerPlayer player = passer(helper, floor.offset(3, 0, 1), "Listener");
            LocationProgression.openAtHost(player, somebody(helper, "street_busker", floor.offset(3, 0, 3)));
            long before = knuts(player);
            check(helper, use(player, Streets.LOCATION, "busker_tune"), () -> "no tune for a coin");
            long paid = before - knuts(player);
            check(helper, paid > 0 && paid <= 29, () -> "a tune cost " + paid);
            check(helper, !use(player, Streets.LOCATION, "busker_tune") && before - knuts(player) == paid,
                    () -> "two tunes at once");
            after(helper, 150, () -> check(helper, !use(player, Streets.LOCATION, "busker_tune"), () -> "over after 7.5 seconds"));
            after(helper, 250, () -> {
                check(helper, use(player, Streets.LOCATION, "busker_tune"), () -> "still playing after 12.5 seconds");
                helper.succeed();
            });
        });
    }

    private static void muggleFather(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 9, 9);
        after(helper, 5, () -> {
            ServerPlayer player = passer(helper, floor.offset(4, 0, 1), "Showoff");
            SettlementNpcEntity father = somebody(helper, "street_muggle", floor.offset(4, 0, 5));
            father.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, player.getEyePosition());
            check(helper, !CastSurvey.isMuggle(father), () -> "the father of a Muggle-born counts as a Muggle witness");
            var law = at.koopro.wizardsandbeasts.ministry.trace.SpellLaw.defaultFor(null);
            int seen = CastSurvey.survey(player, law, player.level().getGameTime()).muggleWitnesses();
            check(helper, seen == 0, () -> seen + " Muggles saw it");
            var villager = Objects.requireNonNull(EntityType.VILLAGER.create(helper.getLevel(),
                    net.minecraft.world.entity.EntitySpawnReason.TRIGGERED));
            villager.setNoAi(true);
            villager.snapTo(floor.getX() + 3.5, floor.getY(), floor.getZ() + 4.5, 180.0f, 0.0f);
            villager.setYHeadRot(180.0f);
            helper.getLevel().addFreshEntity(villager);
            int now = CastSurvey.survey(player, law, player.level().getGameTime()).muggleWitnesses();
            check(helper, now == 1, () -> "beside him a real Muggle: " + now);
            helper.succeed();
        });
    }

    private static void gossip(GameTestHelper helper) {
        scene(helper);
        BlockPos floor = floor(helper, 7, 7);
        after(helper, 5, () -> {
            ServerPlayer player = passer(helper, floor.offset(3, 0, 1), "Curious");
            SettlementNpcEntity witch = somebody(helper, "street_shopping_witch", floor.offset(3, 0, 3));
            // The game test world is an Overworld, so she talks about Hogsmeade's shops.
            Identifier shop = id("honeydukes");
            MarketDefinition market = Objects.requireNonNull(Locations.open(shop)).market().orElseThrow();
            var good = market.sells().getFirst();
            MarketBook.get(player.level().getServer()).set(MarketBook.key(shop.toString(), MarketDefinition.Side.SELLS, good.id()),
                    good.depth(), player.level().getGameTime());
            Set<String> said = new HashSet<>();
            for (long seed = 0; seed < 60; seed++) {
                Optional.ofNullable(StreetTalk.news(witch, player, seed)).ifPresent(line -> said.add(line.toString()));
            }
            check(helper, said.stream().anyMatch(line -> line.contains("gossip.dear")), () -> "she says " + said);
            helper.succeed();
        });
    }
}
