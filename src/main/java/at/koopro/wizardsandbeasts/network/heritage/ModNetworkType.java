package at.koopro.wizardsandbeasts.network.heritage;

import at.koopro.wizardsandbeasts.client.network.ClientPayloadHandlers;

import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworkType {

    private ModNetworkType() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(
                HeritageDataSyncS2CPayload.TYPE,
                HeritageDataSyncS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleHeritageDataSync);

        registrar.playToClient(
                HeritageRulesSyncS2CPayload.TYPE,
                HeritageRulesSyncS2CPayload.STREAM_CODEC,
                HeritageRulesSyncS2CPayload::handleClient);

        registrar.playToServer(
                HeritageSelectC2SPayload.TYPE,
                HeritageSelectC2SPayload.STREAM_CODEC,
                HeritageSelectC2SPayload::handle);

        registrar.playToServer(
                ProfessionUnlockC2SPayload.TYPE,
                ProfessionUnlockC2SPayload.STREAM_CODEC,
                ProfessionUnlockC2SPayload::handle);

        registrar.playToServer(
                ProfessionSelectC2SPayload.TYPE,
                ProfessionSelectC2SPayload.STREAM_CODEC,
                ProfessionSelectC2SPayload::handle);

        registrar.playToClient(
                SyncHeritageAppearancePayload.TYPE,
                SyncHeritageAppearancePayload.STREAM_CODEC,
                ClientPayloadHandlers::handleSyncHeritageAppearance);

        registrar.playToClient(
                MetamorphHairS2CPayload.TYPE,
                MetamorphHairS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleMetamorphHair);
        registrar.playToClient(
                at.koopro.wizardsandbeasts.network.animagus.AnimagusMishapS2CPayload.TYPE,
                at.koopro.wizardsandbeasts.network.animagus.AnimagusMishapS2CPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> at.koopro.wizardsandbeasts.client.heritage
                        .AnimagusMishapLayer.remember(payload.player(), payload.form(), payload.colour())));
        registrar.playToClient(
                HeritageIdentitySyncS2CPayload.TYPE,
                HeritageIdentitySyncS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleHeritageIdentitySync);

        registrar.playToServer(
                HeritageProfileC2SPayload.TYPE,
                HeritageProfileC2SPayload.STREAM_CODEC,
                HeritageProfileC2SPayload::handle);

        registrar.playToClient(
                HeritageProfileS2CPayload.TYPE,
                HeritageProfileS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleHeritageProfile);

        registrar.playToClient(
                BloodDataSyncS2CPayload.TYPE,
                BloodDataSyncS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleBloodDataSync);
    }
}
