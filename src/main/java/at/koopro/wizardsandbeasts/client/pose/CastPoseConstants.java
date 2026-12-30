package at.koopro.wizardsandbeasts.client.pose;

import at.koopro.wizardsandbeasts.client.pose.FlightPoseConstants.PartRotation;
import org.jspecify.annotations.NullMarked;

/**
 * What a cast pose is made of, how one is read off a running cast, and the tuning every gesture shares. The movements
 * themselves are {@link CastGestures}.
 *
 * <h2>The performance</h2>
 *
 * <ul>
 *   <li><b>Gather</b> — held for as long as the player holds the wand. A gesture may draw something first.</li>
 *   <li><b>Strike</b> — from the gather to the pose the spell leaves from. A channelled spell (a beam) plays it as the
 *       channel opens and holds its end.</li>
 *   <li><b>Settle</b> — the follow-through and the way back into the vanilla hold.</li>
 * </ul>
 *
 * <h2>Arm only, by D4</h2>
 *
 * <p>The pose layer owns the casting arm; the wand's {@code GeoItem} owns the wand's own bones and tip FX. These
 * values move the casting arm and give the chest and head only enough to stop the arm looking detached.
 *
 * <h2>Sign conventions</h2>
 *
 * <p>{@code ModelPart} rotations in degrees, written for a right-handed cast (the pass mirrors yaw and roll for a
 * left hand). Limb {@code xRot} negative swings forward: {@code -90} points straight ahead, {@code -180} straight
 * up. {@link CastPose#aim} is the share of the caster's look pitch added to the arm's {@code xRot}, so a strike
 * points where the player looks, as vanilla's bow aim does.
 *
 * <h2>First person</h2>
 *
 * <p>Holding a wand, vanilla draws the item and not the arm, so first person moves the held wand instead
 * ({@link FirstPersonCast}): a translation in screen blocks and a turn about the hand.
 */
@NullMarked
public final class CastPoseConstants {

    private CastPoseConstants() {}

    /**
     * One phase's third-person pose.
     *
     * @param castingArm the wand arm — whichever {@code mainArm} reports
     * @param chest      torso twist; a cast that moves only the arm reads as a puppet
     * @param headPitch  added to the real look pitch
     * @param aim        0..1 share of the look pitch added to the arm's {@code xRot}
     * @param offArm     the free arm, written as the LEFT arm of a right-handed caster (inward is +yRot, outward
     *                   is -zRot) and mirrored with the rest for a left-hander; only shown by its {@code offShare}
     * @param offShare   0..1 how much the free arm is part of the gesture. Zero leaves it to vanilla (or to the
     *                   broom grip), which is what every single-arm gesture wants
     * @param wrist      how the hand turns the wand; {@code WandRenderer} applies it to the drawn wand
     */
    public record CastPose(PartRotation castingArm, PartRotation chest, float headPitch, float aim,
                           PartRotation offArm, float offShare, Wrist wrist) {

        public CastPose lerp(CastPose to, float t) {
            if (t <= 0f || t >= 1f) {
                return t <= 0f ? this : to;
            }
            return new CastPose(
                    castingArm.lerp(to.castingArm(), t),
                    chest.lerp(to.chest(), t),
                    FlightPoseConstants.lerp(headPitch, to.headPitch(), t),
                    FlightPoseConstants.lerp(aim, to.aim(), t),
                    // The free arm's angles travel only while it matters; from a one-armed pose it starts where it
                    // is going, so a share rising from zero does not swing it in from straight down.
                    offShare <= 0f ? to.offArm() : to.offShare() <= 0f ? offArm : offArm.lerp(to.offArm(), t),
                    FlightPoseConstants.lerp(offShare, to.offShare(), t),
                    wrist.lerp(to.wrist(), t));
        }

        /** The same pose with the chest twist scaled and the free arm released: the broom variant (D7). */
        public CastPose mounted(float chestShare) {
            return new CastPose(castingArm,
                    new PartRotation(chest.xRot() * chestShare, chest.yRot() * chestShare, chest.zRot() * chestShare),
                    headPitch, aim, offArm, 0f, wrist);
        }
    }

    /**
     * How the hand holds the wand against the forearm. Vanilla hangs a held item at a right angle to the arm, and the
     * player model has no wrist, so without this an arm pointing at a target carries its wand upright.
     *
     * @param along degrees from that right angle toward the arm's line: 90 lies along the arm, more dips the point
     *              below it, less lifts the point
     * @param turn  degrees the point swings toward the caster's other side
     */
    public record Wrist(float along, float turn) {

