package at.koopro.wizardsandbeasts.client.settlement;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.pose.WizardCastPose;
import at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Draws Aurors and Dark wizards: a face and plain underclothes on vanilla's player rig, and over it the mod's own
 * wardrobe, drawn by the renderer that dresses players ({@link DressedNpcLayer}). The wand arm comes up
 * with the synced stance, so a spell can be seen coming, and the spell itself is cast with a player's movements
 * ({@link WizardCastPose}).
 */
@NullMarked
public class WizardNpcRenderer extends LivingEntityRenderer<DuellingWizardEntity, WizardNpcRenderer.State,
        WizardNpcRenderer.Model> {

    /** What {@code AvatarRenderer} scales a player by; the wardrobe is cut for it. */
    private static final float PLAYER_SCALE = 0.9375f;

    public WizardNpcRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
        this.addLayer(new DressedNpcLayer<>(this));
        this.addLayer(new ItemInHandLayer<>(this));
    }

    @Override
    public Identifier getTextureLocation(State state) {
        return state.skin;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DuellingWizardEntity wizard, State state, float partialTick) {
        super.extractRenderState(wizard, state, partialTick);
        HumanoidMobRenderer.extractHumanoidRenderState(wizard, state, partialTick, this.itemModelResolver);
        state.skin = skin(wizard.face());
        state.wear(wizard, wizard.worn());
        state.armRaise = wizard.armRaise(partialTick);
        state.cast = WizardCastPose.of(wizard.getId(), partialTick);
    }

    @Override
    protected void scale(State state, PoseStack poseStack) {
        poseStack.scale(PLAYER_SCALE, PLAYER_SCALE, PLAYER_SCALE);
    }

    @Override
    protected boolean shouldShowName(DuellingWizardEntity wizard, double distanceSq) {
        return NpcNames.readable(wizard, distanceSq) && super.shouldShowName(wizard, distanceSq);
    }

    static Identifier skin(String face) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/entity/wizard/" + face + ".png");
    }

    /** Whose face, how high the wand is, and the cast on it. */
    public static class State extends DressedNpcState {
        public Identifier skin = skin("face_00");
        public float armRaise;
        public WizardCastPose.@Nullable Frame cast;
    }

    /** The player rig with a wand arm. */
    public static class Model extends HumanoidModel<State> {

        public Model(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            hat.visible = state.showsHair();
            if (state.armRaise > 0.0f) {
                float flick = Mth.sin(state.attackTime * Mth.PI) * 0.7f;
                rightArm.xRot = Mth.lerp(state.armRaise, rightArm.xRot, -1.75f + head.xRot) + flick;
                rightArm.yRot = Mth.lerp(state.armRaise, rightArm.yRot, head.yRot - 0.1f);
                rightArm.zRot = Mth.lerp(state.armRaise, rightArm.zRot, 0.0f);
            }
            if (state.cast != null) {
                WizardCastPose.apply(this, state.cast, state.mainArm, state.xRot, state.yRot);
            }
        }
    }
}
