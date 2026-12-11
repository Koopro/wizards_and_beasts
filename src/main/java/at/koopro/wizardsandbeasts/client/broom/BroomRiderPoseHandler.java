package at.koopro.wizardsandbeasts.client.broom;

import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.client.pose.ClientCastAnimationState;
import at.koopro.wizardsandbeasts.client.pose.KindFade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import org.jspecify.annotations.NullMarked;

import java.util.HashMap;
import java.util.Map;

/**
 * Poses a broom rider. Vanilla puts any passenger in the boat pose — legs folded 81° forward at the
 * hip and both arms raised — which reads as sitting in a chair, not as straddling a shaft. This
 * replaces it with legs hanging near-straight astride the handle and both arms reaching forward to
 * grip it, then leans the torso into the broom's own forward lean so the rider and the broom bank
 * together instead of the rider standing upright on a tilted broom.
 *
 * <p>Called from {@code PlayerModelMixin} at the tail of {@code setupAnim}: the pose has to be
 * written after {@link HumanoidModel} has finished, or the passenger crouch overwrites it. The
 * riding flag arrives on the render state via {@link BroomRiderRenderer#getRide}, never by reading
 * the entity at render time.
 *
 * <p>Nothing has to undo this. The render state is rebuilt from scratch each frame and only carries
 * the ride data while {@code getVehicle()} is a broom. Mounting eases the crouch in and dismounting
 * lets it go over a few ticks ({@link #MOUNT_TICKS}, {@link #DISMOUNT_TICKS}); switching the module
 * off restores the vanilla pose on the very next frame.
 */
@NullMarked
public final class BroomRiderPoseHandler {

    /*
     * The seat (2026-12-11, owner: "looks goofy, get film references or concept art"). Measured against the films
     * (Harry on the Firebolt in Half-Blood Prince, the Quidditch stills): a rider at speed folds well forward over the
     * handle, both fists on the shaft in front of the chest, knees down either side of the shaft and the feet under
     * the seat on the footrests. A Minecraft leg has no knee, so the closest honest reading is a leg that hangs from
     * the hip to the footrest: nearly vertical in the WORLD. The pose before this swung the legs back from the hip and
     * then the whole rider tipped forward with the broom, so at boost the legs trailed out flat behind like a diver's.
     *
     * Arms, head and legs are not children of the torso in a humanoid model, so leaning the torso alone would tear the
     * figure apart. Vanilla's crouch solves this with offsets for a 0.5 rad lean (head down 4.2, torso and arms down
     * 3.2, legs back 4); this uses the same offsets scaled to its own lean, and moves the torso forward over the hip
     * so it leans over the handle instead of pivoting behind it.
     *
     * Round 3 (same day, after the in-game shots): legs hanging straight down read as STANDING over the broom in a
     * hover, and at speed the broom itself tipped ~30 degrees nose-down, so torso lean plus broom tilt folded the rider
     * like a jack-knife. Now the broom stays near level (BroomTuning.MAX_FORWARD_TUCK), the legs reach slightly
     * forward in a hover (seated) and trail back along the shaft at speed (jockey), and the torso does the tucking.
     */
    /** Torso lean over the handle, in radians, parked and at cruise; the broom's own tilt comes on top of it. */
    private static final float HOVER_LEAN = 0.12F;
    private static final float CRUISE_LEAN = 0.70F;
    /** Extra fold while the boost fires: chest down onto the handle. */
    private static final float BOOST_TUCK = 0.25F;
    /** Vanilla's crouch offsets per radian of lean (its 0.5 rad crouch moves the head 4.2 down, and so on). */
    private static final float HEAD_DROP_PER_RAD = 4.2F / 0.5F;
    private static final float BODY_DROP_PER_RAD = 3.2F / 0.5F;
    /** The torso slides forward over the hip as it folds (model units per radian), the head a little further. */
    private static final float BODY_FORWARD_PER_RAD = 3.0F;
    private static final float HEAD_FORWARD_PER_RAD = 4.0F;
    /** Legs barely move back as the torso folds, unlike vanilla's sneak: the rider is seated, not standing. */
    private static final float LEG_BACK_PER_RAD = 2.0F;
    /** Leg angle from the vertical in the world. In a hover the legs reach a little forward, so the rider reads as
     * sitting astride rather than standing over the shaft (round 2 hung them straight down and it read as standing);
     * at speed they trail back along the shaft like a jockey's, more so in a boost. */
    private static final float HOVER_LEG_X_ROT = -0.28F;
    private static final float CRUISE_LEG_X_ROT = 0.30F;
    private static final float BOOST_LEG_TUCK = 0.15F;
    /** How much of the broom's tilt the legs undo, so their angle is set in the world, not by the broom's pitch. */
    private static final float LEG_TILT_COMPENSATION = 1.0F;
    /** Splay, so the legs read as either side of the broom rather than fused together. */
    private static final float HOVER_LEG_Z_ROT = 0.22F;
    private static final float CRUISE_LEG_Z_ROT = 0.14F;
    /** Arms reach forward and down to the handle: further as the torso folds. */
    private static final float HOVER_ARM_X_ROT = -0.70F;
    private static final float CRUISE_ARM_X_ROT = -1.05F;
    private static final float BOOST_ARM_REACH = 0.15F;
    /** The left fist sits a little behind the right (wand) hand on the shaft. */
    private static final float LEFT_ARM_LAG = 0.08F;
    /** Arms turn inward so both fists close on the shaft at the midline instead of hanging at shoulder width. */
    private static final float RIGHT_ARM_Y_ROT = -0.50F;
    private static final float LEFT_ARM_Y_ROT = 0.46F;
    /** The hanging legs swing a little, out of step, and stop once the broom flies. */
    private static final float DANGLE_AMPLITUDE = 0.12F;
    private static final float DANGLE_RATE = 0.11F;
    /** At speed the wind plucks at the legs. */
    private static final float FLUTTER_AMPLITUDE = 0.03F;
    private static final float FLUTTER_RATE = 0.85F;