        public static final Wrist REST = new Wrist(0f, 0f);

        public Wrist lerp(Wrist to, float t) {
            return new Wrist(FlightPoseConstants.lerp(along, to.along(), t),
                    FlightPoseConstants.lerp(turn, to.turn(), t));
        }
    }

    /**
     * One moment's first-person wand offset: where the held wand moves on screen. Written for a right hand;
     * {@code across}, {@code yaw} and {@code roll} are mirrored for a left one.
     *
     * @param across  blocks toward the wand side (+) or the middle of the view (-)
     * @param up      blocks up (+) in the hand's frame
     * @param forward blocks away from the camera (+)
     * @param pitch   degrees about the hand; negative lifts the point up and back toward the caster
     * @param yaw     degrees; positive swings the point toward the middle of the view
     * @param roll    degrees about the view axis
     */
    public record FirstPersonPose(float across, float up, float forward, float pitch, float yaw, float roll) {

        public FirstPersonPose lerp(FirstPersonPose to, float t) {
            return new FirstPersonPose(
                    FlightPoseConstants.lerp(across, to.across(), t),
                    FlightPoseConstants.lerp(up, to.up(), t),
                    FlightPoseConstants.lerp(forward, to.forward(), t),
                    FlightPoseConstants.lerp(pitch, to.pitch(), t),
                    FlightPoseConstants.lerp(yaw, to.yaw(), t),
                    FlightPoseConstants.lerp(roll, to.roll(), t));
        }
    }

    /** Neutral. What the pose blends out of and back into. */
    public static final CastPose NEUTRAL =
            new CastPose(PartRotation.NONE, PartRotation.NONE, 0f, 0f, PartRotation.NONE, 0f, Wrist.REST);

    /** The first person counterpart of {@link #NEUTRAL}: the wand where vanilla holds it. */
    public static final FirstPersonPose FP_NEUTRAL = new FirstPersonPose(0f, 0f, 0f, 0f, 0f, 0f);

    // ── sampling a cast ──────────────────────────────────────────────────────

    /** {@link #keyAt}'s body, for a cast whose hold time does not matter. */
    public static CastPose at(ClientCastAnimationState.ActiveCast cast, float progress) {
        return keyAt(cast, progress, Float.MAX_VALUE).pose();
    }

    /**
     * Resolves both views for a point in the cast.
     *
     * <p>Neutral → gather across the wind-up window, gather → release across the release window, release → neutral
     * across recovery. Recovery ends on neutral because the end of a cast <em>is</em> not casting. A held gather
     * follows the gesture's draw path once and a held strike plays the strike once, both by {@code heldTicks}, then
     * they rest where the hold rests: the server still says what is held and for how long.
     */
    public static CastGesture.Key keyAt(ClientCastAnimationState.ActiveCast cast, float progress, float heldTicks) {
        CastGesture gesture = CastGestures.forSpell(cast.spellId());
        if (cast.holdPhase() == 0) {
            return gesture.gatherAt(heldTicks);
        }
        if (cast.holdPhase() == 1) {
            return gesture.strikeAt(Math.min(1f, heldTicks / gesture.holdTicks()));
        }
        float windup = cast.windup(progress);
        if (windup < 1f) {
            return new CastGesture.Key(0f, NEUTRAL, FP_NEUTRAL).lerp(gesture.gather(), windup);
        }
        float release = cast.release(progress);
        if (release < 1f) {
            return gesture.strikeAt(release);
        }
        return gesture.settleAt(cast.recovery(progress));
    }

    // ── tuning ───────────────────────────────────────────────────────────────

    /**
     * Ticks a timed cast eases out over at its end. The start is the crossfade in {@link ClientCastAnimationState}.
     *
     * <p>Short: a cast is a sharp action, and easing it over the same eight ticks the flight pose uses would eat
     * most of a thirty-tick cast.
     */
    public static final int FADE_OUT_TICKS = 3;

    /** Ticks a held gather takes to build to its full charge (raise plus tremor). */
    public static final int CHARGE_TICKS = 40;
    /** Degrees the casting arm keeps rising over a full charge. */
    public static final float CHARGE_RAISE_DEG = 9f;
    /** Peak tremor of a fully charged gather, degrees. Small: power held in check, not a shiver. */
    public static final float CHARGE_TREMOR_DEG = 1.6f;
    /** Share of the chest twist a mounted caster keeps (D7). */
    public static final float MOUNTED_CHEST_SHARE = 0.35f;

    /** Default duration for {@code /wandb debug pose cast play} when none is given. */
    public static final int DEFAULT_TEST_TICKS = 30;
}
