package at.koopro.wizardsandbeasts.travel.knightbus;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import org.jspecify.annotations.NullMarked;

import java.util.HashMap;
import java.util.Map;

/**
 * What the Knight Bus knows of a player.
 *
 * @param stops    where each kind of place was that they last stood in, by {@link BusStop#id}
 * @param lastRide game time of their last arrival
 */
@NullMarked
public record BusPass(Map<String, BlockPos> stops, long lastRide) {

    /** Five minutes between two rides. */
    public static final long REST_TICKS = 6000;
    private static final long NEVER = -REST_TICKS;

    public static final BusPass EMPTY = new BusPass(Map.of(), NEVER);

    public static final Codec<BusPass> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, BlockPos.CODEC).optionalFieldOf("stops", Map.of()).forGetter(BusPass::stops),
            Codec.LONG.optionalFieldOf("last_ride", NEVER).forGetter(BusPass::lastRide)
    ).apply(i, BusPass::new));

    public BusPass {
        stops = Map.copyOf(stops);
    }

    public BusPass been(BusStop stop, BlockPos where) {
        Map<String, BlockPos> next = new HashMap<>(stops);
        next.put(stop.id(), where);
        return new BusPass(next, lastRide);
    }

    public BusPass rode(long now) {
        return new BusPass(stops, now);
    }

    /** Ticks until the next ride; 0 for now. A clock set back does not keep anybody waiting for longer than the rest. */
    public long restLeft(long now) {
        return now < lastRide ? 0 : Math.max(0, lastRide + REST_TICKS - now);
    }
}
