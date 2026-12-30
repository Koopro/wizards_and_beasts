package at.koopro.wizardsandbeasts.client.pose;

import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.HumanoidArm;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The cast of a wizard who is not a player: the same synced cast and the same {@link CastGestures} a player's body
 * plays, on the plain humanoid rig. Their wand turns with it in {@code WandRenderer}, which asks by entity id.
 */
@NullMarked
public final class WizardCastPose {

    private WizardCastPose() {}

    /**
     * One frame of a wizard's cast, taken when the render state is extracted.
     *
     * @param resolved the pose and its share
     * @param charge   0..1 how long the gather has been held
     * @param time     client tick plus partial tick
     */
    public record Frame(ClientCastAnimationState.Resolved resolved, float charge, double time) {}

    /** What the entity's cast shows now, or null when it casts nothing or the module is off. */
    public static @Nullable Frame of(int entityId, float partialTick) {
        if (!ModuleManager.isEnabled(Module.PLAYER_ANIMATION)) {
            return null;
        }
        long now = ClientCastAnimationState.clientTick();
        double time = now + partialTick;
        ClientCastAnimationState.Resolved resolved = ClientCastAnimationState.resolve(entityId, now, time);
        return resolved == null || resolved.weight() <= 0f ? null
                : new Frame(resolved, CastPosePass.charge(resolved.cast(), time), time);
    }

    /** Poses the model over its stance. Both looks in degrees, the yaw against the body. */
    public static void apply(HumanoidModel<?> model, Frame frame, HumanoidArm mainArm, float lookPitch, float lookYaw) {
        PoseBuilder builder = new PoseBuilder();
        CastPosePass.body(builder, frame.resolved().pose(), frame.resolved().weight(), frame.charge(),
                frame.resolved().arm(mainArm), lookPitch, lookYaw, frame.time());
        PlayerPoseLayer.get().applyTo(model, builder);
    }
}
