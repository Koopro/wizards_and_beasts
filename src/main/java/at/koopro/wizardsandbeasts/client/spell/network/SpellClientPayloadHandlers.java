package at.koopro.wizardsandbeasts.client.spell.network;

import at.koopro.wizardsandbeasts.client.spell.SpellVfxClient;
import at.koopro.wizardsandbeasts.client.spell.state.ClientSignatureSpellState;
import at.koopro.wizardsandbeasts.client.spell.state.ClientSpellDataState;
import at.koopro.wizardsandbeasts.client.spell.state.ClientSpellRejectFeedback;
import at.koopro.wizardsandbeasts.client.beam.BeamChannelClient;
import at.koopro.wizardsandbeasts.network.spell.AvadaBlastS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.BeamChannelS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.CrucioIntentFeedbackS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.ImperioControlS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.ImperioResistS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.ImperioVictimBoundS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.PatronusFormSetS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.ProtegoAnimationS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.ProtegoChargeS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.SpellDataDeltaS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.SpellDataSyncS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.SpellDeniedS2CPayload;
import at.koopro.wizardsandbeasts.client.camera.ScreenShakeHandler;
import at.koopro.wizardsandbeasts.client.pose.ClientCastAnimationState;
import at.koopro.wizardsandbeasts.network.spell.SpellCastAnimationS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.SpellImpactBurstS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.SpellProficiencySyncS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.SpellPracticeSyncS2CPayload;
import at.koopro.wizardsandbeasts.spell.core.SpellFamily;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client-side handlers for S2C spell payloads. Keeps payload records pure data
 * (dist-safe): common-code registrars reference these handlers via method
 * reference, the NeoForge-documented pattern for client-only payload handling.
 */
public final class SpellClientPayloadHandlers {
    private SpellClientPayloadHandlers() {}

    private static final int AVADA_ARGB = 0xFF00FF00;

