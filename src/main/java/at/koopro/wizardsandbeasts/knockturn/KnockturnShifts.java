package at.koopro.wizardsandbeasts.knockturn;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * Who stands in Knockturn Alley when, as rules. Twice a day, at dawn and at dusk, five of eleven traders take five of the
 * six places along the lane and two or three people walk through it. A shift is drawn from the world's seed and its own
 * number, so it is the same after a restart and on every copy of the world, and nothing about it needs saving.
 */
@NullMarked
public final class KnockturnShifts {

    public static final String HAG = "knockturn_hag";
    public static final String HEADS_MAN = "knockturn_heads_man";
    public static final String FENCE = "knockturn_fence";
    public static final String POISONER = "knockturn_poisoner";
    public static final String VAMPIRE = "knockturn_vampire";
    public static final String BANSHEE_HUNTER = "knockturn_banshee_hunter";
    public static final String SEER = "knockturn_seer";
    public static final String TATTOOIST = "knockturn_tattooist";
    public static final String WAND_FENCE = "knockturn_wand_fence";
    public static final String WARLOCK = "knockturn_warlock";
    public static final String STRANGER = "knockturn_stranger";

    /** Everybody who trades here. The vampire comes out after dusk only. */
    public static final List<String> TRADERS = List.of(HAG, HEADS_MAN, FENCE, POISONER, VAMPIRE, BANSHEE_HUNTER, SEER,
            TATTOOIST, WAND_FENCE, WARLOCK, STRANGER);
    /** Everybody who only walks through, one role to an outfit. */
    public static final List<String> PASSERS = List.of("knockturn_passer_0", "knockturn_passer_1", "knockturn_passer_2",
            "knockturn_passer_3", "knockturn_passer_4", "knockturn_passer_5", "knockturn_passer_6", "knockturn_passer_7");

    /** Places along the lane, one more than there are traders in a shift. */
    public static final int PLACES = 6;
    public static final int TRADING = 5;
    public static final int MAX_PASSERS = 3;

    private static final long DAY = 24000L;
    /** The day begins at tick 23000, the night at 13000: vanilla's first and last light. */
    private static final long DAWN = 23000L;
    private static final long NIGHT_AFTER_DAWN = 14000L;

    private KnockturnShifts() {}

    /**
     * One shift.
     *
     * @param index   its number, two to a day; even by day, odd by night
     * @param traders who stands at each of the {@link #PLACES}; null where nobody does
     * @param passers who walks through
     */
    public record Shift(long index, List<@Nullable String> traders, List<String> passers) {
        public boolean night() {
            return Math.floorMod(index, 2L) == 1L;
        }

        public boolean has(String role) {
            return traders.contains(role) || passers.contains(role);
        }
    }

    /** The number of the shift at this time of the world's day clock. */
    public static long indexAt(long dayTime) {
        long sinceDawn = dayTime + DAY - DAWN;
        return Math.floorDiv(sinceDawn, DAY) * 2L + (Math.floorMod(sinceDawn, DAY) >= NIGHT_AFTER_DAWN ? 1L : 0L);
    }

    public static Shift at(long seed, long dayTime) {
        return draw(seed, indexAt(dayTime));
    }

    public static Shift draw(long seed, long index) {
        Random random = random(seed, index, 1);
        boolean night = Math.floorMod(index, 2L) == 1L;
        List<String> pool = new ArrayList<>(TRADERS);
        if (!night) {
            pool.remove(VAMPIRE);
        }
        Collections.shuffle(pool, random);
        List<@Nullable String> places = new ArrayList<>(pool.subList(0, TRADING));
        places.add(random.nextInt(PLACES), null);
        List<String> walkers = new ArrayList<>(PASSERS);
        Collections.shuffle(walkers, random);
        return new Shift(index, Collections.unmodifiableList(places),
                List.copyOf(walkers.subList(0, 2 + random.nextInt(MAX_PASSERS - 1))));
    }

    /** What the hooded stranger has this shift: one key of {@code weights}, drawn by its weight; null when there are none. */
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
