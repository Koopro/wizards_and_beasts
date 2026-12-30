package at.koopro.wizardsandbeasts.network.trunk;

import at.koopro.wizardsandbeasts.client.network.ClientPayloadHandlers;

import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworkPocket {
    private ModNetworkPocket() {
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(
                PocketStatusS2CPayload.TYPE,
                PocketStatusS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handlePocketStatus);
        registrar.playToClient(
                at.koopro.wizardsandbeasts.tent.TentView.TYPE,
                at.koopro.wizardsandbeasts.tent.TentView.STREAM_CODEC,
                ClientPayloadHandlers::handleTentView);
        registrar.playToClient(
                at.koopro.wizardsandbeasts.tent.TentCompany.TYPE,
                at.koopro.wizardsandbeasts.tent.TentCompany.STREAM_CODEC,
                ClientPayloadHandlers::handleTentCompany);
        registrar.playToServer(
                PocketConfigC2SPayload.TYPE,
                PocketConfigC2SPayload.STREAM_CODEC,
                PocketConfigC2SPayload::handleServer);
    }
}
