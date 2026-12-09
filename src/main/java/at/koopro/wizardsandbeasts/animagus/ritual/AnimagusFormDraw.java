package at.koopro.wizardsandbeasts.animagus.ritual;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Which animal the rite shows (CANON_ANIMAGUS.md §3.1, design implication 4). Never chosen: "you become the animal
 * that suits you best" (Rowling, 2004). The Patronus pulls, moderately: McGonagall's cat and James's stag match, but
 * nothing in canon makes it a rule, so the Patronus animal is likelier, never certain. A Patronus with no mundane
 * Animagus counterpart among the forms here (or none at all) pulls nothing.
 *
 * <p>Pure and seeded by the person: the same witch or wizard always sees the same animal, and it never follows a
 * Patronus that changes later (the draw is made once, at the drink).
 */
@NullMarked
public final class AnimagusFormDraw {

    /** How strongly the Patronus pulls: the chance its animal is the one shown. */
    public static final double PATRONUS_PULL = 0.4;

    /** Patronus animal (as {@code PatronusFormDeterminer} names it) to the Animagus form of the same animal. */
    public static final Map<String, String> PATRONUS_TO_FORM = Map.of(
            "minecraft:horse", "animagus_horse",
            "minecraft:wolf", "animagus_wolf",
            "minecraft:fox", "animagus_fox",
            "minecraft:rabbit", "animagus_hare",
            "minecraft:cat", "animagus_cat",
            "minecraft:goat", "animagus_goat",
            "minecraft:parrot", "animagus_hawk",
            "minecraft:bat", "animagus_bat");

    private AnimagusFormDraw() {}

    /**
     * @param person   whose rite it is
     * @param patronus their Patronus animal id, or null when it has none here
     * @param pool     forms that have a body (never empty)
     */
    public static String draw(UUID person, @Nullable String patronus, List<String> pool) {
        if (pool.isEmpty()) {
            throw new IllegalArgumentException("no Animagus form has a body");
        }
        Random random = new Random(person.getMostSignificantBits() * 31 ^ person.getLeastSignificantBits());
        String pulled = patronus == null ? null : PATRONUS_TO_FORM.get(patronus);
        if (pulled != null && pool.contains(pulled) && random.nextDouble() < PATRONUS_PULL) {
            return pulled;
        }
        return pool.get(random.nextInt(pool.size()));
    }
}
