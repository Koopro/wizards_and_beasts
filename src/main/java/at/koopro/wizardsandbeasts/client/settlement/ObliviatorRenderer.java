package at.koopro.wizardsandbeasts.client.settlement;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.entity.wizard.WizardNpcType;
import at.koopro.wizardsandbeasts.equipment.wardrobe.Outfit;
import at.koopro.wizardsandbeasts.ministry.trace.ObliviatorEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.Optional;

/**
 * The Obliviator on vanilla's player rig, as the settlement people are drawn: the Ministry's own Obliviator
 * ({@code npc_roles/ministry_obliviator.json}) out in the field, in the same teal robe.
 */
@NullMarked
public class ObliviatorRenderer extends LivingEntityRenderer<ObliviatorEntity, DressedNpcState,
        HumanoidModel<DressedNpcState>> {

    private static final Identifier SKIN = id("textures/entity/settlement_npc/ministry_obliviator_0.png");

    private List<ItemStack> robe = List.of();

    public ObliviatorRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
        this.addLayer(new DressedNpcLayer<>(this));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
    }

    @Override
    public DressedNpcState createRenderState() {
        return new DressedNpcState();
    }

    @Override
    public void extractRenderState(ObliviatorEntity entity, DressedNpcState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTick, this.itemModelResolver);
        if (robe.isEmpty()) {
            robe = List.of(new WizardNpcType.Piece(id("ministry_robe_chest"), Optional.of(id("ministry_teal")), 1, false,
                    Outfit.Fit.TROUSERS).stack());
        }
        state.wear(entity, robe);
    }

    @Override
    public Identifier getTextureLocation(DressedNpcState state) {
        return SKIN;
    }
}
