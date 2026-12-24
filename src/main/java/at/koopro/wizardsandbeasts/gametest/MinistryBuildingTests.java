package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.location.LocationPresence;
import at.koopro.wizardsandbeasts.location.LocationProgression;
import at.koopro.wizardsandbeasts.location.LocationView;
import at.koopro.wizardsandbeasts.ministry.building.Courtroom;
import at.koopro.wizardsandbeasts.ministry.building.MinistryBuilding;
import at.koopro.wizardsandbeasts.ministry.building.MinistryLifts;
import at.koopro.wizardsandbeasts.ministry.building.TelephoneBoxBlock;
import at.koopro.wizardsandbeasts.ministry.building.blueprint.MinistryBlueprint;
import at.koopro.wizardsandbeasts.ministry.trace.CaseRules;
import at.koopro.wizardsandbeasts.ministry.trace.CaseStage;
import at.koopro.wizardsandbeasts.ministry.trace.Exposure;
import at.koopro.wizardsandbeasts.ministry.trace.Incident;
import at.koopro.wizardsandbeasts.ministry.trace.LegalClass;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryCaseData;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace;
import at.koopro.wizardsandbeasts.ministry.trace.OpenCase;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.module.ModuleState;
import at.koopro.wizardsandbeasts.network.ministry.MinistryScreenS2CPayload;
import at.koopro.wizardsandbeasts.registry.FurnitureBlocks;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.ministry.building.veil.DeathVeilBlock;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/**
 * The Ministry under London on a live server: it stands and is staffed, a telephone box leads in and out of it, the
 * lifts run, a summons is answered in its courtroom and nowhere else, and each desk does its own business only.
 *
 * <p>Alone, every one of them: there is one Ministry to a world, and its lifts and chunks are shared.
 */
public final class MinistryBuildingTests {

