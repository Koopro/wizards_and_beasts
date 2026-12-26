package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.registry.WandItemRegistry;
import at.koopro.wizardsandbeasts.registry.WoodSet;
import at.koopro.wizardsandbeasts.wand.WandComponents;
import at.koopro.wizardsandbeasts.wand.bench.BenchMaking;
import at.koopro.wizardsandbeasts.wand.bench.WandmakersBenchBlockEntity;
import at.koopro.wizardsandbeasts.wand.gui.WandmakersBenchMenu;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.item.ItemResource;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/**
 * Wandwood under a tool, as a player works it: an axe strips it, and a blank held to it takes its wood. Both go
 * through data the loader has to find (a NeoForge data map, a block tag), which a check of the files cannot show.
 */
public final class WandwoodWorkTests {

    private static final BlockPos LOG = new BlockPos(2, 18, 2);

    private WandwoodWorkTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("wandwood_strips_with_an_axe",
                "wandwood: an axe strips the log and the wood of every species, and the block keeps its axis",
                WandwoodWorkTests::strips);
        tests.add("wandwood_shapes_a_blank",
                "wandwood: a blank held to a log of any species, stripped or not, starts the carve and ends with that wood",
                WandwoodWorkTests::shapes);
        tests.add("wandwood_is_carved_at_the_bench",
                "wandwood: the bench refuses a log in its bark, carves every stripped one into a blank of its wood, and is "
                        + "then ready to turn it",
                WandwoodWorkTests::carvedAtTheBench);
    }

    private static void strips(GameTestHelper helper) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "Woodcutter");
        try {
            for (WoodSet set : ModBlocks.ALL_WOOD_SETS) {
                strip(helper, player, set.log().get(), set.strippedLog().get());
                strip(helper, player, set.wood().get(), set.strippedWood().get());
            }
            helper.succeed();
        } finally {
            helper.setBlock(LOG, Blocks.AIR);
            WizardTestSupport.retire(helper, player);
        }
    }

    private static void strip(GameTestHelper helper, ServerPlayer player, Block from, Block to) {
        helper.setBlock(LOG, from.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        player.setItemInHand(InteractionHand.MAIN_HAND, axe);
        axe.getItem().useOn(click(helper, player, axe));
        BlockState now = helper.getBlockState(LOG);
        check(helper, now.is(to), () -> "an axe on " + from + " left " + now);
        check(helper, now.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X, () -> from + " lost its axis: " + now);
    }

    private static void shapes(GameTestHelper helper) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "Carver");
        try {
            for (WoodSet set : ModBlocks.ALL_WOOD_SETS) {
                shape(helper, player, set.log().get(), set.name());
                shape(helper, player, set.strippedLog().get(), set.name());
            }
            shape(helper, player, Blocks.OAK_LOG, "rowan");
            helper.succeed();
        } finally {
            helper.setBlock(LOG, Blocks.AIR);
            WizardTestSupport.retire(helper, player);
        }
    }

    private static void shape(GameTestHelper helper, ServerPlayer player, Block log, String wood) {
        helper.setBlock(LOG, log);
        Vec3 centre = Vec3.atCenterOf(helper.absolutePos(LOG));
        player.teleportTo(centre.x, centre.y - player.getEyeHeight(), centre.z - 2.0);
        player.lookAt(EntityAnchorArgument.Anchor.EYES, centre);
        ItemStack blank = new ItemStack(WandItemRegistry.WAND_BLANK.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, blank);
        blank.getItem().useOn(click(helper, player, blank));
        check(helper, player.isUsingItem(), () -> "a blank on " + log + " started no carve");
        ItemStack shaped = blank.finishUsingItem(helper.getLevel(), player);
        player.stopUsingItem();
        Identifier got = WandComponents.getWood(shaped);
        check(helper, got != null && got.getPath().equals(wood), () -> "a blank on " + log + " took " + got + ", not " + wood);
    }

    private static void carvedAtTheBench(GameTestHelper helper) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "BenchCarver");
        try {
            helper.setBlock(LOG, ModBlocks.WANDMAKERS_BENCH.get());
            BlockPos pos = helper.absolutePos(LOG);
            player.teleportTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
            WandmakersBenchBlockEntity bench = (WandmakersBenchBlockEntity) helper.getLevel().getBlockEntity(pos);
            WandmakersBenchMenu menu = new WandmakersBenchMenu(1, player.getInventory(), bench);
            for (WoodSet set : ModBlocks.ALL_WOOD_SETS) {
                ItemStack barked = new ItemStack(set.log().get());
                check(helper, menu.getSlot(0).mayPlace(barked), () -> "the bench does not take " + barked);
                bench.getInventory().set(0, ItemResource.of(barked), 1);
                check(helper, BenchMaking.begin(bench, player) == BenchMaking.Status.BARK && bench.slot(0).is(barked.getItem()),
                        () -> set.name() + " in its bark left " + bench.slot(0));
                bench.getInventory().set(0, ItemResource.of(new ItemStack(set.strippedLog().get())), 1);
                check(helper, BenchMaking.begin(bench, player) == BenchMaking.Status.CARVE,
                        () -> "stripped " + set.name() + " was not carved: " + bench.slot(0));
                ItemStack blank = bench.slot(0);
                Identifier wood = WandComponents.getWood(blank);
                check(helper, blank.is(WandItemRegistry.WAND_BLANK.get()) && wood != null && wood.getPath().equals(set.name()),
                        () -> "stripped " + set.name() + " became " + blank + " of " + wood);
                check(helper, BenchMaking.next(bench, player).status() == BenchMaking.Status.READY,
                        () -> "the bench cannot turn a blank of " + set.name());
            }
            check(helper, !menu.getSlot(0).mayPlace(new ItemStack(Items.STONE)), () -> "the bench took a stone for a log");
            bench.getInventory().set(0, ItemResource.EMPTY, 0);
            helper.succeed();
        } finally {
            helper.setBlock(LOG, Blocks.AIR);
            WizardTestSupport.retire(helper, player);
        }
    }

    private static UseOnContext click(GameTestHelper helper, ServerPlayer player, ItemStack stack) {
        BlockPos pos = helper.absolutePos(LOG);
        return new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
    }
}
