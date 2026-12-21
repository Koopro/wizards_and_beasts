package at.koopro.wizardsandbeasts.network.education;

import at.koopro.wizardsandbeasts.network.career.ChooseProfessionPacket;
import at.koopro.wizardsandbeasts.network.career.ProfessionSyncPayload;

import at.koopro.wizardsandbeasts.client.network.ClientPayloadHandlers;

import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworkOWLs {
    private ModNetworkOWLs() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(RequestOWLExamPacket.TYPE, RequestOWLExamPacket.STREAM_CODEC, RequestOWLExamPacket::handleServer);
        registrar.playToClient(OWLDataSyncPayload.TYPE, OWLDataSyncPayload.STREAM_CODEC, ClientPayloadHandlers::handleOWLDataSync);
        registrar.playToServer(ChooseProfessionPacket.TYPE, ChooseProfessionPacket.STREAM_CODEC, ChooseProfessionPacket::handleServer);
        registrar.playToClient(ProfessionSyncPayload.TYPE, ProfessionSyncPayload.STREAM_CODEC, ClientPayloadHandlers::handleProfessionSync);
    }
}
