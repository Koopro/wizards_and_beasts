package at.koopro.wizardsandbeasts.client.form;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.form.geo.PlayerFormGeoRenderer;
import at.koopro.wizardsandbeasts.client.form.geo.PlayerFormRig;
import at.koopro.wizardsandbeasts.client.form.state.ClientFormStates;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * Draws a player's body from the {@code heritage_form} definition and their synced {@code FormState}.
 *
 * <p>The one render path for every form on {@code FormController}. The legacy path ({@code FormModelRenderer})
 * still draws the forms that are not on the controller yet (the Animagus beasts until P3/P5); it never runs for a
 * player this class claims, so the two can never draw the same player twice.
 */
@NullMarked
public final class FormBodyRenderer {

    /** Set on a player's render state whenever they are in a form or changing; absent otherwise. */
    public static final ContextKey<Body> BODY =
            new ContextKey<>(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "form_body"));

    private FormBodyRenderer() {}

    /**
     * What the render state carries: whose body it is, the form to draw (empty: the human, mid-shift), and the
     * live movement flags the clip choice needs.
     */
    public record Body(UUID player, Optional<ClientFormStates.View> view, boolean sprinting, boolean airborne,
                       boolean swimming, boolean sneaking) {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void registerModifier(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier((Class) LivingEntityRenderer.class, (entity, renderState) -> {
            if (!(entity instanceof Player player) || !(renderState instanceof LivingEntityRenderState living)) {
                return;
            }
            if (!ClientFormStates.get(player.getUUID()).transformed()) {
                return;
            }
            boolean airborne = !player.onGround() && !player.isInWater() && !player.isPassenger()
                    && !player.getAbilities().flying;
            living.setRenderData(BODY, new Body(player.getUUID(), ClientFormStates.drawn(player.getUUID()),
                    player.isSprinting(), airborne, player.isInWater() && !player.onGround(),
                    player.isCrouching()));
        });
    }

    /**
     * A vanilla body has no shift clip of its own, so its share of a shift is a scale: up out of the person's crouch
     * (0.55 to 1) entering, back down leaving. A GeckoLib body plays its own clip and stays at 1.
     */
    static float shiftScale(ClientFormStates.View view) {
        var state = view.state();
        if (view.definition().rig().vanilla().isEmpty() || !state.phase().shifting()) {
            return 1f;
        }
        var level = net.minecraft.client.Minecraft.getInstance().level;
        float p = state.progress(level == null ? state.phaseStart() : level.getGameTime());
        float share = 1f - at.koopro.wizardsandbeasts.form.def.FormShift.CROSSFADE;
        float t = state.phase() == at.koopro.wizardsandbeasts.form.state.FormState.Phase.SHIFTING_IN
                ? (p - at.koopro.wizardsandbeasts.form.def.FormShift.CROSSFADE) / share
                : 1f - p / share;
        return 0.55f + 0.45f * net.minecraft.util.Mth.clamp(t, 0f, 1f);
    }

    /** The definition's one-shot clip for a running shift (emerge in, recede out), qualified; null when settled. */
    static @Nullable String shiftClip(ClientFormStates.View view) {
        var phase = view.state().phase();
        if (!phase.shifting()) {
            return null;
        }
        var rig = view.definition().rig();
        return view.definition().shift()
                .flatMap(shift -> (phase == at.koopro.wizardsandbeasts.form.state.FormState.Phase.SHIFTING_IN
                        ? shift.in() : shift.out()).formClip())
                .map(rig::qualify)
                .orElse(null);
    }

    public static @Nullable Body bodyOf(LivingEntityRenderState state) {
        return state.getRenderData(BODY);
    }

    /**
     * Draws the form for {@code body}. Returns false when there is nothing to draw (the human shows), which the
     * caller answers by letting vanilla draw the player.
     */
    public static boolean render(Body body, LivingEntityRenderState state, PoseStack poseStack,
                                 SubmitNodeCollector collector, CameraRenderState camera) {
        if (body.view().isEmpty()) {
            return false;
        }
        ClientFormStates.View view = body.view().get();
        float scale = view.definition().body().scale() * shiftScale(view);
        var vanilla = view.definition().rig().vanilla();
        if (vanilla.isPresent()) {
            poseStack.pushPose();
            poseStack.scale(scale, scale, scale);
            try {
                return VanillaFormRenderer.render(body.player(), vanilla.get(),
                        view.definition().rig().variantOrDefault(view.state().variant()), state, poseStack, collector,
                        camera);
            } finally {
                poseStack.popPose();
            }
        }
        PlayerFormRig rig = PlayerFormRig.of(view.definition().rig(), view.state().variant());
        poseStack.pushPose();
        poseStack.scale(scale, scale, scale);
        try {
            return PlayerFormGeoRenderer.render(rig, body.player(), state, body.sprinting(), body.airborne(),
                    body.swimming(), body.sneaking(), shiftClip(view), poseStack, collector, camera);
        } finally {
            poseStack.popPose();
        }
    }
}
