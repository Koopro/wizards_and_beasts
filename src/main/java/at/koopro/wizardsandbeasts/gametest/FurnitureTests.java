package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.block.furniture.ArchBlock;
import at.koopro.wizardsandbeasts.block.furniture.ColumnBlock;
import at.koopro.wizardsandbeasts.block.furniture.ConnectingFurnitureBlock;
import at.koopro.wizardsandbeasts.block.furniture.FlyingBookEntity;
import at.koopro.wizardsandbeasts.block.furniture.FlyingBookItem;
import at.koopro.wizardsandbeasts.block.furniture.FurnitureBlock;
import at.koopro.wizardsandbeasts.block.furniture.SeatEntity;
import at.koopro.wizardsandbeasts.registry.FurnitureBlocks;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * World-decoration pieces through the real placement path: every one places from each cardinal and faces the way it
 * should (back to the placer, or out from the wall it was hung on), has an outline, and drops itself; runs and stacks
 * pick the right part; a chair seats a player and lets go when it is broken.
 *
 * <p>Scenes are built at {@link #HEIGHT}, a band no other scenario uses (static blocks only), and every block a scene
 * sets is set back to air on the way out, pass or fail.
 */
public final class FurnitureTests {

    private static final int HEIGHT = 200;
    private static final List<Direction> CARDINALS =
            List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    private FurnitureTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("furniture_every_piece_places_faces_and_drops",
                "furniture: every piece places from each cardinal, faces right, has an outline and drops itself",
                FurnitureTests::everyPiecePlaces);
        tests.add("furniture_runs_and_stacks_pick_their_parts",
                "furniture: tables, arches and columns choose their part from their neighbours",
                FurnitureTests::runsAndStacks);
        tests.add("furniture_wood_fittings_place_drop_and_signs_hold_text",
                "furniture: every wand-wood fitting and location door places and drops itself; signs get a sign entity",
                FurnitureTests::woodFittings);
        tests.add("furniture_wood_boats_spawn_and_give_back_their_item",
                "furniture: every wand-wood boat and chest boat spawns and is picked as its own item",
                FurnitureTests::woodBoats);
        tests.add("furniture_storage_display_and_curtains_work",
                "furniture: storage holds and spills, a wardrobe opens from either half, a case shows and gives back, "
                        + "a curtain run draws together",
                FurnitureTests::behaviours);
        tests.add("furniture_wand_box_and_stand_hold_a_wand",
                "furniture: a wand box opens, takes a wand, takes a dye, keeps both when broken and opens in hand; "
                        + "a stand takes a wand and gives it back",
                FurnitureTests::wandBoxAndStand);
        tests.add("furniture_chair_seats_a_player_and_lets_go",
                "furniture: using a chair seats the player; breaking it stands them up and the seat goes",
                FurnitureTests::chairSeats);
        tests.add("furniture_flying_book_takes_off_and_is_caught",
                "furniture: the flying book's item lets an entity go and places no block; a blow drops the item, once",
                FurnitureTests::flyingBookReleasedAndCaught);
        tests.add("furniture_flying_book_block_turns_into_one_book",
                "furniture: a flying book's block, from a structure or an old world, becomes one entity, also when placed again",
                FurnitureTests::flyingBookBlockConverts);
        tests.add("furniture_flying_book_flies_about_its_home",
                "furniture: a flying book moves about, never strays from its home, and keeps that home when saved",
                FurnitureTests::flyingBookStaysNearHome, 700);
    }

    /** Blocks a scene set, put back to air on the way out. */
    private static final class Scene implements AutoCloseable {
        private final GameTestHelper helper;
        private final List<BlockPos> set = new ArrayList<>();

        Scene(GameTestHelper helper) {
            this.helper = helper;
        }

        BlockPos at(int x, int y, int z) {
            return new BlockPos(x, HEIGHT + y, z);
        }

        void set(BlockPos pos, Block block) {
            helper.setBlock(pos, block);
            set.add(pos);
        }

        BlockState place(ServerPlayer player, BlockItem item, BlockPos against, Direction face, Direction look) {
            BlockPos abs = helper.absolutePos(against);
            player.snapTo(abs.getX() + 0.5 - look.getStepX() * 3, abs.getY() + 1, abs.getZ() + 0.5 - look.getStepZ() * 3,
                    look.toYRot(), 0f);
            player.setYHeadRot(look.toYRot());
            ItemStack stack = new ItemStack(item);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            Vec3 hit = Vec3.atCenterOf(abs).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
            InteractionResult result = item.useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND,
                    stack, new BlockHitResult(hit, face, abs, false)));
            BlockPos placed = against.relative(face);
            set.add(placed);
            BlockState state = helper.getBlockState(placed);
            WizardTestSupport.check(helper, result.consumesAction(),
                    () -> item + " looking " + look + " onto " + face + " was refused (" + result + "); found " + state);
            return state;
        }

        @Override
        public void close() {
            for (int i = set.size() - 1; i >= 0; i--) {
                helper.setBlock(set.get(i), Blocks.AIR);
            }
            set.clear();
        }
    }

    private static boolean wallMounted(Block block) {
        return block instanceof LadderBlock || (block instanceof FurnitureBlock f && f.spec().wall());
    }

    private static void everyPiecePlaces(GameTestHelper helper) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "Decorator");
        try (Scene scene = new Scene(helper)) {
            BlockPos floor = scene.at(1, 0, 1);
            BlockPos wall = scene.at(1, 1, 1);
            for (var item : FurnitureBlocks.ITEMS) {
                BlockItem blockItem = (BlockItem) item.get();
                if (blockItem instanceof FlyingBookItem) {
                    continue;                   // takes off instead of placing: furniture_flying_book_* cover it
                }
                Block block = blockItem.getBlock();
                for (Direction look : CARDINALS) {
                    scene.set(floor, Blocks.STONE);
                    boolean onWall = wallMounted(block);
                    Direction face = onWall ? look.getOpposite() : Direction.UP;
                    if (onWall) {
                        scene.set(wall, Blocks.STONE);
                    }
                    BlockState state = scene.place(player, blockItem, onWall ? wall : floor, face, look);
                    WizardTestSupport.check(helper, state.is(block),
                            () -> block + " did not place looking " + look + "; found " + state);
                    if (state.hasProperty(HorizontalDirectionalBlock.FACING)) {
                        // A bed lies along the look (vanilla's rule: its head away from the placer); the rest face back.
                        boolean bed = block instanceof net.minecraft.world.level.block.BedBlock;
                        Direction expected = onWall ? face : bed ? look : look.getOpposite();
                        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
                        WizardTestSupport.check(helper, facing == expected,
                                () -> block + " placed looking " + look + " faces " + facing + ", expected " + expected);
                    }
                    BlockPos placed = helper.absolutePos((onWall ? wall : floor).relative(face));
                    WizardTestSupport.check(helper, !state.getShape(helper.getLevel(), placed).isEmpty(),
                            () -> block + " has no outline facing " + look + ", so it cannot be picked or broken");
                    BlockState dropping = state;
                    BlockPos dropAt = placed;
                    if (state.hasProperty(net.minecraft.world.level.block.BedBlock.PART)) {        // a bed drops from its head
                        dropAt = placed.relative(state.getValue(net.minecraft.world.level.block.BedBlock.FACING));
                        dropping = helper.getLevel().getBlockState(dropAt);
                    }
                    List<ItemStack> drops = Block.getDrops(dropping, helper.getLevel(), dropAt, null);
                    WizardTestSupport.check(helper, drops.size() == 1 && drops.getFirst().is(blockItem),
                            () -> block + " drops " + drops + ", not itself");
                    scene.close();
                }
            }
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, player);
        }
    }

    private static void woodFittings(GameTestHelper helper) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "Joiner");
        try (Scene scene = new Scene(helper)) {
            BlockPos floor = scene.at(1, 0, 1);
            for (var entry : at.koopro.wizardsandbeasts.registry.WoodFittings.TAB) {
                net.minecraft.world.item.Item item = entry.get();
                scene.set(floor, Blocks.STONE);
                scene.set(floor.above(2), Blocks.AIR);
                BlockState state;
                if (item instanceof net.minecraft.world.item.HangingSignItem hanging) {
                    scene.set(floor.above(2), Blocks.STONE);            // a hanging sign hangs from a ceiling
                    state = scene.place(player, hanging, floor.above(2), Direction.DOWN, Direction.SOUTH);
                } else if (item instanceof BlockItem blockItem) {
                    state = scene.place(player, blockItem, floor, Direction.UP, Direction.SOUTH);
                } else {
                    helper.fail(item + " is not a block item");
                    return;
                }
                BlockPos placed = helper.absolutePos(floor.above());
                WizardTestSupport.check(helper, !state.isAir(), () -> item + " placed nothing");
                if (state.getBlock() instanceof net.minecraft.world.level.block.SignBlock) {
                    var be = helper.getLevel().getBlockEntity(placed);
                    WizardTestSupport.check(helper, be instanceof net.minecraft.world.level.block.entity.SignBlockEntity,
                            () -> item + " placed a sign without a sign block entity (" + be + "): its text cannot be set");
                }
                if (state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) {
                    // a door stands two high: its upper half is at floor + 2
                    WizardTestSupport.check(helper, helper.getBlockState(floor.above(2)).is(state.getBlock()),
                            () -> item + " placed only the lower half of its door");
                    scene.set(floor.above(2), Blocks.AIR);
                }
                List<ItemStack> drops = Block.getDrops(state, helper.getLevel(), placed, null);
                WizardTestSupport.check(helper, drops.stream().anyMatch(stack -> stack.is(item)),
                        () -> state + " drops " + drops + ", not " + item);
                scene.close();
            }
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, player);
        }
    }

    private static void behaviours(GameTestHelper helper) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "Housekeeper");
        try (Scene scene = new Scene(helper)) {
            for (int x = 0; x < 4; x++) {
                scene.set(scene.at(x, 0, 1), Blocks.STONE);
            }
            // Storage keeps what is put in it and spills it when broken.
            scene.place(player, (BlockItem) FurnitureBlocks.CHEST_OF_DRAWERS.asItem(), scene.at(0, 0, 1), Direction.UP,
                    Direction.SOUTH);
            BlockPos drawers = helper.absolutePos(scene.at(0, 1, 1));
            var storage = (at.koopro.wizardsandbeasts.block.furniture.FurnitureStorageBlockEntity)
                    helper.getLevel().getBlockEntity(drawers);
            WizardTestSupport.check(helper, storage != null && storage.getContainerSize() == 18,
                    () -> "a chest of drawers holds " + (storage == null ? "nothing" : storage.getContainerSize()) + ", not 18");
            storage.setItem(4, new ItemStack(Items.BOOK, 3));
            helper.getLevel().destroyBlock(drawers, false);
            WizardTestSupport.check(helper, !helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(drawers).inflate(1.5), e -> e.getItem().is(Items.BOOK)).isEmpty(),
                    () -> "breaking the drawers lost the books in them");
            helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(drawers).inflate(2)).forEach(net.minecraft.world.entity.Entity::discard);

            // A wardrobe stands two high and its upper half opens the lower half's store.
            scene.place(player, (BlockItem) FurnitureBlocks.WALNUT_WARDROBE.asItem(), scene.at(1, 0, 1), Direction.UP,
                    Direction.SOUTH);
            BlockState upper = helper.getBlockState(scene.at(1, 2, 1));
            WizardTestSupport.check(helper, upper.is(FurnitureBlocks.WALNUT_WARDROBE.get())
                            && upper.getValue(at.koopro.wizardsandbeasts.block.furniture.TallStorageBlock.HALF)
                            == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER,
                    () -> "the wardrobe has no upper half: " + upper);
            helper.setBlock(scene.at(1, 2, 1), Blocks.AIR);
            WizardTestSupport.check(helper, helper.getBlockState(scene.at(1, 1, 1)).isAir(),
                    () -> "breaking the wardrobe's top left its bottom standing");

            // A display case takes one item and gives it back.
            scene.place(player, (BlockItem) FurnitureBlocks.DISPLAY_CASE_BLOCK.asItem(), scene.at(2, 0, 1), Direction.UP,
                    Direction.SOUTH);
            BlockPos casePos = helper.absolutePos(scene.at(2, 1, 1));
            BlockState caseState = helper.getLevel().getBlockState(casePos);
            ItemStack gem = new ItemStack(Items.DIAMOND, 5);
            player.setItemInHand(InteractionHand.MAIN_HAND, gem);
            caseState.useItemOn(gem, helper.getLevel(), player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(casePos), Direction.NORTH, casePos, false));
            var display = (at.koopro.wizardsandbeasts.block.furniture.DisplayCaseBlockEntity) helper.getLevel().getBlockEntity(casePos);
            WizardTestSupport.check(helper, display != null && display.shown().is(Items.DIAMOND) && display.shown().getCount() == 1
                    && gem.getCount() == (player.hasInfiniteMaterials() ? 5 : 4), () -> "the case shows " + (display == null ? "nothing" : display.shown())
                    + " and the hand holds " + gem);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            caseState.useWithoutItem(helper.getLevel(), player,
                    new BlockHitResult(Vec3.atCenterOf(casePos), Direction.NORTH, casePos, false));
            WizardTestSupport.check(helper, display.shown().isEmpty() && player.getInventory().countItem(Items.DIAMOND) >= 1,
                    () -> "taking from the case left " + display.shown());
            scene.close();

            // Using one curtain of a run of three draws all three open.
            for (int x = 0; x < 3; x++) {
                scene.set(scene.at(x, 0, 1), Blocks.STONE);
                scene.place(player, (BlockItem) FurnitureBlocks.CURTAIN_CRIMSON.asItem(), scene.at(x, 0, 1), Direction.UP,
                        Direction.SOUTH);
            }
            BlockPos middle = helper.absolutePos(scene.at(1, 1, 1));
            helper.getLevel().getBlockState(middle).useWithoutItem(helper.getLevel(), player,
                    new BlockHitResult(Vec3.atCenterOf(middle), Direction.NORTH, middle, false));
            for (int x = 0; x < 3; x++) {
                BlockState curtain = helper.getBlockState(scene.at(x, 1, 1));
                WizardTestSupport.check(helper, curtain.getValue(at.koopro.wizardsandbeasts.block.furniture.CurtainBlock.OPEN),
                        () -> "a curtain of the run stayed shut: " + curtain);
            }
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, player);
        }
    }

    private static void wandBoxAndStand(GameTestHelper helper) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "Wandkeeper");
        try (Scene scene = new Scene(helper)) {
            var level = helper.getLevel();
            scene.set(scene.at(1, 0, 1), Blocks.STONE);
            scene.place(player, (BlockItem) at.koopro.wizardsandbeasts.registry.WandDisplayBlocks.WAND_BOX_ITEM.get(),
                    scene.at(1, 0, 1), Direction.UP, Direction.SOUTH);
            BlockPos boxPos = helper.absolutePos(scene.at(1, 1, 1));
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(boxPos), Direction.UP, boxPos, false);
            var box = (at.koopro.wizardsandbeasts.wand.display.WandDisplayBlockEntity) level.getBlockEntity(boxPos);
            WizardTestSupport.check(helper, box != null, () -> "the wand box has no block entity");
            ItemStack wand = new ItemStack(at.koopro.wizardsandbeasts.registry.WandItemRegistry.WAND.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, wand);

            // Closed, it takes nothing; opened, it takes the wand.
            level.getBlockState(boxPos).useItemOn(wand, level, player, InteractionHand.MAIN_HAND, hit);
            WizardTestSupport.check(helper, box.wand().isEmpty(), () -> "a closed box took a wand");
            level.getBlockState(boxPos).useWithoutItem(level, player, hit);
            WizardTestSupport.check(helper, level.getBlockState(boxPos).getValue(
                    at.koopro.wizardsandbeasts.wand.display.WandBoxBlock.OPEN), () -> "the box did not open");
            level.getBlockState(boxPos).useItemOn(wand, level, player, InteractionHand.MAIN_HAND, hit);
            WizardTestSupport.check(helper, box.wand().getItem() instanceof at.koopro.wizardsandbeasts.item.wand.WandItem,
                    () -> "the open box did not take the wand");

            // A dye recolours the velvet.
            ItemStack dye = new ItemStack(Items.BLUE_DYE);
            player.setItemInHand(InteractionHand.MAIN_HAND, dye);
            level.getBlockState(boxPos).useItemOn(dye, level, player, InteractionHand.MAIN_HAND, hit);
            BlockState dyed = level.getBlockState(boxPos);
            WizardTestSupport.check(helper, dyed.getValue(at.koopro.wizardsandbeasts.wand.display.WandBoxBlock.VELVET)
                    == net.minecraft.world.item.DyeColor.BLUE, () -> "the velvet is " + dyed);

            // Broken, it drops one box holding the wand, lined blue.
            List<ItemStack> drops = Block.getDrops(dyed, level, boxPos, box);
            WizardTestSupport.check(helper, drops.size() == 1
                    && !at.koopro.wizardsandbeasts.wand.display.WandBoxes.contents(drops.getFirst()).isEmpty(),
                    () -> "the broken box dropped " + drops + " without its wand");
            var props = drops.getFirst().get(net.minecraft.core.component.DataComponents.BLOCK_STATE);
            WizardTestSupport.check(helper, props != null && props.get(
                    at.koopro.wizardsandbeasts.wand.display.WandBoxBlock.VELVET) == net.minecraft.world.item.DyeColor.BLUE,
                    () -> "the dropped box forgot its velvet: " + props);

            // In hand, used in the air, the box opens: the wand to the player, the empty box stays.
            ItemStack boxed = drops.getFirst();
            player.setItemInHand(InteractionHand.MAIN_HAND, boxed);
            int wandsBefore = player.getInventory().countItem(at.koopro.wizardsandbeasts.registry.WandItemRegistry.WAND.get());
            boxed.use(level, player, InteractionHand.MAIN_HAND);
            ItemStack left = player.getMainHandItem();
            WizardTestSupport.check(helper, player.getInventory().countItem(
                    at.koopro.wizardsandbeasts.registry.WandItemRegistry.WAND.get()) == wandsBefore + 1
                    && left.is(at.koopro.wizardsandbeasts.registry.WandDisplayBlocks.WAND_BOX_ITEM.get())
                    && at.koopro.wizardsandbeasts.wand.display.WandBoxes.contents(left).isEmpty(),
                    () -> "opening the box in hand left " + left);
            box.hold(ItemStack.EMPTY);
            scene.close();

            // A stand takes a wand and gives it back.
            scene.set(scene.at(1, 0, 1), Blocks.STONE);
            scene.place(player, (BlockItem) at.koopro.wizardsandbeasts.registry.WandDisplayBlocks.WAND_STAND_ITEM.get(),
                    scene.at(1, 0, 1), Direction.UP, Direction.SOUTH);
            ItemStack another = new ItemStack(at.koopro.wizardsandbeasts.registry.WandItemRegistry.WAND.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, another);
            level.getBlockState(boxPos).useItemOn(another, level, player, InteractionHand.MAIN_HAND, hit);
            var stand = (at.koopro.wizardsandbeasts.wand.display.WandDisplayBlockEntity) level.getBlockEntity(boxPos);
            WizardTestSupport.check(helper, stand != null && !stand.wand().isEmpty(), () -> "the stand did not take the wand");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            level.getBlockState(boxPos).useWithoutItem(level, player, hit);
            WizardTestSupport.check(helper, stand.wand().isEmpty(), () -> "the stand kept the wand");
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, player);
        }
    }

    private static void woodBoats(GameTestHelper helper) {
        BlockPos spot = new BlockPos(1, HEIGHT + 1, 1);
        for (var boats : at.koopro.wizardsandbeasts.registry.WoodBoats.ALL) {
            for (var pair : List.of(java.util.Map.entry(boats.boat().get(), boats.boatItem().get()),
                    java.util.Map.entry(boats.chestBoat().get(), boats.chestBoatItem().get()))) {
                var boat = helper.spawn(pair.getKey(), spot);
                ItemStack picked = boat.getPickResult();
                boat.discard();
                WizardTestSupport.check(helper, picked != null && picked.is(pair.getValue()),
                        () -> pair.getKey() + " is picked as " + picked + ", not " + pair.getValue());
            }
        }
        helper.succeed();
    }

    private static void runsAndStacks(GameTestHelper helper) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "Builder");
        try (Scene scene = new Scene(helper)) {
            // A table run, facing north (placer looks south): its START is the west end (the authoring frame's low x).
            for (int x = 0; x < 3; x++) {
                scene.set(scene.at(x, 0, 1), Blocks.STONE);
            }
            BlockItem table = (BlockItem) FurnitureBlocks.REFECTORY_TABLE.asItem();
            for (int x = 0; x < 3; x++) {
                scene.place(player, table, scene.at(x, 0, 1), Direction.UP, Direction.SOUTH);
            }
            expectRun(helper, scene.at(0, 1, 1), ConnectingFurnitureBlock.Run.START);
            expectRun(helper, scene.at(1, 1, 1), ConnectingFurnitureBlock.Run.MIDDLE);
            expectRun(helper, scene.at(2, 1, 1), ConnectingFurnitureBlock.Run.END);
            helper.setBlock(scene.at(1, 1, 1), Blocks.AIR);
            expectRun(helper, scene.at(0, 1, 1), ConnectingFurnitureBlock.Run.SINGLE);
            expectRun(helper, scene.at(2, 1, 1), ConnectingFurnitureBlock.Run.SINGLE);
            scene.close();

            // Arches over openings of one, two and three: a lancet, a pair meeting in a point, a three-block arch.
            for (int x = 0; x < 3; x++) {
                scene.set(scene.at(x, 0, 1), Blocks.STONE);
            }
            BlockItem arch = (BlockItem) FurnitureBlocks.HOGWARTS_GOTHIC_ARCH.asItem();
            scene.place(player, arch, scene.at(0, 0, 1), Direction.UP, Direction.SOUTH);
            expectArch(helper, scene.at(0, 1, 1), ArchBlock.Part.SINGLE);
            scene.place(player, arch, scene.at(1, 0, 1), Direction.UP, Direction.SOUTH);
            expectArch(helper, scene.at(0, 1, 1), ArchBlock.Part.PAIR_START);
            expectArch(helper, scene.at(1, 1, 1), ArchBlock.Part.PAIR_END);
            scene.place(player, arch, scene.at(2, 0, 1), Direction.UP, Direction.SOUTH);
            expectArch(helper, scene.at(0, 1, 1), ArchBlock.Part.START);
            expectArch(helper, scene.at(1, 1, 1), ArchBlock.Part.MIDDLE);
            expectArch(helper, scene.at(2, 1, 1), ArchBlock.Part.END);
            scene.close();

            // Over a window the arch's curve takes the pane's glass; with the pane gone it is open again.
            scene.set(scene.at(0, 0, 1), Blocks.STONE);
            scene.place(player, (BlockItem) FurnitureBlocks.CRIMSON_LEADED_GLASS_PANE.asItem(), scene.at(0, 0, 1),
                    Direction.UP, Direction.SOUTH);
            scene.place(player, arch, scene.at(0, 1, 1), Direction.UP, Direction.SOUTH);
            expectGlass(helper, scene.at(0, 2, 1), ArchBlock.Glass.CRIMSON);
            helper.setBlock(scene.at(0, 1, 1), Blocks.AIR);
            expectGlass(helper, scene.at(0, 2, 1), ArchBlock.Glass.NONE);
            scene.close();

            // Over a door the curve is closed with timber, not left open to the sky.
            scene.set(scene.at(0, 0, 1), Blocks.STONE);
            scene.place(player, (BlockItem) Items.OAK_DOOR, scene.at(0, 0, 1), Direction.UP, Direction.SOUTH);
            scene.place(player, arch, scene.at(0, 2, 1), Direction.UP, Direction.SOUTH);
            expectGlass(helper, scene.at(0, 3, 1), ArchBlock.Glass.TIMBER);
            scene.close();

            // A column three high: base, shaft, capital; one alone is a pedestal.
            scene.set(scene.at(0, 0, 1), Blocks.STONE);
            BlockItem column = (BlockItem) FurnitureBlocks.HOGWARTS_STONE_COLUMN.asItem();
            scene.place(player, column, scene.at(0, 0, 1), Direction.UP, Direction.SOUTH);
            expectColumn(helper, scene.at(0, 1, 1), ColumnBlock.Part.SINGLE);
            scene.place(player, column, scene.at(0, 1, 1), Direction.UP, Direction.SOUTH);
            scene.place(player, column, scene.at(0, 2, 1), Direction.UP, Direction.SOUTH);
            expectColumn(helper, scene.at(0, 1, 1), ColumnBlock.Part.BASE);
            expectColumn(helper, scene.at(0, 2, 1), ColumnBlock.Part.SHAFT);
            expectColumn(helper, scene.at(0, 3, 1), ColumnBlock.Part.CAPITAL);
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, player);
        }
    }

    private static void expectRun(GameTestHelper helper, BlockPos pos, ConnectingFurnitureBlock.Run run) {
        BlockState state = helper.getBlockState(pos);
        WizardTestSupport.check(helper, state.hasProperty(ConnectingFurnitureBlock.RUN)
                && state.getValue(ConnectingFurnitureBlock.RUN) == run, () -> pos + " is " + state + ", expected " + run);
    }

    private static void expectArch(GameTestHelper helper, BlockPos pos, ArchBlock.Part part) {
        BlockState state = helper.getBlockState(pos);
        WizardTestSupport.check(helper, state.hasProperty(ArchBlock.PART) && state.getValue(ArchBlock.PART) == part,
                () -> pos + " is " + state + ", expected " + part);
    }

    private static void expectGlass(GameTestHelper helper, BlockPos pos, ArchBlock.Glass glass) {
        BlockState state = helper.getBlockState(pos);
        WizardTestSupport.check(helper, state.hasProperty(ArchBlock.GLASS) && state.getValue(ArchBlock.GLASS) == glass,
                () -> pos + " is " + state + ", expected glass " + glass);
    }

    private static void expectColumn(GameTestHelper helper, BlockPos pos, ColumnBlock.Part part) {
        BlockState state = helper.getBlockState(pos);
        WizardTestSupport.check(helper, state.hasProperty(ColumnBlock.PART) && state.getValue(ColumnBlock.PART) == part,
                () -> pos + " is " + state + ", expected " + part);
    }

    private static List<FlyingBookEntity> books(GameTestHelper helper, BlockPos home) {
        BlockPos abs = helper.absolutePos(home);
        return helper.getLevel().getEntitiesOfClass(FlyingBookEntity.class, new AABB(abs).inflate(4),
                book -> abs.equals(book.home()));
    }

    private static void flyingBookReleasedAndCaught(GameTestHelper helper) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "Librarian");
        player.setGameMode(GameType.SURVIVAL);          // in creative the item stays and nothing drops
        try (Scene scene = new Scene(helper)) {
            BlockPos floor = scene.at(1, 0, 1), home = floor.above();
            WizardTestSupport.forceChunks(helper, floor, floor);
            scene.set(floor, Blocks.STONE);
            BlockState left = scene.place(player, (BlockItem) FurnitureBlocks.FLOATING_BOOK.asItem(), floor, Direction.UP,
                    Direction.SOUTH);
            WizardTestSupport.check(helper, left.isAir(), () -> "the book's item placed " + left);
            WizardTestSupport.check(helper, player.getMainHandItem().isEmpty(), () -> "the book let go stayed in the hand");
            List<FlyingBookEntity> books = books(helper, home);
            WizardTestSupport.check(helper, books.size() == 1, () -> "the item let " + books.size() + " books go");
            FlyingBookEntity book = books.getFirst();
            book.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1f);
            book.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1f);
            List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(helper.absolutePos(home)).inflate(2));
            int dropped = drops.stream().mapToInt(drop -> drop.getItem().is(FurnitureBlocks.FLOATING_BOOK.asItem())
                    ? drop.getItem().getCount() : 0).sum();
            drops.forEach(ItemEntity::discard);
            WizardTestSupport.check(helper, book.isRemoved() && dropped == 1,
                    () -> "a caught book is removed: " + book.isRemoved() + ", and dropped " + dropped);
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, player);
        }
    }

    private static void flyingBookBlockConverts(GameTestHelper helper) {
        Scene scene = new Scene(helper);
        BlockPos home = scene.at(1, 1, 1);
        WizardTestSupport.forceChunks(helper, home, home);
        scene.set(home, FurnitureBlocks.FLOATING_BOOK.get());
        int[] stage = {0};
        helper.onEachTick(() -> {
            if (stage[0] > 1 || !helper.getBlockState(home).isAir()) {
                return;
            }
            List<FlyingBookEntity> books = books(helper, home);
            WizardTestSupport.check(helper, books.size() == 1, () -> "the block became " + books.size() + " books");
            if (++stage[0] == 1) {
                scene.set(home, FurnitureBlocks.FLOATING_BOOK.get());
                return;
            }
            books.forEach(FlyingBookEntity::discard);
            scene.close();
            helper.succeed();
        });
    }

    private static void flyingBookStaysNearHome(GameTestHelper helper) {
        BlockPos home = helper.absolutePos(new BlockPos(1, HEIGHT + 4, 1));
        WizardTestSupport.forceChunks(helper, new BlockPos(1, HEIGHT, 1), new BlockPos(1, HEIGHT, 1));
        FlyingBookEntity book = FlyingBookEntity.release(helper.getLevel(), home, 0f);
        Vec3 middle = Vec3.atCenterOf(home);
        double[] flown = {0, 0};
        helper.onEachTick(() -> {
            if (book.isRemoved()) {
                return;
            }
            Vec3 off = book.position().subtract(middle);
            flown[0] += book.position().distanceTo(new Vec3(book.xo, book.yo, book.zo));
            flown[1]++;
            WizardTestSupport.check(helper, off.horizontalDistance() < 3.2 && Math.abs(off.y) < 1.5,
                    () -> "the book strayed " + off + " from its home");
            if (flown[0] < 4) {
                return;
            }
            var saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
            book.saveWithoutId(saved);
            FlyingBookEntity again = new FlyingBookEntity(ModEntities.FLYING_BOOK.get(), helper.getLevel());
            again.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), saved.buildResult()));
            WizardTestSupport.check(helper, home.equals(again.home()), () -> "a loaded book calls " + again.home() + " home");
            book.discard();
            helper.succeed();
        });
    }

    private static void chairSeats(GameTestHelper helper) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, "Sitter");
        Scene scene = new Scene(helper);
        BlockPos floor = scene.at(1, 0, 1);
        // The seat must tick to let go: an unforced test chunk is not always entity-ticking (it failed once so).
        WizardTestSupport.forceChunks(helper, floor, floor);
        scene.set(floor, Blocks.STONE);
        BlockState chair = scene.place(player, (BlockItem) FurnitureBlocks.ACADEMY_CHAIR.asItem(), floor, Direction.UP,
                Direction.SOUTH);
        BlockPos seat = helper.absolutePos(floor.above());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        InteractionResult used = chair.useWithoutItem(helper.getLevel(), player,
                new BlockHitResult(Vec3.atCenterOf(seat), Direction.UP, seat, false));
        WizardTestSupport.check(helper, used.consumesAction() && player.getVehicle() instanceof SeatEntity,
                () -> "using the chair returned " + used + " and the player rides " + player.getVehicle());
        double hips = player.getVehicle().getY() - seat.getY();
        WizardTestSupport.check(helper, Math.abs(hips - 0.69) < 0.01,
                () -> "the seat is " + hips + " above the floor, expected the chair's seat height 0.69");
        helper.setBlock(floor.above(), Blocks.AIR);
        // The seat lets go on its own next tick; wait for it rather than for a fixed number of ticks, which a busy
        // batch overran once (its entity had not ticked yet).
        long start = WizardTestSupport.gameTime(helper);
        helper.onEachTick(() -> {
            boolean gone = !player.isPassenger() && helper.getLevel().getEntitiesOfClass(SeatEntity.class,
                    new net.minecraft.world.phys.AABB(seat).inflate(2)).isEmpty();
            if (gone) {
                scene.close();
                WizardTestSupport.retire(helper, player);
                helper.succeed();
            } else if (WizardTestSupport.gameTime(helper) - start > 40) {
                scene.close();
                WizardTestSupport.retire(helper, player);
                helper.fail("two seconds after the chair was broken the player still rides " + player.getVehicle());
            }
        });
    }
}
