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
 * <p>The form's own first-person arms (paws, claws) arrive with the P2 rigs; until then the hand is simply not drawn,
 * the same as the Animagus beasts.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class FormClientViewHandler {

    private FormClientViewHandler() {}

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        Player self = Minecraft.getInstance().player;
        if (self != null && ClientFormStates.drawn(self.getUUID()).isPresent()) {
            event.setCanceled(true);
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
