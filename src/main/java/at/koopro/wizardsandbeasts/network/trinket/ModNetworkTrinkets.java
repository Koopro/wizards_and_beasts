package at.koopro.wizardsandbeasts.network.trinket;

import at.koopro.wizardsandbeasts.client.network.ClientPayloadHandlers;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Network payloads for dark-arts trinkets (Pensieve, Two-Way Mirror, Riddle's Diary). */
public final class ModNetworkTrinkets {

    private ModNetworkTrinkets() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(
                PensieveOpenS2CPayload.TYPE,
                PensieveOpenS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handlePensieveOpen);
        registrar.playToServer(
                PensieveActionC2SPayload.TYPE,
                PensieveActionC2SPayload.STREAM_CODEC,
                PensieveActionC2SPayload::handle);

        // Mirror of Erised
        registrar.playToClient(
                at.koopro.wizardsandbeasts.artefact.erised.ErisedVisionS2CPayload.TYPE,
                at.koopro.wizardsandbeasts.artefact.erised.ErisedVisionS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleErisedVision);

        // Two-Way Mirror
        registrar.playToClient(
                MirrorOpenS2CPayload.TYPE,
                MirrorOpenS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleMirrorOpen);
        registrar.playToClient(
                MirrorPresenceS2CPayload.TYPE,
                MirrorPresenceS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleMirrorPresence);
        registrar.playToClient(
                MirrorCloseS2CPayload.TYPE,
                MirrorCloseS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleMirrorClose);
        registrar.playToServer(
                MirrorConnectC2SPayload.TYPE,
                MirrorConnectC2SPayload.STREAM_CODEC,
                MirrorConnectC2SPayload::handle);
        registrar.playToServer(
                MirrorCloseC2SPayload.TYPE,
                MirrorCloseC2SPayload.STREAM_CODEC,
                MirrorCloseC2SPayload::handle);

        registrar.playToClient(
                MirrorPromptS2CPayload.TYPE,
                MirrorPromptS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleMirrorPrompt);
        registrar.playToClient(
                MirrorSpeechS2CPayload.TYPE,
                MirrorSpeechS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleMirrorSpeech);
        registrar.playToServer(
                MirrorSpeakC2SPayload.TYPE,
                MirrorSpeakC2SPayload.STREAM_CODEC,
                MirrorSpeakC2SPayload::handle);

        // Riddle's Diary
        registrar.playToClient(
                DiaryReplyS2CPayload.TYPE,
                DiaryReplyS2CPayload.STREAM_CODEC,
                ClientPayloadHandlers::handleDiaryReply);
        registrar.playToServer(
                DiaryWriteC2SPayload.TYPE,
                DiaryWriteC2SPayload.STREAM_CODEC,
                DiaryWriteC2SPayload::handle);

        // The Sorting
        registrar.playToClient(
                at.koopro.wizardsandbeasts.house.SortingOfferS2CPayload.TYPE,
                at.koopro.wizardsandbeasts.house.SortingOfferS2CPayload.STREAM_CODEC,
                at.koopro.wizardsandbeasts.house.SortingOfferS2CPayload::handleClient);
        registrar.playToServer(
                at.koopro.wizardsandbeasts.house.SortingChoiceC2SPayload.TYPE,
                at.koopro.wizardsandbeasts.house.SortingChoiceC2SPayload.STREAM_CODEC,
                at.koopro.wizardsandbeasts.house.SortingChoiceC2SPayload::handle);

        // Howler
        registrar.playToServer(
                HowlerSealC2SPayload.TYPE,
                HowlerSealC2SPayload.STREAM_CODEC,
                HowlerSealC2SPayload::handle);
    }
}
