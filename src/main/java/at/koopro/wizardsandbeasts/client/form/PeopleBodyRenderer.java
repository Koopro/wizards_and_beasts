package at.koopro.wizardsandbeasts.client.form;

import at.koopro.wizardsandbeasts.client.form.geo.PlayerFormGeoRenderer;
import at.koopro.wizardsandbeasts.client.heritage.state.ClientHeritageIdentityState;
import at.koopro.wizardsandbeasts.heritage.body.PeopleBody;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Draws a rigged people's everyday body (goblin, house-elf, centaur) with their own GeckoLib rig in place of the
 * player model (heritage remake P7). Which people a player is comes from the per-player heritage identity every
 * client already has; the size is the SCALE attribute, so only the rig-to-box scale is applied here.
 */
@NullMarked
public final class PeopleBodyRenderer {

    /** A body to draw instead, for the heritage gate's preview of a people the player is not (yet). */
    private static final java.util.Map<java.util.UUID, PeopleBody> PREVIEW = new java.util.concurrent.ConcurrentHashMap<>();

    private PeopleBodyRenderer() {}

    public static void preview(java.util.UUID player, @Nullable PeopleBody body) {
        if (body == null) {
            PREVIEW.remove(player);
        } else {
            PREVIEW.put(player, body);
        }
    }

    /** What the renderer needs of the player, gathered while the render state is extracted. */
    public record Rigged(PeopleBody body, java.util.UUID player, boolean sprinting, boolean airborne) {}

    public static final net.minecraft.util.context.ContextKey<Rigged> RIGGED = new net.minecraft.util.context.ContextKey<>(
            net.minecraft.resources.Identifier.fromNamespaceAndPath(at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID,
                    "people_body"));

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void registerModifier(net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier((Class) net.minecraft.client.renderer.entity.LivingEntityRenderer.class,
                (entity, renderState) -> {
                    if (!(entity instanceof AbstractClientPlayer player)
                            || !(renderState instanceof LivingEntityRenderState living)) {
                        return;
                    }
                    PeopleBody preview = PREVIEW.get(player.getUUID());
                    var identity = ClientHeritageIdentityState.get(player.getUUID());
                    if (preview == null && identity == null) {
                        return;
                    }
                    PeopleBody body = preview != null ? preview : PeopleBody.of(identity.heritage(), identity.variant());
                    if (body.rigged()) {
                        living.setRenderData(RIGGED, new Rigged(body, player.getUUID(), player.isSprinting(),
                                !player.onGround()));
                    }
                });
    }

    /** The rigged body to draw for this render state, or null to draw the ordinary player. */
    public static @Nullable Rigged rigged(LivingEntityRenderState state) {
        return state.getRenderData(RIGGED);
    }

    /** Returns whether the rig drew (and the vanilla player must not). */
    public static boolean render(Rigged rigged, LivingEntityRenderState state, PoseStack poseStack,
                                 SubmitNodeCollector collector, CameraRenderState camera) {
        float k = rigged.body().rigScale();
        poseStack.pushPose();
        poseStack.scale(k, k, k);
        boolean drawn = PlayerFormGeoRenderer.render(rigged.body().bodyId(), rigged.player(), state,
                rigged.sprinting(), rigged.airborne(), poseStack, collector, camera);
        poseStack.popPose();
        return drawn;
    }
}
