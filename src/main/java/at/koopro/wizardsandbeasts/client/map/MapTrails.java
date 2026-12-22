package at.koopro.wizardsandbeasts.client.map;

import at.koopro.wizardsandbeasts.map.TrackedEntityEntry;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The footprints behind every moving dot.
 *
 * <p>The positions are arriving for the dots anyway, so a trail is a short memory of them on this side: no extra
 * sweep, no extra packet. It says nothing the dot at its head does not already say.
 */
public final class MapTrails {

    /** Footprints kept behind one person, a walk of some thirty blocks. */
    private static final int MAX_STEPS = 24;
    /** Blocks between two footprints. */
    static final double STEP_BLOCKS = 1.25;
    /** A jump longer than this is an Apparition, and nobody walks across the map between its ends. */
    private static final double LEAP_BLOCKS = 12;
    private static final long FADE_MILLIS = 9000L;

    /**
     * One footprint.
     *
     * @param heading direction of the step in radians, east to south
     * @param left    the left foot
     */
    public record Step(double x, double z, double heading, boolean left, long stampedAt) {

        /** From 0, just set down, to 1, gone. */
        public float age(long now) {
            return Math.clamp((now - stampedAt) / (float) FADE_MILLIS, 0F, 1F);
        }
    }

    private static final Map<UUID, Deque<Step>> TRAILS = new HashMap<>();
    private static final Map<UUID, double[]> LAST = new HashMap<>();

    private MapTrails() {
    }

    /** Takes in one sweep. Whoever is missing from it leaves their last steps behind to fade. */
    public static void record(List<TrackedEntityEntry> entries) {
        long now = System.currentTimeMillis();
        for (TrackedEntityEntry entry : entries) {
            step(entry.uuid(), entry.x(), entry.z(), now);
        }
        prune(now);
    }

    static void step(UUID who, double x, double z, long now) {
        double[] last = LAST.get(who);
        if (last == null) {
            LAST.put(who, new double[]{x, z});
            return;
        }
        double dx = x - last[0];
        double dz = z - last[1];
        double walked = Math.sqrt(dx * dx + dz * dz);
        if (walked < STEP_BLOCKS) {
            return;
        }
        LAST.put(who, new double[]{x, z});
        if (walked > LEAP_BLOCKS) {
            return;
        }
        Deque<Step> trail = TRAILS.computeIfAbsent(who, k -> new ArrayDeque<>());
        double heading = Math.atan2(dz, dx);
        int count = (int) (walked / STEP_BLOCKS);
        for (int i = 1; i <= count; i++) {
            boolean left = trail.isEmpty() || !trail.peekLast().left();
            double share = i / (double) count;
            trail.addLast(new Step(last[0] + dx * share, last[1] + dz * share, heading, left, now));
        }
        while (trail.size() > MAX_STEPS) {
            trail.removeFirst();
        }
    }

    private static void prune(long now) {
        Iterator<Map.Entry<UUID, Deque<Step>>> it = TRAILS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Deque<Step>> entry = it.next();
            entry.getValue().removeIf(step -> step.age(now) >= 1F);
            if (entry.getValue().isEmpty()) {
                it.remove();
            }
        }
        if (LAST.size() > 1024) {
            LAST.keySet().retainAll(TRAILS.keySet());
        }
    }

    public static Iterable<Step> of(UUID who) {
        Deque<Step> trail = TRAILS.get(who);
        return trail != null ? trail : List.of();
    }

    public static void clear() {
        TRAILS.clear();
        LAST.clear();
    }
}