    private BroomRiderPoseHandler() {}

    /** Ticks the crouch takes to settle on mounting, and to let go on dismounting. */
    static final int MOUNT_TICKS = 6;
    static final int DISMOUNT_TICKS = 5;

    private enum Seat { RIDING }

    /**
     * Mounting used to cut from the vanilla stance to the jockey crouch in one frame, and dismounting back. The ride
     * flag arrives on the render state only while the player is a passenger, so this remembers it per entity and eases
     * the crouch in and out; the lean is remembered too, so a dismount lets go of the crouch the rider actually had.
     */
    private static final KindFade<Seat> FADE = new KindFade<>(MOUNT_TICKS, DISMOUNT_TICKS);
    private static final Map<Integer, Float> LAST_LEAN = new HashMap<>();
    private static final Map<Integer, Float> LAST_SPEED = new HashMap<>();

    public static void applyRidingPose(PlayerModel model, AvatarRenderState state) {
        if (!ModuleManager.isEnabled(Module.BROOM_FLIGHT)) {
            return;
        }
        BroomRiderRenderer.BroomRideData ride = BroomRiderRenderer.getRide(state);
        double time = ClientCastAnimationState.clientTick()
                + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        KindFade.Shares<Seat> shares = FADE.observe(state.id, ride == null ? null : Seat.RIDING, time);
        float weight = shares.current() == Seat.RIDING ? shares.weight() : shares.fall();
        if (weight <= 0f) {
            LAST_LEAN.remove(state.id);
            LAST_SPEED.remove(state.id);
            return;
        }

        boolean boosting = ride != null && ride.boosting();
        float speed;
        float lean;
        float tilt;
        if (ride != null) {
            speed = Mth.clamp(ride.speed(), 0.0F, 1.0F);
            lean = Mth.lerp(speed, HOVER_LEAN, CRUISE_LEAN) + (boosting ? BOOST_TUCK : 0.0F);
            LAST_LEAN.put(state.id, lean);
            LAST_SPEED.put(state.id, speed);
            // BroomRiderRenderHandler tips the whole rider by -(forwardLean + pitchTilt) degrees: positive is nose-down.
            tilt = -(ride.forwardLean() + ride.pitchTilt()) * Mth.DEG_TO_RAD;
        } else {
            lean = LAST_LEAN.getOrDefault(state.id, HOVER_LEAN);
            speed = LAST_SPEED.getOrDefault(state.id, 0.0F);
            tilt = 0.0F;
        }
        float calm = 1.0F - speed;
        // Phased by entity id so two riders hovering side by side do not swing their legs in step.
        float dangle = DANGLE_AMPLITUDE * calm * Mth.sin((float) (time * DANGLE_RATE) + state.id);
        float flutter = FLUTTER_AMPLITUDE * speed * Mth.sin((float) (time * FLUTTER_RATE) + state.id * 0.7F);
        float legX = Mth.lerp(speed, HOVER_LEG_X_ROT, CRUISE_LEG_X_ROT) + (boosting ? BOOST_LEG_TUCK : 0.0F)
                - tilt * LEG_TILT_COMPENSATION;
        float legZ = Mth.lerp(speed, HOVER_LEG_Z_ROT, CRUISE_LEG_Z_ROT);
        float armX = Mth.lerp(speed, HOVER_ARM_X_ROT, CRUISE_ARM_X_ROT) - (boosting ? BOOST_ARM_REACH : 0.0F);

        HumanoidModel<?> humanoid = model;
        float fold = lean * weight;
        humanoid.body.xRot = Mth.lerp(weight, humanoid.body.xRot, lean);
        humanoid.body.y += BODY_DROP_PER_RAD * fold;
        humanoid.body.z -= BODY_FORWARD_PER_RAD * fold;
        humanoid.head.y += HEAD_DROP_PER_RAD * fold;
        humanoid.head.z -= HEAD_FORWARD_PER_RAD * fold;
        humanoid.rightArm.y += BODY_DROP_PER_RAD * fold;
        humanoid.leftArm.y += BODY_DROP_PER_RAD * fold;
        humanoid.rightArm.z -= BODY_FORWARD_PER_RAD * fold;
        humanoid.leftArm.z -= BODY_FORWARD_PER_RAD * fold;
        humanoid.rightLeg.z += LEG_BACK_PER_RAD * fold;
        humanoid.leftLeg.z += LEG_BACK_PER_RAD * fold;

        blend(humanoid.rightLeg, weight, legX + dangle + flutter, 0.0F, legZ);
        blend(humanoid.leftLeg, weight, legX - dangle - flutter, 0.0F, -legZ);
        blend(humanoid.rightArm, weight, armX, RIGHT_ARM_Y_ROT, 0.0F);
        blend(humanoid.leftArm, weight, armX + LEFT_ARM_LAG, LEFT_ARM_Y_ROT, 0.0F);
    }

    /** Called from the client tick: forgets riders nobody has rendered for a while. */
    public static void sweep(double time) {
        FADE.sweep(time);
    }

    public static void clear() {
        FADE.clear();
        LAST_LEAN.clear();
        LAST_SPEED.clear();
    }

    /** Moves a limb {@code weight} of the way from whatever vanilla left toward the riding rotation. */
    private static void blend(ModelPart part, float weight, float x, float y, float z) {
        part.xRot = Mth.lerp(weight, part.xRot, x);
        part.yRot = Mth.lerp(weight, part.yRot, y);
        part.zRot = Mth.lerp(weight, part.zRot, z);
    }
}
