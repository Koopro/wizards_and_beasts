package at.koopro.wizardsandbeasts.entity.wizard;

import org.jspecify.annotations.NullMarked;

/**
 * What a duellist makes of the moment: which of their spells is worth sending now, and how long the wand is up before
 * it leaves. Pure, so the judgement can be tested without a duel.
 *
 * <p>The kind's own weights stay the character: a multiplier of 1 changes nothing, and nothing here adds a spell a kind
 * does not have.
 */
@NullMarked
public final class DuelTactics {

    /** Wind-up of a light, an ordinary and a heavy spell: the heavier, the longer it can be seen coming. */
    static final int LIGHT_WINDUP = 9;
    static final int WINDUP = 12;
    static final int HEAVY_WINDUP = 18;
    /** Base damage from which a spell is heavy. */
    private static final float HEAVY_DAMAGE = 6.0f;
    /** Somebody this near is too near. */
    private static final double CROWDED = 5.0;

    private DuelTactics() {}

    /**
     * What a spell does, as far as a duellist weighs it.
     *
     * @param damage   base damage
     * @param dark     of the Dark Arts
     * @param fells    stuns or binds
     * @param disarms  takes the wand
     * @param hinders  slows, silences, confuses or makes dance
     * @param shoves   throws the target back
     */
    public record Traits(float damage, boolean dark, boolean fells, boolean disarms, boolean hinders, boolean shoves) {
        public boolean heavy() {
            return damage >= HEAVY_DAMAGE || dark;
        }
    }

    /**
     * The opponent, as they look from across the duel.
     *
     * @param shielded    a Shield Charm stands between
     * @param drawing     their wand is up for a spell
     * @param down        stunned or bound
     * @param recentFalls how often they were stunned or bound lately: the next one holds them for less
     * @param health      share of their health, 0 to 1
     */
    public record Opponent(boolean shielded, boolean drawing, boolean down, int recentFalls, float health,
                           double distance) {}

    /** How much more (or less) than usual {@code spell} is worth against {@code opponent}. */
    public static float worth(Traits spell, Opponent opponent) {
        float worth = 1.0f;
        if (opponent.shielded()) {
            // A shield is beaten by force; a clever hex only comes back.
            worth *= spell.damage() >= 4.0f ? 2.0f : 0.15f;
        }
        if (opponent.drawing() && (spell.disarms() || spell.fells())) {
            worth *= 1.8f;
        }
        if (opponent.down()) {
            worth *= spell.damage() > 0.0f ? 1.5f : 0.5f;
        }
        if (spell.fells() && opponent.recentFalls() > 0) {
            worth *= 1.0f / (1 + opponent.recentFalls());
        }
        if (opponent.distance() < CROWDED && (spell.shoves() || spell.hinders())) {
            worth *= 2.0f;
        }
        if (opponent.health() < 0.35f && spell.damage() > 0.0f) {
            worth *= 1.5f;
        }
        return worth;
    }

    /** Whether every spell they know would break on that shield, so they had better wait for it to fall. */
    public static boolean holdsBack(float bestDamage, Opponent opponent) {
        return opponent.shielded() && bestDamage < 4.0f;
    }

    /** Ticks the wand is up before {@code spell} leaves it. */
    public static int windup(Traits spell) {
        if (spell.heavy()) {
            return HEAVY_WINDUP;
        }
        return spell.fells() || spell.hinders() ? WINDUP : LIGHT_WINDUP;
    }
}
