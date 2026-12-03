package at.koopro.wizardsandbeasts.client.form;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.form.state.ClientFormStates;
import net.minecraft.client.Minecraft;
import net.minecraft.util.TriState;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import org.jspecify.annotations.NullMarked;

/**
 * What a player in a {@code heritage_form} body shows of themselves: no human hand in first person, and no name
 * over the form when its definition hides it. Events, not mixins: NeoForge exposes both.
 *
 * <p>In first person the human hand gives way to the form's own arm ({@code FormArmsRenderer}) when the definition
 * asks for {@code arms}; a form with {@code none} (a beetle, a smoke mass) shows nothing.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class FormClientViewHandler {

    private FormClientViewHandler() {}

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        var self = Minecraft.getInstance().player;
        if (self == null) {
            return;
        }
        var view = ClientFormStates.drawn(self.getUUID());
        if (view.isEmpty()) {
            return;
        }
        event.setCanceled(true);
        // One arm, in the main-hand slot: a paw has nothing to hold in the other.
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) {
            return;
        }
        var rig = at.koopro.wizardsandbeasts.client.form.geo.FormArmsRenderer.armsFor(self);
        if (rig != null) {
            at.koopro.wizardsandbeasts.client.form.geo.FormArmsRenderer.render(rig,
                    view.get().definition().body().scale(), view.get().definition().rig().firstPersonPose(),
                    event.getPoseStack(), event.getSubmitNodeCollector(),
                    event.getPackedLight(), event.getSwingProgress(), event.getEquipProgress());
        }
    }

    @SubscribeEvent
    public static void onRenderNameTag(RenderNameTagEvent.CanRender event) {
        if (event.getEntity() instanceof Player player
                && ClientFormStates.drawn(player.getUUID())
                .map(view -> view.definition().hideNametag()).orElse(false)) {
            event.setCanRender(TriState.FALSE);
        }
    }
}
