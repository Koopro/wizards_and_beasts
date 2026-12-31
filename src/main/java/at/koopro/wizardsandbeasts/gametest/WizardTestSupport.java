package at.koopro.wizardsandbeasts.gametest;

import net.minecraft.network.chat.Component;
import net.minecraft.commands.CommandSource;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import at.koopro.wizardsandbeasts.item.wand.WandItem;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import at.koopro.wizardsandbeasts.spell.data.PlayerSpellData;
import at.koopro.wizardsandbeasts.wand.WandComponents;
import at.koopro.wizardsandbeasts.wand.stat.WandCore;
import at.koopro.wizardsandbeasts.wand.stat.WandFlexibility;
import at.koopro.wizardsandbeasts.wand.stat.WandLength;
import at.koopro.wizardsandbeasts.wand.stat.WandWood;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Everything a game test in this mod needs that is not the scenario itself.
 *
 * <p>Standing a real, usable wizard up inside a game test is most of the work of writing one, and almost
 * none of it is obvious: three separate pieces of setup exist only because a mock connection is not a
 * client, and each was found by watching a test fail in a way that had nothing to do with what it was
 * testing. They are collected here so the next test does not have to rediscover them.
 *
 * <p>The registration side is here for the same reason. 1.21.11 has no {@code @GameTest} annotation —
 * tests are entries in the {@code TEST_INSTANCE} registry, that registry is synced to every joining
 * client, and the two obvious datapack routes into it are closed to mods. {@link ScenarioTest} carries
 * the whole story and the codec the sync needs.
 */
public final class WizardTestSupport {

    /**
     * Vanilla's zero-block test structure, which ships in the client resources. Tests that do not care
     * about the world should use it and place their entities themselves; there is nothing to build and
     * nothing to keep in sync.
     */
    public static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");

    private WizardTestSupport() {}

    // ── registration ────────────────────────────────────────────────────────────────────────────

    /**
     * Hands a test class somewhere to put its scenarios without repeating the event plumbing.
     *
     * @param event       the live registration event
     * @param environment the environment every scenario in this run shares
     * @param maxTicks    timeout for each scenario
     */
    public record Registrar(RegisterGameTestsEvent event,
                            Holder<TestEnvironmentDefinition> environment,
                            int maxTicks) {

        /**
         * Run only the scenarios whose name contains this ({@code -Pwb.gametest.only=flight_} on the Gradle command
         * line, passed through as a system property). The whole suite takes minutes; a scenario being written
         * should not. Unset, everything runs.
         */
        private static final String ONLY = System.getProperty("wb.gametest.only", "");

        private static boolean skipped(String name) {
            return !ONLY.isEmpty() && java.util.Arrays.stream(ONLY.split(",")).noneMatch(name::contains);
        }

        /** Registers one scenario against {@link #EMPTY_STRUCTURE}. */
        public void add(String name, String description, Consumer<GameTestHelper> scenario) {
            add(name, description, EMPTY_STRUCTURE, scenario);
        }

        /**
         * {@link #add(String, String, Consumer)} with its own timeout, for a scenario that first waits for forced
         * chunks: on a cold server, generating them can take most of the default budget.
         */
        public void add(String name, String description, Consumer<GameTestHelper> scenario, int ticks) {
            if (skipped(name)) {
                return;
            }
            event.registerTest(
                    Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, name),
                    new ScenarioTest(description, scenario,
                            new TestData<>(environment, EMPTY_STRUCTURE, ticks, 0, true)));
        }

        /**
         * Registers a scenario that rewrites server-wide configuration (applies a whole profile in replace mode,
         * restores a snapshot). Scenarios in one environment run together in one batch, and such a scenario would
         * reset values a neighbour in the same batch has just set; its own environment puts it in a batch of its own.
         *
         * <p>Alone in space too: {@link ScenarioIsolation} clears the level of whatever earlier scenarios left there
         * before the body runs, keeps it clear while it runs, and takes down what the scenario itself left at its end.
         */
        public void addAlone(String name, String description, Consumer<GameTestHelper> scenario) {
            addAlone(name, description, scenario, maxTicks);
        }

