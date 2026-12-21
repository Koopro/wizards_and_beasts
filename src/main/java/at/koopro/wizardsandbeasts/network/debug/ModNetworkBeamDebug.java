package at.koopro.wizardsandbeasts.network.debug;

import org.jspecify.annotations.NullMarked;

import at.koopro.wizardsandbeasts.client.wand.BeamClientPayloadHandlers;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@NullMarked
public final class ModNetworkBeamDebug {

    private ModNetworkBeamDebug() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(
                BeamDebugOpenS2CPayload.TYPE,
                BeamDebugOpenS2CPayload.STREAM_CODEC,
                BeamDebugOpenS2CPayload::handleClient);
        registrar.playToClient(
                BeamPresetS2CPayload.TYPE,
                BeamPresetS2CPayload.STREAM_CODEC,
                BeamClientPayloadHandlers::handleBeamPreset);
    }
}
