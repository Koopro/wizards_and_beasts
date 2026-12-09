package at.koopro.wizardsandbeasts.client.form;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.form.state.ClientFormStates;
import at.koopro.wizardsandbeasts.form.def.FormDefinitions;
import at.koopro.wizardsandbeasts.form.flight.FormFlightRules;
import at.koopro.wizardsandbeasts.form.state.FormState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jspecify.annotations.NullMarked;

/**
 * Form flight on the player's own client (where player movement is decided): jump takes off and beats the wings,
 * forward flies along the look, letting go glides. The physics are {@link FormFlightRules}; the server lightens
 * gravity and allows the flight ({@code FormFlightServer}).
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class FormFlightClient {

    private static int lastFlapTick = -1000;
    private static double takeoffY;
    private static boolean wasOnGround = true;

    private FormFlightClient() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isPassenger() || player.isInWater() || player.isSpectator()) {
            return;
        }
        FormState state = ClientFormStates.get(player.getUUID());
        if (state.phase() != FormState.Phase.IN_FORM) {
            return;
        }
        var def = state.form().map(FormDefinitions::clientGet).orElse(null);
        if (def == null || def.flight().isEmpty()) {
            return;
        }
        var flight = def.flight().get();
        // Wings, not creative flight: the "may fly" the server grants is only there to keep the kick away.
        player.getAbilities().flying = false;
        if (player.onGround()) {
            takeoffY = player.getY();
        } else if (wasOnGround) {
            takeoffY = player.getY();
        }
        wasOnGround = player.onGround();
        var keys = player.input.keyPresses;
        var options = Minecraft.getInstance().options;
        // The key mappings as well as the input record: the record is only filled while the player is the camera.
        boolean jump = keys.jump() || options.keyJump.isDown();
        float forward = keys.forward() || options.keyUp.isDown() ? 1f : keys.backward() ? -1f : 0f;
        boolean ready = player.tickCount - lastFlapTick >= flight.flapCooldownTicks();
        var step = FormFlightRules.step(flight, player.getDeltaMovement(), player.onGround(), jump, ready,
                forward, (float) Math.toRadians(player.getYRot()), player.getY(), takeoffY);
        if (step.flapped()) {
            lastFlapTick = player.tickCount;
        }
        player.setDeltaMovement(step.velocity());
        player.resetFallDistance();
    }
}
