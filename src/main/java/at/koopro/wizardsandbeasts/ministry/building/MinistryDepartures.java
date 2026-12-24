package at.koopro.wizardsandbeasts.ministry.building;

import at.koopro.wizardsandbeasts.network.ministry.MinistryScreenS2CPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Rides in the telephone box, as far as they take time: the box in the Atrium closes its door for a moment before it
 * goes up, and whoever rides is safe until the ride's picture is off their screen. Held in memory only; a server that
 * stops in between leaves the rider where they stood.
 */
@NullMarked
final class MinistryDepartures {

    /** As long as the client's door takes to close ({@code BoxDepartureScreen}). */
    static final int DEPARTURE_TICKS = 11;
    /** The ride's picture lasts two seconds from the moment the other side is there. */
    static final int SHIELD_TICKS = 60;

    private static final Map<UUID, Integer> GOING_UP = new HashMap<>();
    private static final Map<UUID, Integer> SHIELDED = new HashMap<>();

    private MinistryDepartures() {}

    static void goUp(ServerPlayer visitor, BlockPos box) {
        int now = visitor.level().getServer().getTickCount();
        if (GOING_UP.putIfAbsent(visitor.getUUID(), now + DEPARTURE_TICKS) == null) {
            MinistryScreenS2CPayload.open(visitor, MinistryScreenS2CPayload.Kind.GOING_UP, box);
        }
    }

    static void shield(ServerPlayer visitor) {
        SHIELDED.put(visitor.getUUID(), visitor.level().getServer().getTickCount() + SHIELD_TICKS);
    }

    static boolean riding(ServerPlayer player) {
        Integer until = SHIELDED.get(player.getUUID());
        return until != null && player.level().getServer().getTickCount() < until;
    }

    static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        SHIELDED.values().removeIf(until -> until <= now);
        if (GOING_UP.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Integer>> riders = GOING_UP.entrySet().iterator();
        while (riders.hasNext()) {
            Map.Entry<UUID, Integer> rider = riders.next();
            if (rider.getValue() > now) {
                continue;
            }
            riders.remove();
            ServerPlayer visitor = server.getPlayerList().getPlayer(rider.getKey());
            if (visitor != null && visitor.isAlive() && visitor.level().dimension() == MinistryBuilding.LEVEL) {
                MinistryBuilding.leave(visitor);
            }
        }
    }

    /** A stopped server takes its clock with it. */
    static void clear() {
        GOING_UP.clear();
        SHIELDED.clear();
    }
}
