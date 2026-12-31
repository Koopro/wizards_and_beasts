package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.diagon.DiagonArchwayBlock;
import at.koopro.wizardsandbeasts.diagon.DiagonArchwayMovingBlock;
import at.koopro.wizardsandbeasts.azkaban.structure.OnePerWorldPlacement;
import at.koopro.wizardsandbeasts.item.wand.WandItem;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/**
 * The wall behind the Leaky Cauldron, as the yard builds it: five bricks wide and six high under a rounded crown, the
 * key three up in the middle. A wand on the key opens every brick of the arch; with nobody standing in it, the arch
 * closes again and every brick is resting wall once more. Built high, clear of the arenas below (isolation by height).
 */
public final class DiagonWallTests {

    private static final int HEIGHT = 250;
    /** Opening, standing open, and the closing animation, with room to spare. */
    private static final int CLOSED_BY = 160 + 32 + 60;

    private DiagonWallTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("diagon_wall_opens_to_a_wand_and_closes_behind",
                "diagon: a wand on the key opens the whole arch, which closes again when nobody stands in it",
                DiagonWallTests::opensAndCloses, CLOSED_BY + 100);
        tests.addAlone("diagon_wall_open_without_a_start_time_still_closes",
                "diagon: an arch saved open with no changed_at (placed, or from old data) closes when nobody is in it",
                DiagonWallTests::openWithoutStartTimeCloses, CLOSED_BY + 100);
        tests.addAlone("diagon_wall_who_opens_it",
                "diagon: a knock opens for the wandless only; a wand opens on the key or the brick over it and never casts at the rest",
                DiagonWallTests::whoOpensTheWall, 100);
        tests.addAlone("diagon_marble_is_no_ministry",
                "diagon: marble underfoot asks for Ministry papers in the open world, never in the Alley",
                DiagonWallTests::marbleIsNoMinistry, 100);
        tests.addAlone("diagon_pub_stands_near_a_new_spawn",
                "diagon: a new world puts the pub 17 to 29 chunks from its spawn; an older one keeps the place it had",
                DiagonWallTests::pubNearANewSpawn, 100);
    }

    /** Fortescue's floor is Ministry marble: the same slab laid in both worlds is premises in only one. */
    private static void marbleIsNoMinistry(GameTestHelper helper) {
        net.minecraft.server.level.ServerLevel here = helper.getLevel();
        WizardTestSupport.forceChunks(helper, new BlockPos(0, HEIGHT, 0), new BlockPos(12, HEIGHT, 12));
        BlockPos floor = helper.absolutePos(new BlockPos(6, HEIGHT, 6));
        try {
            slab(here, floor, marble());
            check(helper, at.koopro.wizardsandbeasts.ministry.licence.MinistryLicenceEvents.onPremises(
                    here.dimension(), here, floor), () -> "a Ministry built in the open world no longer asks for papers");
            check(helper, !at.koopro.wizardsandbeasts.ministry.licence.MinistryLicenceEvents.onPremises(
                            at.koopro.wizardsandbeasts.diagon.DiagonAlley.LEVEL, here, floor),
                    () -> "a shop floor in Diagon Alley was taken for the Ministry");
            helper.succeed();
        } finally {
            slab(here, floor, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        }
    }

    private static BlockState marble() {
        return BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(
                "wizards_and_beasts", "ministry_checkered_marble")).defaultBlockState();
    }

    private static void slab(net.minecraft.server.level.ServerLevel level, BlockPos centre, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-5, -1, -5), centre.offset(5, -1, 5))) {
            level.setBlock(pos, state, 2);
        }
    }

    /** One arch, set back to rest between tries. */
    private static void whoOpensTheWall(GameTestHelper helper) {
        int base = HEIGHT - 40;
        BlockPos key = new BlockPos(2, base + 2, 2);
        BlockPos over = key.above();
        BlockPos corner = new BlockPos(2, base, 0);
        WizardTestSupport.forceChunks(helper, new BlockPos(0, base, 0), new BlockPos(4, base + 6, 4));
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "DiagonKnocker", GameType.SURVIVAL);
        try {
            WizardTestSupport.parkAtOrigin(helper, player);
            ItemStack wand = BuiltInRegistries.ITEM.stream().filter(item -> item instanceof WandItem).findFirst()
                    .map(ItemStack::new).orElse(ItemStack.EMPTY);

            rest(helper, base, key);
            knock(helper, corner, player);
            check(helper, isOpen(helper, key) && isOpen(helper, corner), () -> "nobody opened to a wandless knock");

            rest(helper, base, key);
            player.getInventory().setItem(20, wand.copy());
            knock(helper, key, player);
            check(helper, !isOpen(helper, key), () -> "the wall opened to a knock from someone with a wand");

            player.setItemInHand(InteractionHand.MAIN_HAND, wand);
            check(helper, tap(helper, corner, player).consumesAction(), () -> "a wand on the wrong brick went on to cast");
            check(helper, !isOpen(helper, key), () -> "the wall opened to the wrong brick");
            tap(helper, over, player);
            check(helper, isOpen(helper, key) && isOpen(helper, corner), () -> "the brick over the key did not open it");

            rest(helper, base, key);
            BlockPos at = helper.absolutePos(corner);
            helper.getLevel().getBlockState(at).useItemOn(wand, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(at), Direction.EAST, at, false));
            check(helper, isOpen(helper, key) && isOpen(helper, corner), () -> "a wand from the alley side did not open it");
            for (BlockPos brick : arch(base)) {
                helper.setBlock(brick, net.minecraft.world.level.block.Blocks.AIR);
            }
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, player);
        }
    }

    private static void rest(GameTestHelper helper, int base, BlockPos key) {
        for (BlockPos brick : arch(base)) {
            helper.setBlock(brick, ModBlocks.DIAGON_ARCHWAY.get().defaultBlockState()
                    .setValue(DiagonArchwayBlock.KEY, brick.equals(key)));
        }
    }

    private static boolean isOpen(GameTestHelper helper, BlockPos brick) {
        BlockState state = helper.getBlockState(brick);
        return state.is(ModBlocks.DIAGON_ARCHWAY_MOVING.get()) && state.getValue(DiagonArchwayMovingBlock.OPEN);
    }

    private static BlockHitResult hit(BlockPos at) {
        return new BlockHitResult(Vec3.atCenterOf(at), Direction.WEST, at, false);
    }

    private static void knock(GameTestHelper helper, BlockPos brick, ServerPlayer player) {
        BlockPos at = helper.absolutePos(brick);
        helper.getLevel().getBlockState(at).useWithoutItem(helper.getLevel(), player, hit(at));
    }

    private static net.minecraft.world.InteractionResult tap(GameTestHelper helper, BlockPos brick, ServerPlayer player) {
        BlockPos at = helper.absolutePos(brick);
        return helper.getLevel().getBlockState(at).useItemOn(player.getMainHandItem(), helper.getLevel(), player,
                InteractionHand.MAIN_HAND, hit(at));
    }

    /** The arch's bricks, test-relative: the wall runs along z at x 2. */
    private static List<BlockPos> arch() {
        return arch(HEIGHT);
    }

    private static List<BlockPos> arch(int base) {
        List<BlockPos> bricks = new ArrayList<>();
        for (int z = 0; z < 5; z++) {
            for (int y = 0; y < 6; y++) {
                if ((y == 4 && (z == 0 || z == 4)) || (y == 5 && z != 2)) {
                    continue;
                }
                bricks.add(new BlockPos(2, base + y, z));
            }
        }
        return bricks;
    }

    private static void pubNearANewSpawn(GameTestHelper helper) {
        var level = helper.getLevel().getServer().overworld();
        var state = level.getChunkSource().getGeneratorState();
        var set = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET)
                .getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("wizards_and_beasts", "leaky_cauldron"));
        check(helper, set != null && set.placement() instanceof OnePerWorldPlacement, () -> "no pub placement: " + set);
        var near = ((OnePerWorldPlacement) set.placement()).nearSpawn();
        check(helper, near.isPresent(), () -> "the pub's placement lost its near_spawn band");
        var ground = net.minecraft.core.HolderSet.direct(level.getNoiseBiome(0, 16, 0));
        var far = new OnePerWorldPlacement.Band(32, 80);
        OnePerWorldPlacement asItWas = placement(ground, far, java.util.Optional.empty());
        OnePerWorldPlacement pub = placement(ground, far, near);
        check(helper, pub.target(state).equals(asItWas.target(state)), () -> "an older world's pub moved from "
                + asItWas.target(state) + " to " + pub.target(state));
        pub.useNearSpawn(true);
        var centre = new net.minecraft.world.level.ChunkPos(state.randomState().sampler().findSpawnPosition());
        double chunks = Math.sqrt(centre.distanceSquared(pub.target(state)));
        check(helper, chunks >= near.get().min() - 1 && chunks <= near.get().max() + 1,
                () -> "a new world's pub is " + chunks + " chunks from its spawn");
        pub.useNearSpawn(false);
        check(helper, pub.target(state).equals(asItWas.target(state)), () -> "the old place was not kept");
        helper.succeed();
    }

    private static OnePerWorldPlacement placement(net.minecraft.core.HolderSet<net.minecraft.world.level.biome.Biome> ground,
                                                  OnePerWorldPlacement.Band band,
                                                  java.util.Optional<OnePerWorldPlacement.Band> near) {
        return new OnePerWorldPlacement(net.minecraft.core.Vec3i.ZERO,
                net.minecraft.world.level.levelgen.structure.placement.StructurePlacement.FrequencyReductionMethod.DEFAULT,
                1f, 70312459, java.util.Optional.empty(), ground, band, near);
    }

    private static void opensAndCloses(GameTestHelper helper) {
        BlockPos key = new BlockPos(2, HEIGHT + 2, 2);
        WizardTestSupport.forceChunks(helper, new BlockPos(0, HEIGHT, 0), new BlockPos(4, HEIGHT + 6, 4));
        for (BlockPos brick : arch()) {
            helper.setBlock(brick, ModBlocks.DIAGON_ARCHWAY.get().defaultBlockState()
                    .setValue(DiagonArchwayBlock.KEY, brick.equals(key)));
        }
        ServerPlayer wizard = WizardTestSupport.placeMockPlayer(helper, "DiagonTapper", GameType.SURVIVAL);
        WizardTestSupport.parkAtOrigin(helper, wizard);
        ItemStack wand = BuiltInRegistries.ITEM.stream().filter(item -> item instanceof WandItem).findFirst()
                .map(ItemStack::new).orElse(ItemStack.EMPTY);
        check(helper, !wand.isEmpty(), () -> "no wand item is registered");
        wizard.setItemInHand(InteractionHand.MAIN_HAND, wand);
        helper.startSequence()
                .thenExecute(() -> {
                    BlockPos at = helper.absolutePos(key);
                    BlockState state = helper.getLevel().getBlockState(at);
                    state.useItemOn(wand, helper.getLevel(), wizard, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(at), Direction.WEST, at, false));
                    for (BlockPos brick : arch()) {
                        BlockState now = helper.getBlockState(brick);
                        check(helper, now.is(ModBlocks.DIAGON_ARCHWAY_MOVING.get())
                                        && now.getValue(DiagonArchwayMovingBlock.OPEN),
                                () -> "the brick at " + brick + " did not open: " + now);
                    }
                })
                .thenExecuteAfter(CLOSED_BY, () -> {
                    for (BlockPos brick : arch()) {
                        BlockState now = helper.getBlockState(brick);
                        check(helper, now.is(ModBlocks.DIAGON_ARCHWAY.get()),
                                () -> "the brick at " + brick + " is not resting wall again: " + now);
                    }
                    check(helper, helper.getBlockState(key).getValue(DiagonArchwayBlock.KEY),
                            () -> "the key brick lost its key after closing");
                })
                .thenExecute(() -> WizardTestSupport.retire(helper, wizard))
                .thenSucceed();
    }

    /**
     * Bricks that are open with no opening time on record: {@code changed_at} absent, so it reads as the
     * never-set sentinel. The close check once subtracted from that sentinel, overflowed negative, and read
     * "opened a moment ago" forever, so such an arch never closed.
     */
    private static void openWithoutStartTimeCloses(GameTestHelper helper) {
        int base = HEIGHT - 20;
        BlockPos key = new BlockPos(2, base + 2, 2);
        WizardTestSupport.forceChunks(helper, new BlockPos(0, base, 0), new BlockPos(4, base + 6, 4));
        for (BlockPos brick : arch(base)) {
            helper.setBlock(brick, ModBlocks.DIAGON_ARCHWAY_MOVING.get().defaultBlockState()
                    .setValue(DiagonArchwayMovingBlock.OPEN, true)
                    .setValue(DiagonArchwayMovingBlock.KEY, brick.equals(key)));
        }
        helper.startSequence()
                .thenExecuteAfter(CLOSED_BY, () -> {
                    for (BlockPos brick : arch(base)) {
                        BlockState now = helper.getBlockState(brick);
                        check(helper, now.is(ModBlocks.DIAGON_ARCHWAY.get()),
                                () -> "the brick at " + brick + " is still not resting wall: " + now);
                    }
                })
                .thenSucceed();
    }
}
