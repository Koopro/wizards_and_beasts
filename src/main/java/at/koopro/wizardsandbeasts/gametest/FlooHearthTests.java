package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.block.floo.FlooGrateBlock;
import at.koopro.wizardsandbeasts.block.floo.FlooGrateBlockEntity;
import at.koopro.wizardsandbeasts.block.floo.HearthFire;
import at.koopro.wizardsandbeasts.diagon.DiagonAlleyEvents;
import at.koopro.wizardsandbeasts.floo.FlooDeparture;
import at.koopro.wizardsandbeasts.floo.FlooNetworkManager;
import at.koopro.wizardsandbeasts.settlement.VillageHearth;
import at.koopro.wizardsandbeasts.floo.FlooTravelHandler;
import at.koopro.wizardsandbeasts.floo.hearth.HearthPattern;
import at.koopro.wizardsandbeasts.floo.hearth.HearthPatterns;
import at.koopro.wizardsandbeasts.floo.hearth.HearthStamp;
import at.koopro.wizardsandbeasts.world.ShowcasePlacement;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;
import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.retire;

/**
 * The player-built Floo hearth in a real world (Floo remake P3/P4, 2026-11-26): built from its pattern, lit, a pinch
 * thrown, a traveller standing in the fire hopping to a second hearth; a broken build, a cold grate and a mined grate.
 * Built twenty blocks up from the test's corner so no neighbouring scenario's ground is in the way.
 */
@NullMarked
final class FlooHearthTests {

