package at.koopro.wizardsandbeasts.gametest;

import com.mojang.logging.LogUtils;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.module.ModuleState;
import at.koopro.wizardsandbeasts.module.data.ModuleStateData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.StreamSupport;

/**
 * Makes an {@code addAlone} scenario alone in space as well as in time.
 *
 * <p>The GameTest server runs batches one after another on one grid of cells that is never cleared
 * ({@code StructureGridSpawner(pos, 8, false)}), with empty-structure cells about six blocks apart, and creatures sense
 * for 32 blocks. A scenario in a batch of its own therefore still shared the world with whatever earlier scenarios left
 * there. Seen in the CI run of 2026-12-05: {@code creature_ai_event_wakes_within_a_few_ticks} failed through a
 * {@code check} inside {@code onEachTick}, so its {@code arena.clear()} never ran and its unicorn stayed with its AI on;
 * the next acromantula scenario hunted exactly that unicorn, and a stray in the following one fled from a creature 17
 * blocks away. Three red results from one leak.
 *
 * <p>So while an alone scenario runs, the world is its own:
 * <ul>
 *   <li>when it starts, every entity in the level is removed and every leftover (mock) player is logged out, each named
 *       in a WARN so that the scenario which left it can be found and fixed;</li>
 *   <li>an entity read back from disk that this scenario never spawned (a leftover saved with a chunk an earlier batch
 *       stopped forcing) is refused, and {@link WizardTestSupport#forceChunksAt} removes leftovers in chunks it brings up
 *       that were loaded but not yet accessible;</li>
 *   <li>blocks earlier scenarios left standing around its cell are taken away, named in a WARN;</li>
 *   <li>the module cache is what the world has stored, as on a running server; a module an earlier scenario left
 *       switched is named in a WARN;</li>
 *   <li>it starts in the morning, whatever time the ones before it left;</li>
 *   <li>when it ends, pass or fail, whatever it spawned and left alive is removed, again with a WARN naming it.</li>
 * </ul>
 *
 * <p>Ownership is "joined the level fresh while this scenario ran": that is what {@code helper.spawn},
 * {@code addFreshEntity} and a mock player's login all do, and what a scenario reloading its own chunks gets back.
 * Shared batches are left as they were: their scenarios run side by side and own each other's surroundings.
 */
@NullMarked
public final class ScenarioIsolation {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long DAY = 24_000L;
    private static final long MORNING = 1_000L;
    /** From here to the evening the creatures of dusk and dawn sleep; at night those of the day do. */
    private static final long LATE_MORNING = 3_000L;

    /** How far around the cell, and how far up, the ground is cleared: a chunk each way. */
    private static final int GROUND_REACH = 16;
    private static final int GROUND_HEIGHT = 24;

    /** The alone scenario running now, if any. Server thread only. */
    private static @Nullable Running running;
    private static boolean listening;

    private ScenarioIsolation() {}

    private record Running(GameTestInfo info, ServerLevel level, Set<UUID> own) {
        String name() {
            return info.id().toString();
        }
    }

    /**
     * Called by {@link ScenarioTest} before an alone scenario's body runs: clears the level and starts keeping it
     * clear until the scenario ends.
     */
    static void begin(GameTestHelper helper) {
        if (!listening) {
            NeoForge.EVENT_BUS.addListener(ScenarioIsolation::onJoin);
            listening = true;
        }
        if (running != null) {
            end(running);
        }
        ServerLevel level = helper.getLevel();
        byDay(level);
        Running now = new Running(helper.testInfo, level, new HashSet<>());
        String before = "before alone scenario " + now.name();
        for (ServerPlayer player : List.copyOf(level.players())) {
            LOGGER.warn("GameTest leftover {}: player {} still logged in at {}; logging it out",
                    before, player.getGameProfile().name(), player.blockPosition().toShortString());
            level.getServer().getPlayerList().remove(player);
        }
        clearGround(helper, before);
        remove(foreign(level, StreamSupport.stream(level.getAllEntities().spliterator(), false).toList(), null), before);
        modulesAsStored(level.getServer(), before);
        running = now;
        WizardTestSupport.atEnd(helper, () -> {
            if (running == now) {
                end(now);
            }
        });
    }

