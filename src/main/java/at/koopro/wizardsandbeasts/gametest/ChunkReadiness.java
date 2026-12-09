package at.koopro.wizardsandbeasts.gametest;

import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.TicketStorage;
import net.minecraft.world.level.chunk.status.ChunkStatus;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * What a chunk that a scenario forced is doing on its way to ticking entities, in words a failure message can carry.
 *
 * <p>A chunk ticks entities when two things hold: its simulation ticket level has reached entity-ticking (level 31,
 * which a forced ticket gives it once the ticket has propagated), and its {@link ChunkHolder} has been promoted to
 * {@code ENTITY_TICKING}, which needs every chunk two around it generated to {@code FULL} on the worker threads. The
 * text says which of the two is missing and what the server was doing.
 */
final class ChunkReadiness {

    private ChunkReadiness() {}

    static boolean entityTicking(ServerLevel level, ChunkPos chunk, int y) {
        return level.isPositionEntityTicking(new net.minecraft.core.BlockPos(chunk.getMinBlockX(), y, chunk.getMinBlockZ()));
    }

    /** One chunk: its tickets, its two ticket levels, its holder's status, and its entity section. */
    static String describe(ServerLevel level, ChunkPos chunk) {
        long key = chunk.toLong();
        var chunkMap = level.getChunkSource().chunkMap;
        var distances = chunkMap.getDistanceManager();
        TicketStorage tickets = level.getChunkSource().getDataStorage().computeIfAbsent(TicketStorage.TYPE);
        List<Ticket> held = tickets.getTickets(key);
        int simulation = distances.getChunkLevel(key, true);
        int loading = distances.getChunkLevel(key, false);
        ChunkHolder holder = chunkMap.getVisibleChunkIfPresent(key);
        String holderText;
        if (holder == null) {
            holderText = "no holder";
        } else {
            ChunkStatus latest = holder.getLatestStatus();
            holderText = String.format(Locale.ROOT, "holder level %d, full status %s, latest %s, entity-ticking future %s",
                    holder.getTicketLevel(), holder.getFullStatus(), latest,
                    holder.getEntityTickingChunkFuture().isDone() ? "done" : "pending");
        }
        boolean inRange = distances.inEntityTickingRange(key);
        return String.format(Locale.ROOT,
                "chunk [%d, %d]: forced %s, tickets %s, simulation level %d (%s), loading level %d (%s), %s, "
                        + "entity section %s, entities loaded %s",
                chunk.x, chunk.z, level.getForceLoadedChunks().contains(key),
                held.stream().map(Ticket::toString).collect(Collectors.joining(", ", "[", "]")),
                simulation, ChunkLevel.fullStatus(simulation), loading, ChunkLevel.fullStatus(loading), holderText,
                inRange && !entityTicking(level, chunk, level.getMinY()) ? "not ticking" : (inRange ? "ticking" : "out of range"),
                level.areEntitiesLoaded(key));
    }

    /**
     * Holds the server thread, still running the chunk system's main-thread work, until every chunk in {@code chunks}
     * ticks entities or {@code limitNanos} of real time have passed; returns the time it held.
     *
     * <p>This is how vanilla itself waits for a chunk it needs now ({@code ServerChunkCache.getChunk} blocks in
     * {@code managedBlock} until the chunk is loaded): the work is done on worker threads, in real time. A GameTest
     * server never waits between ticks, so a wait counted in ticks gives the workers next to nothing: 500 ticks went
     * by in 160 ms and 1200 in 256 ms while a forced chunk was still on its way to entity-ticking.
     */
    static long await(ServerLevel level, List<ChunkPos> chunks, int y, long limitNanos) {
        long start = System.nanoTime();
        while (!chunks.stream().allMatch(chunk -> entityTicking(level, chunk, y))
                && System.nanoTime() - start < limitNanos) {
            if (!level.getChunkSource().pollTask()) {
                java.util.concurrent.locks.LockSupport.parkNanos(100_000L);
            }
        }
        return System.nanoTime() - start;
    }

    /** The server around the wait: what the chunk system still has queued. */
    static String server(ServerLevel level) {
        return String.format(Locale.ROOT, "server tick %d, chunk main-thread tasks pending %d, loaded chunks %d",
                level.getServer().getTickCount(), level.getChunkSource().getPendingTasksCount(),
                level.getChunkSource().getLoadedChunksCount());
    }
}