    private static final int Y = 140;
    private static final Identifier MINISTRY = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "ministry");

    private MinistryBuildingTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("ministry_building_stands_and_is_staffed",
                "ministry building: drawn blocks stand in the pocket, and everybody is at their post",
                MinistryBuildingTests::standsAndIsStaffed, 400);
        tests.addAlone("ministry_building_telephone_box",
                "ministry building: 62442 leads down, a wrong number or a dead line does not, and the box leads back up",
                MinistryBuildingTests::telephoneBox, 200);
        tests.addAlone("ministry_building_lifts",
                "ministry building: the lift carries whoever stands in the cage from level eight to level two",
                MinistryBuildingTests::lifts, 400);
        tests.addAlone("ministry_building_summons_is_answered_in_court",
                "ministry building: a running summons is answered in Courtroom Ten and nowhere else",
                MinistryBuildingTests::summonsIsAnsweredInCourt, 200);
        tests.addAlone("ministry_building_every_desk_its_own_business",
                "ministry building: the broom office sells the broom licence and no other desk's papers",
                MinistryBuildingTests::everyDeskItsOwnBusiness, 400);
        tests.addAlone("ministry_building_the_veil_takes",
                "ministry building: whoever goes through the veil is dead whatever they hold, what they carried stays before "
                        + "it, creatures and things are gone, and a creative player walks through",
                MinistryBuildingTests::veilTakes, 200);
    }

    private static void standsAndIsStaffed(GameTestHelper helper) {
        ServerLevel pocket = pocket(helper);
        MinistryBlueprint drawing = MinistryBuilding.blueprint();
        BlockPos dock = MinistryBuilding.pos(drawing.spot("dock"));
        check(helper, pocket.getBlockState(dock.north()).is(FurnitureBlocks.CHAINED_CHAIR.get()),
                () -> "no chained chair before the dock: " + pocket.getBlockState(dock.north()));
        check(helper, pocket.getBlockState(MinistryBuilding.pos(drawing.spot("box"))).is(FurnitureBlocks.TELEPHONE_BOX.get()),
                () -> "no telephone box in the Atrium");
        for (MinistryBlueprint.Cage cage : drawing.cages()) {
            BlockPos panel = MinistryBuilding.pos(cage.at()).offset(0, 1, -1);
            check(helper, pocket.getBlockState(panel).is(FurnitureBlocks.LIFT_PANEL.get()), () -> "no panel in " + cage);
        }
        helper.succeedWhen(() -> {
            List<SettlementNpcEntity> people = staff(pocket);
            TreeMap<String, Long> there = people.stream().collect(Collectors.groupingBy(SettlementNpcEntity::roleId,
                    TreeMap::new, Collectors.counting()));
            TreeMap<String, Long> wanted = drawing.posts().stream().collect(Collectors.groupingBy(
                    post -> WizardsAndBeastsMod.MODID + ":" + post.role(), TreeMap::new, Collectors.counting()));
            check(helper, there.equals(wanted), () -> "the staff is " + there + ", should be " + wanted);
            for (SettlementNpcEntity somebody : people) {
                check(helper, !somebody.isInWall(), () -> somebody.roleId() + " stands in a wall at " + somebody.position());
                check(helper, drawing.posts().stream().anyMatch(post -> somebody.roleId().endsWith(":" + post.role())
                        && Vec3.atBottomCenterOf(MinistryBuilding.pos(post.at())).distanceTo(somebody.position()) < 4),
                        () -> somebody.roleId() + " left their post: " + somebody.position());
            }
        });
    }

    private static void telephoneBox(GameTestHelper helper) {
        ServerLevel pocket = pocket(helper);
        lease(helper);
        ServerLevel street = helper.getLevel();
        WizardTestSupport.forceChunks(helper, new BlockPos(0, Y, 0), new BlockPos(8, Y, 8));
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, Y - 1, z), Blocks.STONE);
            }
        }
        BlockPos box = helper.absolutePos(new BlockPos(4, Y, 2));
        BlockState lower = FurnitureBlocks.TELEPHONE_BOX.get().defaultBlockState()
                .setValue(TelephoneBoxBlock.FACING, Direction.SOUTH);
        street.setBlockAndUpdate(box, lower.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
        street.setBlockAndUpdate(box.above(), lower.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
        ServerPlayer visitor = player(helper, "wandb-min-visitor");
        visitor.snapTo(box.getX() + 0.5, box.getY(), box.getZ() + 1.5, 180.0f, 0.0f);

        WizardTestSupport.drainClientbound(visitor);
        use(street, box.above(), visitor);
        check(helper, WizardTestSupport.drainClientboundPayloads(visitor).stream().anyMatch(sent ->
                sent instanceof MinistryScreenS2CPayload screen && screen.kind() == MinistryScreenS2CPayload.Kind.TELEPHONE
                        && screen.pos().equals(box)), () -> "lifting the receiver showed no telephone");
        MinistryBuilding.dial(visitor, box, "12345");
        check(helper, visitor.level() == street, () -> "a wrong number led to the Ministry");
        MinistryBuilding.dial(visitor, box.above(4), MinistryBuilding.NUMBER);
        check(helper, visitor.level() == street, () -> "dialling in the open air led to the Ministry");
        ModuleState was = ModuleManager.state(Module.MINISTRY);
        ModuleManager.overrideCached(Module.MINISTRY, ModuleState.DISABLED);
        try {
            MinistryBuilding.dial(visitor, box, MinistryBuilding.NUMBER);
            check(helper, visitor.level() == street, () -> "a dead line led to the Ministry");
        } finally {
            ModuleManager.overrideCached(Module.MINISTRY, was);
        }

        MinistryBuilding.dial(visitor, box, MinistryBuilding.NUMBER);
        BlockPos arrival = MinistryBuilding.pos(MinistryBuilding.blueprint().spot("arrival"));
        check(helper, visitor.level() == pocket && visitor.blockPosition().equals(arrival),
                () -> "62442 led to " + visitor.level().dimension().identifier() + " " + visitor.blockPosition());

        float health = visitor.getHealth();
        visitor.hurtServer(pocket, pocket.damageSources().magic(), 2.0f);
        check(helper, visitor.getHealth() == health, () -> "somebody was hurt while the ride still covered their eyes");

        WizardTestSupport.drainClientbound(visitor);
        use(pocket, MinistryBuilding.pos(MinistryBuilding.blueprint().spot("box")), visitor);
        check(helper, WizardTestSupport.drainClientboundPayloads(visitor).stream().anyMatch(sent ->
                sent instanceof MinistryScreenS2CPayload screen && screen.kind() == MinistryScreenS2CPayload.Kind.GOING_UP),
                () -> "the box going up did not close its door");
        helper.succeedWhen(() -> check(helper, visitor.level() == street && visitor.blockPosition().equals(box.south()),
                () -> "the box led up to " + visitor.level().dimension().identifier() + " " + visitor.blockPosition()
                        + ", not to " + box.south()));
    }

    private static void veilTakes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        WizardTestSupport.forceChunks(helper, new BlockPos(0, Y, 0), new BlockPos(8, Y, 8));
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, Y - 1, z), Blocks.STONE);
            }
        }
        BlockPos foot = helper.absolutePos(new BlockPos(4, Y, 4));
        BlockState veil = ModBlocks.DEATH_VEIL.get().defaultBlockState().setValue(DeathVeilBlock.AXIS, Direction.Axis.Z);
        for (int up = 0; up < 3; up++) {
            for (int side = -1; side <= 1; side++) {
                level.setBlockAndUpdate(foot.offset(0, up, side), veil.setValue(DeathVeilBlock.MAIN, up == 0 && side == 0));
            }
        }
        Vec3 here = Vec3.atBottomCenterOf(foot).add(1.5, 0, 0);
        Vec3 beyond = Vec3.atBottomCenterOf(foot).add(-1.5, 0, 0);

        ServerPlayer spared = player(helper, "wandb-min-spared");
        spared.setGameMode(GameType.CREATIVE);
        through(spared, here, beyond);
        check(helper, spared.isAlive() && spared.position().equals(beyond), () -> "the veil touched a creative player");

        ServerPlayer lost = player(helper, "wandb-min-lost");
        lost.getInventory().add(new ItemStack(Items.DIAMOND, 7));
        lost.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        through(lost, here, here.add(-0.2, 0, 0));
        check(helper, lost.isAlive(), () -> "somebody died before the veil");
        through(lost, here, beyond);
        check(helper, lost.isDeadOrDying(), () -> "somebody came through the veil alive");
        AABB around = new AABB(foot).inflate(5);
        List<ItemEntity> left = level.getEntitiesOfClass(ItemEntity.class, around);
        check(helper, left.stream().filter(thing -> thing.getItem().is(Items.DIAMOND)).mapToInt(t -> t.getItem().getCount()).sum() == 7
                        && left.stream().anyMatch(thing -> thing.getItem().is(Items.TOTEM_OF_UNDYING)),
                () -> "what the dead carried is not there: " + left);
        check(helper, left.stream().allMatch(thing -> thing.getX() > foot.getX() + 1.5),
                () -> "what the dead carried is not on the side they came from: "
                        + left.stream().map(Entity::position).toList());
        left.forEach(Entity::discard);

        Cow cow = EntityType.COW.create(level, EntitySpawnReason.COMMAND);
        cow.snapTo(beyond);
        level.addFreshEntity(cow);
        through(cow, beyond, here);
        ItemEntity thrown = new ItemEntity(level, here.x, here.y, here.z, new ItemStack(Items.APPLE));
        level.addFreshEntity(thrown);
        through(thrown, here, beyond);
        check(helper, cow.isRemoved() && thrown.isRemoved(), () -> "the veil let something out again");
        check(helper, level.getEntitiesOfClass(ItemEntity.class, around).isEmpty(), () -> "a creature left something behind");
        helper.succeed();
    }

    private static void through(Entity entity, Vec3 from, Vec3 to) {
        entity.snapTo(to);
        entity.xo = from.x;
        entity.yo = from.y;
        entity.zo = from.z;
        entity.setOldPosAndRot(from, entity.getYRot(), entity.getXRot());
        entity.applyEffectsFromBlocks(from, to);
    }

    private static void lifts(GameTestHelper helper) {
        ServerLevel pocket = pocket(helper);
        MinistryBlueprint drawing = MinistryBuilding.blueprint();
        MinistryBlueprint.Cage from = cage(8, 1);
        MinistryBlueprint.Cage to = cage(2, 1);
        ServerPlayer rider = player(helper, "wandb-min-rider");
        ServerPlayer left = player(helper, "wandb-min-left");
        enter(rider, pocket, MinistryBuilding.pos(from.at()));
        enter(left, pocket, MinistryBuilding.pos(MinistryBlueprint.landing(8)));
        check(helper, MinistryLifts.cageAt(rider.position()) == from, () -> "not in the cage: " + rider.position());
        check(helper, !MinistryLifts.call(left, 2), () -> "somebody in the lobby moved the lift");
        check(helper, !MinistryLifts.call(rider, 10) && !MinistryLifts.call(rider, 8) && !MinistryLifts.call(rider, 0),
                () -> "the lift goes to level ten, or to where it is");
        check(helper, MinistryLifts.call(rider, 2), () -> "the lift does not answer");
        check(helper, !MinistryLifts.call(rider, 5), () -> "a lift under way took another call");
        BlockPos there = MinistryBuilding.pos(to.at());
        helper.succeedWhen(() -> {
            check(helper, rider.blockPosition().equals(there), () -> "the rider is at " + rider.blockPosition());
            check(helper, left.getY() < MinistryBlueprint.floor(8) + 1.0, () -> "the lift took somebody from the lobby");
        });
    }

    private static void summonsIsAnsweredInCourt(GameTestHelper helper) {
        ServerLevel pocket = pocket(helper);
        lease(helper);
        ServerPlayer accused = player(helper, "wandb-min-accused");
        WizardTestSupport.parkAtOrigin(helper, accused);
        MinistryCaseData data = MinistryCaseData.get(helper.getLevel().getServer());
        long now = MinistryTrace.now(helper.getLevel().getServer());
        Incident incident = new Incident(data.allocateId(), accused.getUUID(), accused.getGameProfile().name(), "sectumsempra",
                helper.getLevel().dimension().identifier(), accused.blockPosition(), now, LegalClass.DARK, Exposure.LOW,
                false, false, 0, List.of(), Optional.empty(), true);
        data.putIncident(incident);
        OpenCase open = new OpenCase(CaseStage.SUMMONED, List.of(incident.id()), now, now + CaseRules.SUMMONS_TICKS,
                incident.dimension(), incident.pos(), 0L, 0, false).withCaseId(data.allocateId());
        data.putDossier(accused.getUUID(), data.dossier(accused.getUUID()).withOpenCase(Optional.of(open)));

        check(helper, !Courtroom.mayAnswer(accused), () -> "a summons can be answered from anywhere");
        plead(accused);
        check(helper, data.dossier(accused.getUUID()).openCase().isPresent(), () -> "the command heard the case in the wild");
        enter(accused, pocket, MinistryBuilding.pos(MinistryBuilding.blueprint().spot("arrival")));
        check(helper, !Courtroom.mayAnswer(accused), () -> "a summons can be answered in the Atrium");

        BlockPos dock = MinistryBuilding.pos(MinistryBuilding.blueprint().spot("dock"));
        enter(accused, pocket, dock);
        check(helper, Courtroom.mayAnswer(accused), () -> "the courtroom does not hear a summons");
        WizardTestSupport.drainClientbound(accused);
        use(pocket, dock.north(), accused);
        List<String> said = WizardTestSupport.drainClientbound(accused).lines();
        check(helper, accused.isPassenger(), () -> "nobody can sit in the chained chair");
        check(helper, said.contains("ministry.wizards_and_beasts.court.charge"), () -> "the court said " + said);
        plead(accused);
        check(helper, data.dossier(accused.getUUID()).openCase().isEmpty()
                && data.dossier(accused.getUUID()).lastCase().isPresent(), () -> "the hearing did not close the case");
        accused.stopRiding();
        helper.succeed();
    }

    private static void everyDeskItsOwnBusiness(GameTestHelper helper) {
        ServerLevel pocket = pocket(helper);
        lease(helper);
        ServerPlayer visitor = player(helper, "wandb-min-errand");
        helper.succeedWhen(() -> {
            LocationView broom = at(helper, pocket, visitor, "ministry_broom_regulator");
            Set<String> services = services(broom);
            check(helper, services.equals(Set.of("licence_broom")), () -> "the broom office offers " + services);
            check(helper, broom.offers().isEmpty() && broom.market().isEmpty(), () -> "the broom office trades or posts notices");
            check(helper, LocationProgression.useService(visitor, MINISTRY, Identifier.fromNamespaceAndPath(
                            WizardsAndBeastsMod.MODID, "apparition_test")) == LocationProgression.Result.NOT_THERE,
                    () -> "the broom office held an Apparition test");
            LocationView portkeys = at(helper, pocket, visitor, "ministry_portkey_officer");
            check(helper, !portkeys.market().isEmpty() && services(portkeys).isEmpty(),
                    () -> "the Portkey Office: " + portkeys.market() + " " + services(portkeys));
            check(helper, services(at(helper, pocket, visitor, "ministry_apparition_examiner")).equals(Set.of("apparition_test")),
                    () -> "the examiner does not hold the Apparition test");
        });
    }

    // ── shared ──

    private static LocationView at(GameTestHelper helper, ServerLevel pocket, ServerPlayer visitor, String role) {
        SettlementNpcEntity official = staff(pocket).stream()
                .filter(npc -> npc.roleId().equals(WizardsAndBeastsMod.MODID + ":" + role)).findFirst().orElse(null);
        check(helper, official != null, () -> role + " is not there");
        enter(visitor, pocket, official.blockPosition());
        check(helper, MINISTRY.equals(LocationPresence.hostedBy(official)), () -> role + " keeps " + LocationPresence.hostedBy(official));
        LocationPresence.admit(visitor, official);
        LocationView view = LocationProgression.view(visitor, MINISTRY);
        check(helper, view != null && view.present(), () -> role + " does not deal with the visitor");
        return view;
    }

    private static Set<String> services(LocationView view) {
        return view.services().stream().map(line -> line.id().getPath()).collect(Collectors.toSet());
    }

    private static void plead(ServerPlayer accused) {
        accused.level().getServer().getCommands().performPrefixedCommand(accused.createCommandSourceStack().withSuppressedOutput(),
                "wandb ministry summons answer guilty");
    }

    private static void use(ServerLevel level, BlockPos at, ServerPlayer player) {
        level.getBlockState(at).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
    }

    private static void enter(ServerPlayer player, ServerLevel pocket, BlockPos feet) {
        player.teleportTo(pocket, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, Set.of(), 0.0f, 0.0f, false);
    }

    private static MinistryBlueprint.Cage cage(int level, int lift) {
        return MinistryBuilding.blueprint().cages().stream().filter(cage -> cage.level() == level && cage.lift() == lift)
                .findFirst().orElseThrow();
    }

    private static List<SettlementNpcEntity> staff(ServerLevel pocket) {
        return pocket.getEntitiesOfClass(SettlementNpcEntity.class, new AABB(-8, -8, -8, 110, 136, 50),
                npc -> npc.getTags().stream().anyMatch(tag -> tag.startsWith(MinistryBuilding.STAFF_TAG)));
    }

    /** The Ministry's pocket, built, with every chunk of it awake for the length of the test. */
    private static ServerLevel pocket(GameTestHelper helper) {
        ServerLevel pocket = GameTestDimensions.open(helper.getLevel().getServer(), MinistryBuilding.LEVEL);
        check(helper, pocket != null && MinistryBuilding.ensureBuilt(pocket), () -> "there is no Ministry in this world");
        List<ChunkPos> chunks = ChunkPos.rangeClosed(new ChunkPos(0, 0), new ChunkPos(6, 2)).toList();
        chunks.forEach(chunk -> pocket.setChunkForced(chunk.x, chunk.z, true));
        WizardTestSupport.atEnd(helper, () -> chunks.forEach(chunk -> pocket.setChunkForced(chunk.x, chunk.z, false)));
        ChunkReadiness.await(pocket, chunks, 60, TimeUnit.SECONDS.toNanos(10));
        return pocket;
    }

    private static void lease(GameTestHelper helper) {
        WizardTestSupport.atEnd(helper, WizardTestSupport.leaseModule(Module.MINISTRY));
        helper.onEachTick(() -> WizardTestSupport.keepLeased(Module.MINISTRY));
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, GameType.SURVIVAL);
        WizardTestSupport.atEnd(helper, () -> WizardTestSupport.retire(helper, player));
        player.setNoGravity(true);
        return player;
    }
}