        /** {@link #addAlone(String, String, Consumer)} with its own timeout, for a scenario that measures over time. */
        public void addAlone(String name, String description, Consumer<GameTestHelper> scenario, int ticks) {
            if (skipped(name)) {
                return;
            }
            Holder<TestEnvironmentDefinition> own = event.registerEnvironment(
                    Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "alone_" + name),
                    new TestEnvironmentDefinition.AllOf());
            event.registerTest(
                    Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, name),
                    new ScenarioTest(description, helper -> {
                        ScenarioIsolation.begin(helper);
                        scenario.accept(helper);
                    }, new TestData<>(own, EMPTY_STRUCTURE, ticks, 0, true)));
        }

        /** Registers one scenario against a named structure. */
        public void add(String name, String description, Identifier structure,
                        Consumer<GameTestHelper> scenario) {
            if (skipped(name)) {
                return;
            }
            event.registerTest(
                    Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, name),
                    new ScenarioTest(description, scenario,
                            new TestData<>(environment, structure, maxTicks, 0, true)));
        }
    }

    // ── a player who can actually cast ──────────────────────────────────────────────────────────

    /**
     * A real {@link ServerPlayer} in the server's player list, on a connection that behaves enough like a
     * client for the mod to work against.
     *
     * <p>{@code GameTestHelper.makeMockServerPlayerInLevel()} does almost this and cannot be used. Its
     * connection has negotiated no channels, so the first mod payload sent to the new player throws
     * {@code Payload ... may not be sent to the client} — and that happens <em>inside</em>
     * {@code placeNewPlayer}, while {@code PlayerLoggedInEvent} runs the login sync, so there is no moment
     * at which a caller could patch it up afterwards. Hence the same construction repeated here with two
     * additions:
     *
     * <ul>
     *   <li>{@code NetworkRegistry.configureMockConnection}, which NeoForge documents as "configures a mock
     *       connection for use in game tests", standing in for the channel negotiation a real client does
     *       during configuration;</li>
     *   <li>a {@code ServerboundPlayerLoadedPacket}, because {@code ServerPlayer.isInvulnerableTo} returns
     *       true for <em>every</em> damage source until the client reports that it has finished loading.
     *       Without it the test player is quietly immortal and {@code Entity.kill()} is a silent no-op —
     *       which is exactly how it presents, with no error and full health.</li>
     * </ul>
     *
     * <p>Both are properties of the harness, not of the mod: a real client negotiates its channels and
     * reports itself loaded long before any of this matters.
     */
    public static ServerPlayer placeMockPlayer(GameTestHelper helper, String name) {
        return placeMockPlayer(helper, name, GameType.CREATIVE);
    }

    /**
     * The same player in a chosen game mode.
     *
     * <p>Worth knowing before writing a scenario about damage: a creative player is invulnerable to
     * everything, and vanilla answers that in {@code isInvulnerableTo} — <em>before</em> the incoming
     * damage event — so a creative test player silently never fires one. Anything that measures what
     * a hit does needs {@link GameType#SURVIVAL}.
     */
    public static ServerPlayer placeMockPlayer(GameTestHelper helper, String name, GameType mode) {
        return placeMockPlayer(helper, name, UUID.randomUUID(), mode);
    }

    /**
     * The same player under a chosen profile id — which is what a reconnect is. The player's saved data is
     * loaded first, the way {@code PrepareSpawnTask} does it for a real client during configuration: on 1.21.11
     * {@code placeNewPlayer} loads nothing itself, so a player {@linkplain #retire retired} and placed again
     * under the same id used to come back with an empty inventory.
     */
    public static ServerPlayer placeMockPlayer(GameTestHelper helper, String name, UUID id, GameType mode) {
        return placeMockPlayer(helper.getLevel(), name, id, mode);
    }

    /** The same player outside a game test, for the dev-only world probes. */
    public static ServerPlayer placeMockPlayer(ServerLevel level, String name, UUID id, GameType mode) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(id, name), false);
        ServerPlayer player = new ServerPlayer(
                level.getServer(), level, cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public GameType gameMode() {
                return mode;
            }
        };
        try (ProblemReporter.ScopedCollector reporter =
                     new ProblemReporter.ScopedCollector(player.problemPath(), LogUtils.getLogger())) {
            level.getServer().getPlayerList().loadPlayerData(player.nameAndId())
                    .map(tag -> TagValueInput.create(reporter, level.getServer().registryAccess(), tag))
                    .ifPresent(player::load);
        }
        // The Apprentice's Path pays steps once a second (a handbook, coins, a skill point). A scenario about anything
        // else must not be paid by it, so mock players start with the path switched off; ApprenticePathTests turn it
        // on for their own players. A reconnect keeps whatever the saved data said.
        if (!player.hasData(at.koopro.wizardsandbeasts.registry.ModAttachments.APPRENTICE_PATH.get())) {
            player.setData(at.koopro.wizardsandbeasts.registry.ModAttachments.APPRENTICE_PATH.get(),
                    at.koopro.wizardsandbeasts.journey.PathRecord.EMPTY.guided(false));
        }
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        // placeNewPlayer hands out the server's default abilities, which in a game-test server are
        // creative ones — and creative abilities carry invulnerable=true whatever gameMode() says.
        player.setGameMode(mode);
        return player;
    }

    /**
     * Parks a player at the test's origin and stops it falling.
     *
     * <p>Freezing it in place rather than giving it a floor keeps the world out of tests that are not about
     * the world: with {@link #EMPTY_STRUCTURE} there is nothing to stand on, and a falling player is one
     * more thing that can go wrong between two assertions.
     */
    public static void parkAtOrigin(GameTestHelper helper, ServerPlayer player) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        player.teleportTo(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 0.5);
        player.setNoGravity(true);
    }

    /**
     * Force-loads every chunk under a box given in test-relative block coordinates, and returns once they all tick
     * entities.
     *
     * <p>A test only forces its structure's own chunks — one, for {@link #EMPTY_STRUCTURE} — and tests land at
     * arbitrary offsets. An entity placed two blocks out can sit across a chunk boundary, where it is neither
     * ticked nor found: {@code ServerLevel.getEntity(UUID)} returned null for an Imperius victim standing in
     * plain sight, one run in six. {@code GameTestRunner} unforces every forced chunk when the batch ends.
     *
     * <p>The wait is in real time, holding the server thread while the chunk system works, the way vanilla waits
     * for a chunk it needs at once ({@code ServerChunkCache.getChunk}). A forced chunk ticks entities only when every
     * chunk two around it has been generated on the worker threads, and a GameTest server never waits between ticks:
     * in full suites (2026-12-09) 500 ticks went by in 160 ms and 1200 in 256 ms while forced chunks were still on
     * their way. Counted in ticks, that wait made a red cap that never ticked time out, a giant walk up to the edge of
     * a chunk that did not tick and stop there with its boulder frozen in the air, and an ecology scenario's
     * 1200-tick wait run out. Held here, the slowest of 85 waits in a full suite took 409 ms. Vanilla does the same
     * for its own structure: a test's clock does not start until its chunks tick entities.
     */
    public static void forceChunks(GameTestHelper helper, BlockPos relativeMin, BlockPos relativeMax) {
        forceChunksAt(helper.getLevel(), helper.absolutePos(relativeMin), helper.absolutePos(relativeMax));
    }

    /** {@link #forceChunks} for a box already in world coordinates. */
    public static void forceChunksAt(ServerLevel level, BlockPos min, BlockPos max) {
        List<ChunkPos> area = ChunkPos.rangeClosed(new ChunkPos(min), new ChunkPos(max)).toList();
        area.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        ChunkReadiness.await(level, area, min.getY(), CHUNK_WAIT_LIMIT_NANOS);
        ChunkPos low = new ChunkPos(min);
        ChunkPos high = new ChunkPos(max);
        ScenarioIsolation.sweep(level, new BlockPos(low.getMinBlockX(), min.getY(), low.getMinBlockZ()),
                new BlockPos(high.getMaxBlockX(), max.getY(), high.getMaxBlockZ()));
        area.stream().filter(chunk -> !ChunkReadiness.entityTicking(level, chunk, min.getY())).findFirst()
                .ifPresent(stuck -> LogUtils.getLogger().warn("Forced chunks still not ticking entities after {} s: {}; {}",
                        java.util.concurrent.TimeUnit.NANOSECONDS.toSeconds(CHUNK_WAIT_LIMIT_NANOS),
                        ChunkReadiness.describe(level, stuck), ChunkReadiness.server(level)));
    }

    /**
     * Takes away every block from the box's floor to the top of the world, for an alone scenario that reads sky light
     * or a heightmap. The grid is never cleared, and scenarios that build stages and houses high above their own cell
     * leave them standing over the cells after it: an open field is then in the shade, and the highest solid block of a
     * pond is somebody's floor. Scenarios run in a different order every time, so that shows only now and then. What was
     * in the way is named in a WARN. The light follows on its own thread: wait for it with {@link #inRealTime}.
     */
    static void openTheSky(GameTestHelper helper, BlockPos relativeMin, BlockPos relativeMax) {
        ServerLevel level = helper.getLevel();
        BlockPos min = helper.absolutePos(relativeMin);
        BlockPos max = helper.absolutePos(relativeMax).atY(level.getMaxY());
        java.util.Map<String, Integer> found = new java.util.TreeMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (!level.getBlockState(pos).isAir()) {
                found.merge(level.getBlockState(pos).getBlock().getDescriptionId() + " at y " + pos.getY(), 1, Integer::sum);
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
            }
        }
        if (!found.isEmpty()) {
            LogUtils.getLogger().warn("GameTest leftover over {}: removed blocks {}", helper.testInfo.id(), found);
        }
    }

    /**
     * Real time forced chunks get to reach entity-ticking: twenty-four times the slowest wait seen (409 ms). Past it
     * a chunk is not slow but stuck, and {@link #forceChunksAt} logs, and {@link #checkChunksTick} fails with, what
     * it was doing.
     */
    private static final long CHUNK_WAIT_LIMIT_NANOS = java.util.concurrent.TimeUnit.SECONDS.toNanos(10);

    /**
     * Asserts that the chunks {@link #forceChunks} loaded tick entities; as a wait step it also covers chunks forced
     * some other way. A failure names the first chunk that does not and says why: its tickets, both ticket levels,
     * its holder's status and its entity section, with what the chunk system still had queued.
     */
    public static void checkChunksTick(GameTestHelper helper, BlockPos relativeMin, BlockPos relativeMax) {
        ServerLevel level = helper.getLevel();
        BlockPos min = helper.absolutePos(relativeMin);
        List<ChunkPos> area = ChunkPos.rangeClosed(new ChunkPos(min), new ChunkPos(helper.absolutePos(relativeMax))).toList();
        List<ChunkPos> waiting = area.stream().filter(chunk -> !ChunkReadiness.entityTicking(level, chunk, min.getY())).toList();
        check(helper, waiting.isEmpty(), () -> "the chunks under the scenario never started ticking entities: "
                + waiting.size() + " of " + area.size() + " not ticking; first " + ChunkReadiness.describe(level, waiting.get(0))
                + "; " + ChunkReadiness.server(level));
    }

    /** One tick of a real server. */
    private static final long REAL_TICK_NANOS = java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(50);

    /**
     * {@code ready}, and if it is not, a real tick's rest first. For what another thread has to do, such as working out
     * the light over a field that was just laid: this server's ticks take next to no time, so a number of them is no
     * wait at all.
     */
    static boolean readyOrRest(boolean ready) {
        long until = System.nanoTime() + REAL_TICK_NANOS;
        for (long left = REAL_TICK_NANOS; !ready && left > 0; left = until - System.nanoTime()) {
            java.util.concurrent.locks.LockSupport.parkNanos(left);
        }
        return ready;
    }

    /**
     * A wait step ({@code thenWaitUntil}) for work the server finishes in real time inside its own tick, so that
     * {@link #forceChunks}' way of holding the thread cannot be used: entities read back from disk are only added by
     * the level's tick, a chunk is only unloaded by it. While {@code check} fails, the tick it failed in is stretched
     * to a real server's 50 ms before the next try, so the wait runs at the pace the work was written for rather than
     * at a GameTest server's, which never waits between ticks. Seen 2026-12-09: the entities of one of nine reloaded
     * chunks came back from disk 80 ms after the others, by which time 333 ticks had gone by and too little of the
     * scenario's 400 was left for its last step; at a real pace that wait is two ticks.
     */
    public static Runnable inRealTime(Runnable check) {
        return () -> {
            try {
                check.run();
            } catch (RuntimeException e) {
                // In a loop: work handed to the server thread unparks it, and a park with such a permit returns at once.
                long until = System.nanoTime() + REAL_TICK_NANOS;
                for (long left = REAL_TICK_NANOS; left > 0; left = until - System.nanoTime()) {
                    java.util.concurrent.locks.LockSupport.parkNanos(left);
                }
                throw e;
            }
        };
    }

    /**
     * Runs {@code cleanup} when the scenario ends, pass or fail, timeout included: the place for taking down what a
     * scenario put into the world (its creatures, a time of day it set). A {@code finally} only covers the setup call,
     * and a last sequence step or the end of an {@code onEachTick} only runs on the path that reaches it: a failed
     * {@code check} throws past both. That is how {@code creature_ai_event_wakes_within_a_few_ticks} left its unicorn
     * alive with its AI on, for the next three scenarios to sense (2026-12-05).
     *
     * <p>Cleanups run last registered first, from the test's own listener once the test is done; by then the runner
     * may already have set up the next batch, whose scenarios have not started.
     */
    public static void atEnd(GameTestHelper helper, Runnable cleanup) {
        java.util.Deque<Runnable> cleanups = AT_END.get(helper.testInfo);
        if (cleanups == null) {
            java.util.Deque<Runnable> fresh = new java.util.ArrayDeque<>();
            AT_END.put(helper.testInfo, fresh);
            helper.testInfo.addListener(new net.minecraft.gametest.framework.GameTestListener() {
                private void run(net.minecraft.gametest.framework.GameTestInfo info) {
                    AT_END.remove(info);
                    // Last registered first, like undo: what a scenario built is taken down before the isolation
                    // registered at its start looks for leftovers.
                    for (Runnable next = fresh.pollLast(); next != null; next = fresh.pollLast()) {
                        try {
                            next.run();
                        } catch (RuntimeException e) {
                            // The result is already reported; a cleanup that throws must not stop the others.
                            LogUtils.getLogger().error("GameTest cleanup after {} failed", info.id(), e);
                        }
                    }
                }

                @Override
                public void testStructureLoaded(net.minecraft.gametest.framework.GameTestInfo info) {
                }

                @Override
                public void testPassed(net.minecraft.gametest.framework.GameTestInfo info,
                                       net.minecraft.gametest.framework.GameTestRunner runner) {
                    run(info);
                }

                @Override
                public void testFailed(net.minecraft.gametest.framework.GameTestInfo info,
                                       net.minecraft.gametest.framework.GameTestRunner runner) {
                    run(info);
                }

                @Override
                public void testAddedForRerun(net.minecraft.gametest.framework.GameTestInfo old,
                                              net.minecraft.gametest.framework.GameTestInfo rerun,
                                              net.minecraft.gametest.framework.GameTestRunner runner) {
                }
            });
            cleanups = fresh;
        }
        cleanups.addLast(cleanup);
    }

    /**
     * Takes back the litter a fresh adult niffler brings into the world (three times in ten, one to three babies within
     * two blocks, AI on: {@code NifflerEventHandler.onNifflerJoinLevel}). Real behaviour, and no scenario's subject:
     * the babies were never cleared with their parent, and turned up beside later scenarios' creatures (2026-12-09,
     * found by ScenarioIsolation before chamber_ and ecology_ scenarios). Call right after spawning the adult: the
     * litter joins in the same call, so it is the babies within three blocks that have not ticked yet.
     */
    public static void withoutLitter(GameTestHelper helper, net.minecraft.world.entity.Entity adult) {
        helper.getLevel().getEntitiesOfClass(at.koopro.wizardsandbeasts.entity.niffler.BabyNifflerEntity.class,
                        adult.getBoundingBox().inflate(3.0), baby -> baby.tickCount == 0 && baby != adult)
                .forEach(net.minecraft.world.entity.Entity::discard);
    }

    /** {@link #atEnd} cleanups per running test. Server thread only. */
    private static final java.util.Map<net.minecraft.gametest.framework.GameTestInfo, java.util.Deque<Runnable>> AT_END =
            new java.util.IdentityHashMap<>();

    /**
     * Makes a player wandkind, so {@code SpellNetworkGuards.canUseWand} passes: {@code WIZARDKIND} declares
     * {@code canUseWand}, and the half-blood variant carries no {@code no_wand} tag.
     */
    public static void makeWandkind(ServerPlayer player) {
        PlayerHeritageData heritage = player.getData(ModAttachments.HERITAGE_DATA.get());
        heritage.setSelectedHeritage(Heritage.WIZARDKIND);
        heritage.setSelectedHeritageVariant(HeritageVariant.HALF_BLOOD);
    }

    /**
     * Gives a player Outstanding O.W.L.s and N.E.W.T.s in every paper sat at each level, so scenarios about something
     * else (a build's capstone, an advanced brew) are not stopped at a qualification gate. The gates themselves are
     * exercised in {@code EducationTests}.
     */
    public static void grantNewts(ServerPlayer player) {
        java.util.Map<at.koopro.wizardsandbeasts.education.exam.OWLSubject, at.koopro.wizardsandbeasts.education.exam.OWLGrade> owl =
                new java.util.EnumMap<>(at.koopro.wizardsandbeasts.education.exam.OWLSubject.class);
        java.util.Map<at.koopro.wizardsandbeasts.education.exam.OWLSubject, at.koopro.wizardsandbeasts.education.exam.OWLGrade> newt =
                new java.util.EnumMap<>(at.koopro.wizardsandbeasts.education.exam.OWLSubject.class);
        for (at.koopro.wizardsandbeasts.education.exam.OWLSubject subject : at.koopro.wizardsandbeasts.education.exam.OWLSubject.values()) {
            if (at.koopro.wizardsandbeasts.education.exam.OWLGradeRules.ladder(subject) != null) {
                owl.put(subject, at.koopro.wizardsandbeasts.education.exam.OWLGrade.O);
            }
            if (at.koopro.wizardsandbeasts.education.exam.OWLGradeRules.newtLadder(subject) != null) {
                newt.put(subject, at.koopro.wizardsandbeasts.education.exam.OWLGrade.O);
            }
        }
        player.setData(ModAttachments.OWL_DATA.get(), new at.koopro.wizardsandbeasts.education.exam.data.PlayerOWLData(
                owl, true, 1, 1L, newt, 1, 1L));
    }

    /**
     * Puts a wand bonded to this player in their main hand.
     *
     * <p>The bond is the point. {@code WandHelper.isWandBondedTo} is checked early in the cast pipeline, and
     * an unbonded wand is refused with {@code WAND_NOT_BONDED} long before anything interesting is reached.
     */
    public static ItemStack giveBondedWand(ServerPlayer player) {
        ItemStack wand = WandItem.createWand(
                WandWood.HOLLY, WandCore.PHOENIX_FEATHER, WandLength.STANDARD, WandFlexibility.PLIANT);
        wand.set(WandComponents.WAND_MASTER.get(), Optional.of(player.getUUID()));
        player.setItemInHand(InteractionHand.MAIN_HAND, wand);
        return wand;
    }

    /**
     * Gives the wand in hand its master's full bond, so a scenario about whether a cast happened is not also
     * about how the wand feels.
     *
     * <p>Originally this cancelled a 0.65% misfire the old allegiance layer added to an unbound fixture wand (a
     * misfire counts the cast but applies nothing, which failed effect assertions about one run in nine). That
     * layer no longer rolls anything; the bond now changes power and cooldown by a fixed amount, and a full bond
     * pins it.
     */
    public static void settleAllegiance(ServerPlayer player) {
        player.getMainHandItem().set(WandComponents.WAND_ALLEGIANCE_SCORE.get(), 1.0f);
    }

    /**
     * Teaches a spell and selects it in the first loadout slot.
     *
     * @param prerequisiteId also learned when it resolves, so a spell with a {@code knows} requirement works
     *                       whether or not {@code Config.enforceSpellRequirements} is on. May be {@code null}.
     * @return the spell's canonical id, which is what every keyed lookup in the cast pipeline uses
     */
    public static String learnAndSelect(GameTestHelper helper, ServerPlayer player,
                                        String spellId, String prerequisiteId) {
        Spell spell = Spells.byId(spellId);
        if (spell == null) {
            helper.fail("test spell '" + spellId + "' is not registered; this scenario cannot run without it");
        }
        PlayerSpellData data = player.getData(ModAttachments.SPELL_DATA.get());
        data.learnSpell(spell.getId());
        if (prerequisiteId != null) {
            Spell prerequisite = Spells.byId(prerequisiteId);
            if (prerequisite != null) {
                data.learnSpell(prerequisite.getId());
            }
        }
        data.setLoadoutSpell(0, spell.getId());
        data.setActiveSlot(0);
        return spell.getId();
    }

    /**
     * Takes a test's player back out of the player list so scenarios do not accumulate them.
     *
     * <p>Null-safe on purpose. A failed check inside a step does not stop the steps after it in the same tick, so
     * a cleanup step can run for a player the failed step never got as far as creating — and a {@code null} handed
     * to {@code PlayerList.remove} crashes the whole game-test server from inside a logout listener.
     */
    /**
     * Delivers the chunks under {@code watched} to {@code player} the way a real client would let the server: by
     * acknowledging each chunk batch.
     *
     * <p>A mock connection never acknowledges one, and {@code PlayerChunkSender} sends no second batch until the
     * first is acknowledged. So every chunk a mock player comes to view after its first batch stays <em>pending</em>,
     * and {@code ChunkMap.isChunkTracked} refuses to pair the player with any entity standing in a pending chunk.
     * Whether a scenario's chunk made the first batch depends on where the batch layout put it: that is how
     * {@code wand_duo_observer_sees_the_beam} came to fail in some runs and pass in others (2026-10-22).
     */
    public static void deliverChunks(ServerPlayer player, net.minecraft.world.entity.Entity... watched) {
        var sender = player.connection.chunkSender;
        for (int batch = 0; batch < 32; batch++) {
            boolean pending = sender.isPending(player.chunkPosition().toLong());
            for (net.minecraft.world.entity.Entity entity : watched) {
                pending |= sender.isPending(entity.chunkPosition().toLong());
            }
            if (!pending) {
                return;
            }
            sender.onChunkBatchReceivedByClient(64.0f);
            sender.sendNextChunks(player);
        }
    }

    public static void retire(GameTestHelper helper, @org.jspecify.annotations.Nullable ServerPlayer player) {
        if (player != null) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    // ── shared module switches ──────────────────────────────────────────────────────────────────

    private static final java.util.Map<at.koopro.wizardsandbeasts.module.Module, Integer> MODULE_LEASES =
            new java.util.EnumMap<>(at.koopro.wizardsandbeasts.module.Module.class);
    private static final java.util.Set<at.koopro.wizardsandbeasts.module.Module> ENABLED_BY_LEASE =
            java.util.EnumSet.noneOf(at.koopro.wizardsandbeasts.module.Module.class);

    /**
     * Holds a module on for the length of a scenario that needs it across several ticks, and returns the release.
     *
     * <p>Counted, because scenarios run side by side on one server. Two scenarios that each did "note whether it was
     * on, turn it on, turn it back off when done" raced: both noted it off, and whichever finished first turned it off
     * under the other, which then failed on a refused cast one run in a few. A module goes back to
     * its stored state only when the last lease on it is released. Releasing twice is harmless.
     */
    public static Runnable leaseModule(at.koopro.wizardsandbeasts.module.Module module) {
        int holders = MODULE_LEASES.getOrDefault(module, 0);
        if (holders == 0 && !at.koopro.wizardsandbeasts.module.ModuleManager.isEnabled(module)) {
            at.koopro.wizardsandbeasts.module.ModuleManager.overrideCached(module,
                    at.koopro.wizardsandbeasts.module.ModuleState.ENABLED);
            ENABLED_BY_LEASE.add(module);
        }
        MODULE_LEASES.put(module, holders + 1);
        boolean[] released = {false};
        return () -> {
            if (released[0]) {
                return;
            }
            released[0] = true;
            int remaining = MODULE_LEASES.getOrDefault(module, 1) - 1;
            MODULE_LEASES.put(module, Math.max(0, remaining));
            if (remaining <= 0) {
                ENABLED_BY_LEASE.remove(module);
                restoreModule(module);
            }
        };
    }

    /**
     * Puts a module back to what the world has stored for it, or keeps it on while a lease that turned it on is held.
     *
     * <p>For a scenario that switched a module over several ticks. Writing a fixed state back instead is how the cache
     * drifted from the store: most modules ship {@code PREVIEW}, which counts as on, so "it was on, leave it" left it
     * {@code ENABLED} and "turn it off again" left it {@code DISABLED}. {@code admin_profile_apply_preset_and_revert_group}
     * then planned changes against the cache which the first real module change undid (2026-12-31).
     */
    public static void restoreModule(at.koopro.wizardsandbeasts.module.Module module) {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        at.koopro.wizardsandbeasts.module.ModuleManager.overrideCached(module, ENABLED_BY_LEASE.contains(module)
                ? at.koopro.wizardsandbeasts.module.ModuleState.ENABLED
                : at.koopro.wizardsandbeasts.module.data.ModuleStateData.get(server.overworld()).state(module));
    }

    /**
     * Puts a leased module back on if something wiped the cache under the lease. {@code ModuleStateService} replaces the
     * whole module cache whenever any scenario changes any module through it, which reverts every
     * {@link at.koopro.wizardsandbeasts.module.ModuleManager#overrideCached} write, leases included. A scenario that needs a module across many ticks calls
     * this on each of them; a one-tick scenario never needs it.
     */
    public static void keepLeased(at.koopro.wizardsandbeasts.module.Module module) {
        if (MODULE_LEASES.getOrDefault(module, 0) > 0
                && !at.koopro.wizardsandbeasts.module.ModuleManager.isEnabled(module)) {
            at.koopro.wizardsandbeasts.module.ModuleManager.overrideCached(module,
                    at.koopro.wizardsandbeasts.module.ModuleState.ENABLED);
        }
    }

    // ── small conveniences ──────────────────────────────────────────────────────────────────────

    public static PlayerSpellData spellData(ServerPlayer player) {
        return player.getData(ModAttachments.SPELL_DATA.get());
    }

    public static long gameTime(GameTestHelper helper) {
        return helper.getLevel().getGameTime();
    }

    /**
     * Everything the server has sent this player's client since the last call, as mod payloads, in send order.
     *
     * <p>A mock connection has no encoder in its pipeline, so what the server writes stays in the embedded
     * channel's outbound buffer as packet objects — which makes it the one place a game test can see what a
     * second client would have been told. Bundles are opened; vanilla packets are skipped. Draining is the
     * point: without it the buffer only grows, and an assertion about "after the release" would also see
     * everything sent before it.
     *
     * <p>Flushed first. During a server tick the game writes packets without flushing them and flushes each
     * connection once the tick is done — but only connections {@code ServerConnectionListener} owns, which a mock
     * one is not. Unflushed, a payload sent this tick sits in the pipeline where {@code readOutbound} cannot see
     * it, and appears only when some later packet happens to flush it.
     */
    public static List<CustomPacketPayload> drainClientboundPayloads(ServerPlayer player) {
        return drainClientbound(player).payloads();
    }

    /** What a client was sent: mod payloads, and the chat and action-bar lines as their translation keys or text. */
    public record Clientbound(List<CustomPacketPayload> payloads, List<String> lines) {}

    /** {@link #drainClientboundPayloads}, keeping the lines a player is told as well; it drains the same buffer. */
    public static Clientbound drainClientbound(ServerPlayer player) {
        Clientbound sent = new Clientbound(new ArrayList<>(), new ArrayList<>());
        if (!(player.connection.getConnection().channel() instanceof EmbeddedChannel channel)) {
            return sent;
        }
        channel.flushOutbound();
        Object message;
        while ((message = channel.readOutbound()) != null) {
            collect(message, sent);
        }
        return sent;
    }

    private static void collect(Object message, Clientbound into) {
        if (message instanceof ClientboundCustomPayloadPacket custom) {
            into.payloads().add(custom.payload());
        } else if (message instanceof net.minecraft.network.protocol.game.ClientboundSystemChatPacket chat) {
            into.lines().add(chat.content().getContents()
                    instanceof net.minecraft.network.chat.contents.TranslatableContents key ? key.getKey() : chat.content().getString());
        } else if (message instanceof BundlePacket<?> bundle) {
            for (Object sub : bundle.subPackets()) {
                collect(sub, into);
            }
        }
    }

    /**
     * Fails the test with a lazily-built message, so the cost of composing a diagnostic is only paid when
     * there is a failure to diagnose.
     */
    public static void check(GameTestHelper helper, boolean condition, Supplier<String> failure) {
        if (!condition) {
            helper.fail(failure.get());
        }
    }

    /** A console-like command source that records everything a command says back into {@code sink}. */
    public static CommandSource recordingSource(List<String> sink) {
        return new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                sink.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
    }
}
