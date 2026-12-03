package at.koopro.wizardsandbeasts.network.form;

import at.koopro.wizardsandbeasts.client.network.ClientPayloadHandlers;

import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworkForm {

    private ModNetworkForm() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(
                FormStateS2CPayload.TYPE,
                FormStateS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleFormState);

        registrar.playToClient(
                SyncFormDefinitionsPayload.TYPE,
                SyncFormDefinitionsPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleSyncFormDefinitions);
        // The legacy form sync, transition and size-override payloads went with the old form system (heritage
        // remake P7): FormStateS2CPayload carries every form, and a people's size is a synced attribute.
    }
}
