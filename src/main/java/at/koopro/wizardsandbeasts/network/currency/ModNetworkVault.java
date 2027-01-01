package at.koopro.wizardsandbeasts.network.currency;

import at.koopro.wizardsandbeasts.client.network.ClientPayloadHandlers;

import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworkVault {

    private ModNetworkVault() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(
                GringottsOpenS2CPayload.TYPE,
                GringottsOpenS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleGringottsOpen);
        registrar.playToClient(
                DragotQuoteS2CPayload.TYPE,
                DragotQuoteS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleDragotQuote);

        registrar.playToClient(
                BankStatementS2CPayload.TYPE,
                BankStatementS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleBankStatement);

        registrar.playToServer(
                VaultActionC2SPayload.TYPE,
                VaultActionC2SPayload.STREAM_CODEC,
                VaultActionC2SPayload::handle);

        registrar.playToClient(
                VaultSyncS2CPayload.TYPE,
                VaultSyncS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleVaultSync);
    }
}
