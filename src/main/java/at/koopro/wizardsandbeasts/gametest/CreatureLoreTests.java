package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.creature.CreatureDefinitionRegistry;
import at.koopro.wizardsandbeasts.creature.ability.CreatureAbility;
import at.koopro.wizardsandbeasts.creature.ability.LuringCackle;
import at.koopro.wizardsandbeasts.creature.ability.RepelledBy;
import at.koopro.wizardsandbeasts.creature.profile.CreatureActivity;
import at.koopro.wizardsandbeasts.creature.profile.HasActivity;
import at.koopro.wizardsandbeasts.entity.beast.HidebehindEntity;
import at.koopro.wizardsandbeasts.entity.beast.MooncalfEntity;
import at.koopro.wizardsandbeasts.entity.beast.RunespoorEntity;
import at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.wolf.WolfVariants;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/**
 * What the sources say a creature does, held against the running game: the Runespoor's three heads, the Hidebehind
 * behind its tree, the Moke shrinking, and who runs from what. Canon and reading are told apart in
 * {@code documentation/design/creatures/BEAST_RENAISSANCE.md} §3.
 *
 * <p>Every scenario runs alone, on its own floor, and undoes what it changed through {@link TestCleanup}.
 */
public final class CreatureLoreTests {

    private static final int Y = 6;
    private static final int TICKS = 1200;

