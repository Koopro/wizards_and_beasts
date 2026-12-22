package at.koopro.wizardsandbeasts.creature.fx;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Where a creature's nose was last drawn, so what it breathes out rises from the head the player sees: low on the
 * ground in sleep, high when it stands. A hitbox cannot say that, it is the same box in every pose.
 *
 * <p>Written by the client's creature render pass for a rig that has a {@value #BONE} bone, read by
 * {@link CreatureFx} in the same client's tick. Kept as an offset from the creature, so a flier does not leave its
 * smoke a frame behind. A creature that is not being drawn has no fresh spot and falls back to its hitbox.
 */
@NullMarked
public final class NoseSpots {

    /** An empty bone at the tip of the snout, a child of {@code head}. */
    public static final String BONE = "nostrils";

    /**
     * The client runs at most this many ticks before it draws again. Counted in ticks, not in time: after a long
     * frame the caught-up ticks would find every spot too old and puff at the hitbox of a creature in plain view.
     */
    private static final int MAX_AGE_TICKS = 10;

    private record Spot(Vec3 offset, int tick) {}

    // Client main thread only. Weak keys: an unloaded creature drops out by itself.
    private static final Map<Entity, Spot> SPOTS = new WeakHashMap<>();

    private NoseSpots() {}

    public static void put(Entity creature, Vec3 offset) {
        if (withinReach(offset, creature.getBbWidth(), creature.getBbHeight())) {
            SPOTS.put(creature, new Spot(offset, creature.tickCount));
        }
    }

    /** The nose in the world, or {@code null} when the creature has not been drawn just now. */
    static @Nullable Vec3 of(Entity creature) {
        Spot spot = SPOTS.get(creature);
        return spot == null || !fresh(spot.tick(), creature.tickCount) ? null : creature.position().add(spot.offset());
    }

    /** Whether a spot drawn at tick {@code drawn} still counts at tick {@code now}. */
    static boolean fresh(int drawn, int now) {
        return now - drawn <= MAX_AGE_TICKS;
    }

    /**
     * Whether a nose can sit there. A creature drawn in a screen (the Bestiary, a preview) is scaled to pixels and
     * lands far outside this; a long-necked dragon stretches well beyond its hitbox and must not.
     */
    static boolean withinReach(Vec3 offset, float width, float height) {
        double reach = 2.0 * (width + height);
        return offset.lengthSqr() <= reach * reach;
    }
}
