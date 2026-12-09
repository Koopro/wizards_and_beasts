package at.koopro.wizardsandbeasts.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin on LivingEntityRenderer to intercept submit() at HEAD for forms on FormController and rigged peoples.
 * This fires BEFORE vanilla applies state.scale and AvatarRenderer's 0.9375f,
 * giving us full control over the rendering of custom form models.
 */
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {

    @Inject(method = "submit", at = @At("HEAD"), cancellable = true)
    private void WizardsAndBeastsMod$renderCustomForm(
            LivingEntityRenderState state, PoseStack poseStack,
            SubmitNodeCollector collector, CameraRenderState camera,
            CallbackInfo ci) {

        // Forms on FormController (heritage_form definitions) first. A player claimed here never reaches the
        // people body below, even mid-shift while the human body still shows.
        at.koopro.wizardsandbeasts.client.form.FormBodyRenderer.Body body =
                at.koopro.wizardsandbeasts.client.form.FormBodyRenderer.bodyOf(state);
        if (body != null) {
            if (at.koopro.wizardsandbeasts.client.form.FormBodyRenderer.render(body, state, poseStack, collector,
                    camera)) {
                ci.cancel();
            }
            return;
        }
        // A rigged people's everyday body (goblin, house-elf, centaur): their own rig in place of the player model
        // (heritage remake P7; the old FormModelRenderer dispatch is gone).
        at.koopro.wizardsandbeasts.client.form.PeopleBodyRenderer.Rigged people =
                at.koopro.wizardsandbeasts.client.form.PeopleBodyRenderer.rigged(state);
        if (people != null && at.koopro.wizardsandbeasts.client.form.PeopleBodyRenderer.render(people, state,
                poseStack, collector, camera)) {
            ci.cancel();
        }
    }
}
