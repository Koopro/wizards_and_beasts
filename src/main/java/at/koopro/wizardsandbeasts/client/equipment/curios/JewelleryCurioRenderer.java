package at.koopro.wizardsandbeasts.client.equipment.curios;

import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

/**
 * Draws a piece of jewellery worn in a Curios slot using the item's own model: a necklace hangs from the
 * neck, a diadem sits on the brow, a ring on the right hand, so each follows the wearer's turns, bows and swings.
 *
 * <p>The wardrobe renderer ({@link WornGeoCurioRenderer}) only knows armour-built pieces; the Time-Turner was a
 * necklace that drew nothing when worn, and the locket and the diadem could not be worn at all. Same pattern as
 * vanilla's head-item layer: move into the body part's frame, turn to face front, scale down, draw the item model.
 *
 * <p>First person: nothing, like every worn piece.
 */
@NullMarked
public final class JewelleryCurioRenderer implements ICurioRenderer {

    /** Where the piece sits: the origin of its model inside the body part's frame, in blocks. */
    public enum Placement {
        /** Round the neck, from the body part: the model's y 0 is the neck, its chain and pendant hang below. */
        NECKLACE(0.0F, 0.0F, 0.0F),
        /** Round the head, from the head part: the model's y 0 is the neck here too, the band sits at the brow. */
        CIRCLET(0.0F, 0.0F, 0.0F),
        /** On the front of the right hand, from the arm: the model's origin is the middle of the band. */
        FINGER(-0.0625F, 0.5875F, -0.10625F);

        /** Jewellery is modelled in half pixels of the player, so stones and links stay finer than cloth. */
        static final float SCALE = 0.5F;

        final float x;
        final float y;
        final float z;

        Placement(float x, float y, float z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private final Placement placement;

    public JewelleryCurioRenderer(Placement placement) {
        this.placement = placement;
    }

    @Override
    public <S extends LivingEntityRenderState, M extends EntityModel<? super S>> void render(
            ItemStack stack, SlotContext slotContext, PoseStack poseStack, SubmitNodeCollector collector,
            int packedLight, S renderState, RenderLayerParent<S, M> renderLayerParent,
            EntityRendererProvider.Context context, float yRotation, float xRotation) {
        if (!(renderLayerParent.getModel() instanceof HumanoidModel<?> model) || renderState.isInvisible) {
            return;
        }
        poseStack.pushPose();
        switch (placement) {
            case CIRCLET -> model.head.translateAndRotate(poseStack);
            case FINGER -> model.rightArm.translateAndRotate(poseStack);
            case NECKLACE -> model.body.translateAndRotate(poseStack);
        }
        poseStack.translate(placement.x, placement.y, placement.z);
        // Model space is drawn upside down and mirrored; turn the item to face the way the wearer faces.
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.scale(Placement.SCALE, -Placement.SCALE, -Placement.SCALE);
        ItemStackRenderState item = new ItemStackRenderState();
        Minecraft mc = Minecraft.getInstance();
        // HEAD, not FIXED: the item's lookup sends gui/ground/fixed to the flat icon and every other context to
        // its GeckoLib model, and a worn piece should be the model.
        mc.getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.HEAD, slotContext.entity().level(),
                slotContext.entity(), slotContext.entity().getId());
        item.submit(poseStack, collector, packedLight, OverlayTexture.NO_OVERLAY, renderState.outlineColor);
        poseStack.popPose();
    }
}