    private static final Identifier COTTAGE = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "cottage");

    private FlooHearthTests() {
    }

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("floo_hearth_ritual_carries_one_traveller",
                "floo: a built cottage hearth is recognised; logs, a light and a pinch turn it green; a traveller in "
                        + "the fire lands on the hearthstone of the other hearth, which flares, and the pinch is spent",
                FlooHearthTests::ritualCarriesOneTraveller);
        tests.addAlone("floo_hearth_broken_build_loses_the_green",
                "floo: taking a mantel block out of a green hearth unmakes it and drops the fire to an ordinary one",
                FlooHearthTests::brokenBuildLosesTheGreen);
        tests.addAlone("floo_hearth_cold_grate_refuses_a_pinch",
                "floo: a pinch only takes in an ordinary fire; a cold grate and a green one refuse it",
                FlooHearthTests::coldGrateRefusesAPinch);
        tests.addAlone("floo_hearth_pub_registration", "A conflicting Floo address cannot register the pub grate",
                FlooHearthTests::pubRegistration);
        tests.addAlone("floo_hearth_templates_hold_real_hearths",
                "floo: the Leaky Cauldron and the showcase hall, placed from their generated templates, each hold a "
                        + "grate the game recognises as the style the generator built",
                FlooHearthTests::templatesHoldRealHearths);
        tests.addAlone("floo_the_three_broomsticks_is_on_the_network",
                "floo: an old village's narrow fireplace is rebuilt as a hearth and answers to Hogsmeade, but not over a player's blocks",
                FlooHearthTests::villageHearth);
        tests.addAlone("floo_a_turned_pub_has_a_working_hearth",
                "floo: the Leaky Cauldron's hearth is finished whichever way the pub stands, and a grate that faces a wall turns round",
                FlooHearthTests::turnedPub);
        tests.addAlone("floo_the_green_fire_waits_for_who_stands_in_it",
                "floo: a pinch does not burn out under a player who still reads the addresses, and does once they step back",
                FlooHearthTests::fireWaits);
        tests.addAlone("floo_hearth_mined_grate_takes_its_address",
                "floo: breaking the grate removes the hearth's address from the network",
                FlooHearthTests::minedGrateTakesItsAddress);
    }

    private static BlockPos site(GameTestHelper helper, int x, int z) {
        return helper.absolutePos(new BlockPos(x, 20, z));
    }

    /** A cottage hearth with its grate at {@code grate}, facing south, on the network as {@code name}, logs laid. */
    private static FlooGrateBlockEntity hearth(GameTestHelper helper, BlockPos grate, String name) {
        ServerLevel level = helper.getLevel();
        // GameTests reuse the space outside the test structure. The landing is outside the pattern.
        level.setBlock(grate.south(), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(grate.south().above(), Blocks.AIR.defaultBlockState(), 3);
        check(helper, HearthStamp.stamp(level, grate, Direction.SOUTH, COTTAGE), () -> "the cottage style is not loaded");
        FlooGrateBlockEntity be = (FlooGrateBlockEntity) level.getBlockEntity(grate);
        check(helper, be != null && be.formed(), () -> "a stamped cottage hearth was not recognised at " + grate);
        level.setBlock(grate, level.getBlockState(grate).setValue(FlooGrateBlock.FUEL, true), 3);
        FlooNetworkManager.get(level).register(name, level.dimension().identifier(), grate, true, Optional.empty());
        be.setNetworkAddress(name);
        be.setRegistered(true);
        be.setEnabled(true);
        return be;
    }

    private static void light(ServerLevel level, BlockPos grate) {
        level.setBlock(grate, level.getBlockState(grate).setValue(FlooGrateBlock.FIRE, HearthFire.WARM), 3);
    }

    private static HearthFire fire(ServerLevel level, BlockPos grate) {
        return level.getBlockState(grate).getValue(FlooGrateBlock.FIRE);
    }

    private static String suffix(GameTestHelper helper) {
        return Integer.toString(Math.floorMod(helper.getLevel().getGameTime(), 100000));
    }

    private static void ritualCarriesOneTraveller(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        String from = "Testhearth West " + suffix(helper);
        String to = "Testhearth East " + suffix(helper);
        BlockPos a = site(helper, 3, 3);
        BlockPos b = site(helper, 12, 3);
        ServerPlayer traveller = null;
        try {
            FlooGrateBlockEntity origin = hearth(helper, a, from);
            FlooGrateBlockEntity dest = hearth(helper, b, to);
            light(level, a);
            check(helper, origin.throwPinch(level), () -> "a pinch in an ordinary fire did not take");
            check(helper, fire(level, a) == HearthFire.FLOO, () -> "the pinch did not turn the fire green");

            traveller = WizardTestSupport.placeMockPlayer(helper, "Hopper", UUID.randomUUID(), GameType.SURVIVAL);
            traveller.teleportTo(level, a.getX() + 0.5, a.getY() + 0.25, a.getZ() + 0.5, java.util.Set.of(), 0, 0, false);
            FlooTravelHandler.clearCooldown(traveller);
            WizardTestSupport.drainClientbound(traveller);
            FlooTravelHandler.beginTravel(traveller, to, true);
            ServerPlayer hopper = traveller;
            // Failed once in nine full runs (2026-12-09) with no reason given: say which refusal it was.
            List<String> told = WizardTestSupport.drainClientbound(hopper).lines();
            check(helper, FlooDeparture.isDeparting(hopper.getUUID()),
                    () -> "standing in the green fire and saying the address did not start a departure; told " + told
                            + ", windup " + FlooDeparture.windupTicks() + ", fire " + fire(level, a) + ", at "
                            + hopper.blockPosition().toShortString() + " (grate " + a.toShortString() + ")");
            for (int i = 0; i <= FlooDeparture.windupTicks() && FlooDeparture.isDeparting(hopper.getUUID()); i++) {
                FlooDeparture.tick(hopper);
            }
            BlockPos landed = hopper.blockPosition();
            check(helper, landed.equals(b.relative(Direction.SOUTH)),
                    () -> "the traveller landed at " + landed + ", not on the hearthstone in front of " + b);
            check(helper, fire(level, a) == HearthFire.WARM,
                    () -> "the pinch was not spent: the departure fire is " + fire(level, a));
            check(helper, fire(level, b) == HearthFire.FLOO && dest.greenTicks() > 0,
                    () -> "the arrival hearth did not flare green");
            helper.succeed();
        } finally {
            FlooNetworkManager.get(level).unregister(from);
            FlooNetworkManager.get(level).unregister(to);
            retire(helper, traveller);
        }
    }

    private static void brokenBuildLosesTheGreen(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        String name = "Testhearth Broken " + suffix(helper);
        BlockPos grate = site(helper, 3, 3);
        try {
            FlooGrateBlockEntity be = hearth(helper, grate, name);
            light(level, grate);
            check(helper, be.throwPinch(level), () -> "the pinch did not take");
            HearthPattern pattern = HearthPatterns.get(COTTAGE).orElseThrow();
            HearthPattern.Cell mantel = pattern.cells().stream().filter(c -> c.symbol() == 'M').findFirst().orElseThrow();
            level.setBlock(HearthPattern.place(grate, Direction.SOUTH, mantel), Blocks.AIR.defaultBlockState(), 3);
            BlockState state = level.getBlockState(grate);
            check(helper, !be.recheck(level, state), () -> "a hearth missing a mantel block still counts as finished");
            check(helper, fire(level, grate) == HearthFire.WARM,
                    () -> "a broken hearth kept its green fire: " + fire(level, grate));
            helper.succeed();
        } finally {
            FlooNetworkManager.get(level).unregister(name);
        }
    }

    private static void coldGrateRefusesAPinch(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        String name = "Testhearth Cold " + suffix(helper);
        BlockPos grate = site(helper, 3, 3);
        try {
            FlooGrateBlockEntity be = hearth(helper, grate, name);
            check(helper, !be.throwPinch(level) && fire(level, grate) == HearthFire.NONE,
                    () -> "a pinch took in a cold grate");
            light(level, grate);
            check(helper, be.throwPinch(level), () -> "a pinch did not take in an ordinary fire");
            check(helper, !be.throwPinch(level), () -> "a second pinch took in a fire already green");
            helper.succeed();
        } finally {
            FlooNetworkManager.get(level).unregister(name);
        }
    }

    private static void minedGrateTakesItsAddress(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        String name = "Testhearth Mined " + suffix(helper);
        BlockPos grate = site(helper, 3, 3);
        try {
            hearth(helper, grate, name);
            check(helper, FlooNetworkManager.get(level).getEntry(name) != null, () -> "the hearth did not register");
            level.setBlock(grate, Blocks.AIR.defaultBlockState(), 3);
            check(helper, FlooNetworkManager.get(level).getEntry(name) == null,
                    () -> "the address outlived its grate");
            helper.succeed();
        } finally {
            FlooNetworkManager.get(level).unregister(name);
        }
    }

    private static void pubRegistration(GameTestHelper helper) {
        var level = helper.getLevel();
        var network = FlooNetworkManager.get(level);
        var pos = site(helper, 0, 0);
        var dimension = level.dimension().identifier();
        String address = DiagonAlleyEvents.ADDRESS;
        var other = pos.east(8);
        check(helper, network.getEntry(address) == null, () -> "test needs an unused pub address");
        try {
            var grate = hearth(helper, pos, "Old Pub");
            network.unregisterByPos(dimension, pos);
            network.register(address, dimension, other, true);
            DiagonAlleyEvents.syncHearth(level, pos);
            check(helper, !grate.isRegistered() && !grate.isEnabled() && network.findByPos(dimension, pos) == null,
                    () -> "the pub took an occupied address");
            network.unregisterByPos(dimension, other);
            DiagonAlleyEvents.syncHearth(level, pos);
            check(helper, grate.isRegistered() && grate.isEnabled() && address.equals(grate.getNetworkAddress()),
                    () -> "pub registration did not recover");
            network.setEnabled(address, false);
            DiagonAlleyEvents.syncHearth(level, pos);
            check(helper, !grate.isEnabled() && grate.isRegistered(), () -> "chunk load reopened a sealed grate");
        } finally {
            network.unregisterByPos(dimension, pos);
            network.unregisterByPos(dimension, other);
        }
        helper.succeed();
    }

    private static void fireWaits(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        String name = "Testhearth Waits " + suffix(helper);
        BlockPos pos = site(helper, 3, 3);
        FlooGrateBlockEntity grate = hearth(helper, pos, name);
        ServerPlayer reader = WizardTestSupport.placeMockPlayer(helper, "slow_reader");
        WizardTestSupport.atEnd(helper, () -> {
            FlooNetworkManager.get(level).unregister(name);
            WizardTestSupport.retire(helper, reader);
        });
        reader.teleportTo(pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5);
        grate.recheck(level, level.getBlockState(pos));
        level.setBlock(pos, level.getBlockState(pos).setValue(FlooGrateBlock.FUEL, true).setValue(FlooGrateBlock.FIRE, HearthFire.WARM), 3);
        check(helper, grate.throwPinch(level), () -> "setup: the fire did not turn green");
        for (int i = 0; i < 20 * 120; i++) {
            FlooGrateBlockEntity.serverTick(level, pos, level.getBlockState(pos), grate);
        }
        check(helper, fire(level, pos) == HearthFire.FLOO, () -> "the fire turned ordinary under a player");
        reader.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 20.5);
        for (int i = 0; i < 40; i++) {
            FlooGrateBlockEntity.serverTick(level, pos, level.getBlockState(pos), grate);
        }
        check(helper, fire(level, pos) == HearthFire.WARM, () -> "the fire stays green with nobody in it");
        helper.succeed();
    }

    private static void turnedPub(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StructureTemplate pub = level.getStructureManager().get(
                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "diagon_alley/leaky_cauldron/a")).orElseThrow();
        BlockPos origin = site(helper, 0, 0).above(60);
        WizardTestSupport.forceChunksAt(level, origin.offset(-32, 0, -32), origin.offset(32, 0, 32));
        WizardTestSupport.atEnd(helper, () -> BlockPos.betweenClosedStream(origin.offset(-27, 0, -27), origin.offset(27, 27, 27))
                .forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16)));
        for (Rotation rotation : Rotation.values()) {
            BlockPos.betweenClosedStream(origin.offset(-27, 0, -27), origin.offset(27, 27, 27))
                    .forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16));
            var settings = new StructurePlaceSettings().setRotation(rotation).setIgnoreEntities(true);
            pub.placeInWorld(level, origin, origin, settings, level.getRandom(), 2);
            BlockPos spot = origin.offset(StructureTemplate.transform(new BlockPos(5, 1, 1),
                    net.minecraft.world.level.block.Mirror.NONE, rotation, BlockPos.ZERO));
            check(helper, level.getBlockEntity(spot) instanceof FlooGrateBlockEntity be
                    && be.recheck(level, level.getBlockState(spot)), () -> "pub turned " + rotation + ": no finished hearth");
            FlooGrateBlockEntity grate = (FlooGrateBlockEntity) level.getBlockEntity(spot);
            var facing = level.getBlockState(spot).getValue(FlooGrateBlock.FACING);
            level.setBlock(spot, level.getBlockState(spot).setValue(FlooGrateBlock.FACING, facing.getOpposite()), 2);
            check(helper, !grate.recheck(level, level.getBlockState(spot)), () -> "a grate nobody registered turned by itself");
            grate.setRegistered(true);
            check(helper, at.koopro.wizardsandbeasts.floo.FlooHearths.arrivalSpot(level, spot) != null,
                    () -> "pub turned " + rotation + ": nobody can arrive at a hearth nobody has been near");
            check(helper, grate.recheck(level, level.getBlockState(spot))
                    && level.getBlockState(spot).getValue(FlooGrateBlock.FACING) == facing, () -> "the old pub's grate still faces a wall");
            grate.setRegistered(false);
        }
        helper.succeed();
    }

    private static void villageHearth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FlooNetworkManager network = FlooNetworkManager.get(level);
        check(helper, network.getEntry(VillageHearth.ADDRESS) == null, () -> "test needs an unused village address");
        StructureTemplate street = level.getStructureManager().get(VillageHearth.STREET).orElseThrow();
        BlockPos origin = site(helper, 0, 0).above(60);
        StructurePlaceSettings settings = new StructurePlaceSettings();
        var box = street.getBoundingBox(settings, origin);
        WizardTestSupport.forceChunksAt(level, new BlockPos(box.minX(), box.minY(), box.minZ()),
                new BlockPos(box.maxX(), box.maxY(), box.maxZ()));
        WizardTestSupport.atEnd(helper, () -> {
            network.unregister(VillageHearth.ADDRESS);
            BlockPos.betweenClosedStream(box).forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16));
        });
        placeOnClearGround(level, street, origin, settings);
        BlockPos grate = origin.offset(VillageHearth.GRATE);
        BlockPos fire = origin.offset(VillageHearth.CAMPFIRE);
        // The fireplace of a village from before: one block wide, with a campfire in it.
        BlockPos.betweenClosedStream(origin.offset(18, 2, 2), origin.offset(22, 4, 3))
                .forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
        BlockPos.betweenClosedStream(origin.offset(18, 5, 2), origin.offset(22, 5, 2))
                .forEach(pos -> level.setBlock(pos, Blocks.SPRUCE_PLANKS.defaultBlockState(), 2));
        level.setBlock(fire, Blocks.CAMPFIRE.defaultBlockState(), 2);
        level.setBlock(grate.above(), Blocks.BARREL.defaultBlockState(), 2);

        VillageHearth.settle(level, origin, Rotation.NONE);
        check(helper, level.getBlockState(fire).is(Blocks.CAMPFIRE) && level.getBlockState(grate.above()).is(Blocks.BARREL)
                && network.getEntry(VillageHearth.ADDRESS) == null, () -> "a player's barrel by the fire was built over");

        level.setBlock(grate.above(), Blocks.AIR.defaultBlockState(), 2);
        VillageHearth.settle(level, origin, Rotation.NONE);
        check(helper, level.getBlockEntity(grate) instanceof FlooGrateBlockEntity be && be.recheck(level, level.getBlockState(grate))
                && be.style().map(Identifier::getPath).orElse("none").equals("cottage"),
                () -> "no finished hearth stands in the Three Broomsticks: " + level.getBlockState(grate));
        var entry = network.getEntry(VillageHearth.ADDRESS);
        check(helper, entry != null && entry.isLandmark() && entry.blockPos().equals(grate), () -> "the hearth is registered as " + entry);
        helper.succeed();
    }

    /**
     * Places a template where earlier scenarios may have left blocks: a template writes nothing where it says nothing,
     * and a stage left standing in front of a wall pushed a portrait off it (seen 2026-12-23).
     */
    private static void placeOnClearGround(ServerLevel level, StructureTemplate template, BlockPos at,
                                           StructurePlaceSettings settings) {
        var box = template.getBoundingBox(settings, at);
        BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())
                .forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
        template.placeInWorld(level, at, at, settings, level.getRandom(), 2);
    }

    /** Grate offsets in each generated template and the style each must read as (tools/floo_hearths.py placed them). */
    private static void templatesHoldRealHearths(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        record Expect(String template, BlockPos grate, String style) {}
        java.util.List<Expect> expects = java.util.List.of(
                new Expect("diagon_alley/leaky_cauldron/a", new BlockPos(5, 1, 1), "cottage"),
                new Expect("showcase/magic/a", new BlockPos(5, 1, 1), "castle"),
                new Expect("showcase/magic/a", new BlockPos(13, 1, 1), "atrium"),
                new Expect("showcase/magic/a", new BlockPos(20, 1, 1), "shop"));
        BlockPos origin = site(helper, 0, 0).above(60);
        // Clear of the pub, 26 high with its chimney: its walls would otherwise cut into the hall's portraits.
        BlockPos hallOrigin = origin.above(32);
        String placedTemplate = "";
        for (Expect e : expects) {
            BlockPos base = e.template().startsWith("showcase/") ? hallOrigin : origin;
            if (!e.template().equals(placedTemplate)) {
                var template = level.getStructureManager()
                        .get(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, e.template()));
                check(helper, template.isPresent(), () -> "no template " + e.template());
                placeOnClearGround(level, template.get(), base, ShowcasePlacement.settings());
                placedTemplate = e.template();
            }
            BlockPos spot = base.offset(e.grate());
            check(helper, level.getBlockState(spot).is(at.koopro.wizardsandbeasts.registry.ModBlocks.FLOO_GRATE.get()),
                    () -> e.template() + ": no grate at " + e.grate() + " but " + level.getBlockState(spot));
            FlooGrateBlockEntity be = (FlooGrateBlockEntity) level.getBlockEntity(spot);
            check(helper, be != null && be.recheck(level, level.getBlockState(spot)),
                    () -> e.template() + ": the hearth at " + e.grate() + " is not a finished build");
            String style = be.style().map(Identifier::getPath).orElse("none");
            check(helper, style.equals(e.style()),
                    () -> e.template() + ": the hearth at " + e.grate() + " reads as " + style + ", not " + e.style());
        }
        var hall = level.getStructureManager().get(Identifier.fromNamespaceAndPath(
                WizardsAndBeastsMod.MODID, "showcase/magic/a")).orElseThrow();
        var rotated = hallOrigin.above(24);
        var settings = ShowcasePlacement.settings().setRotation(Rotation.CLOCKWISE_90);
        placeOnClearGround(level, hall, rotated, settings);
        for (BlockPos corner : List.of(hallOrigin, rotated)) {
            var paintings = level.getEntitiesOfClass(Painting.class,
                    AABB.encapsulatingFullBlocks(corner.offset(-32, 0, -32), corner.offset(32, 16, 32)));
            check(helper, paintings.size() == 8, () -> "expected eight portraits, found " + paintings.size());
            for (Painting painting : paintings) {
                check(helper, painting.survives(), () -> "unsupported portrait at " + painting.getPos());
                painting.discard();
            }
        }
        helper.succeed();
    }
}