    private CreatureLoreTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("lore_bespoke_beasts_sleep_and_show_it",
                "lore: Streeler, Runespoor, Augurey and Phoenix sleep at night, and the client is told",
                CreatureLoreTests::bespokeBeastsSleep, TICKS);
        tests.addAlone("lore_runespoor_warns_before_it_strikes",
                "lore: a Runespoor hisses at someone on its ground and strikes only when they come close",
                CreatureLoreTests::runespoorWarnsFirst, TICKS);
        tests.addAlone("lore_runespoor_heads_answer_for_themselves",
                "lore: the critic's bite is the venomous one; struck, the planner loses the thread and the critic bites back",
                CreatureLoreTests::runespoorHeadsAnswer, TICKS);
        tests.addAlone("lore_hidebehind_hides_behind_a_tree",
                "lore: looked at with a tree at hand, the Hidebehind puts the trunk between itself and the watcher",
                CreatureLoreTests::hidebehindHides, TICKS);
        tests.addAlone("lore_hidebehind_gives_itself_away",
                "lore: struck, a Hidebehind can be seen for a moment by everyone, then no longer",
                CreatureLoreTests::hidebehindRevealed, TICKS);
        tests.addAlone("lore_gnome_runs_and_does_not_vanish",
                "lore: a struck gnome bolts on foot; it does not teleport", CreatureLoreTests::gnomeBolts, TICKS);
        tests.addAlone("lore_moke_shrinks", "lore: a Moke someone walks up to shrinks, and grows back when left alone",
                CreatureLoreTests::mokeShrinks, TICKS);
        tests.addAlone("lore_yeti_backs_away_from_fire", "lore: a Yeti gives up its prey and backs off from a torch",
                CreatureLoreTests::yetiFearsFire, TICKS);
        tests.addAlone("lore_nogtail_runs_from_a_white_dog",
                "lore: a Nogtail runs from a snowy wolf and not from a grey one", CreatureLoreTests::nogtailFearsWhiteDog,
                TICKS);
        tests.addAlone("lore_erkling_cackle_draws_children",
                "lore: an Erkling's cackle draws a village child and leaves a grown villager alone",
                CreatureLoreTests::erklingLures, TICKS);
        tests.addAlone("lore_mooncalf_digs_itself_in",
                "lore: a Mooncalf is seen digging itself in before it is gone, and out of reach at once",
                CreatureLoreTests::mooncalfDigsIn, TICKS);
    }

    // ── set-up ──────────────────────────────────────────────────────────────────────────────────

    /** A stone floor 0..12 by 0..8 with a glass rail, cleared above, gone at the end. */
    private static CreatureArena stage(GameTestHelper helper) {
        WizardTestSupport.forceChunks(helper, new BlockPos(-2, Y, -2), new BlockPos(24, Y, 12));
        for (int x = -1; x <= 13; x++) {
            for (int z = -1; z <= 9; z++) {
                boolean edge = x < 0 || x > 12 || z < 0 || z > 8;
                helper.setBlock(new BlockPos(x, Y - 1, z), Blocks.STONE);
                for (int y = Y; y <= Y + 5; y++) {
                    helper.setBlock(new BlockPos(x, y, z), edge && y < Y + 3 ? Blocks.GLASS : Blocks.AIR);
                }
            }
        }
        TestCleanup.guard(helper, () -> {
            for (int x = -1; x <= 13; x++) {
                for (int z = -1; z <= 9; z++) {
                    for (int y = Y - 1; y <= Y + 5; y++) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.AIR);
                    }
                }
            }
        });
        return CreatureArena.at(helper, Y);
    }

    private static void ticking(GameTestHelper helper) {
        WizardTestSupport.checkChunksTick(helper, new BlockPos(-2, Y, -2), new BlockPos(14, Y, 10));
    }

    private static void dayTime(GameTestHelper helper, long time) {
        ServerLevel level = helper.getLevel();
        long original = level.getDayTime();
        TestCleanup.guard(helper, () -> level.setDayTime(original));
        level.setDayTime(time);
    }

    private static <M extends net.minecraft.world.entity.Mob> M awake(M mob) {
        mob.setNoAi(false);
        mob.setNoGravity(false);
        return mob;
    }

    /** The ability as the creature's shipped definition declares it. */
    private static <A extends CreatureAbility> A ability(GenericBeastEntity beast, Class<A> kind) {
        return CreatureDefinitionRegistry.snapshot().get(beast.creatureId()).abilities().stream()
                .filter(kind::isInstance).map(kind::cast).findFirst().orElseThrow();
    }

    private static ServerPlayer person(GameTestHelper helper, String name) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, GameType.SURVIVAL);
        TestCleanup.guard(helper, () -> WizardTestSupport.retire(helper, player));
        player.setNoGravity(true);
        return player;
    }

    private static void stand(GameTestHelper helper, ServerPlayer player, double x, double z, float yaw) {
        Vec3 at = helper.absoluteVec(new Vec3(x, Y, z));
        player.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        player.setYHeadRot(yaw);
    }

    /** The world direction (as a yaw) from one spot of the stage to another, however the test structure is turned. */
    private static float yawTo(GameTestHelper helper, Vec3 from, Vec3 to) {
        Vec3 d = helper.absoluteVec(to).subtract(helper.absoluteVec(from));
        return (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0);
    }

    // ── scenarios ───────────────────────────────────────────────────────────────────────────────

    private static void bespokeBeastsSleep(GameTestHelper helper) {
        CreatureArena arena = stage(helper);
        String[] ids = {"streeler", "runespoor", "augurey", "phoenix"};
        PathfinderMob[] mobs = new PathfinderMob[ids.length];
        helper.startSequence()
                .thenWaitUntil(() -> ticking(helper))
                .thenExecute(() -> {
                    dayTime(helper, 18000L);
                    for (int i = 0; i < ids.length; i++) {
                        mobs[i] = awake(arena.creature(ids[i], 1 + i * 3, 4));
                    }
                })
                .thenWaitUntil(() -> {
                    for (PathfinderMob mob : mobs) {
                        check(helper, ((HasActivity) mob).activity() == CreatureActivity.SLEEP, () -> mob.getType()
                                .getDescriptionId() + " shows " + ((HasActivity) mob).activity() + " in the dead of night");
                        check(helper, mob.onGround(), () -> mob.getType().getDescriptionId() + " sleeps in mid-air");
                    }
                })
                .thenSucceed();
    }

    private static void runespoorWarnsFirst(GameTestHelper helper) {
        CreatureArena arena = stage(helper);
        RunespoorEntity[] snake = new RunespoorEntity[1];
        ServerPlayer[] person = new ServerPlayer[1];
        helper.startSequence()
                .thenWaitUntil(() -> ticking(helper))
                .thenExecute(() -> {
                    dayTime(helper, 6000L);
                    snake[0] = awake((RunespoorEntity) arena.creature("runespoor", 1, 4));
                    person[0] = person(helper, "wandb-lore-snake");
                    stand(helper, person[0], 11.5, 4.5, 0);
                })
                .thenWaitUntil(() -> check(helper, snake[0].activity() == CreatureActivity.THREATEN,
                        () -> "it shows " + snake[0].activity() + " to someone at the edge of its ground"))
                .thenExecute(() -> {
                    check(helper, snake[0].getTarget() == null, () -> "it attacked someone it was only warning");
                    Vec3 near = snake[0].position();
                    person[0].snapTo(near.x + 1.5, near.y, near.z, 0, 0);
                })
                .thenWaitUntil(() -> check(helper, snake[0].getTarget() == person[0],
                        () -> "someone stands over it and it does nothing"))
                .thenSucceed();
    }

    private static void runespoorHeadsAnswer(GameTestHelper helper) {
        CreatureArena arena = stage(helper);
        ServerLevel level = helper.getLevel();
        helper.startSequence()
                .thenWaitUntil(() -> ticking(helper))
                .thenExecute(() -> {
                    RunespoorEntity snake = (RunespoorEntity) arena.creature("runespoor", 3, 4);
                    Villager first = arena.spawn(EntityType.VILLAGER, 5, 4);
                    Villager second = arena.spawn(EntityType.VILLAGER, 5, 6);
                    snake.doHurtTarget(level, first);
                    check(helper, first.hasEffect(MobEffects.POISON), () -> "the critic bit and there was no venom");
                    snake.doHurtTarget(level, second);
                    check(helper, !second.hasEffect(MobEffects.POISON), () -> "the planner's bite was venomous");

                    Zombie attacker = arena.spawn(EntityType.ZOMBIE, 3, 6);
                    attacker.removeAllEffects();
                    snake.getParts()[0].hurtServer(level, level.damageSources().mobAttack(attacker), 1.0f);
                    check(helper, snake.atALoss(), () -> "its planner was struck and it still knew what to do");
                    snake.invulnerableTime = 0;
                    Villager striker = arena.spawn(EntityType.VILLAGER, 3, 3);
                    snake.getParts()[2].hurtServer(level, level.damageSources().mobAttack(striker), 1.0f);
                    check(helper, striker.hasEffect(MobEffects.POISON), () -> "the critic was struck and took it quietly");
                })
                .thenSucceed();
    }

    private static void hidebehindHides(GameTestHelper helper) {
        CreatureArena arena = stage(helper);
        HidebehindEntity[] beast = new HidebehindEntity[1];
        Vec3 watcher = new Vec3(2.5, Y, 4.5);
        Vec3 tree = new Vec3(6.5, Y, 4.5);
        helper.startSequence()
                .thenWaitUntil(() -> ticking(helper))
                .thenExecute(() -> {
                    dayTime(helper, 18000L);
                    for (int y = Y; y < Y + 4; y++) {
                        helper.setBlock(new BlockPos(6, y, 4), Blocks.OAK_LOG);
                    }
                    beast[0] = awake((HidebehindEntity) arena.creature("hidebehind", 6, 6));
                    ServerPlayer person = person(helper, "wandb-lore-watcher");
                    stand(helper, person, watcher.x, watcher.z, yawTo(helper, watcher, tree));
                })
                .thenWaitUntil(() -> {
                    Vec3 toTree = helper.absoluteVec(tree).subtract(helper.absoluteVec(watcher)).normalize();
                    Vec3 toBeast = beast[0].position().subtract(helper.absoluteVec(watcher));
                    double sideways = toBeast.subtract(toTree.scale(toBeast.dot(toTree))).horizontalDistance();
                    check(helper, toBeast.dot(toTree) > 4.7 && sideways < 0.5
                                    && beast[0].activity() == CreatureActivity.REST,
                            () -> "not behind the trunk: " + toBeast + " from the watcher, showing " + beast[0].activity());
                })
                .thenSucceed();
    }

    private static void hidebehindRevealed(GameTestHelper helper) {
        CreatureArena arena = stage(helper);
        HidebehindEntity[] beast = new HidebehindEntity[1];
        helper.startSequence()
                .thenWaitUntil(() -> ticking(helper))
                .thenExecute(() -> {
                    beast[0] = awake((HidebehindEntity) arena.creature("hidebehind", 6, 4));
                    check(helper, beast[0].isInvisible(), () -> "an unprovoked Hidebehind is in plain sight");
                    beast[0].hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1.0f);
                    check(helper, beast[0].revealed() && !beast[0].isInvisible(), () -> "struck, it stayed unseen");
                })
                .thenWaitUntil(() -> check(helper, beast[0].isInvisible(), () -> "it never vanished again"))
                .thenSucceed();
    }

    private static void gnomeBolts(GameTestHelper helper) {
        CreatureArena arena = stage(helper);
        GenericBeastEntity[] gnome = new GenericBeastEntity[1];
        Vec3[] last = new Vec3[1];
        double[] furthestStep = new double[1];
        Vec3[] start = new Vec3[1];
        helper.startSequence()
                .thenWaitUntil(() -> ticking(helper))
                .thenExecute(() -> {
                    dayTime(helper, 6000L);
                    gnome[0] = awake((GenericBeastEntity) arena.creature("gnome", 2, 4));
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    Zombie striker = arena.spawn(EntityType.ZOMBIE, 1, 4);
                    start[0] = gnome[0].position();
                    last[0] = start[0];
                    gnome[0].hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(striker), 1.0f);
                })
                .thenExecuteFor(40, () -> {
                    furthestStep[0] = Math.max(furthestStep[0], gnome[0].position().distanceTo(last[0]));
                    last[0] = gnome[0].position();
                })
                .thenExecute(() -> {
                    check(helper, furthestStep[0] < 1.2, () -> "it jumped " + furthestStep[0] + " blocks in one tick");
                    check(helper, gnome[0].position().distanceTo(start[0]) > 3.0,
                            () -> "struck, it only got " + gnome[0].position().distanceTo(start[0]) + " blocks away");
                })
                .thenSucceed();
    }

    private static void mokeShrinks(GameTestHelper helper) {
        CreatureArena arena = stage(helper);
        GenericBeastEntity[] moke = new GenericBeastEntity[1];
        ServerPlayer[] person = new ServerPlayer[1];
        helper.startSequence()
                .thenWaitUntil(() -> ticking(helper))
                .thenExecute(() -> {
                    // Ticking but held in place: the claim is about its size.
                    moke[0] = (GenericBeastEntity) arena.creature("moke", 2, 4);
                    check(helper, moke[0].getSizeScale() == 1.0f, () -> "setup: it started small");
                    person[0] = person(helper, "wandb-lore-moke");
                    stand(helper, person[0], 4.5, 4.5, 0);
                })
                .thenWaitUntil(() -> check(helper, moke[0].getSizeScale() <= 0.21f && moke[0].getBbHeight() < 0.25f,
                        () -> "someone walked up to it and it is still " + moke[0].getSizeScale() + " of its size"))
                .thenExecute(() -> person[0].snapTo(person[0].getX(), person[0].getY() + 40, person[0].getZ()))
                .thenWaitUntil(() -> check(helper, moke[0].getSizeScale() == 1.0f, () -> "left alone, it stayed small"))
                .thenSucceed();
    }

    private static void yetiFearsFire(GameTestHelper helper) {
        CreatureArena arena = stage(helper);
        GenericBeastEntity[] yeti = new GenericBeastEntity[1];
        ServerPlayer[] person = new ServerPlayer[1];
        helper.startSequence()
                .thenWaitUntil(() -> ticking(helper))
                .thenExecute(() -> {
                    yeti[0] = awake((GenericBeastEntity) arena.creature("yeti", 6, 4));
                    person[0] = person(helper, "wandb-lore-yeti");
                    stand(helper, person[0], 1.5, 4.5, 0);
                    person[0].setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
                    yeti[0].setTarget(person[0]);
                })
                .thenWaitUntil(() -> check(helper, yeti[0].getTarget() == null && yeti[0].distanceTo(person[0]) > 7.0,
                        () -> "with a torch in its face it is " + yeti[0].distanceTo(person[0]) + " blocks off, after "
                                + yeti[0].getTarget()))
                .thenSucceed();
    }

    private static void nogtailFearsWhiteDog(GameTestHelper helper) {
        CreatureArena arena = stage(helper);
        helper.startSequence()
                .thenWaitUntil(() -> ticking(helper))
                .thenExecute(() -> {
                    GenericBeastEntity nogtail = (GenericBeastEntity) arena.creature("nogtail", 2, 4);
                    RepelledBy fear = ability(nogtail, RepelledBy.class);
                    Wolf wolf = arena.spawn(EntityType.WOLF, 6, 4);
                    var coats = helper.getLevel().registryAccess().lookupOrThrow(Registries.WOLF_VARIANT);
                    wolf.setComponent(DataComponents.WOLF_VARIANT, coats.getOrThrow(WolfVariants.PALE));
                    check(helper, fear.feared(nogtail) == null, () -> "it ran from a pale wolf");
                    wolf.setComponent(DataComponents.WOLF_VARIANT, coats.getOrThrow(WolfVariants.SNOWY));
                    check(helper, fear.feared(nogtail) != null, () -> "a pure white dog did not trouble it");
                })
                .thenSucceed();
    }

    private static void erklingLures(GameTestHelper helper) {
        CreatureArena arena = stage(helper);
        helper.startSequence()
                .thenWaitUntil(() -> ticking(helper))
                .thenExecute(() -> {
                    GenericBeastEntity erkling = (GenericBeastEntity) arena.creature("erkling", 2, 4);
                    Villager child = arena.spawn(EntityType.VILLAGER, 9, 4);
                    child.setAge(-24000);
                    Villager grown = arena.spawn(EntityType.VILLAGER, 9, 6);
                    LuringCackle cackle = ability(erkling, LuringCackle.class);
                    int drawn = cackle.cackle(erkling);
                    check(helper, drawn == 1, () -> "the cackle drew " + drawn + ", expected the one child");
                    check(helper, child.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)
                                    && !grown.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET),
                            () -> "the wrong one is on its way");
                })
                .thenSucceed();
    }

    private static void mooncalfDigsIn(GameTestHelper helper) {
        stage(helper);
        MooncalfEntity[] calf = new MooncalfEntity[1];
        helper.startSequence()
                .thenWaitUntil(() -> ticking(helper))
                .thenExecute(() -> {
                    dayTime(helper, 6000L);   // by day it is burrowed, whatever the moon
                    calf[0] = helper.spawn(ModEntities.MOONCALF.get(), new BlockPos(6, Y, 4));
                    TestCleanup.guard(helper, () -> calf[0].discard());
                    calf[0].setNoAi(true);
                })
                .thenWaitUntil(() -> check(helper, calf[0].isInvisible(), () -> "a burrowed mooncalf stands on the grass"))
                .thenExecute(() -> {
                    calf[0].refreshMoon(helper.getLevel(), true);
                    calf[0].tick();
                    check(helper, !calf[0].isInvisible(), () -> "the moon is up and it is still underground");
                    calf[0].refreshMoon(helper.getLevel(), false);
                    calf[0].tick();
                    check(helper, !calf[0].isInvisible(), () -> "it was gone at once, nobody could see it dig");
                    check(helper, !calf[0].isPickable() && !calf[0].isAttackable(), () -> "digging in, it could be struck");
                })
                .thenWaitUntil(() -> check(helper, calf[0].isInvisible(), () -> "it never finished digging"))
                .thenSucceed();
    }
}
