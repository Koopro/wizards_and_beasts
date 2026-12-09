package at.koopro.wizardsandbeasts.network.animagus;

import at.koopro.wizardsandbeasts.client.network.ClientPayloadHandlers;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jspecify.annotations.NullMarked;

@NullMarked
public final class ModNetworkAnimagus {

    private ModNetworkAnimagus() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(
                SyncAnimagusFormsPayload.TYPE,
                SyncAnimagusFormsPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleSyncAnimagusForms);
        registrar.playToClient(
                AnimagusHairPayloads.Request.TYPE,
                AnimagusHairPayloads.Request.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(
                        at.koopro.wizardsandbeasts.client.form.AnimagusHairSampler::answer));
        registrar.playToClient(
                AnimagusSummaryS2CPayload.TYPE,
                AnimagusSummaryS2CPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(
                        () -> at.koopro.wizardsandbeasts.client.form.ClientAnimagus.set(payload)));
        registrar.playToServer(
                AnimagusHairPayloads.Answer.TYPE,
                AnimagusHairPayloads.Answer.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer sp) {
                        at.koopro.wizardsandbeasts.animagus.ritual.AnimagusVision.hairAnswered(sp, payload.rgb());
                    }
                }));
    }
}
