package at.koopro.wizardsandbeasts.client.heritage;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.jspecify.annotations.NullMarked;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A Metamorphmagus's changed hair: a close cap of hair over the head, a few short spikes the way Tonks wears it, in
 * the chosen colour. The player's own skin is untouched underneath; with no colour chosen nothing is drawn.
 *
 * <p>Emotion shows through (CANON_PEOPLES.md section 6, Tonks after Lupin's rejection): below a quarter of their health
 * the colour drains to mousy brown whatever they chose. Read off health every client already has, so nothing extra is
 * sent.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class MetamorphHairLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/entity/metamorph_hair.png");
    private static final int MOUSY_BROWN = 0xFF7A6450;
    private static final Map<UUID, Integer> HAIR = new ConcurrentHashMap<>();
    private static final ModelPart MESH = buildMesh();

    public MetamorphHairLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
        super(renderer);
    }

    /** From {@code MetamorphHairS2CPayload}: a colour, or -1 for their own hair. */
    public static void remember(UUID player, int colour) {
        if (colour == -1) {
            HAIR.remove(player);
        } else {
            HAIR.put(player, colour);
        }
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight,
                       AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || HAIR.isEmpty()) {
            return;
        }
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getEntity(state.id) instanceof LivingEntity living)) {
            return;
        }
        Integer chosen = HAIR.get(living.getUUID());
        if (chosen == null) {
            return;
        }
        int colour = living.getHealth() < living.getMaxHealth() * 0.25f ? MOUSY_BROWN : chosen;
        poseStack.pushPose();
        getParentModel().head.translateAndRotate(poseStack);
        collector.submitModelPart(MESH, poseStack, RenderTypes.entityCutoutNoCull(TEXTURE), packedLight,
                OverlayTexture.NO_OVERLAY, null, colour, null);
        poseStack.popPose();
    }

    /** Head-local units: the head box is x -4..4, y -8..0, z -4..4, facing -z. */
    private static ModelPart buildMesh() {
        MeshDefinition mesh = new MeshDefinition();
        CubeListBuilder hair = CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -8, -4, 8, 2, 8, new CubeDeformation(0.7f))   // the cap
                .texOffs(0, 10).addBox(-4, -7, 3, 8, 5, 1, new CubeDeformation(0.7f))   // down the back
                .texOffs(0, 16).addBox(3, -7, -3, 1, 3, 6, new CubeDeformation(0.6f))   // left side
                .texOffs(14, 16).addBox(-4, -7, -3, 1, 3, 6, new CubeDeformation(0.6f)) // right side
                .texOffs(18, 10).addBox(-3, -10, -2, 2, 2, 2, new CubeDeformation(0.1f)) // spikes
                .texOffs(26, 10).addBox(1, -10, -1, 2, 2, 2, new CubeDeformation(0.1f))
                .texOffs(34, 10).addBox(-1, -10, 1, 2, 2, 2, new CubeDeformation(0.1f));
        mesh.getRoot().addOrReplaceChild("hair", hair, PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32).bakeRoot();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        HAIR.clear();
    }
}
