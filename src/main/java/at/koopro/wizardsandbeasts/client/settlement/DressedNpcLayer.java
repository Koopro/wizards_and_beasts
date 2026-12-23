package at.koopro.wizardsandbeasts.client.settlement;

import at.koopro.wizardsandbeasts.client.equipment.curios.WornGeoCurioRenderer;
import at.koopro.wizardsandbeasts.item.armor.WizardArmorItem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;

/** What an NPC wears, piece by piece in the order it is listed, by the renderer that dresses players. */
@NullMarked
final class DressedNpcLayer<S extends DressedNpcState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {

    DressedNpcLayer(RenderLayerParent<S, M> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight, S state,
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
