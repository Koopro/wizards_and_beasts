package at.koopro.wizardsandbeasts.entity.flight;

import at.koopro.wizardsandbeasts.creature.profile.CreatureActivity;

import java.util.function.Predicate;

/**
 * Which loop a creature that both walks and flies should be playing, from what the client can see of it.
 *
 * <p>The generic fliers used to have one moving loop, {@code fly}, so a dragon crossing a field beat its wings at
 * walking pace with its feet on the grass. On the ground this defers to the creature's {@link CreatureActivity}
 * (sleep, eat, run…) with {@code walk} as the moving loop; in the air it flies, and glides while it is losing height
 * on the move. A rig that lacks a clip gets the nearest one it has, never a name GeckoLib would throw on.
 *
 * <p>How hard the wings work follows what the flight asks of them: climbing or hovering in place beats fast,
 * cruising level beats slowly, and sinking on the move holds the wings still in a glide.
 */
public final class FlightLoop {

    /** Losing height faster than this per tick while travelling is a glide, not a flap. */
    static final double GLIDE_SINK = -0.05;

    /** Gaining height faster than this per tick is a climb: the wings beat hard. */
    static final double CLIMB_RISE = 0.04;

    /** Clip speed while climbing or hovering, and while cruising level. */
    static final double HARD_BEAT = 1.3;
    static final double CRUISE_BEAT = 0.75;

    private FlightLoop() {}

    /**
     * @param supported  on the ground or in water (the synced ground state)
     * @param moving     moving at all (GeckoLib's test)
     * @param climb      vertical movement this tick; negative is down
     * @param travelling moving across the ground, not only up or down
     * @param activity   what the server says it is doing
     * @param has        whether the rig defines a clip
     */
    public static CreatureActivity.Loop pick(boolean supported, boolean moving, double climb, boolean travelling,
                                             CreatureActivity activity, Predicate<String> has) {
        if (supported) {
            if (has.test("walk")) {
                return activity.loop(moving, has, "walk");
            }
            // No walk on this rig yet: its wings at half speed read better than sliding on the idle.
            CreatureActivity.Loop loop = activity.loop(moving, has, "fly");
            return "fly".equals(loop.clip()) ? new CreatureActivity.Loop("fly", loop.speed() * 0.5) : loop;
        }
        if (climb < GLIDE_SINK && travelling) {
            return has.test("glide") ? new CreatureActivity.Loop("glide", 1.0) : new CreatureActivity.Loop("fly", 0.6);
        }
        if (climb > CLIMB_RISE || !travelling) {
            return new CreatureActivity.Loop("fly", HARD_BEAT);
        }
        return new CreatureActivity.Loop("fly", CRUISE_BEAT);
    }
}