    /** A wand beam channel started, is still running, or stopped for one caster. */
    public static void handleBeamChannel(BeamChannelS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (pkt.active()) {
                BeamChannelClient.start(pkt.casterId(), pkt.spellId(), pkt.range());
            } else {
                BeamChannelClient.stop(pkt.casterId());
            }
        });
    }

    public static void handleAvadaBlast(AvadaBlastS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return;
            }

            Vec3 from = new Vec3(pkt.startX(), pkt.startY(), pkt.startZ());
            Vec3 to = new Vec3(pkt.endX(), pkt.endY(), pkt.endZ());
            SpellVfxClient.spawnTintBeam(from, to, SpellFamily.DARK, AVADA_ARGB);
            SpellVfxClient.spawnTintBurst(to, SpellFamily.DARK, AVADA_ARGB, 20, 0.4f);
            at.koopro.wizardsandbeasts.client.vfx.SpellVfxDirector.cue("avada_kedavra",
                    at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.Stage.HIT_ENTITY, to,
                    from.subtract(to), 1f, AVADA_ARGB, -1);
        });
    }

    public static void handleCrucioIntentFeedback(CrucioIntentFeedbackS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (Minecraft.getInstance().player != null) {
                ClientSignatureSpellState.setLastIntentMultiplier(pkt.intentMultiplier());
                ClientSignatureSpellState.triggerImperioScreenShake();
            }
        });
    }

    public static void handleImperioControl(ImperioControlS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (Minecraft.getInstance().player != null) {
                ClientSignatureSpellState.setImperioControl(pkt.isControlled(), pkt.controllerUUID());
            }
        });
    }

    public static void handleImperioResist(ImperioResistS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            String msg = pkt.success()
                    ? "§6You throw off the Imperius Curse!"
                    : "§eYou struggle against the Imperius Curse... (" + String.format("%.0f%%", pkt.resistanceProgress() * 100f) + ")";
            mc.player.displayClientMessage(Component.literal(msg), true);
        });
    }

    public static void handleImperioVictimBound(ImperioVictimBoundS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (Minecraft.getInstance().player != null) {
                ClientSignatureSpellState.setImperioBoundVictim(pkt.victimUuid());
            }
        });
    }

    public static void handlePatronusFormSet(PatronusFormSetS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (Minecraft.getInstance().player != null) {
                ClientSignatureSpellState.setPatronusForm(pkt.form());
            }
        });
    }

    public static void handleProtegoCharge(ProtegoChargeS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ProtegoClientPacketHandlers.handleCharge(pkt));
    }

    public static void handleProtegoAnimation(ProtegoAnimationS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ProtegoClientPacketHandlers.handleAnimation(pkt));
    }

    public static void handleSpellDataDelta(SpellDataDeltaS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientSpellDataState.applyDelta(pkt));
    }

    public static void handleSpellDataSync(SpellDataSyncS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientSpellDataState.applyFullSync(pkt));
    }

    /** Opens the tracing screen. The screen class is named only inside the lambda, so it loads client-side. */
    public static void handleSpellTraceOpen(at.koopro.wizardsandbeasts.network.spell.SpellTraceOpenS2CPayload pkt,
                                            IPayloadContext ctx) {
        ctx.enqueueWork(() -> at.koopro.wizardsandbeasts.client.spell.trace.SpellTraceClient.open(pkt));
    }

    /** Opens (or refreshes) the textbook screen. */
    public static void handleSpellBookOpen(at.koopro.wizardsandbeasts.network.spell.SpellBookOpenS2CPayload pkt,
                                           IPayloadContext ctx) {
        ctx.enqueueWork(() -> at.koopro.wizardsandbeasts.client.spell.book.SpellBookScreen.show(pkt));
    }

    /** Hands the server's verdict to an open tracing screen. */
    public static void handleSpellTraceResult(at.koopro.wizardsandbeasts.network.spell.SpellTraceResultS2CPayload pkt,
                                              IPayloadContext ctx) {
        ctx.enqueueWork(() -> at.koopro.wizardsandbeasts.client.spell.trace.SpellTraceClient.result(pkt));
    }

    public static void handleSpellDenied(SpellDeniedS2CPayload pkt, IPayloadContext ctx) {
        // Routed through ClientSpellRejectFeedback (not an inline SoundManager.play) so this class —
        // loaded server-side when the registrar resolves the method ref — never forces
        // verification-time loading of the client-only SoundInstance type. That class plays the
        // denied sound and decides whether the reason is drawn on the spell HUD or the action bar.
        ctx.enqueueWork(() -> ClientSpellRejectFeedback.onDenied(pkt.reason()));
    }

    /**
     * Records a cast animation for the pose layer to draw.
     *
     * <p>Stored rather than played: the consumer is {@code KeyframePosePass}, which does not exist
     * yet. Storing it now is what keeps the client from inventing its own timing later.
     */
    public static void handleSpellCastAnimation(SpellCastAnimationS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            ClientCastAnimationState.handle(pkt, ClientCastAnimationState.clientTick());
            // The server sends the strike only once it took the cast: mark that moment at the wand.
            if (pkt.holdPhase() == SpellCastAnimationS2CPayload.NO_HOLD && pkt.ticks() > 0 && !pkt.spellId().isEmpty()) {
                at.koopro.wizardsandbeasts.client.spell.SpellVfxClient.releaseFlash(pkt.entityId(), pkt.spellId());
            }
        });
    }

    public static void handleSpellCue(
            at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> SpellVfxClient.cue(pkt));
    }

    public static void handleSpellVfxShape(
            at.koopro.wizardsandbeasts.network.spell.SpellVfxShapeS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> SpellVfxClient.spawnShape(pkt));
    }

    public static void handleSpellImpactBurst(SpellImpactBurstS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Vec3 pos = new Vec3(pkt.x(), pkt.y(), pkt.z());
            SpellFamily family = SpellFamily.byOrdinal(pkt.familyOrdinal());
            int count = Math.max(1, pkt.count());
            SpellVfxClient.spawnTintBurst(pos, family, pkt.argb(), count, pkt.spread());
            // This payload already reaches everyone tracking the impact and already carries where
            // it landed and how big it was, so the camera kick rides along on it — no extra packet,
            // and every existing impact call site gets one without being touched.
            if (pkt.shake()) {
                ScreenShakeHandler.impact(pos, count);
            }
        });
    }

    public static void handleSpellProficiencySync(SpellProficiencySyncS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientSpellDataState.applyProficiencyDelta(pkt));
    }

    public static void handleSpellPracticeSync(SpellPracticeSyncS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientSpellDataState.applyPractice(pkt));
    }

}
