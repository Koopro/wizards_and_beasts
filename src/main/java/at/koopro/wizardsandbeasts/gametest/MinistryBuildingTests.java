package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.floo.FlooNetworkManager;
import at.koopro.wizardsandbeasts.location.LocationPresence;
import at.koopro.wizardsandbeasts.location.LocationProgression;
import at.koopro.wizardsandbeasts.location.LocationView;
import at.koopro.wizardsandbeasts.ministry.building.Courtroom;
import at.koopro.wizardsandbeasts.ministry.building.DepartmentWings;
import at.koopro.wizardsandbeasts.floo.FlooNetworkManager;
import at.koopro.wizardsandbeasts.ministry.building.MinistryBuilding;
import at.koopro.wizardsandbeasts.ministry.building.MinistryBuildingData;
import at.koopro.wizardsandbeasts.ministry.building.MinistryLifts;
import at.koopro.wizardsandbeasts.ministry.building.TelephoneBoxBlock;
import at.koopro.wizardsandbeasts.ministry.building.blueprint.Board;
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
import at.koopro.wizardsandbeasts.network.ministry.TelephoneDialC2SPayload;
import at.koopro.wizardsandbeasts.registry.FurnitureBlocks;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.ministry.building.veil.DeathVeilBlock;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import at.koopro.wizardsandbeasts.block.furniture.MinistryFixtureBlock;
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
import net.neoforged.neoforge.network.handling.ServerPayloadContext;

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
        tests.addAlone("ministry_building_redrawn_on_an_operators_word",
                "ministry building: a world with an older layout keeps it until the command, which clears the pocket, draws the "
                        + "current one and leaves nobody at a post twice",
                MinistryBuildingTests::redrawnOnWord, 400);
        tests.addAlone("ministry_building_telephone_box",
                "ministry building: 62442 leads down with enforcement off, a wrong number does not, and the box leads back up",
                MinistryBuildingTests::telephoneBox, 200);
        tests.addAlone("ministry_building_floo_gate",
                "ministry building: switching enforcement off still closes the Atrium to Floo arrivals",
                MinistryBuildingTests::flooGate, 250);
        tests.addAlone("ministry_building_lifts",
                "ministry building: the lift carries whoever stands in the cage from level eight to level two",
                MinistryBuildingTests::lifts, 400);
        tests.addAlone("ministry_building_summons_is_answered_in_court",
                "ministry building: a running summons is answered in Courtroom Ten and nowhere else",
                MinistryBuildingTests::summonsIsAnsweredInCourt, 200);
        tests.addAlone("ministry_building_every_desk_its_own_business",
                "ministry building: the broom office sells no papers, and no desk does another's business",
                MinistryBuildingTests::everyDeskItsOwnBusiness, 400);
        tests.addAlone("ministry_building_the_veil_takes",
                "ministry building: whoever goes through the veil is dead whatever they hold, what they carried stays before "
                        + "it, creatures and things are gone, and a creative player walks through",
                MinistryBuildingTests::veilTakes, 200);
    }

    private static void standsAndIsStaffed(GameTestHelper helper) {
        ServerLevel pocket = pocket(helper);
        MinistryBlueprint drawing = MinistryBuilding.blueprint();
        checkWings(pocket);
        checkFixtures(pocket);
        check(helper, MinistryBuilding.ensureBuilt(pocket), () -> "second visit failed");
        for (var fire : drawing.hearths()) {
            var grate = new BlockPos(fire.x(), fire.y(), fire.z());
            check(helper, pocket.getBlockEntity(grate) instanceof at.koopro.wizardsandbeasts.block.floo.FlooGrateBlockEntity,
                    () -> "missing hearth at " + grate);
            boolean arrival = FlooNetworkManager.get(pocket).findByPos(MinistryBuilding.LEVEL.identifier(), grate) != null;
            check(helper, arrival == grate.equals(new BlockPos(17, 27, 4)), () -> "wrong Floo registration at " + grate);
        }
        for (var at : List.of(new BlockPos(46, 18, 14), new BlockPos(45, 18, 22), new BlockPos(61, 87, 13))) {
            var expected = at.getY() == 87 ? FurnitureBlocks.MINISTRY_MEMO
                    : at.getZ() == 14 ? FurnitureBlocks.PROPHECY_SHELF_BANDED : FurnitureBlocks.PROPHECY_SHELF;
            var state = pocket.getBlockState(at);
            check(helper, state.is(expected.get()) && pocket.getBlockEntity(at) == null, () -> "wrong static prop at " + at);
            check(helper, state.getValue(BlockStateProperties.HORIZONTAL_FACING)
                    == (at.getZ() == 22 ? Direction.NORTH : Direction.SOUTH),
                    () -> "wrong prop rotation at " + at);
        }
        for (int z = 10; z <= 26; z++) {
            for (int y = 17; y <= 18; y++) {
                var feet = new BlockPos(41, y, z);
                check(helper, pocket.isEmptyBlock(feet), () -> "obstructed aisle at " + feet);
            }
        }
        BlockPos dock = MinistryBuilding.pos(drawing.spot("dock"));
        check(helper, pocket.getBlockState(dock.north()).is(FurnitureBlocks.CHAINED_CHAIR.get()),
                () -> "no chained chair before the dock: " + pocket.getBlockState(dock.north()));
        // Exercise all orientations at the actual destinations and restore the generated state.
        for (BlockPos at : List.of(dock.north(), new BlockPos(46, 18, 14), new BlockPos(45, 18, 22), new BlockPos(61, 87, 13))) {
            BlockState original = pocket.getBlockState(at);
            try {
                for (Direction face : Direction.Plane.HORIZONTAL) {
                    BlockState rotated = original.setValue(BlockStateProperties.HORIZONTAL_FACING, face);
                    pocket.setBlockAndUpdate(at, rotated);
                    var shape = pocket.getBlockState(at).getCollisionShape(pocket, at);
                    check(helper, pocket.getBlockState(at) == rotated && !shape.isEmpty()
                                    && shape.min(Direction.Axis.X) >= 0 && shape.max(Direction.Axis.X) <= 1
                                    && shape.min(Direction.Axis.Z) >= 0 && shape.max(Direction.Axis.Z) <= 1
                                    && shape.max(Direction.Axis.Y) <= (at.equals(dock.north()) ? 2 : 1),
                            () -> "prop exceeds clearance at " + at + " facing " + face);
                }
            } finally {
                pocket.setBlockAndUpdate(at, original);
            }
        }
        check(helper, pocket.isEmptyBlock(dock.north().above()), () -> "blocked chair back");
        check(helper, pocket.getBlockState(MinistryBuilding.pos(drawing.spot("box"))).is(FurnitureBlocks.TELEPHONE_BOX.get()),
                () -> "no telephone box in the Atrium");
        for (MinistryBlueprint.Cage cage : drawing.cages()) {
            BlockPos panel = MinistryBuilding.pos(cage.at()).offset(0, 1, -1);
            check(helper, pocket.getBlockState(panel).is(FurnitureBlocks.LIFT_PANEL.get()), () -> "no panel in " + cage);
        }
        helper.succeedWhen(() -> {
            checkMaps(helper, pocket);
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

    private static void checkFixtures(ServerLevel level) {
        var fixtures = new java.util.HashMap<BlockPos, net.minecraft.world.level.block.Block>();
        for (int x : new int[]{47, 53}) fixtures.put(new BlockPos(x, 104, 7), FurnitureBlocks.MINISTRY_LEAF_SCONCE.get());
        for (int x : new int[]{49, 50}) fixtures.put(new BlockPos(x, 102, 11), FurnitureBlocks.MINISTRY_CLERK_DESK.get());
        fixtures.put(new BlockPos(72, 28, 12), FurnitureBlocks.MINISTRY_WAND_BALANCE.get());
        fixtures.forEach((at, block) -> checkFixture(level, at, block, Direction.SOUTH));
        int count = 0;
        for (var piece : DepartmentWings.plan(level, level.getSeed())) {
            if (!piece.room()) continue;
            var expected = switch (piece.name()) {
                case "decree_press" -> FurnitureBlocks.MINISTRY_SEAL_PRESS.get();
                case "evidence_vault" -> FurnitureBlocks.MINISTRY_EVIDENCE_CASE.get();
                case "egg_nursery" -> FurnitureBlocks.MINISTRY_INCUBATOR.get();
                case "border_maps" -> FurnitureBlocks.MINISTRY_MAP_STAND.get();
                case "broom_repairs" -> FurnitureBlocks.MINISTRY_BROOM_BENCH.get();
                case "trophy_store" -> FurnitureBlocks.MINISTRY_TROPHY_DISPLAY.get();
                default -> null;
            };
            if (expected == null) continue;
            var b = piece.bounds();
            for (var at : BlockPos.betweenClosed(b.minX(), b.minY()+1, b.minZ(), b.maxX(), b.minY()+2, b.maxZ())) {
                if (!level.getBlockState(at).is(expected)) continue;
                checkFixture(level, at, expected, piece.inward().getOpposite());
                count++;
            }
        }
        if (count != 12) throw new AssertionError("Expected 12 room fixture cells, found " + count);
    }

    private static void checkFixture(ServerLevel level, BlockPos at, net.minecraft.world.level.block.Block block, Direction face) {
        var state = level.getBlockState(at);
        if (!state.is(block) || state.getValue(BlockStateProperties.HORIZONTAL_FACING) != face
                || !state.canSurvive(level, at) || level.getBlockEntity(at) != null) {
            throw new AssertionError("Fixture at " + at + " expected " + block + " facing " + face + ", got " + state);
        }
        if (state.getCollisionShape(level, at).max(Direction.Axis.Y) > 1
                && !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) {
            throw new AssertionError("Fixture clips ceiling at " + at);
        }
        var second = MinistryFixtureBlock.Wide.SECOND;
        if (state.hasProperty(second)) {
            boolean right = state.getValue(second);
            var pair = level.getBlockState(at.relative(right ? face.getCounterClockWise() : face.getClockWise()));
            if (!pair.is(block) || pair.getValue(second) == right) throw new AssertionError("Unpaired fixture " + at);
        }
        for (var rotation : net.minecraft.world.level.block.Rotation.values()) {
            if (state.rotate(rotation).getValue(BlockStateProperties.HORIZONTAL_FACING) != rotation.rotate(face)) {
                throw new AssertionError("Rotation mismatch at " + at);
            }
        }
    }

    private static void checkWings(ServerLevel level) {
        long seed = level.getSeed();
        var plan = DepartmentWings.plan(level, seed);
        var names = plan.stream().map(DepartmentWings.Piece::name).toList();
        if (!names.equals(DepartmentWings.plan(level, seed).stream().map(DepartmentWings.Piece::name).toList())
                || names.equals(DepartmentWings.plan(level, seed ^ 1).stream().map(DepartmentWings.Piece::name).toList())) {
            throw new AssertionError("Ministry seed selection");
        }
        var unique = new java.util.HashSet<String>();
        for (int floor = 1; floor <= 7; floor++) {
            int y = MinistryBlueprint.floor(floor);
            var queue = new java.util.ArrayDeque<BlockPos>();
            var reached = new java.util.HashSet<BlockPos>();
            queue.add(new BlockPos(92, y, 19));
            while (!queue.isEmpty()) {
                var feet = queue.removeFirst();
                if (feet.getX() < 14 || feet.getX() > 93 || feet.getZ() < 11 || feet.getZ() > 81
                        || !reached.add(feet)) continue;
                if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                        || !level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                        || level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty()) continue;
                for (var dir : Direction.Plane.HORIZONTAL) queue.add(feet.relative(dir));
            }
            for (var piece : plan) {
                if (piece.level() != floor) continue;
                var box = piece.bounds();
                for (var pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
                    var state = level.getBlockState(pos);
                    if (state.is(Blocks.JIGSAW)) throw new AssertionError("unconsumed port " + pos);
                    if (!state.isAir()) continue;
                    if (pos.getY() == box.minY() || pos.getY() == box.maxY()) {
                        throw new AssertionError("missing floor or ceiling " + pos);
                    }
                    for (var dir : Direction.Plane.HORIZONTAL) {
                        var outside = pos.relative(dir);
                        if (!box.isInside(outside) && outside.getZ() >= 27
                                && plan.stream().noneMatch(other -> other.bounds().isInside(outside))) {
                            throw new AssertionError("exposed side " + piece.name() + " at " + pos);
                        }
                    }
                }
                if (!piece.room()) continue;
                if (!unique.add(piece.name())) throw new AssertionError("duplicate room " + piece.name());
                if (!(level.getBlockEntity(piece.plaque()) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign)
                        || !sign.getFrontText().getMessage(1, false).getString().equalsIgnoreCase(piece.name().split("_")[0])) {
                    throw new AssertionError("wrong room plaque for " + piece.name());
                }
                for (int i = 0; i <= 2; i++) {
                    var pos = piece.door().relative(piece.inward(), i);
                    clear(level, pos);
                    if (!reached.contains(pos)) throw new AssertionError("disconnected room " + piece.name() + " at " + pos);
                }
            }
        }
        if (unique.size() != 21) throw new AssertionError("missing rooms " + unique);
    }

    /** Every wall map hangs once. They are entities: a reloaded chunk brings them ticks after its blocks, so wait for them. */
    private static void checkMaps(GameTestHelper helper, ServerLevel level) {
        int maps = 0;
        for (var piece : DepartmentWings.plan(level, level.getSeed())) {
            for (var map : level.getEntitiesOfClass(net.minecraft.world.entity.decoration.painting.Painting.class,
                    net.minecraft.world.phys.AABB.of(piece.bounds()))) {
                maps++;
                check(helper, map.survives(), () -> "loose wall map in " + piece.name() + " at " + map.blockPosition());
            }
        }
        int found = maps;
        check(helper, found == 5, () -> "expected 5 wall maps, found " + found);
    }

    private static void clear(ServerLevel level, BlockPos feet) {
        if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                || !level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                || level.getBlockState(feet.below()).isAir()) throw new AssertionError("blocked route " + feet);
    }

    private static void redrawnOnWord(GameTestHelper helper) {
        ServerLevel pocket = pocket(helper);
        MinistryBuildingData data = MinistryBuildingData.get(pocket.getServer());
        int posts = MinistryBuilding.blueprint().posts().size();
        BlockPos left = MinistryBuilding.pos(MinistryBuilding.blueprint().spot("arrival")).east(3);
        boolean[] redrawn = new boolean[1];
        WizardTestSupport.atEnd(helper, () -> data.markBuilt(MinistryBuilding.LAYOUT));
        helper.succeedWhen(() -> {
            if (!redrawn[0]) {
                check(helper, staff(pocket).size() == posts, () -> "the staff has not come yet");
                checkMaps(helper, pocket);
                check(helper, MinistryBuilding.rebuild(pocket) == MinistryBuilding.Rebuild.CURRENT, () -> "redrew the current layout");
                for (int layout = DepartmentWings.FIRST_WINGS; layout <= MinistryBuilding.LAYOUT; layout++) {
                    int saved = layout;
                    data.markBuilt(saved);
                    for (var piece : DepartmentWings.plan(pocket, pocket.getSeed())) {
                        check(helper, !piece.room() || DepartmentWings.contains(pocket, piece.door().relative(piece.inward(), 2)),
                                () -> "a world with layout " + saved + " throws visitors out of " + piece.name());
                    }
                }
                data.markBuilt(2);
                for (SettlementNpcEntity somebody : staff(pocket)) {
                    somebody.removeTag(MinistryBuilding.STAFF_TAG + MinistryBuilding.LAYOUT);
                    somebody.addTag(MinistryBuilding.STAFF_TAG + 2);
                }
                for (var map : pocket.getEntitiesOfClass(net.minecraft.world.entity.decoration.painting.Painting.class,
                        new AABB(0, 0, 0, Board.WIDTH, Board.HEIGHT, Board.DEPTH))) {
                    map.removeTag(MinistryBuilding.STAFF_TAG + MinistryBuilding.LAYOUT);
                    map.addTag(MinistryBuilding.STAFF_TAG + 2);
                }
                pocket.setBlockAndUpdate(left, Blocks.GOLD_BLOCK.defaultBlockState());
                check(helper, MinistryBuilding.ensureBuilt(pocket) && pocket.getBlockState(left).is(Blocks.GOLD_BLOCK),
                        () -> "an older layout was redrawn without being asked");
                var result = MinistryBuilding.rebuild(pocket);
                redrawn[0] = true;
                check(helper, result == MinistryBuilding.Rebuild.DONE, () -> "the redraw ended with " + result);
            }
            check(helper, data.built() == MinistryBuilding.LAYOUT && pocket.isEmptyBlock(left), () -> "the old layout still stands");
            check(helper, staff(pocket).size() == posts, () -> staff(pocket).size() + " people at " + posts + " posts");
            checkMaps(helper, pocket);
            checkWings(pocket);
            checkFixtures(pocket);
        });
    }

    private static void flooGate(GameTestHelper helper) {
        var network = FlooNetworkManager.get(pocket(helper));
        var entry = network.getEntry(MinistryBuilding.ADDRESS);
        check(helper, entry != null, () -> "the Atrium has no Floo address");
        boolean open = entry.isEnabled();
        var was = ModuleManager.state(Module.MINISTRY);
        WizardTestSupport.atEnd(helper, () -> {
            ModuleManager.overrideCached(Module.MINISTRY, was);
            network.setEnabled(MinistryBuilding.ADDRESS, open);
        });

        // MinistryBuildingEvents updates the address every 100 server ticks.
        ModuleManager.overrideCached(Module.MINISTRY, ModuleState.DISABLED);
        helper.runAfterDelay(101, () -> {
            check(helper, !network.getEntry(MinistryBuilding.ADDRESS).isEnabled(), () -> "the Floo stayed open");
            ModuleManager.overrideCached(Module.MINISTRY, ModuleState.ENABLED);
            helper.succeedWhen(() -> check(helper, network.getEntry(MinistryBuilding.ADDRESS).isEnabled(),
                    () -> "the Floo did not reopen"));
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
        var context = new ServerPayloadContext(visitor.connection, TelephoneDialC2SPayload.TYPE.id());
        TelephoneDialC2SPayload.handleServer(new TelephoneDialC2SPayload(box, "12345"), context);
        check(helper, visitor.level() == street, () -> "a wrong number led to the Ministry");
        TelephoneDialC2SPayload.handleServer(new TelephoneDialC2SPayload(box.above(4), "62442"), context);
        check(helper, visitor.level() == street, () -> "dialling in the open air led to the Ministry");
        ModuleState was = ModuleManager.state(Module.MINISTRY);
        ModuleManager.overrideCached(Module.MINISTRY, ModuleState.DISABLED);
        try {
            WizardTestSupport.drainClientbound(visitor);
            use(street, box.above(), visitor);
            check(helper, WizardTestSupport.drainClientboundPayloads(visitor).stream().anyMatch(sent ->
                    sent instanceof MinistryScreenS2CPayload screen
                            && screen.kind() == MinistryScreenS2CPayload.Kind.TELEPHONE && screen.pos().equals(box)),
                    () -> "the disabled enforcement module left the telephone line dead");

            TelephoneDialC2SPayload.handleServer(new TelephoneDialC2SPayload(box, "62442"), context);
            BlockPos arrival = MinistryBuilding.pos(MinistryBuilding.blueprint().spot("arrival"));
            check(helper, visitor.level() == pocket && visitor.blockPosition().equals(arrival),
                    () -> "62442 with enforcement off led to " + visitor.level().dimension().identifier()
                            + " " + visitor.blockPosition());
        } finally {
            ModuleManager.overrideCached(Module.MINISTRY, was);
        }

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
            check(helper, services.isEmpty(), () -> "the broom office offers " + services);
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