    /**
     * Takes away every block above the ground around the scenario's cell, its own barrier casing aside. Cells are about
     * six blocks apart and never cleared, stages and houses are far larger, and the order is another one every run: a
     * wall somebody left hid a poacher, and an unlicensed Apparition, from the official two blocks off (2026-12-31).
     * The chunks two around a ticking one are loaded, so this reaches as far as it says. What stands higher up is
     * {@link WizardTestSupport#openTheSky}'s.
     */
    private static void clearGround(GameTestHelper helper, String where) {
        ServerLevel level = helper.getLevel();
        AABB casing = helper.getBounds().inflate(1.5);
        java.util.Map<String, Integer> found = new java.util.TreeMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(-GROUND_REACH, 1, -GROUND_REACH)),
                helper.absolutePos(new BlockPos(GROUND_REACH, GROUND_HEIGHT, GROUND_REACH)))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.BARRIER) && casing.contains(pos.getCenter())) {
                continue;
            }
            found.merge(state.getBlock().getDescriptionId(), 1, Integer::sum);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE
                    | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
        }
        if (!found.isEmpty()) {
            LOGGER.warn("GameTest leftover {}: removed blocks {}", where, found);
        }
    }

    /**
     * {@link ModuleManager#overrideCached} writes the cache alone, so one a scenario did not take back lasts until the
     * next real module change replaces the whole cache. A profile planned before that change and applied across it
     * then changed fewer values than it had announced (2026-12-31).
     */
    private static void modulesAsStored(MinecraftServer server, String where) {
        List<String> left = new ArrayList<>();
        ModuleStateData.get(server.overworld()).allStates().forEach((module, stored) -> {
            ModuleState cached = ModuleManager.state(module);
            if (cached != stored) {
                left.add(module + " " + cached + " instead of " + stored);
                ModuleManager.overrideCached(module, stored);
            }
        });
        if (!left.isEmpty()) {
            LOGGER.warn("GameTest leftover {}: modules {}", where, left);
        }
    }

    /**
     * Goes on to the next morning unless it is morning. Scenarios run in a different order every time and the suite
     * is longer than a day, so whichever came late ran at an hour when its creatures sleep: a hippogriff that hunts
     * nothing, a kneazle that stays in an open cage. Only ever forward, for what is counted in days; a scenario about
     * the night sets it itself.
     */
    private static void byDay(ServerLevel level) {
        long day = level.getDayTime();
        long hour = Math.floorMod(day, DAY);
        if (hour < MORNING || hour > LATE_MORNING) {
            level.setDayTime(day - hour + (hour < MORNING ? MORNING : DAY + MORNING));
            level.updateSkyBrightness();
        }
    }

    /**
     * Removes the entities in a box that the running alone scenario does not own: chunks it forces late may hold
     * entities that were loaded but in a section nobody could see when the scenario started. Nothing outside an alone
     * scenario.
     */
    static void sweep(ServerLevel level, BlockPos min, BlockPos max) {
        Running now = running;
        if (now == null || now.level != level || now.info.isDone()) {
            return;
        }
        AABB box = AABB.encapsulatingFullBlocks(min, max).inflate(0, level.getHeight(), 0);
        remove(foreign(level, level.getEntities((Entity) null, box, e -> true), now.own),
                "in chunks forced by alone scenario " + now.name());
    }

    /**
     * The entities in a box that the running alone scenario did not spawn; empty outside one. For the harness's own
     * regression test.
     */
    static List<Entity> foreignTo(ServerLevel level, AABB box) {
        Running now = running;
        return now == null ? List.of() : foreign(level, level.getEntities((Entity) null, box, e -> true), now.own);
    }

    private static List<Entity> foreign(ServerLevel level, List<Entity> entities, @Nullable Set<UUID> own) {
        List<Entity> found = new ArrayList<>();
        for (Entity entity : entities) {
            if (!(entity instanceof Player) && !entity.isRemoved() && (own == null || !own.contains(entity.getUUID()))) {
                found.add(entity);
            }
        }
        return found;
    }

    /**
     * Discards {@code entities} with one WARN line: a living or moving thing by type, id and position, so the scenario
     * that left it can be found; loose items, orbs and the like (a settlement build drops hundreds) only counted.
     */
    private static void remove(List<Entity> entities, String where) {
        if (entities.isEmpty()) {
            return;
        }
        java.util.Map<String, Integer> counted = new java.util.TreeMap<>();
        List<String> named = new ArrayList<>();
        for (Entity entity : entities) {
            if (entity instanceof net.minecraft.world.entity.LivingEntity || entity instanceof net.minecraft.world.entity.projectile.Projectile) {
                named.add(describe(entity) + " at " + entity.blockPosition().toShortString());
            } else {
                counted.merge(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(), 1, Integer::sum);
            }
            entity.discard();
        }
        LOGGER.warn("GameTest leftover {}: removed {}{}{}", where, named,
                counted.isEmpty() ? "" : " and ", counted.isEmpty() ? "" : counted);
    }

    private static String describe(Entity entity) {
        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())
                + " " + entity.getUUID() + (entity instanceof net.minecraft.world.entity.Mob mob && !mob.isNoAi() ? " (AI on)" : "");
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        Running now = running;
        if (now == null || event.getLevel() != now.level || now.info.isDone()) {
            return;
        }
        Entity entity = event.getEntity();
        if (!event.loadedFromDisk()) {
            now.own.add(entity.getUUID());
        } else if (!now.own.contains(entity.getUUID()) && !(entity instanceof Player)) {
            LOGGER.warn("GameTest leftover read back from disk during alone scenario {}: {} at {}; refusing it",
                    now.name(), describe(entity), entity.blockPosition().toShortString());
            event.setCanceled(true);
        }
    }

    /** Takes down whatever the scenario spawned and left behind, and stops guarding. */
    private static void end(Running now) {
        running = null;
        String after = "left behind by alone scenario " + now.name();
        List<Entity> left = new ArrayList<>();
        for (UUID id : now.own) {
            Entity entity = now.level.getEntity(id);
            if (entity == null || entity.isRemoved()) {
                continue;
            }
            if (entity instanceof ServerPlayer player) {
                if (now.level.getServer().getPlayerList().getPlayer(id) == player) {
                    LOGGER.warn("GameTest leftover {}: player {} still logged in; logging it out", after,
                            player.getGameProfile().name());
                    now.level.getServer().getPlayerList().remove(player);
                }
            } else if (!(entity instanceof Player)) {
                left.add(entity);
            }
        }
        remove(left, after);
    }
}
