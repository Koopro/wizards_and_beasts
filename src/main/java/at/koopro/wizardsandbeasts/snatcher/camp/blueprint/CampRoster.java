package at.koopro.wizardsandbeasts.snatcher.camp.blueprint;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Who stands guard in a camp, drawn from its seed: always somebody who finds people or somebody who holds them, a pack
 * leader in every second camp, and ordinary Snatchers for the rest. Kinds are {@code wizard_npcs/<id>.json} names.
 */
public final class CampRoster {

    public static final String CHIEF = "snatcher_chief";
    public static final String PACK_LEADER = "snatcher_werewolf";
    static final List<String> SKILLED = List.of("snatcher_tracker", "snatcher_brute");
    private static final List<String> REST = List.of("snatcher_1", "snatcher_2", "snatcher_3", "snatcher_4",
            "snatcher_novice", "snatcher_tracker", "snatcher_brute");
    private static final List<String> POACHERS = List.of("poacher", "poacher_dragon", "poacher_egg_thief");

    private CampRoster() {}

    private static Random random(long seed, int salt) {
        return new Random(seed * 0x9E3779B97F4A7C15L + salt);
    }

    /** One kind per place, the first two decided by the rules above. */
    public static List<String> guards(long seed, int places) {
        Random random = random(seed, 41);
        List<String> kinds = new ArrayList<>();
        kinds.add(SKILLED.get(random.nextInt(SKILLED.size())));
        if (random.nextBoolean()) {
            kinds.add(PACK_LEADER);
        }
        while (kinds.size() < places) {
            kinds.add(REST.get(random.nextInt(REST.size())));
        }
        return List.copyOf(kinds.subList(0, places));
    }

    /** Two different trades at the pens. */
    public static List<String> poachers(long seed, int places) {
        int first = random(seed, 43).nextInt(POACHERS.size());
        List<String> kinds = new ArrayList<>();
        for (int i = 0; i < places; i++) {
            kinds.add(POACHERS.get((first + i) % POACHERS.size()));
        }
        return List.copyOf(kinds);
    }
}
