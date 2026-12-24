package at.koopro.wizardsandbeasts.knockturn;

import at.koopro.wizardsandbeasts.settlement.street.Shifts;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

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
            return Shifts.night(index);
        }

        public boolean has(String role) {
            return traders.contains(role) || passers.contains(role);
        }
    }

    /** {@link Shifts#indexAt}. */
    public static long indexAt(long dayTime) {
        return Shifts.indexAt(dayTime);
    }

    public static Shift at(long seed, long dayTime) {
        return draw(seed, indexAt(dayTime));
    }

    public static Shift draw(long seed, long index) {
        Random random = random(seed, index, 1);
        boolean night = Shifts.night(index);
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
        return Shifts.ware(seed, index, weights);
    }

    /** A shift's own dice, a separate set for every {@code use}. */
    public static Random random(long seed, long index, int use) {
        return Shifts.random(seed, index, use);
    }
}
