package at.koopro.wizardsandbeasts.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.level.ChunkPos;

import java.util.List;

/**
 * The harness's own promises about time. A GameTest server never waits between ticks, so anything the server does in
 * real time (chunks generated on worker threads, entities read back from disk) takes many more ticks than it would in a
 * game, and a wait counted in ticks runs out early.
 *
 * <ul>
 *   <li>When {@link WizardTestSupport#forceChunks} returns, every chunk in its box ticks entities. Scenarios build on
 *       it without waiting; before it held, a full suite failed one of them now and then (a red cap that never
 *       ticked, a giant stopped at the edge of a chunk that did not tick, an ecology scenario whose 1200-tick chunk
 *       wait ran out in a quarter of a second).</li>
 *   <li>A wait wrapped in {@link WizardTestSupport#inRealTime} gets real time per tick, so work that takes a second
 *       is waited for in about twenty ticks, as on a real server.</li>
 * </ul>
 */
final class HarnessTimingTests {

    /**
     * How far out the box is put: far enough that no scenario of this run has loaded it, so its chunks and every
     * chunk around them must be generated first, which is the slow case. Test positions are random per run.
     */
    private static final int FAR = 2048;

    private HarnessTimingTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("harness_forced_chunks_tick_entities_when_forcing_returns",
                "harness: chunks never loaded before tick entities as soon as forceChunks returns; an entity there is found and ticks",
                HarnessTimingTests::forcedChunksTickAtOnce);
        tests.addAlone("harness_a_real_time_wait_runs_at_a_real_pace",
                "harness: a wait on work that takes a second of real time takes about twenty ticks, as on a real server",
                HarnessTimingTests::realTimeWaitIsPaced, 2000);
    }

    /**
     * Work that takes one second of real time is waited for with {@link WizardTestSupport#inRealTime}: at a real
     * server's 50 ms a tick that is twenty waiting ticks, and five more are allowed for the moments the work and the
     * tick do not line up. Counted, not timed out: how many ticks a GameTest server fits into a second depends on what
     * else it is doing (a fraction of a millisecond each deep in a suite, ten just after it starts).
     */
    private static void realTimeWaitIsPaced(GameTestHelper helper) {
        java.util.concurrent.atomic.AtomicBoolean done = new java.util.concurrent.atomic.AtomicBoolean();
        java.util.concurrent.CompletableFuture.runAsync(() -> done.set(true),
                java.util.concurrent.CompletableFuture.delayedExecutor(1, java.util.concurrent.TimeUnit.SECONDS));
        int[] waited = {0};
        helper.startSequence()
                .thenWaitUntil(WizardTestSupport.inRealTime(() -> {
                    waited[0]++;
                    WizardTestSupport.check(helper, done.get(), () -> "one second of real work not done after "
                            + waited[0] + " ticks");
                }))
                .thenExecute(() -> WizardTestSupport.check(helper, waited[0] <= 25, () -> "a one-second wait took "
                        + waited[0] + " ticks; at a real pace it is about twenty"))
                .thenSucceed();
    }

    private static void forcedChunksTickAtOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos min = new BlockPos(FAR, 1, 0);
        BlockPos max = new BlockPos(FAR + 40, 1, 40);
        WizardTestSupport.forceChunks(helper, min, max);
        // In the same tick, with no wait of any kind.
        BlockPos absoluteMin = helper.absolutePos(min);
        List<ChunkPos> area = ChunkPos.rangeClosed(new ChunkPos(absoluteMin), new ChunkPos(helper.absolutePos(max))).toList();
        List<ChunkPos> waiting = area.stream()
                .filter(chunk -> !ChunkReadiness.entityTicking(level, chunk, absoluteMin.getY())).toList();
        if (!waiting.isEmpty()) {
            helper.fail(waiting.size() + " of " + area.size() + " forced chunks do not tick entities when forceChunks "
                    + "returns; first " + ChunkReadiness.describe(level, waiting.get(0)) + "; " + ChunkReadiness.server(level));
            return;
        }
        Cow cow = helper.spawn(EntityType.COW, new BlockPos(FAR + 20, 1, 20));
        cow.setNoAi(true);
        // An area query skips entity sections that are not yet accessible. A noise looked for the creature it should
        // frighten this way, in a chunk forced the same tick, and found nobody (ecology_life_running_person_frightens_
        // the_shy, full suite 2026-12-09).
        if (!level.getEntitiesOfClass(Cow.class, cow.getBoundingBox().inflate(4.0)).contains(cow)) {
            cow.discard();
            helper.fail("a cow spawned in the forced chunks is not found by an area query around it");
            return;
        }
        helper.runAfterDelay(3, () -> {
            int lived = cow.tickCount;
            cow.discard();
            if (lived < 2) {
                helper.fail("a cow in the forced chunks ticked " + lived + " times in three ticks");
            } else {
                helper.succeed();
            }
        });
    }
}
