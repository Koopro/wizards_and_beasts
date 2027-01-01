package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.artefact.portrait.PortraitLife;
import at.koopro.wizardsandbeasts.artefact.portrait.PortraitMind;
import at.koopro.wizardsandbeasts.artefact.portrait.PortraitVisit;
import at.koopro.wizardsandbeasts.artefact.portrait.Portraits;
import at.koopro.wizardsandbeasts.artefact.portrait.Sitter;
import at.koopro.wizardsandbeasts.artefact.staircase.Flight;
import at.koopro.wizardsandbeasts.artefact.staircase.StaircasePivotBlockEntity;
import at.koopro.wizardsandbeasts.artefact.staircase.TurningStaircase;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** The magical house: portraits that live and keep doors, and staircases that turn. */
public final class MagicalHouseTests {

    private static final int TURN = TurningStaircase.STIRS + 170;

    private MagicalHouseTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("magic_portraits_visit_and_pass_it_on",
                "portraits: one calls on another, both know afterwards what either saw, and both are home again",
                MagicalHouseTests::visit, 900);
        tests.addAlone("magic_portrait_password_opens_the_wall",
                "portraits: the wrong word does nothing; the right one parts the wall, which comes back block for block",
                MagicalHouseTests::password, 400);
        tests.addAlone("magic_portrait_sees_only_what_can_be_seen",
                "portraits: a cloaked player and one behind the wall are not noticed, one in front is",
                MagicalHouseTests::sight);
        tests.addAlone("magic_portrait_keeps_itself",
                "portraits: knocked off the wall it drops as the same portrait; its password survives a save",
                MagicalHouseTests::keeps);
        tests.addAlone("magic_staircase_turns_with_a_rider",
                "staircase: the flight comes to rest at the other landing, whole, and carries a villager there",
                MagicalHouseTests::turns, 400);
        tests.addAlone("magic_staircase_stays_when_it_cannot",
                "staircase: no stairs, no second landing or a wall in the way, and nothing moves",
                MagicalHouseTests::stays);
        tests.addAlone("magic_staircase_survives_a_reload",
                "staircase: saved half way round and loaded again it still comes to rest with every block",
                MagicalHouseTests::reload, 400);
        tests.addAlone("magic_staircase_killed_gives_back_its_blocks",
                "staircase: killed on the way it puts its blocks down",
                MagicalHouseTests::killed, 400);
    }

    // -- portraits ----------------------------------------------------------------------------------------------------

    /** A wall two thick along x at z = 0 and 1, its front to the north (-z), and a floor on both sides. */
    private static void wall(GameTestHelper helper) {
        WizardTestSupport.forceChunks(helper, new BlockPos(-2, 0, -6), new BlockPos(12, 6, 8));
        for (int x = -1; x <= 11; x++) {
            for (int z = -5; z <= 6; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE_BRICKS);
            }
            for (int y = 2; y <= 6; y++) {
                helper.setBlock(x, y, 0, Blocks.STONE_BRICKS);
                helper.setBlock(x, y, 1, x % 2 == 0 ? Blocks.OAK_PLANKS : Blocks.BRICKS);
            }
        }
    }

    private static Painting hang(GameTestHelper helper, Sitter sitter, int x) {
        ServerLevel level = helper.getLevel();
        var key = ResourceKey.create(Registries.PAINTING_VARIANT,
                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, sitter.variant()));
        Painting painting = new Painting(level, helper.absolutePos(new BlockPos(x, 3, -1)), Direction.NORTH,
                level.registryAccess().lookupOrThrow(Registries.PAINTING_VARIANT).getOrThrow(key));
        check(helper, painting.survives(), () -> "setup: the portrait does not hang");
        level.addFreshEntity(painting);
        check(helper, Sitter.of(painting) == sitter, () -> "setup: not the portrait asked for");
        return painting;
    }

    private static ServerPlayer visitor(GameTestHelper helper, String name, double x, double z) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(new BlockPos(0, 2, 0));
        player.teleportTo(at.getX() + x, at.getY(), at.getZ() + z);
        player.setNoGravity(true);
        WizardTestSupport.atEnd(helper, () -> WizardTestSupport.retire(helper, player));
        return player;
    }

    private static void visit(GameTestHelper helper) {
        wall(helper);
        ServerLevel level = helper.getLevel();
        Painting witch = hang(helper, Sitter.STERN_WITCH, 2);
        Painting banker = hang(helper, Sitter.GOBLIN_BANKER, 8);
        ServerPlayer player = visitor(helper, "Passer", 2.5, -3);
        check(helper, Portraits.canCall(witch, banker) || Portraits.life(banker).asleep(level.getGameTime(), level.getDayTime()),
                () -> "the witch may not call on the banker");
        long[] called = {0};
        helper.runAfterDelay(15, () -> check(helper, Portraits.mind(witch).passers().stream()
                .anyMatch(p -> p.who().equals(player.getUUID())) || Portraits.life(witch).asleep(level.getGameTime(), level.getDayTime()),
                () -> "the witch did not notice who stood before her"));
        helper.runAfterDelay(20, () -> {
            Portraits.call(level, witch, Sitter.STERN_WITCH, banker, 200);
            called[0] = Portraits.life(witch).away().map(PortraitVisit::leaves).orElse(0L);
            check(helper, Portraits.life(banker).guest().isPresent() && Portraits.life(witch).away().isPresent(),
                    () -> "nobody set out");
            check(helper, !Portraits.canCall(banker, witch), () -> "the banker may leave his guest");
        });
        helper.runAfterDelay(30 + 36, () -> check(helper, !Portraits.life(witch).atHome(level.getGameTime()),
                () -> "the witch is still in her frame"));
        long most = 20 + 2 * (36 + 160) + 200 + 2 * 36 + 20;
        helper.runAfterDelay(most, () -> {
            // Portraits call on each other of their own accord, so by now one may have set out anew.
            long now = level.getGameTime();
            var away = Portraits.life(witch).away();
            var guest = Portraits.life(banker).guest();
            check(helper, away.isEmpty() || away.get().leaves() > called[0], () -> "the visit never ended: now " + now + ", " + away);
            check(helper, guest.isEmpty() || guest.get().leaves() > called[0], () -> "the guest never left: now " + now + ", " + guest);
            check(helper, away.isPresent() || Portraits.life(witch).atHome(now), () -> "the witch is not home");
            helper.succeed();
        });
    }

    private static void password(GameTestHelper helper) {
        wall(helper);
        ServerLevel level = helper.getLevel();
        Painting lady = hang(helper, Sitter.LADY_IN_ROSE, 4);
        ServerPlayer owner = visitor(helper, "Owner", 4.5, -3);
        AABB wall = new AABB(helper.absolutePos(new BlockPos(-1, 2, 0))).minmax(new AABB(helper.absolutePos(new BlockPos(11, 6, 1))));
        List<BlockState> before = BlockPos.betweenClosedStream(wall.deflate(0.01)).map(level::getBlockState).toList();

        owner.setShiftKeyDown(true);
        Portraits.speakTo(lady, Sitter.LADY_IN_ROSE, owner);
        owner.setShiftKeyDown(false);
        check(helper, Portraits.hear(owner, "Caput Draconis"), () -> "the new password was not taken");
        check(helper, Portraits.mind(lady).watchword().isPresent(), () -> "she has no password");
        check(helper, !Portraits.hear(owner, "pig snout") && !Portraits.life(lady).isOpen(), () -> "a wrong word opened her");
        check(helper, Portraits.hear(owner, "caput draconis!"), () -> "the right word was not heard");
        check(helper, Portraits.life(lady).isOpen(), () -> "she did not swing open");
        long gone = BlockPos.betweenClosedStream(wall.deflate(0.01)).filter(p -> level.getBlockState(p).is(ModBlocks.PORTRAIT_HOLE)).count();
        check(helper, gone == 3 * 3 * 2, () -> "the opening is " + gone + " blocks, not 3 by 3 by 2");
        helper.runAfterDelay(40, () -> check(helper, lady.isAlive() && lady.survives(), () -> "the portrait fell from its open wall"));
        helper.runAfterDelay(160, () -> {
            check(helper, !Portraits.life(lady).isOpen(), () -> "she never closed");
            check(helper, BlockPos.betweenClosedStream(wall.deflate(0.01)).map(level::getBlockState).toList().equals(before),
                    () -> "the wall did not come back as it was");
            BlockPos back = helper.absolutePos(new BlockPos(4, 3, 1));
            check(helper, !Portraits.push(owner, back), () -> "pushed open from the front, without the word");
            BlockPos inside = helper.absolutePos(new BlockPos(4, 2, 3));
            owner.teleportTo(inside.getX() + 0.5, inside.getY(), inside.getZ() + 0.5);
            check(helper, Portraits.push(owner, back) && Portraits.life(lady).isOpen(), () -> "a push from inside did not open her");
            helper.succeed();
        });
    }

    private static void sight(GameTestHelper helper) {
        wall(helper);
        Painting friar = hang(helper, Sitter.JOLLY_FRIAR, 4);
        ServerPlayer player = visitor(helper, "Seen", 4.5, -3);
        check(helper, Portraits.sees(friar, player), () -> "a player in front is not seen");
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 200));
        player.setInvisible(true);
        check(helper, !Portraits.sees(friar, player), () -> "an invisible player is seen");
        player.removeAllEffects();
        player.setInvisible(false);
        BlockPos behind = helper.absolutePos(new BlockPos(4, 2, 4));
        player.teleportTo(behind.getX() + 0.5, behind.getY(), behind.getZ() + 0.5);
        check(helper, !Portraits.sees(friar, player), () -> "a player behind the wall is seen");
        helper.succeed();
    }

    private static void keeps(GameTestHelper helper) {
        wall(helper);
        ServerLevel level = helper.getLevel();
        Painting knight = hang(helper, Sitter.PORTLY_KNIGHT, 5);
        ServerPlayer owner = visitor(helper, "Keeper", 5.5, -3);
        owner.setShiftKeyDown(true);
        Portraits.speakTo(knight, Sitter.PORTLY_KNIGHT, owner);
        owner.setShiftKeyDown(false);
        Portraits.hear(owner, "Oddsbodikins");
        Painting again = (Painting) reloaded(helper, knight);
        check(helper, Portraits.mind(again).watchword().map(PortraitMind.Watchword::word).equals(Optional.of("Oddsbodikins")),
                () -> "the password was lost with the save");
        check(helper, Portraits.life(again).getClass() == PortraitLife.class && Sitter.of(again) == Sitter.PORTLY_KNIGHT, () -> "it is another picture now");

        knight.dropItem(level, null);
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, knight.getBoundingBox().inflate(2));
        check(helper, drops.size() == 1 && drops.getFirst().getItem().get(DataComponents.PAINTING_VARIANT) != null
                        && drops.getFirst().getItem().get(DataComponents.PAINTING_VARIANT).equals(knight.getVariant()),
                () -> "it dropped " + drops.stream().map(ItemEntity::getItem).toList());
        helper.succeed();
    }

    private static Entity reloaded(GameTestHelper helper, Entity entity) {
        ServerLevel level = helper.getLevel();
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        check(helper, entity.save(output), () -> "it is not saved at all");
        CompoundTag tag = output.buildResult();
        Entity again = EntityType.create(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag),
                level, EntitySpawnReason.LOAD).orElseThrow();
        return again;
    }

    // -- staircases ---------------------------------------------------------------------------------------------------

    private static final BlockPos PIVOT = new BlockPos(8, 2, 8);
    private static final int STEPS = 4;

    /** Three lanes of four steps going north from the pivot, and a landing for each of {@code sides}. */
    private static StaircasePivotBlockEntity hall(GameTestHelper helper, Direction... sides) {
        WizardTestSupport.forceChunks(helper, new BlockPos(-2, 0, -2), new BlockPos(18, 9, 18));
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                helper.setBlock(PIVOT.offset(x, 0, z), Blocks.STONE_BRICKS);
            }
        }
        helper.setBlock(PIVOT, ModBlocks.STAIRCASE_PIVOT.get());
        for (int step = 0; step < STEPS; step++) {
            for (int x = -1; x <= 1; x++) {
                helper.setBlock(PIVOT.offset(x, 1 + step, -2 - step),
                        Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
            }
        }
        for (Direction side : sides) {
            for (int across = -1; across <= 1; across++) {
                helper.setBlock(PIVOT.relative(side, STEPS + 2).relative(side.getClockWise(), across).above(STEPS), Blocks.STONE_BRICKS);
            }
        }
        return helper.getBlockEntity(PIVOT, StaircasePivotBlockEntity.class);
    }

    private static long stairs(GameTestHelper helper, Direction toward) {
        long found = 0;
        for (int step = 0; step < STEPS; step++) {
            for (int across = -1; across <= 1; across++) {
                BlockState state = helper.getBlockState(PIVOT.relative(toward, 2 + step).relative(toward.getClockWise(), across).above(1 + step));
                if (state.is(Blocks.STONE_BRICK_STAIRS) && state.getValue(StairBlock.FACING) == toward) {
                    found++;
                }
            }
        }
        return found;
    }

    private static TurningStaircase moving(GameTestHelper helper) {
        List<TurningStaircase> moving = helper.getLevel().getEntitiesOfClass(TurningStaircase.class,
                new AABB(helper.absolutePos(PIVOT)).inflate(2));
        check(helper, moving.size() == 1, () -> moving.size() + " staircases are turning");
        return moving.getFirst();
    }

    private static void turns(GameTestHelper helper) {
        StaircasePivotBlockEntity pivot = hall(helper, Direction.NORTH, Direction.EAST);
        check(helper, pivot.turn(helper.getLevel()) == StaircasePivotBlockEntity.Answer.TURNS, () -> "it did not set off");
        check(helper, pivot.turn(helper.getLevel()) == StaircasePivotBlockEntity.Answer.ALREADY, () -> "it set off twice");
        Villager villager = helper.spawn(EntityType.VILLAGER, PIVOT.offset(0, 4, -4));
        villager.setNoAi(true);
        BlockPos stood = helper.absolutePos(PIVOT.offset(0, 0, -4));
        villager.setPos(stood.getX() + 0.5, stood.getY() + 4.0, stood.getZ() + 0.5);
        helper.runAfterDelay(TurningStaircase.STIRS + 40, () -> {
            check(helper, stairs(helper, Direction.NORTH) == 0 && stairs(helper, Direction.EAST) == 0, () -> "the blocks are still in the world");
            moving(helper);
        });
        helper.runAfterDelay(TURN, () -> {
            check(helper, stairs(helper, Direction.EAST) == STEPS * 3, () -> stairs(helper, Direction.EAST) + " of 12 steps arrived");
            check(helper, stairs(helper, Direction.NORTH) == 0, () -> "stairs were left behind");
            BlockPos there = helper.absolutePos(PIVOT.offset(4, 0, 0));
            double off = Math.hypot(villager.getX() - there.getX() - 0.5, villager.getZ() - there.getZ() - 0.5);
            check(helper, off < 0.6, () -> "the villager was left " + off + " blocks from their step");
            check(helper, villager.getY() > there.getY() + 3 && villager.isAlive(), () -> "the villager fell to " + villager.getY());
            check(helper, helper.getLevel().getEntitiesOfClass(TurningStaircase.class,
                    new AABB(helper.absolutePos(PIVOT)).inflate(2)).isEmpty(), () -> "the moving staircase is still about");
            helper.succeed();
        });
    }

    private static void stays(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StaircasePivotBlockEntity pivot = hall(helper, Direction.NORTH);
        check(helper, pivot.turn(level) == StaircasePivotBlockEntity.Answer.NOWHERE, () -> "it left for no landing");
        hall(helper, Direction.NORTH, Direction.EAST);
        helper.setBlock(PIVOT.offset(3, 3, -3), Blocks.BEDROCK);
        check(helper, pivot.turn(level) == StaircasePivotBlockEntity.Answer.NOWHERE, () -> "it went through a wall");
        helper.setBlock(PIVOT.offset(3, 3, -3), Blocks.AIR);
        helper.setBlock(PIVOT.offset(0, 1, -2), Blocks.AIR);
        check(helper, pivot.turn(level) == StaircasePivotBlockEntity.Answer.NO_STAIRS, () -> "it turned a flight without a foot");
        helper.succeed();
    }

    private static void reload(GameTestHelper helper) {
        StaircasePivotBlockEntity pivot = hall(helper, Direction.NORTH, Direction.WEST);
        pivot.turn(helper.getLevel());
        helper.runAfterDelay(TurningStaircase.STIRS + 40, () -> {
            TurningStaircase staircase = moving(helper);
            Entity again = reloaded(helper, staircase);
            staircase.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            check(helper, stairs(helper, Direction.WEST) == 0, () -> "unloading put the blocks down and saved them too");
            check(helper, helper.getLevel().addFreshEntity(again), () -> "it did not come back");
        });
        helper.runAfterDelay(TURN, () -> {
            check(helper, stairs(helper, Direction.WEST) == STEPS * 3, () -> stairs(helper, Direction.WEST) + " of 12 steps arrived");
            helper.succeed();
        });
    }

    private static void killed(GameTestHelper helper) {
        StaircasePivotBlockEntity pivot = hall(helper, Direction.NORTH, Direction.EAST);
        pivot.turn(helper.getLevel());
        helper.runAfterDelay(TurningStaircase.STIRS + 40, () -> {
            moving(helper).kill(helper.getLevel());
            check(helper, stairs(helper, Direction.EAST) == STEPS * 3, () -> stairs(helper, Direction.EAST) + " of 12 steps were given back");
            Map<BlockPos, BlockState> flight = Flight.at(helper.getLevel(), helper.absolutePos(PIVOT)).byPlace(BlockPos.ZERO);
            check(helper, flight.size() == STEPS * 3, () -> "the flight is not whole");
            helper.succeed();
        });
    }
}
