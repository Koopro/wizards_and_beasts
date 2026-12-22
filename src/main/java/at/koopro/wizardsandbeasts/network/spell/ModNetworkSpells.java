package at.koopro.wizardsandbeasts.network.spell;


import at.koopro.wizardsandbeasts.client.spell.network.SpellClientPayloadHandlers;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworkSpells {

    private ModNetworkSpells() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(
                SpellCastC2SPayload.TYPE,
                SpellCastC2SPayload.STREAM_CODEC,
                SpellCastC2SPayload::handle);

        registrar.playToServer(
                SpellSelectC2SPayload.TYPE,
                SpellSelectC2SPayload.STREAM_CODEC,
                SpellSelectC2SPayload::handle);

        registrar.playToServer(
                SpellAssignC2SPayload.TYPE,
                SpellAssignC2SPayload.STREAM_CODEC,
                SpellAssignC2SPayload::handle);

        registrar.playToServer(
                SpellLeviosaAdjustC2SPayload.TYPE,
                SpellLeviosaAdjustC2SPayload.STREAM_CODEC,
                SpellLeviosaAdjustC2SPayload::handle);

        registrar.playToServer(
                SpellLeviosaThrowC2SPayload.TYPE,
                SpellLeviosaThrowC2SPayload.STREAM_CODEC,
                SpellLeviosaThrowC2SPayload::handle);

        // Before every other spell payload in this method purely for readability: it is the one that
        // has to arrive for any of the others to mean anything, since a spell id on the wire is a key
        // into the table this payload carries.
        registrar.playToClient(
                SpellDefinitionsSyncS2CPayload.TYPE,
                SpellDefinitionsSyncS2CPayload.STREAM_CODEC,
                at.koopro.wizardsandbeasts.client.spell.network.ClientSpellDefinitions::handle);
        // Administrator overrides on top of those definitions: cooldowns, damage, range, enabled.
        registrar.playToClient(
                SpellTuningSyncS2CPayload.TYPE,
                SpellTuningSyncS2CPayload.STREAM_CODEC,
                SpellTuningSyncS2CPayload::handleClient);

        registrar.playToClient(
                SpellDataSyncS2CPayload.TYPE,
                SpellDataSyncS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleSpellDataSync);

        registrar.playToClient(
                SpellDataDeltaS2CPayload.TYPE,
                SpellDataDeltaS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleSpellDataDelta);
        registrar.playToClient(
                SpellProficiencySyncS2CPayload.TYPE,
                SpellProficiencySyncS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleSpellProficiencySync);

        registrar.playToClient(
                SpellPracticeSyncS2CPayload.TYPE,
                SpellPracticeSyncS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleSpellPracticeSync);

        registrar.playToClient(
                SpellDeniedS2CPayload.TYPE,
                SpellDeniedS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleSpellDenied);

        registrar.playToClient(
                AvadaBlastS2CPayload.TYPE,
                AvadaBlastS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleAvadaBlast);

        registrar.playToClient(
                SpellImpactBurstS2CPayload.TYPE,
                SpellImpactBurstS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleSpellImpactBurst);
        registrar.playToClient(
                SpellVfxShapeS2CPayload.TYPE,
                SpellVfxShapeS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleSpellVfxShape);
        registrar.playToClient(
                SpellCueS2CPayload.TYPE,
                SpellCueS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleSpellCue);
        registrar.playToClient(
                SpellCastAnimationS2CPayload.TYPE,
                SpellCastAnimationS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleSpellCastAnimation);

        registrar.playToClient(
                BeamChannelS2CPayload.TYPE,
                BeamChannelS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleBeamChannel);
        registrar.playToClient(
                ProtegoChargeS2CPayload.TYPE,
                ProtegoChargeS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleProtegoCharge);
        registrar.playToClient(
                ProtegoAnimationS2CPayload.TYPE,
                ProtegoAnimationS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleProtegoAnimation);

        registrar.playToClient(
                PatronusFormSetS2CPayload.TYPE,
                PatronusFormSetS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handlePatronusFormSet);
        registrar.playToClient(
                ImperioControlS2CPayload.TYPE,
                ImperioControlS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleImperioControl);
        registrar.playToClient(
                ImperioResistS2CPayload.TYPE,
                ImperioResistS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleImperioResist);
        registrar.playToClient(
                ImperioVictimBoundS2CPayload.TYPE,
                ImperioVictimBoundS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleImperioVictimBound);
        registrar.playToClient(
                CrucioIntentFeedbackS2CPayload.TYPE,
                CrucioIntentFeedbackS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleCrucioIntentFeedback);

        registrar.playToServer(
                ImperioCommandC2SPayload.TYPE,
                ImperioCommandC2SPayload.STREAM_CODEC,
                ImperioCommandC2SPayload::handle);
        registrar.playToServer(
                ImperioResistC2SPayload.TYPE,
                ImperioResistC2SPayload.STREAM_CODEC,
                ImperioResistC2SPayload::handle);

        // Spell tracing: the challenge every newly learned spell passes through.
        registrar.playToClient(
                SpellTraceOpenS2CPayload.TYPE,
                SpellTraceOpenS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleSpellTraceOpen);
        registrar.playToClient(
                SpellTraceResultS2CPayload.TYPE,
                SpellTraceResultS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleSpellTraceResult);
        registrar.playToServer(
                SpellTraceSubmitC2SPayload.TYPE,
                SpellTraceSubmitC2SPayload.STREAM_CODEC,
                SpellTraceSubmitC2SPayload::handle);
        registrar.playToServer(
                SpellTraceAssistC2SPayload.TYPE,
                SpellTraceAssistC2SPayload.STREAM_CODEC,
                SpellTraceAssistC2SPayload::handle);
        registrar.playToServer(
                SpellTraceRequestC2SPayload.TYPE,
                SpellTraceRequestC2SPayload.STREAM_CODEC,
                SpellTraceRequestC2SPayload::handle);

        // Spell textbooks: a book read through, and the chapter picked to study.
        registrar.playToClient(
                SpellBookOpenS2CPayload.TYPE,
                SpellBookOpenS2CPayload.STREAM_CODEC,
                SpellClientPayloadHandlers::handleSpellBookOpen);
        registrar.playToServer(
                SpellBookChapterC2SPayload.TYPE,
                SpellBookChapterC2SPayload.STREAM_CODEC,
                SpellBookChapterC2SPayload::handle);
    }
}
