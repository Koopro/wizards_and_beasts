package at.koopro.wizardsandbeasts.network.ministry;

import at.koopro.wizardsandbeasts.client.network.ClientPayloadHandlers;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworkMinistry {

    private ModNetworkMinistry() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(
                MinistryRecordSyncS2CPayload.TYPE,
                MinistryRecordSyncS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleMinistryRecordSync);
        registrar.playToClient(
                LicenceOpenS2CPayload.TYPE,
                LicenceOpenS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleLicenceOpen);
        registrar.playToClient(
                CourtOpenS2CPayload.TYPE,
                CourtOpenS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleCourtOpen);
        registrar.playToClient(
                MinistryScreenS2CPayload.TYPE,
                MinistryScreenS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleMinistryScreen);
        registrar.playToClient(
                at.koopro.wizardsandbeasts.network.snatcher.CarriedOffS2CPayload.TYPE,
                at.koopro.wizardsandbeasts.network.snatcher.CarriedOffS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleCarriedOff);
        registrar.playToServer(
                TelephoneDialC2SPayload.TYPE,
                TelephoneDialC2SPayload.STREAM_CODEC,
                TelephoneDialC2SPayload::handleServer);
        registrar.playToServer(
                LiftCallC2SPayload.TYPE,
                LiftCallC2SPayload.STREAM_CODEC,
                LiftCallC2SPayload::handleServer);
    }
}
