package at.koopro.wizardsandbeasts.client.form.geo;

import at.koopro.wizardsandbeasts.client.form.state.ClientFormStates;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.renderer.base.BoneSnapshots;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.base.RenderPassInfo;

import java.util.Set;

/**
 * The form's own arm in first person: a paw, a claw, where the human hand would be.
 *
 * <p>Draws the same rig the world sees, with every bone but one arm chain skipped for the pass (GeckoLib's per-pass
 * {@code skipRender}), so the arm moves with the body's own clips. Placed in the hand slot of the first-person pose
 * stack like vanilla's bare arm: shoulder low on the right, the arm raised forward into view, the swing a rake.
 */
@NullMarked
public final class FormArmsRenderer extends GeoObjectRenderer<PlayerFormAnimatable, Void, GeoRenderState> {

    /** The arm drawn on the right of the screen. A rig faces -Z natively, so the +X arm is GeckoLib's "left". */
    static final String ARM = "arm_left";
    private static final Set<String> KEEP = Set.of(ARM, ARM + "_fore", ARM + "_hand");
    /** Bones whose own cubes are skipped but whose children (the arm) still draw. */
    private static final Set<String> CARRY = Set.of("root", "body", "chest");

    private static @Nullable FormArmsRenderer instance;

    /** Key of the first-person arm's own animatable (never a real player's UUID). */
    private static final java.util.UUID FIRST_PERSON_KEY = new java.util.UUID(0x77eb0f0fL, 0xa7a5L);

    private FormArmsRenderer() {
        super(new PlayerFormGeoModel());
    }

    static FormArmsRenderer get() {
        FormArmsRenderer local = instance;
        if (local == null) {
            local = new FormArmsRenderer();
            instance = local;
        }
        return local;
    }

    /**
     * Draws the local player's form arm in the hand slot. Returns false when there is no form arm to draw (the caller
     * then just hides the human hand).
     */
    public static boolean render(PlayerFormRig rig, float formScale, PoseStack poseStack, SubmitNodeCollector collector,
                                 int packedLight, float swingProgress, float equipProgress) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer self = mc.player;
        // Only when the eyes are the player's own: a spectator camera or a showcase camera is not "first person".
        if (self == null || mc.getCameraEntity() != self) {
            return false;
        }
        // Its own animatable, never the world body's: two passes a frame asking one controller for different clips
        // (the paw knows nothing of attack or hurt) restart its blend every frame and freeze the body.
        PlayerFormAnimatable animatable = PlayerFormAnimatable.forPlayer(FIRST_PERSON_KEY, rig,
                self.walkAnimation.speed(), self.isSprinting(), !self.onGround(), self.isInWater() && !self.onGround(),
                self.isCrouching(), false, false, null);
        poseStack.pushPose();
        try {
            float swing = Mth.sin(Mth.sqrt(swingProgress) * Mth.PI);
            float[] p = placement();
            // Shoulder low and right of centre, the arm raised forward into view; a swing rakes it across and down.
            poseStack.translate(p[0] + swing * -0.18f, p[1] - equipProgress * 0.6f, p[2]);
            poseStack.mulPose(Axis.XP.rotationDegrees(p[3] - swing * 38f));
            poseStack.mulPose(Axis.ZP.rotationDegrees(p[4] + swing * 20f));
            float scale = formScale * p[5];
            poseStack.scale(scale, scale, scale);
            // Shoulder pivot of the arm in model space (werewolf rig: x 5, y 20.5 units). GeckoLib draws model X
            // mirrored, so the +5 arm lands at -5 and is brought back by +5.
            poseStack.translate(5f / 16f, -20.5f / 16f, 0f);
            get().performRenderPass(animatable, null, poseStack, collector,
                    mc.levelRenderer.levelRenderState.cameraRenderState, packedLight, OverlayTexture.NO_OVERLAY);
        } finally {
            poseStack.popPose();
        }
        return true;
    }

    /**
     * tx, ty, tz, rotX, rotZ of the shoulder in the hand slot, and a size factor.
     */
    private static final float[] PLACEMENT = {0.5f, -0.9f, -0.6f, 150f, -10f, 0.6f};

    /** The placement, or in a dev run the {@code wb.form_arm} property ("tx,ty,tz,rx,rz") so a capture can tune it. */
    private static float[] placement() {
        if (net.neoforged.fml.loading.FMLEnvironment.isProduction()) {
            return PLACEMENT;
        }
        String tune = System.getProperty("wb.form_arm");
        if (tune == null) {
            return PLACEMENT;
        }
        try {
            String[] parts = tune.split(",");
            float[] out = new float[6];
            out[5] = 1f;
            for (int i = 0; i < Math.min(6, parts.length); i++) {
                out[i] = Float.parseFloat(parts[i].trim());
            }
            return out;
        } catch (RuntimeException e) {
            return PLACEMENT;
        }
    }

    @Override
    public void addRenderData(PlayerFormAnimatable animatable, @Nullable Void unused, GeoRenderState renderState,
                              float partialTick) {
        super.addRenderData(animatable, unused, renderState, partialTick);
        renderState.addGeckolibData(PlayerFormGeoModel.TICKET_RIG, animatable.rig());
    }

    @Override
    public void adjustRenderPose(RenderPassInfo<GeoRenderState> info) {
        // No body yaw here: the first-person pose stack is already the camera's.
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<GeoRenderState> info, BoneSnapshots snapshots) {
        for (var bone : info.model().topLevelBones()) {
            skipAllBut(bone, snapshots);
        }
    }

    private static void skipAllBut(software.bernie.geckolib.cache.model.GeoBone bone, BoneSnapshots snapshots) {
        String name = bone.name();
        if (KEEP.contains(name)) {
            return;
        }
        if (CARRY.contains(name)) {
            snapshots.ifPresent(name, s -> s.skipRender(true));
            for (var child : bone.children()) {
                skipAllBut(child, snapshots);
            }
            return;
        }
        snapshots.ifPresent(name, s -> s.skipRender(true).skipChildrenRender(true));
    }

    /** The local player's arm, if they are drawn in a form whose definition wants arms in first person. */
    public static @Nullable PlayerFormRig armsFor(LocalPlayer self) {
        return ClientFormStates.drawn(self.getUUID())
                .filter(view -> view.definition().rig().firstPerson()
                        == at.koopro.wizardsandbeasts.form.def.FormRig.FirstPerson.ARMS)
                .map(view -> PlayerFormRig.of(view.definition().rig(), view.state().variant()))
                .orElse(null);
    }
}
