package at.koopro.wizardsandbeasts.effect;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.item.wand.WandItem;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class LumosEvents {
    private LumosEvents() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.hasEffect(ModEffects.LUMOS_FIELD)) {
            LumosFieldEffect.placeOrUpdateLight(player);
            // Once a second, everyone near is told the wand is lit; the client keeps a light at its tip. A wand put
            // away still lights the way, but there is no tip to draw the glow at: it hung in front of the player's eyes.
            if (player.tickCount % 20 == 0 && player.isHolding(stack -> stack.getItem() instanceof WandItem)) {
                at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.send(player.level(), "lumos",
                        at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.Stage.CHANNEL,
                        player.getEyePosition(), net.minecraft.world.phys.Vec3.ZERO, player.getId());
            }
        } else {
            LumosFieldEffect.removeLight(player);
        }
    }
}
