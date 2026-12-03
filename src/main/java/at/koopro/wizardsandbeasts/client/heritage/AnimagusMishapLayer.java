package at.koopro.wizardsandbeasts.client.heritage;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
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
 * A botched Animagus (heritage remake P5e; CANON_ANIMAGUS.md §1.3, "permanent half-human, half-animal"): the animal's
 * ears on the head and its tail on the back, in the coat's colour, on the person's own body. Mojang-style boxes, one
 * white sheet tinted per player.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class AnimagusMishapLayer extends RenderLayer<AvatarRenderState, PlayerModel> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/entity/animagus_mishap.png");

    private record Shown(String form, int colour) {}

    private static final Map<UUID, Shown> SHOWN = new ConcurrentHashMap<>();
    private static final Map<String, ModelPart[]> PARTS = new ConcurrentHashMap<>();

    public AnimagusMishapLayer(RenderLayerParent<AvatarRenderState, PlayerModel> renderer) {
        super(renderer);
    }

    /** From {@code AnimagusMishapS2CPayload}: an empty form clears it. */
    public static void remember(UUID player, String form, int colour) {
        if (form.isEmpty()) {
            SHOWN.remove(player);
        } else {
            SHOWN.put(player, new Shown(form, colour));
        }
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight,
                       AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || SHOWN.isEmpty()) {
            return;
        }
        var level = Minecraft.getInstance().level;
        if (level == null || !(level.getEntity(state.id) instanceof LivingEntity living)) {
            return;
        }
        Shown shown = SHOWN.get(living.getUUID());
        if (shown == null) {
            return;
        }
        ModelPart[] parts = PARTS.computeIfAbsent(animal(shown.form()), AnimagusMishapLayer::build);
        int colour = 0xFF000000 | shown.colour();
        poseStack.pushPose();
        getParentModel().head.translateAndRotate(poseStack);
        collector.submitModelPart(parts[0], poseStack, RenderTypes.entityCutoutNoCull(TEXTURE), packedLight,
                OverlayTexture.NO_OVERLAY, null, colour, null);
        poseStack.popPose();
        poseStack.pushPose();
        getParentModel().body.translateAndRotate(poseStack);
        collector.submitModelPart(parts[1], poseStack, RenderTypes.entityCutoutNoCull(TEXTURE), packedLight,
                OverlayTexture.NO_OVERLAY, null, colour, null);
        poseStack.popPose();
    }

    static String animal(String form) {
        return form.startsWith("animagus_") ? form.substring("animagus_".length()) : form;
    }

    /**
     * Ears (head-local: head box x -4..4, y -8..0, z -4..4, facing -z) and tail (body-local: body box x -4..4,
     * y 0..12, z -2..2) for one animal.
     */
    private static ModelPart[] build(String animal) {
        MeshDefinition head = new MeshDefinition();
        CubeListBuilder ears = CubeListBuilder.create().texOffs(0, 0);
        switch (animal) {
            case "cat", "fox", "wolf" -> ears
                    .addBox(-4, -10, -1, 2, 2, 1).addBox(-3.5f, -11, -1, 1, 1, 1)
                    .addBox(2, -10, -1, 2, 2, 1).addBox(2.5f, -11, -1, 1, 1, 1);
            case "bat" -> ears.addBox(-5, -11, -1, 3, 3, 1).addBox(2, -11, -1, 3, 3, 1);
            case "hare" -> ears.addBox(-3, -14, 0, 2, 6, 1).addBox(1, -14, 0, 2, 6, 1);
            case "rat" -> ears.addBox(-5, -9, 0, 2, 2, 1).addBox(3, -9, 0, 2, 2, 1);
            case "dog" -> ears.addBox(-5, -7, -1, 1, 4, 3).addBox(4, -7, -1, 1, 4, 3);
            case "horse" -> ears.addBox(-3, -11, 0, 1, 3, 1).addBox(2, -11, 0, 1, 3, 1);
            case "stag" -> ears
                    .addBox(-3, -12, 0, 1, 4, 1).addBox(-5, -12, 0, 2, 1, 1).addBox(-3, -14, 0, 1, 2, 1)
                    .addBox(2, -12, 0, 1, 4, 1).addBox(3, -12, 0, 2, 1, 1).addBox(2, -14, 0, 1, 2, 1);
            case "goat" -> ears
                    .addBox(-3, -10, 0, 1, 2, 2).addBox(-3, -10, 2, 1, 1, 2)
                    .addBox(2, -10, 0, 1, 2, 2).addBox(2, -10, 2, 1, 1, 2);
            case "beetle" -> ears.addBox(-2, -12, -3, 1, 4, 1).addBox(1, -12, -3, 1, 4, 1);
            case "hawk" -> ears.addBox(-1, -10, -1, 2, 2, 4).addBox(-0.5f, -11, 1, 1, 1, 3);
            default -> { }
        }
        head.getRoot().addOrReplaceChild("ears", ears, PartPose.ZERO);

        MeshDefinition body = new MeshDefinition();
        CubeListBuilder tail = CubeListBuilder.create().texOffs(0, 8);
        float droop = 0.6f;
        switch (animal) {
            case "cat", "rat" -> tail.addBox(-0.5f, 0, 0, 1, 1, 9);
            case "fox", "wolf", "dog" -> {
                tail.addBox(-1.5f, -1.5f, 0, 3, 3, 7);
                droop = 0.9f;
            }
            case "stag", "goat" -> tail.addBox(-1, 0, 0, 2, 2, 2);
            case "hare" -> tail.addBox(-1.5f, -1.5f, 0, 3, 3, 2);
            case "horse" -> {
                tail.addBox(-1, 0, 0, 2, 1, 10);
                droop = 1.2f;
            }
            case "hawk" -> {
                tail.addBox(-2, 0, 0, 4, 1, 5);
                droop = 1.0f;
            }
            default -> { }
        }
        body.getRoot().addOrReplaceChild("tail", tail, PartPose.offsetAndRotation(0, 10, 2, -droop, 0, 0));
        return new ModelPart[]{
                LayerDefinition.create(head, 64, 32).bakeRoot(),
                LayerDefinition.create(body, 64, 32).bakeRoot()};
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        SHOWN.clear();
    }
}
