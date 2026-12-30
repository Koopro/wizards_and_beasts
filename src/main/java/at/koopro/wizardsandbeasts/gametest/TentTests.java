package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.block.trunk.TentBlockEntity;
import at.koopro.wizardsandbeasts.block.trunk.TentPartBlock;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.module.ModuleState;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.registry.ModDimensions;
import at.koopro.wizardsandbeasts.tent.TentPassage;
import at.koopro.wizardsandbeasts.tent.TentRecord;
import at.koopro.wizardsandbeasts.tent.TentRegistryData;
import at.koopro.wizardsandbeasts.tent.TentRoom;
import at.koopro.wizardsandbeasts.tent.TentService;
import at.koopro.wizardsandbeasts.tent.TentView;
import at.koopro.wizardsandbeasts.tent.TentCompany;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.animal.feline.Cat;
import com.mojang.datafixers.util.Either;
import io.netty.buffer.Unpooled;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** Perkins's tent: pitched and struck in one piece, walked into and out of, and its room goes with it. */
public final class TentTests {

    /**
     * Middle of the tent's floor; it reaches one block out each way, so the scene is x 0 to 2, clear of the
     * barriers the harness puts around its own block.
     */
    private static final BlockPos CENTRE = new BlockPos(1, 1, 4);

    private TentTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("tent_pitch_and_strike",
                "tent: pitched from the item it fills three blocks each way; breaking any part takes all of it down and "
                        + "leaves one tent that knows its room", leased(TentTests::pitchAndStrike));
        tests.add("tent_needs_room",
                "tent: with a block in the way nothing is pitched and the item stays in the hand", leased(TentTests::needsRoom));
        tests.add("tent_room_is_furnished",
                "tent: the room has a whole floor, a way in and lamps that shine, and is sent to a client block for block",
                leased(TentTests::roomIsFurnished));
        tests.add("tent_walk_in_and_out",
                "tent: over the threshold a player stands at the same spot in the room, looking the same way, and comes "
                        + "back out where they went in", leased(TentTests::walkInAndOut));
        tests.add("tent_two_players_share_a_room",
                "tent: two players who walk into one tent meet in the same room", leased(TentTests::twoPlayers));
        tests.add("tent_keeps_its_room",
                "tent: what was changed inside is still there after the tent was packed up and pitched elsewhere, and "
                        + "whoever stayed inside comes out at the new place", leased(TentTests::keepsItsRoom));
        tests.add("tent_company_is_told",
                "tent: who stands on the far side reaches a client with place, looks and what they wear, looks only once; "
                        + "spectators are left out", leased(TentTests::companyIsTold));
        tests.addAlone("tent_bunks_sleep",
                "tent: all eight beds can be slept in and got up from; by day they refuse; the night passes for the sleeper only "
                        + "when those outside sleep too, and then it is morning outside", leased(TentTests::bunksSleep), 400);
        tests.add("tent_not_in_the_realm", "tent: no tent unfolds inside an enchanted space", leased(TentTests::notInTheRealm));
        tests.add("tent_module_off",
                "tent: with pocket dimensions switched off nobody is carried inside", leased(TentTests::moduleOff));
        tests.add("tent_copy_gets_own_room",
                "tent: a second tent with the same room id gets a room of its own", leased(TentTests::copyGetsOwnRoom));
    }

    /** Nothing of a switched-off module can be placed, so every scenario holds the module on until it ends. */
    private static java.util.function.Consumer<GameTestHelper> leased(java.util.function.Consumer<GameTestHelper> scenario) {
        return helper -> {
            Runnable release = WizardTestSupport.leaseModule(Module.POCKET_DIMENSIONS);
            GameTestDimensions.open(helper.getLevel().getServer(), ModDimensions.EXTENSION_REALM);
            try {
                scenario.accept(helper);
            } finally {
                release.run();
            }
        };
    }

    private static void pitchAndStrike(GameTestHelper helper) {
        ServerPlayer player = player(helper, "TentPitcher");
        ItemStack stack = new ItemStack(ModBlocks.TENT_CANVAS_ITEM.get());
        pitch(helper, player, stack, CENTRE);
        BlockPos centre = helper.absolutePos(CENTRE);
        ServerLevel level = helper.getLevel();
        check(helper, stack.isEmpty(), () -> "the item was not used up");
        check(helper, parts(level, centre) == 26, () -> "parts around the middle: " + parts(level, centre));
        UUID id = tent(level, centre).tentId();
        player.gameMode.destroyBlock(centre.offset(-1, 1, 1));
        check(helper, parts(level, centre) == 0 && level.getBlockState(centre).isAir(), () -> "something is left standing");
        // In the first tick of a run the ground may not list its entities yet.
        helper.runAfterDelay(10, () -> {
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(centre).inflate(2.5));
            check(helper, drops.size() == 1 && id.equals(drops.getFirst().getItem().get(ModDataComponents.TENT_ID.get())),
                    () -> "dropped: " + drops.stream().map(ItemEntity::getItem).toList());
            drops.forEach(ItemEntity::discard);
            done(helper, player);
        });
    }

    private static void needsRoom(GameTestHelper helper) {
        ServerPlayer player = player(helper, "TentCramped");
        helper.setBlock(CENTRE.offset(1, 2, 1), Blocks.STONE);
        ItemStack stack = new ItemStack(ModBlocks.TENT_CANVAS_ITEM.get());
        pitch(helper, player, stack, CENTRE);
        BlockPos centre = helper.absolutePos(CENTRE);
        check(helper, stack.getCount() == 1 && helper.getLevel().getBlockState(centre).isAir()
                && parts(helper.getLevel(), centre) == 0, () -> "a tent was pitched into a stone");
        done(helper, player);
    }

    private static void roomIsFurnished(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TentRecord tent = new TentRecord(UUID.randomUUID(), 3000, level.dimension(), helper.absolutePos(CENTRE), Direction.NORTH, true);
        TentRoom.build(level, tent.slot());
        BlockPos in = BlockPos.containing(TentRoom.threshold(tent.slot()));
        for (int x = -6; x <= 6; x++) {
            for (int z = 0; z < 13; z++) {
                BlockPos floor = in.offset(x, -1, z);
                check(helper, level.getBlockState(floor).isCollisionShapeFullBlock(level, floor), () -> "a hole in the floor at " + floor);
            }
        }
        for (BlockPos way : List.of(in, in.above(), in.north(), in.north().above())) {
            check(helper, level.getBlockState(way).isAir(), () -> "the way in is blocked at " + way);
        }
        TentView view = TentView.ofRoom(level, tent);
        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        TentView.STREAM_CODEC.encode(wire, view);
        TentView read = TentView.STREAM_CODEC.decode(wire);
        check(helper, wire.readableBytes() == 0 && read.passage().equals(view.passage()) && read.min().equals(view.min()),
                () -> "read back as " + read.passage());
        int lamps = 0;
        for (int y = 0; y < read.sizeY(); y++) {
            for (int z = 0; z < read.sizeZ(); z++) {
                for (int x = 0; x < read.sizeX(); x++) {
                    BlockPos at = read.min().offset(x, y, z);
                    check(helper, read.stateAt(x, y, z).equals(level.getBlockState(at)), () -> "another block at " + at);
                    lamps += read.stateAt(x, y, z).is(Blocks.LANTERN) ? 1 : 0;
                }
            }
        }
        int hung = lamps;
        isShutAndConnected(helper, level, in, tent.slot());
        check(helper, hung == 6, () -> "lamps: " + hung);
        // Nobody goes in, so without a ticket the chunk is put away before its light is worked out.
        helper.runAfterDelay(60, () -> {
            check(helper, !TentView.ofRoom(level, tent).waitsForLight(), () -> "a lamp in the new flat never shone");
            helper.succeed();
        });
    }

    /** From the threshold one comes to the bunks and the bath, and nowhere out into the void. */
    private static void isShutAndConnected(GameTestHelper helper, ServerLevel level, BlockPos from, int slot) {
        AABB flat = TentRoom.box(slot);
        Set<BlockPos> open = new HashSet<>(Set.of(from));
        Deque<BlockPos> next = new ArrayDeque<>(open);
        while (!next.isEmpty()) {
            BlockPos at = next.pop();
            check(helper, flat.contains(Vec3.atCenterOf(at)), () -> "the flat is open to the void at " + at);
            for (Direction way : Direction.values()) {
                BlockPos to = at.relative(way);
                if (!level.getBlockState(to).isCollisionShapeFullBlock(level, to) && open.add(to)) {
                    next.add(to);
                }
            }
        }
        check(helper, open.contains(from.offset(-12, 0, 6)), () -> "no way to the bunks");
        check(helper, open.contains(from.offset(10, 0, 7)), () -> "no way to the bath");
    }

    private static void companyIsTold(GameTestHelper helper) {
        ServerPlayer player = player(helper, "TentSeen");
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        Cat cat = helper.spawnWithNoFreeWill(EntityType.CAT, CENTRE);
        cat.setCustomName(Component.literal("Tufty"));
        check(helper, TentCompany.Seen.canShow(player) && TentCompany.Seen.canShow(cat), () -> "left out");
        List<TentCompany.Seen> seen = List.of(TentCompany.Seen.of(player), TentCompany.Seen.of(cat));
        check(helper, seen.get(1).looksPrint() == TentCompany.Seen.of(cat).looksPrint(), () -> "unchanged looks count as news");
        TentCompany first = overTheWire(helper, new TentCompany(helper.getLevel().dimension(), cat.position(), seen));
        TentCompany.Seen wearer = first.seen().getFirst();
        check(helper, first.seen().size() == 2 && wearer.id().equals(player.getUUID()) && wearer.at().equals(player.position())
                && wearer.looks().orElseThrow().gear().getSlots().stream().anyMatch(worn -> worn.getSecond().is(Items.IRON_CHESTPLATE)),
                () -> "read back as " + wearer);
        check(helper, first.seen().get(1).type() == EntityType.CAT
                && !first.seen().get(1).looks().orElseThrow().data().packedItems().isEmpty(), () -> "the cat lost its looks");
        TentCompany next = overTheWire(helper, new TentCompany(helper.getLevel().dimension(), cat.position(),
                seen.stream().map(TentCompany.Seen::withoutLooks).toList()));
        check(helper, next.seen().stream().allMatch(who -> who.looks().isEmpty()), () -> "looks were sent again");
        cat.setCustomName(null);
        check(helper, seen.get(1).looksPrint() != TentCompany.Seen.of(cat).looksPrint(), () -> "new looks are not news");
        ServerPlayer watcher = WizardTestSupport.placeMockPlayer(helper, "TentWatcher", GameType.SPECTATOR);
        check(helper, !TentCompany.Seen.canShow(watcher), () -> "a spectator is given away");
        WizardTestSupport.retire(helper, watcher);
        cat.discard();
        done(helper, player);
    }

    private static TentCompany overTheWire(GameTestHelper helper, TentCompany company) {
        RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        TentCompany.STREAM_CODEC.encode(wire, company);
        TentCompany read = TentCompany.STREAM_CODEC.decode(wire);
        check(helper, wire.readableBytes() == 0, () -> "bytes left over");
        return read;
    }

    private static void walkInAndOut(GameTestHelper helper) {
        ServerPlayer player = player(helper, "TentWalker");
        try {
            TentRecord tent = pitched(helper, player);
            TentPassage in = tent.inward();
            Vec3 past = in.here().add(0.2, 0.0, 0.1);
            stepIn(helper, player, tent, past);
            check(helper, inRealm(player), () -> "still in " + player.level().dimension());
            Vec3 expected = in.carry(past);
            check(helper, player.position().distanceTo(expected) < 1.0E-3, () -> player.position() + " instead of " + expected);
            check(helper, Math.abs(net.minecraft.util.Mth.wrapDegrees(player.getYRot() - TentRoom.INTO.toYRot())) < 0.01,
                    () -> "looks " + player.getYRot());
            ServerLevel realm = player.level();
            BlockPos feet = player.blockPosition();
            check(helper, !realm.getBlockState(feet.below()).isAir() && realm.getBlockState(feet).isAir()
                    && realm.getBlockState(feet.above()).isAir(), () -> "no place to stand at " + feet);
            stepOut(player, tent, 0.1);
            check(helper, player.level() == helper.getLevel(), () -> "did not come out");
            Vec3 out = in.here().add(Vec3.atLowerCornerOf(tent.facing().getUnitVec3i()).scale(0.1));
            check(helper, player.position().distanceTo(out) < 1.0E-3, () -> "came out at " + player.position() + ", not " + out);
        } finally {
            clear(helper);
        }
        done(helper, player);
    }

    private static void twoPlayers(GameTestHelper helper) {
        ServerPlayer one = player(helper, "TentGuestOne");
        ServerPlayer two = player(helper, "TentGuestTwo");
        try {
            TentRecord tent = pitched(helper, one);
            Vec3 past = tent.inward().here().add(0.0, 0.0, 0.1);
            one.snapTo(past.x, past.y, past.z, 0.0f, 0.0f);
            two.snapTo(past.x, past.y, past.z, 0.0f, 0.0f);
            TentService.tickTent(helper.getLevel(), tent.id(), tent.pos(), tent.facing());
            check(helper, inRealm(one) && inRealm(two) && one.position().distanceTo(two.position()) < 0.01,
                    () -> one.position() + " and " + two.position());
        } finally {
            clear(helper);
        }
        WizardTestSupport.retire(helper, two);
        done(helper, one);
    }

    private static void keepsItsRoom(GameTestHelper helper) {
        ServerPlayer player = player(helper, "TentKeeper");
        try {
            TentRecord tent = pitched(helper, player);
            stepIn(helper, player, tent, tent.inward().here().add(0.0, 0.0, 0.1));
            BlockPos keepsake = BlockPos.containing(TentRoom.threshold(tent.slot())).offset(3, 0, 2);
            player.level().setBlockAndUpdate(keepsake, Blocks.GOLD_BLOCK.defaultBlockState());
            ServerLevel level = helper.getLevel();
            level.destroyBlock(tent.pos().offset(1, 0, 0), true);
            ItemEntity packed = level.getEntitiesOfClass(ItemEntity.class, new AABB(tent.pos()).inflate(2.5)).getFirst();
            ItemStack stack = packed.getItem().copy();
            packed.discard();
            ServerPlayer other = player(helper, "TentCarrier");
            BlockPos next = CENTRE.above(4);
            for (BlockPos ground : BlockPos.betweenClosed(next.offset(-1, -1, -1), next.offset(1, -1, 1))) {
                helper.setBlock(ground, Blocks.STONE);
            }
            pitch(helper, other, stack, next);
            BlockPos centre = helper.absolutePos(next);
            TentBlockEntity again = tent(level, centre);
            check(helper, tent.id().equals(again.tentId()), () -> "the room was lost");
            TentRecord moved = TentRegistryData.get(level).stands(again.tentId(), level, centre, tent.facing());
            check(helper, moved.slot() == tent.slot() && moved.built(), () -> "a new room: " + moved);
            check(helper, player.level().getBlockState(keepsake).is(Blocks.GOLD_BLOCK), () -> "the room was built anew");
            stepOut(player, moved, 0.1);
            check(helper, player.level() == level && Math.abs(player.getY() - centre.getY()) < 0.01,
                    () -> "came out at " + player.position());
            stepIn(helper, player, moved, moved.inward().here().add(0.0, 0.0, 0.1));
            level.removeBlock(centre, false);
            BlockPos wall = BlockPos.containing(moved.inward().here().add(0.0, 0.0, -0.2));
            level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            stepOut(player, moved, 0.1);
            check(helper, player.level() == level && level.noCollision(player), () -> "came out in a wall at " + player.position());
            level.removeBlock(wall, false);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(centre).inflate(2.5)).forEach(ItemEntity::discard);
            WizardTestSupport.retire(helper, other);
        } finally {
            clear(helper);
        }
        done(helper, player);
    }

    private static void bunksSleep(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Alone scenarios share one spot, and what an earlier one built there may still stand.
        WizardTestSupport.openTheSky(helper, CENTRE.offset(-1, 0, -1), CENTRE.offset(1, 0, 1));
        ServerPlayer player = player(helper, "TentSleeper");
        ServerPlayer awake = player(helper, "TentWatchman");
        long day = level.getDayTime();
        var rules = level.getGameRules();
        int percentage = rules.get(GameRules.PLAYERS_SLEEPING_PERCENTAGE);
        Runnable release = WizardTestSupport.leaseModule(Module.POCKET_DIMENSIONS);
        Runnable restore = () -> {
            level.setDayTime(day);
            rules.set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, percentage, level.getServer());
            release.run();
            clear(helper);
        };
        long evening = day - day % 24000L + 24000L + 14_000L;
        BlockPos[] pillow = new BlockPos[1];
        guarded(restore, () -> {
            TentRecord tent = pitched(helper, player);
            stepIn(helper, player, tent, tent.inward().here().add(0.0, 0.0, 0.1));
            rules.set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, 100, level.getServer());
            level.setDayTime(evening - 8_000L);
        }).run();
        // Mock players have no connection to tick them.
        helper.onEachTick(() -> {
            if (player.isSleeping()) {
                player.doTick();
            }
        });
        helper.startSequence()
                // The sky follows the clock a tick later.
                .thenExecuteAfter(2, guarded(restore, () -> {
                    List<BlockPos> pillows = pillows(player);
                    check(helper, pillows.size() == 8, () -> "beds: " + pillows);
                    pillow[0] = pillows.getFirst();
                    check(helper, lieDown(player, pillow[0]).left().isPresent() && !player.isSleeping(), () -> "slept at noon");
                    level.setDayTime(evening);
                }))
                .thenExecuteAfter(2, guarded(restore, () -> {
                    for (BlockPos bed : pillows(player)) {
                        var slept = lieDown(player, bed);
                        check(helper, slept.right().isPresent() && player.isSleeping(), () -> bed + " refused: " + slept.left());
                        player.stopSleepInBed(true, true);
                        check(helper, !player.isSleeping() && player.level().noCollision(player)
                                && TentRoom.box(slot(player)).contains(player.position()), () -> "got up from " + bed + " at " + player.position());
                    }
                    lieDown(player, pillow[0]);
                }))
                .thenExecuteAfter(120, guarded(restore, () -> {
                    check(helper, player.isSleeping() && player.isSleepingLongEnough(), () -> "woken while somebody outside was up: asleep "
                            + player.isSleeping() + " for " + player.getSleepTimer() + ", " + (level.getDayTime() - evening) + " ticks after the evening");
                    check(helper, level.getDayTime() < evening + 1_000L, () -> "the night passed for one sleeper of two");
                    WizardTestSupport.retire(helper, awake);
                    BlockState bed = player.level().getBlockState(pillow[0]);
                    player.level().setBlock(pillow[0], Blocks.AIR.defaultBlockState(), 2 | 16);
                    player.doTick();
                    check(helper, !player.isSleeping(), () -> "asleep in a bed that is gone");
                    player.level().setBlock(pillow[0], bed.setValue(BlockStateProperties.OCCUPIED, false), 2 | 16);
                    lieDown(player, pillow[0]);
                    // Only this sleeper is needed, whoever a previous scenario left on the server.
                    rules.set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, 0, level.getServer());
                }))
                .thenExecuteAfter(110, guarded(restore, () -> {
                    check(helper, !player.isSleeping() && inRealm(player), () -> "still asleep, or not in the tent any more");
                    long now = level.getDayTime() - evening;
                    check(helper, now >= 10_000L && now < 10_200L, () -> "not the next morning but " + now + " ticks after the evening");
                    restore.run();
                    WizardTestSupport.retire(helper, player);
                }))
                .thenSucceed();
    }

    /** As a player does it: from the floor beside the bed. */
    private static Either<Player.BedSleepingProblem, Unit> lieDown(ServerPlayer player, BlockPos pillow) {
        int floor = BlockPos.containing(TentRoom.threshold(slot(player))).getY();
        player.snapTo(pillow.getX() + 1.5, floor, pillow.getZ() + 0.5, 0.0f, 0.0f);
        return player.startSleepInBed(pillow);
    }

    private static int slot(ServerPlayer player) {
        return TentRoom.slotAt(player.blockPosition());
    }

    private static List<BlockPos> pillows(ServerPlayer player) {
        AABB flat = TentRoom.box(slot(player));
        return BlockPos.betweenClosedStream(flat.deflate(0.1)).filter(pos -> player.level().getBlockState(pos)
                .getOptionalValue(BlockStateProperties.BED_PART).orElse(null) == BedPart.HEAD).map(BlockPos::immutable).toList();
    }

    /** Runs {@code step}; if it fails, {@code restore} runs first, so the server's clock is left alone. */
    private static Runnable guarded(Runnable restore, Runnable step) {
        return () -> {
            try {
                step.run();
            } catch (RuntimeException | Error e) {
                restore.run();
                throw e;
            }
        };
    }

    private static void notInTheRealm(GameTestHelper helper) {
        ServerPlayer player = player(helper, "TentNester");
        try {
            TentRecord tent = pitched(helper, player);
            stepIn(helper, player, tent, tent.inward().here().add(0.0, 0.0, 0.1));
            ItemStack stack = new ItemStack(ModBlocks.TENT_CANVAS_ITEM.get());
            BlockPos floor = BlockPos.containing(TentRoom.threshold(tent.slot())).offset(0, -1, 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false)));
            check(helper, stack.getCount() == 1, () -> "a tent was pitched in a tent");
        } finally {
            clear(helper);
        }
        done(helper, player);
    }

    private static void moduleOff(GameTestHelper helper) {
        ServerPlayer player = player(helper, "TentMuggle");
        TentRecord tent = pitched(helper, player);
        ModuleState before = ModuleManager.state(Module.POCKET_DIMENSIONS);
        ModuleManager.overrideCached(Module.POCKET_DIMENSIONS, ModuleState.DISABLED);
        try {
            stepIn(helper, player, tent, tent.inward().here().add(0.0, 0.0, 0.1));
        } finally {
            ModuleManager.overrideCached(Module.POCKET_DIMENSIONS, before);
        }
        check(helper, player.level() == helper.getLevel(), () -> "carried into a realm that is switched off");
        clear(helper);
        done(helper, player);
    }

    private static void copyGetsOwnRoom(GameTestHelper helper) {
        ServerPlayer player = player(helper, "TentCopier");
        TentRecord first = pitched(helper, player);
        BlockPos next = CENTRE.above(4);
        for (BlockPos ground : BlockPos.betweenClosed(next.offset(-1, -1, -1), next.offset(1, -1, 1))) {
            helper.setBlock(ground, Blocks.STONE);
        }
        ItemStack copy = new ItemStack(ModBlocks.TENT_CANVAS_ITEM.get());
        copy.set(ModDataComponents.TENT_ID.get(), first.id());
        pitch(helper, player, copy, next);
        helper.runAfterDelay(3, () -> {
            UUID second = tent(helper.getLevel(), helper.absolutePos(next)).tentId();
            check(helper, !second.equals(first.id()), () -> "two tents share the room " + second);
            check(helper, tent(helper.getLevel(), first.pos()).tentId().equals(first.id()), () -> "the first tent lost its room");
            helper.getLevel().removeBlock(helper.absolutePos(next), false);
            clear(helper);
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(first.pos()).inflate(6)).forEach(ItemEntity::discard);
            done(helper, player);
        });
    }



    // -- helpers ----------------------------------------------------------------------------------

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, GameType.SURVIVAL);
        WizardTestSupport.parkAtOrigin(helper, player);
        player.setYRot(0.0f);
        return player;
    }

    /** Uses the item on the ground a block north of {@code centre}, looking south, as a player does. */
    private static void pitch(GameTestHelper helper, ServerPlayer player, ItemStack stack, BlockPos centre) {
        for (BlockPos ground : BlockPos.betweenClosed(CENTRE.offset(-1, -1, -1), CENTRE.offset(1, -1, 1))) {
            helper.setBlock(ground, Blocks.STONE);
        }
        BlockPos ground = helper.absolutePos(centre.offset(0, -1, 0)).north();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setYRot(0.0f);
        Vec3 aside = Vec3.atBottomCenterOf(ground).add(0, 1, -2);
        player.snapTo(aside.x, aside.y, aside.z, 0.0f, 0.0f);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false)));
    }

    private static TentRecord pitched(GameTestHelper helper, ServerPlayer player) {
        pitch(helper, player, new ItemStack(ModBlocks.TENT_CANVAS_ITEM.get()), CENTRE);
        BlockPos centre = helper.absolutePos(CENTRE);
        check(helper, helper.getLevel().getBlockState(centre).is(ModBlocks.TENT_CANVAS.get()), () -> "no tent was pitched; in the way: "
                + BlockPos.betweenClosedStream(centre.offset(-1, 0, -1), centre.offset(1, 2, 1))
                        .filter(pos -> !helper.getLevel().getBlockState(pos).canBeReplaced())
                        .map(pos -> helper.getLevel().getBlockState(pos) + " at " + pos.immutable()).toList()
                + helper.getLevel().getEntities((Entity) null, new AABB(centre).inflate(2.0)) + ", module "
                + ModuleManager.state(Module.POCKET_DIMENSIONS));
        return TentRegistryData.get(helper.getLevel()).stands(tent(helper.getLevel(), centre).tentId(), helper.getLevel(), centre,
                Direction.NORTH);
    }

    private static TentBlockEntity tent(ServerLevel level, BlockPos centre) {
        return (TentBlockEntity) level.getBlockEntity(centre);
    }

    private static int parts(ServerLevel level, BlockPos centre) {
        int parts = 0;
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-1, 0, -1), centre.offset(1, 2, 1))) {
            if (level.getBlockState(pos).getBlock() instanceof TentPartBlock) {
                parts++;
            }
        }
        return parts;
    }


    private static void stepIn(GameTestHelper helper, ServerPlayer player, TentRecord tent, Vec3 at) {
        player.snapTo(at.x, at.y, at.z, tent.facing().getOpposite().toYRot(), 0.0f);
        TentService.tickTent(helper.getLevel(), tent.id(), tent.pos(), tent.facing());
        player.hasChangedDimension(); // what a client answers when it has arrived
    }

    private static void stepOut(ServerPlayer player, TentRecord tent, double past) {
        Vec3 at = tent.inward().there().subtract(Vec3.atLowerCornerOf(TentRoom.INTO.getUnitVec3i()).scale(past));
        player.snapTo(at.x, at.y, at.z, TentRoom.INTO.getOpposite().toYRot(), 0.0f);
        TentService.onPlayerTick(new PlayerTickEvent.Post(player));
    }

    private static boolean inRealm(ServerPlayer player) {
        return player.level().dimension().equals(ModDimensions.EXTENSION_REALM);
    }

    private static void clear(GameTestHelper helper) {
        BlockPos centre = helper.absolutePos(CENTRE);
        helper.getLevel().removeBlock(centre, false);
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(centre).inflate(2.5)).forEach(ItemEntity::discard);
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        WizardTestSupport.retire(helper, player);
        helper.succeed();
    }
}
