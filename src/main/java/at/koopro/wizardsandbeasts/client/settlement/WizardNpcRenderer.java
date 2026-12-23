package at.koopro.wizardsandbeasts.client.settlement;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.equipment.curios.WornGeoCurioRenderer;
import at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity;
import at.koopro.wizardsandbeasts.equipment.EquipmentType;
import at.koopro.wizardsandbeasts.equipment.WearableDefinitions;
import at.koopro.wizardsandbeasts.item.armor.CapeItem;
import at.koopro.wizardsandbeasts.item.armor.RobeHood;
import at.koopro.wizardsandbeasts.item.armor.WizardArmorItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Draws Aurors and Dark wizards: a face and plain underclothes on vanilla's player rig, and over it the mod's own
 * wardrobe, drawn by the renderer that dresses players ({@link WornGeoCurioRenderer#draw}). The wand arm comes up
 * with the synced stance, so a spell can be seen coming.
 */
@NullMarked
public class WizardNpcRenderer extends LivingEntityRenderer<DuellingWizardEntity, WizardNpcRenderer.State,
        WizardNpcRenderer.Model> {

    /** What {@code AvatarRenderer} scales a player by; the wardrobe is cut for it. */
    private static final float PLAYER_SCALE = 0.9375f;

    public WizardNpcRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
        this.addLayer(new OutfitLayer(this));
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
        state.wearer = wizard;
        state.worn = wizard.worn();
        state.armRaise = wizard.armRaise(partialTick);
        state.hat = false;
        state.cape = false;
        state.hood = false;
        for (ItemStack stack : state.worn) {
            state.hat |= WearableDefinitions.is(stack, EquipmentType.HEADWEAR);
            state.cape |= stack.getItem() instanceof CapeItem;
            state.hood |= RobeHood.isUp(stack);
        }
    }

    @Override
    protected void scale(State state, PoseStack poseStack) {
        poseStack.scale(PLAYER_SCALE, PLAYER_SCALE, PLAYER_SCALE);
    }

    @Override
    protected boolean shouldShowName(DuellingWizardEntity wizard, double distanceSq) {
        return wizard.hasCustomName() && super.shouldShowName(wizard, distanceSq);
    }

    static Identifier skin(String face) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/entity/wizard/" + face + ".png");
    }

    /** The humanoid state, whose face, what is worn and how high the wand is. */
    public static class State extends HumanoidRenderState {
        public Identifier skin = skin("face_00");
        public List<ItemStack> worn = List.of();
        public @Nullable DuellingWizardEntity wearer;
        public float armRaise;
        public boolean hat;
        public boolean cape;
        public boolean hood;
    }

    /** The player rig with a wand arm. */
    public static class Model extends HumanoidModel<State> {

        public Model(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(State state) {
            super.setupAnim(state);
            // Hair stands half a pixel off the head and would come through a hat or a hood.
            hat.visible = !state.hat && !state.hood;
            if (state.armRaise > 0.0f) {
                float flick = Mth.sin(state.attackTime * Mth.PI) * 0.7f;
                rightArm.xRot = Mth.lerp(state.armRaise, rightArm.xRot, -1.75f + head.xRot) + flick;
                rightArm.yRot = Mth.lerp(state.armRaise, rightArm.yRot, head.yRot - 0.1f);
                rightArm.zRot = Mth.lerp(state.armRaise, rightArm.zRot, 0.0f);
            }
        }
    }

    /** The outfit, piece by piece in the order the kind's file lists it. */
    private static final class OutfitLayer extends RenderLayer<State, Model> {

        OutfitLayer(RenderLayerParent<State, Model> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, State state,
                           float yRot, float xRot) {
            if (state.isInvisible || state.wearer == null) {
                return;
            }
            for (ItemStack stack : state.worn) {
                if (stack.getItem() instanceof WizardArmorItem item) {
                    WornGeoCurioRenderer.draw(item, stack, state.wearer, state.cape, state.hat, poseStack, collector,
                            packedLight, state, getParentModel());
                }
            }
        }
    }
}
