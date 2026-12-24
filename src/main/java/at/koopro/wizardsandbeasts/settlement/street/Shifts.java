package at.koopro.wizardsandbeasts.settlement.street;

import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * The clock every street's people live by. Twice a day, at dawn and at dusk, others come. A shift is a number; who that
 * brings is drawn from the world's seed and the number, so it is the same after a restart and on every copy of the world,
 * and nothing about it needs saving.
 */
@NullMarked
public final class Shifts {

    private static final long DAY = 24000L;
    /** The day begins at tick 23000, the night at 13000: vanilla's first and last light. */
    private static final long DAWN = 23000L;
    private static final long NIGHT_AFTER_DAWN = 14000L;

    private Shifts() {}

    /** The number of the shift at this time of the world's day clock, two to a day. */
    public static long indexAt(long dayTime) {
        long sinceDawn = dayTime + DAY - DAWN;
        return Math.floorDiv(sinceDawn, DAY) * 2L + (Math.floorMod(sinceDawn, DAY) >= NIGHT_AFTER_DAWN ? 1L : 0L);
    }

    /** The shift the Overworld's clock is in; the pocket worlds have no clock of their own. */
    public static long now(MinecraftServer server) {
        return indexAt(server.overworld().getDayTime());
    }

    /** Even by day, odd by night. */
    public static boolean night(long index) {
        return Math.floorMod(index, 2L) == 1L;
    }

    /** One key of {@code weights}, drawn by its weight for this shift; null when there are none. */
    public static @Nullable String ware(long seed, long index, Map<String, Float> weights) {
        double total = weights.values().stream().mapToDouble(Float::doubleValue).sum();
        double roll = random(seed, index, 2).nextDouble() * total;
        String last = null;
        for (Map.Entry<String, Float> entry : new TreeMap<>(weights).entrySet()) {
            last = entry.getKey();
            roll -= entry.getValue();
            if (roll < 0.0) {
                return last;
            }
        }
        return last;
    }

    /** A shift's own dice, a separate set for every {@code use}. */
    public static Random random(long seed, long index, int use) {
        // Neighbouring seeds give java.util.Random nearly equal first numbers; mixed, two shifts have nothing in common.
        long mixed = (seed ^ index * 0x9E3779B97F4A7C15L) + use * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ mixed >>> 30) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ mixed >>> 27) * 0x94D049BB133111EBL;
        return new Random(mixed ^ mixed >>> 31);
    }
}
