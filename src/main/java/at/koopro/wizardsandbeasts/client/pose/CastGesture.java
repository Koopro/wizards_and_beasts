package at.koopro.wizardsandbeasts.client.pose;

import at.koopro.wizardsandbeasts.client.pose.CastPoseConstants.CastPose;
import at.koopro.wizardsandbeasts.client.pose.CastPoseConstants.FirstPersonPose;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * One wand movement, as keys along the three phases the server times: the gather while the wand is held, the strike,
 * and the settle back to rest. Both views are authored in the same keys, so they cannot drift apart.
 *
 * <p>A gesture owns no clock. It is sampled at a phase and a share of that phase, or, for a held cast, at the ticks the
 * hold has lasted; {@link CastPoseConstants#at} does the asking.
 *
 * @param draw      path the held gather follows once before it rests on {@code gather}; empty for a gather that is
 *                  simply reached. A movement that takes longer than a strike may (the Patronus circles) belongs here
 * @param gather    where the wand waits while it is held
 * @param strike    keys of the strike, the last at 1: the pose the spell leaves from, and the one a beam holds
 * @param settle    keys between the strike and rest, each before 1
 * @param holdTicks ticks {@code draw} takes, and ticks a beam takes to play its strike before it holds it
 */
@NullMarked
public record CastGesture(List<Key> draw, Key gather, List<Key> strike, List<Key> settle, int holdTicks) {

    /**
     * One moment of a gesture.
     *
     * @param at    0..1 share of its phase
     * @param pose  the body
     * @param first the wand on the caster's own screen
     */
    public record Key(float at, CastPose pose, FirstPersonPose first) {

        Key lerp(Key to, float t) {
            return new Key(at, pose.lerp(to.pose(), t), first.lerp(to.first(), t));
        }
    }

    private static final Key REST = new Key(1f, CastPoseConstants.NEUTRAL, CastPoseConstants.FP_NEUTRAL);

    public CastGesture {
        draw = List.copyOf(draw);
        strike = List.copyOf(strike);
        settle = List.copyOf(settle);
        if (strike.isEmpty() || strike.getLast().at() != 1f) {
            throw new IllegalArgumentException("a strike must end on its release pose");
        }
    }

    public CastPose windup() {
        return gather.pose();
    }

    public CastPose release() {
        return strike.getLast().pose();
    }

    /** The held gather, {@code held} ticks in. */
    Key gatherAt(float held) {
        if (draw.isEmpty() || held >= holdTicks) {
            return gather;
        }
        return along(draw.getFirst(), draw, gather, held / holdTicks, false);
    }

    /**
     * The strike at {@code t}. A strike with one key snaps: most of the way in the first half, so it has landed by the
     * tick the flash shows at the tip. One with a path keeps its pace, or the path would blur.
     */
    Key strikeAt(float t) {
        float paced = strike.size() == 1 ? 1f - (1f - t) * (1f - t) : t;
        return along(gather, strike, strike.getLast(), paced, false);
    }

    Key settleAt(float t) {
        return along(strike.getLast(), settle, REST, t, true);
    }

    private static Key along(Key from, List<Key> keys, Key end, float t, boolean eased) {
        Key previous = from;
        float start = 0f;
        for (Key key : keys) {
            if (t < key.at()) {
                return between(previous, key, start, key.at(), t, eased);
            }
            previous = key;
            start = key.at();
        }
        return start >= 1f || t >= 1f ? end : between(previous, end, start, 1f, t, eased);
    }

    private static Key between(Key from, Key to, float start, float end, float t, boolean eased) {
        float share = PhaseTimer.between(t, start, end);
        return from.lerp(to, eased ? ClientCastAnimationState.smoothstep(share) : share);
    }
}
