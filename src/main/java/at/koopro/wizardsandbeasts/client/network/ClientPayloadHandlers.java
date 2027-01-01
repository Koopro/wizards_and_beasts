package at.koopro.wizardsandbeasts.client.network;

import at.koopro.wizardsandbeasts.azkaban.attachment.AzkabanTrespasserData;
import at.koopro.wizardsandbeasts.client.ability.state.ClientAbilityCache;
import at.koopro.wizardsandbeasts.client.apparition.state.ClientApparitionWardState;
import at.koopro.wizardsandbeasts.client.azkaban.ClientCellDoor;
import at.koopro.wizardsandbeasts.client.bestiary.ClientBestiaryCache;
import at.koopro.wizardsandbeasts.client.currency.state.ClientVaultDataState;
import at.koopro.wizardsandbeasts.client.heritage.state.ClientBloodState;
import at.koopro.wizardsandbeasts.client.heritage.state.ClientHeritageDataState;
import at.koopro.wizardsandbeasts.client.legilimency.state.ClientLegilimencyVisionState;
import at.koopro.wizardsandbeasts.client.map.MapClientHandler;
import at.koopro.wizardsandbeasts.client.ministry.state.ClientMinistryRecordState;
import at.koopro.wizardsandbeasts.client.standing.state.ClientStandingState;
import at.koopro.wizardsandbeasts.client.education.ClientOWLCache;
import at.koopro.wizardsandbeasts.movement.ClientPetrifyState;
import at.koopro.wizardsandbeasts.pose.ClientPoseState;
import at.koopro.wizardsandbeasts.network.petrify.PetrifiedStateSyncS2CPayload;
import at.koopro.wizardsandbeasts.client.skill.state.ClientSkillBonusCache;
import at.koopro.wizardsandbeasts.client.skill.state.ClientSkillDataState;
import at.koopro.wizardsandbeasts.client.skill.state.ClientVocationCache;
import at.koopro.wizardsandbeasts.client.stats.ClientStatsState;
import at.koopro.wizardsandbeasts.entity.niffler.CarriedNifflerAttachment;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.heritage.TransformationState;
import at.koopro.wizardsandbeasts.item.bloodpact.BloodPactVialItem;
import at.koopro.wizardsandbeasts.network.ClientScreenHooksInvoker;
import at.koopro.wizardsandbeasts.network.ability.AbilityDataSyncPayload;
import at.koopro.wizardsandbeasts.network.apparition.ApparitionWardsSyncS2CPayload;
import at.koopro.wizardsandbeasts.network.azkaban.AzkabanCellSyncPayload;
import at.koopro.wizardsandbeasts.network.azkaban.AzkabanTrespasserSyncPayload;
import at.koopro.wizardsandbeasts.network.ministry.MinistryRecordSyncS2CPayload;
import at.koopro.wizardsandbeasts.network.standing.StandingSyncS2CPayload;
import at.koopro.wizardsandbeasts.bestiary.BestiaryEntryRegistry;
import at.koopro.wizardsandbeasts.network.bestiary.BestiaryDataSyncPayload;
import at.koopro.wizardsandbeasts.network.bestiary.SyncBestiaryEntriesPayload;
import at.koopro.wizardsandbeasts.network.bestiary.niffler.NifflerCarrySyncS2CPayload;
import at.koopro.wizardsandbeasts.network.handbook.SyncHandbookPayload;
import at.koopro.wizardsandbeasts.handbook.HandbookBook;
import at.koopro.wizardsandbeasts.network.handbook.HandbookProgressPayload;
import at.koopro.wizardsandbeasts.network.bloodpact.SBreakPactPayload;
import at.koopro.wizardsandbeasts.network.bloodpact.SUpdateVialPayload;
import at.koopro.wizardsandbeasts.network.currency.GringottsOpenS2CPayload;
import at.koopro.wizardsandbeasts.network.currency.VaultSyncS2CPayload;
import at.koopro.wizardsandbeasts.network.floo.FlooArrivalEffectsS2CPayload;
import at.koopro.wizardsandbeasts.network.floo.OpenFlooGuiS2CPayload;
import at.koopro.wizardsandbeasts.network.heritage.BloodDataSyncS2CPayload;
import at.koopro.wizardsandbeasts.network.heritage.HeritageDataSyncS2CPayload;
import at.koopro.wizardsandbeasts.network.legilimency.LegilimencyVisionS2CPayload;
import at.koopro.wizardsandbeasts.network.map.MapOpenS2CPayload;
import at.koopro.wizardsandbeasts.network.map.MapSyncS2CPayload;
import at.koopro.wizardsandbeasts.network.education.OWLDataSyncPayload;
import at.koopro.wizardsandbeasts.network.career.ProfessionSyncPayload;
import at.koopro.wizardsandbeasts.network.skill.SkillBonusSyncS2CPayload;
import at.koopro.wizardsandbeasts.network.skill.SkillDataSyncS2CPayload;
import at.koopro.wizardsandbeasts.network.skill.VocationDataSyncS2CPayload;
import at.koopro.wizardsandbeasts.network.stats.PlayerStatsSyncPayload;
import at.koopro.wizardsandbeasts.network.trunk.PocketStatusS2CPayload;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import at.koopro.wizardsandbeasts.network.pose.PoseOverrideSyncS2CPayload;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.client.gui.toast.WizardsToasts;

/**
 * Client-side S2C payload handlers.
 *
 * <p>Method bodies here may reference client-only classes ({@code net.minecraft.client.*},
 * {@code at.koopro.wizardsandbeasts.client.*}). Common-side network registrars reference these
 * handlers via method references only — the NeoForge-documented dist-safe pattern: client class
 * references live exclusively inside method bodies of a class that is never loaded on the
 * dedicated server.</p>
 */
@NullMarked
public final class ClientPayloadHandlers {

    private ClientPayloadHandlers() {
    }

    // --- ability ---

    public static void handleAbilityDataSync(AbilityDataSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientAbilityCache.set(payload.data()));
    }

    // --- apparition ---

    public static void handleApparitionWardsSync(ApparitionWardsSyncS2CPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            List<ClientApparitionWardState.WardBox> mapped = payload.wards().stream()
                    .map(w -> new ClientApparitionWardState.WardBox(w.dimensionId(), w.bounds(), w.message()))
                    .toList();
            ClientApparitionWardState.setAll(mapped);
        });
    }

    // --- azkaban ---

    public static void handleAzkabanTrespasserSync(AzkabanTrespasserSyncPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            var player = Minecraft.getInstance().player;
            if (player == null) return;
            player.setData(ModAttachments.AZKABAN_TRESPASSER_TAG.get(),
                    new AzkabanTrespasserData(pkt.tagged()));
        });
    }

    public static void handleAzkabanCellSync(AzkabanCellSyncPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientCellDoor.lockedBehind(pkt.door().orElse(null)));
    }

    // --- ministry ---

    public static void handleMinistryRecordSync(MinistryRecordSyncS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientMinistryRecordState.set(pkt.record(), pkt.traceActive(), pkt.finesActive(),
                pkt.underage(), pkt.wandHeld(), pkt.caseStage()));
    }

    // --- standing ---

    public static void handleStandingSync(StandingSyncS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientStandingState.set(pkt.values(), pkt.bands(), pkt.bound()));
    }

    // --- bestiary ---

    public static void handleBestiaryDataSync(BestiaryDataSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientBestiaryCache.set(payload.data()));
    }

    public static void handleSyncBestiaryEntries(SyncBestiaryEntriesPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            BestiaryEntryRegistry.setClientEntries(payload.entries());
            at.koopro.wizardsandbeasts.bestiary.journal.JournalBook.setClient(payload.layout(), payload.facts());
        });
    }

    public static void handleHeritageIdentitySync(
            at.koopro.wizardsandbeasts.network.heritage.HeritageIdentitySyncS2CPayload payload,
            IPayloadContext context) {
        context.enqueueWork(() ->
                at.koopro.wizardsandbeasts.client.heritage.state.ClientHeritageIdentityState.update(
                        payload.playerUUID(), payload.heritageId(), payload.variantId(),
                        payload.transformationState()));
    }

    public static void handleSyncHeritageAppearance(
            at.koopro.wizardsandbeasts.network.heritage.SyncHeritageAppearancePayload payload,
            IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.heritage.appearance.HeritageAppearanceRegistry
                .setClientEntries(payload.entries()));
    }

    public static void handleSyncAnimagusForms(
            at.koopro.wizardsandbeasts.network.animagus.SyncAnimagusFormsPayload payload, IPayloadContext context) {
        context.enqueueWork(() ->
                at.koopro.wizardsandbeasts.animagus.AnimagusFormRegistry.setClientForms(payload.forms()));
    }

    public static void handleFormState(
            at.koopro.wizardsandbeasts.network.form.FormStateS2CPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            at.koopro.wizardsandbeasts.client.form.state.ClientFormStates.put(payload.player(), payload.state());
            var level = net.minecraft.client.Minecraft.getInstance().level;
            var player = level == null ? null : level.getPlayerByUUID(payload.player());
            if (player != null) {
                player.refreshDimensions();
            }
        });
    }

    public static void handleMetamorphHair(
            at.koopro.wizardsandbeasts.network.heritage.MetamorphHairS2CPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.client.heritage.MetamorphHairLayer
                .remember(payload.player(), payload.colour()));
    }

    public static void handleSyncFormDefinitions(
            at.koopro.wizardsandbeasts.network.form.SyncFormDefinitionsPayload payload, IPayloadContext context) {
        context.enqueueWork(() ->
                at.koopro.wizardsandbeasts.form.def.FormDefinitions.replaceClient(payload.forms()));
    }

    public static void handleSyncSkillDefinitions(
            at.koopro.wizardsandbeasts.network.skill.SyncSkillDefinitionsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.skill.SkillTrees.setClientDefinitions(payload.skills()));
    }

    public static void handleSyncHandbook(SyncHandbookPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            HandbookBook.setClient(payload.book());
            at.koopro.wizardsandbeasts.client.handbook.HandbookClient.acceptRecipes(payload.recipes());
        });
    }

    public static void handleHandbookProgress(HandbookProgressPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.client.handbook.HandbookClient.accept(
                payload.data(), payload.announce()));
    }

    public static void handleNifflerCarrySync(NifflerCarrySyncS2CPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player != null) {
                mc.player.setData(ModAttachments.CARRIED_NIFFLER.get(),
                        new CarriedNifflerAttachment(payload.nifflerUUID()));
            }
        });
    }

    // --- blood pact ---

    public static void handleSBreakPact(SBreakPactPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;
            WizardsToasts.show(NoticeKind.WARN,
                    Component.translatable("bloodpact.wizards_and_beasts.broken.title"),
                    Component.translatable("bloodpact.wizards_and_beasts.broken.body"));
            mc.level.playLocalSound(
                    mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                    ModSounds.BLOOD_PACT_SHATTER.get(), SoundSource.PLAYERS, 1.2f, 0.8f, false);
        });
    }

    public static void handleSUpdateVial(SUpdateVialPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            ItemStack mainHand = mc.player.getMainHandItem();
            if (mainHand.getItem() instanceof BloodPactVialItem) {
                mainHand.set(ModDataComponents.PACT_UUID.get(), Optional.of(pkt.pactUUID()));
                mainHand.set(ModDataComponents.PACT_PARTNER_UUID.get(), Optional.of(pkt.partnerUUID()));
            }
        });
    }

    // --- currency ---

    public static void handleGringottsOpen(GringottsOpenS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            ClientVaultDataState.load(pkt.knuts(), pkt.sickles(), pkt.galleons());
            openGringottsScreenSafe();
        });
    }

    public static void handleDragotQuote(at.koopro.wizardsandbeasts.network.currency.DragotQuoteS2CPayload pkt,
                                         IPayloadContext ctx) {
        ctx.enqueueWork(() -> at.koopro.wizardsandbeasts.client.currency.state.ClientDragotQuoteState
                .load(pkt.rate(), pkt.drift(), pkt.purse()));
    }

    public static void handleBankStatement(at.koopro.wizardsandbeasts.network.currency.BankStatementS2CPayload pkt,
                                           IPayloadContext ctx) {
        ctx.enqueueWork(() -> at.koopro.wizardsandbeasts.client.currency.state.ClientBankStatementState.load(pkt.lines()));
    }

    private static void openGringottsScreenSafe() {
        ClientScreenHooksInvoker.invoke("openGringottsScreen");
    }

    public static void handleVaultSync(VaultSyncS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientVaultDataState.load(pkt.syncVersion(), pkt.knuts(), pkt.sickles(), pkt.galleons()));
    }

    // --- floo ---

    public static void handleFlooArrivalEffects(FlooArrivalEffectsS2CPayload packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) return;
            double cx = packet.pos().getX() + 0.5;
            double cy = packet.pos().getY() + 0.5;
            double cz = packet.pos().getZ() + 0.5;
            mc.level.playLocalSound(packet.pos(), ModSounds.FLOO_WHOOSH.get(), SoundSource.BLOCKS, 0.9f, 1.0f, false);
            for (int i = 0; i < 24; i++) {
                double ox = (mc.level.random.nextDouble() - 0.5) * 0.8;
                double oz = (mc.level.random.nextDouble() - 0.5) * 0.8;
                mc.level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, cx + ox, cy, cz + oz, 0, 0.05, 0);
            }
        });
    }

    public static void handleTimeTrial(at.koopro.wizardsandbeasts.network.travel.TimeTrialS2CPayload packet,
                                       IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.client.travel.TimeTrialClient.accept(packet));
    }

    public static void handleTravelProfile(at.koopro.wizardsandbeasts.network.travel.TravelProfileS2CPayload packet,
                                           IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.client.travel.ClientTravelProfileState.accept(packet.profile()));
    }

    public static void handleFlooTransit(at.koopro.wizardsandbeasts.network.floo.FlooTransitS2CPayload packet,
                                         IPayloadContext context) {
        context.enqueueWork(() ->
                at.koopro.wizardsandbeasts.client.floo.FlooTransitOverlay.trigger(
                        packet.durationTicks(), packet.sootTicks()));
    }

    public static void handleOpenFlooRegistration(
            at.koopro.wizardsandbeasts.network.floo.OpenFlooRegistrationS2CPayload packet,
            IPayloadContext context) {
        // Same reflective route as the network screen, for the same reason: the client-only screen
        // type must not load during server-side verification.
        context.enqueueWork(() ->
                ClientScreenHooksInvoker.invoke("openFlooRegistrationScreen",
                        net.minecraft.core.BlockPos.class, packet.hearthPos(),
                        String.class, packet.currentAddress(),
                        int.class, packet.feeKnuts()));
    }

    /**
     * Who a player now looks like, or that they look like themselves again.
     *
     * <p>An empty target UUID is the revert, so a set and a clear are one packet shape and cannot
     * arrive out of order relative to each other.
     */
    public static void handleDisguiseSync(
            at.koopro.wizardsandbeasts.network.disguise.DisguiseSyncS2CPayload packet) {
        if (packet.targetId().equals(
                at.koopro.wizardsandbeasts.network.disguise.DisguiseSyncS2CPayload.NONE)
                || packet.targetName().isBlank()) {
            at.koopro.wizardsandbeasts.client.disguise.ClientDisguiseState.set(packet.playerUUID(), null);
            return;
        }
        at.koopro.wizardsandbeasts.client.disguise.ClientDisguiseState.set(packet.playerUUID(),
                new at.koopro.wizardsandbeasts.client.disguise.ClientDisguiseState.Disguise(
                        packet.targetId(), packet.targetName()));
    }

    public static void handleOpenFlooGui(OpenFlooGuiS2CPayload packet, IPayloadContext context) {
        // Routed through the reflection invoker (not a direct `new FlooNetworkScreen`) so this
        // class — loaded server-side when the registrar resolves the method ref — never forces
        // verification-time loading of the client-only FlooNetworkScreen / Screen types.
        context.enqueueWork(() ->
                ClientScreenHooksInvoker.invoke("openFlooNetworkScreen",
                        List.class, packet.destinations(),
                        String.class, packet.originAddress()));
    }

    // --- form ---

    /** A player gesture started or stopped; see {@code PlayerGestures}. */
    public static void handlePlayerGesture(
            at.koopro.wizardsandbeasts.network.pose.PlayerGestureS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> at.koopro.wizardsandbeasts.client.pose.ClientGestureState.handle(
                pkt, at.koopro.wizardsandbeasts.client.pose.ClientCastAnimationState.clientTick()));
    }

    /**
     * A player's flight attitude changed: store it, then recompute their collision box.
     *
     * <p>The refresh is the point. {@code PlayerBoxOverrides} flattens the box while a player is
     * drawn lying flat, but a box is only recomputed when something calls
     * {@code refreshDimensions()} — the server does it in {@code PoseOverrideService.set} and this
     * is the client half. Skipping it leaves the local player colliding as a standing 1.8-tall
     * column while the server has them at 0.6, so the client refuses moves the server would have
     * allowed and the player rubber-bands off ceilings they actually fit under.
     */
    public static void handlePoseOverrideSync(PoseOverrideSyncS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            ClientPoseState.apply(pkt.playerUuid(), pkt.override());
            refreshDimensions(pkt.playerUuid());
        });
    }

    /**
     * Recomputes one tracked player's collision box on this client.
     *
     * <p>Shared by the two syncs that change what a player's box should be. Silently does nothing
     * for a player who is not loaded here, which is the ordinary case for a packet that arrives
     * while they are leaving view — their box will be built from the synced state when they come
     * back.
     */
    private static void refreshDimensions(java.util.UUID playerUuid) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        Player player = level.getPlayerByUUID(playerUuid);
        if (player != null) {
            player.refreshDimensions();
        }
    }

    public static void handlePetrifiedStateSync(PetrifiedStateSyncS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientPetrifyState.set(pkt.playerUUID(), pkt.isPetrified()));
    }

    // --- heritage ---

    private static at.koopro.wizardsandbeasts.heritage.@org.jspecify.annotations.Nullable ConditionOrigin resolveCondition(
            String conditionId, String originId) {
        at.koopro.wizardsandbeasts.heritage.MagicalCondition kind =
                at.koopro.wizardsandbeasts.heritage.MagicalCondition.byId(conditionId);
        return kind == null ? null : at.koopro.wizardsandbeasts.heritage.ConditionOrigin.byId(kind, originId);
    }

    public static void handleHeritageDataSync(HeritageDataSyncS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            Heritage heritage = resolveHeritage(pkt.heritageId());
            HeritageVariant variant = resolveVariant(pkt.variantId());
            TransformationState state = resolveState(pkt.transformationState());
            String activeForm = pkt.activeFormId() == null || pkt.activeFormId().isBlank() ? null : pkt.activeFormId();
            String selectedProfessionId = pkt.selectedProfessionId() == null || pkt.selectedProfessionId().isBlank()
                    ? null : pkt.selectedProfessionId();
            ClientHeritageDataState.applySync(pkt.syncVersion(), heritage, variant, pkt.locked(), state, activeForm, pkt.debugOverlay(), pkt.customFlags(),
                    pkt.professionPoints(), pkt.totalProfessionPointsEarned(), pkt.unlockedProfessions(), selectedProfessionId,
                    resolveCondition(pkt.conditionId(), pkt.conditionOriginId()));
            if (pkt.openSelector()) {
                openHeritageSelectionScreenSafe();
            }
        });
    }

    /**
     * The blood pool and the policy that owns the hunger slot.
     *
     * <p>Applied unconditionally rather than being gated on "is this player a vampire" here: the payload
     * carries the policy, so a vampire who loses their heritage is corrected by the same packet that a
     * vampire who gains one is set up by. A client that decided for itself would have no packet at all to
     * tell it the bar had gone away.
     */
    public static void handleHeritageProfile(at.koopro.wizardsandbeasts.network.heritage.HeritageProfileS2CPayload pkt,
                                             IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            at.koopro.wizardsandbeasts.client.heritage.state.ClientHeritageProfileState.accept(pkt.profile(),
                    mc.level == null ? 0L : mc.level.getGameTime());
        });
    }

    public static void handleBloodDataSync(BloodDataSyncS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientBloodState.applySync(
                pkt.policy(), pkt.stage(), pkt.blood(), pkt.maxBlood()));
    }

    @Nullable
    private static Heritage resolveHeritage(@Nullable String heritageId) {
        return heritageId == null || heritageId.isBlank() ? null : Heritage.byId(heritageId);
    }

    @Nullable
    private static HeritageVariant resolveVariant(@Nullable String variantId) {
        return variantId == null || variantId.isBlank() ? null : HeritageVariant.byId(variantId);
    }

    private static TransformationState resolveState(@Nullable String state) {
        if (state == null || state.isBlank()) {
            return TransformationState.NORMAL;
        }
        try {
            return TransformationState.valueOf(state);
        } catch (IllegalArgumentException ignored) {
            return TransformationState.NORMAL;
        }
    }

    private static void openHeritageSelectionScreenSafe() {
        ClientScreenHooksInvoker.invoke("openHeritageSelectionScreen");
    }

    // --- legilimency ---

    public static void handleLegilimencyVision(LegilimencyVisionS2CPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientLegilimencyVisionState.set(payload.markerPos(), payload.durationTicks()));
    }

    // --- map ---

    public static void handleMapOpen(MapOpenS2CPayload pkt, IPayloadContext ctx) {
        MapClientHandler.handleMapOpen(pkt, ctx);
    }

    public static void handleMapSync(MapSyncS2CPayload pkt, IPayloadContext ctx) {
        MapClientHandler.handleMapSync(pkt, ctx);
    }

    public static void handleMapRegion(
            at.koopro.wizardsandbeasts.network.map.MapRegionS2CPayload pkt, IPayloadContext ctx) {
        MapClientHandler.handleMapRegion(pkt, ctx);
    }

    public static void handleMapSheets(
            at.koopro.wizardsandbeasts.network.map.MapSheetsS2CPayload pkt, IPayloadContext ctx) {
        MapClientHandler.handleMapSheets(pkt, ctx);
    }

    public static void handleMapMarkers(
            at.koopro.wizardsandbeasts.network.map.MapMarkersS2CPayload pkt, IPayloadContext ctx) {
        MapClientHandler.handleMapMarkers(pkt, ctx);
    }

    // --- owl ---

    public static void handleOWLDataSync(OWLDataSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientOWLCache.setOWLData(payload.grades(), payload.examTaken(),
                payload.nextSittingDay(), payload.careerOpen(), payload.newtGrades(), payload.goblin()));
    }

    public static void handleProfessionSync(ProfessionSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientOWLCache.setProfession(payload.profession()));
    }

    public static void handleCompanionRoster(at.koopro.wizardsandbeasts.network.companion.CompanionRosterS2CPayload payload,
                                             IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.client.companion.ClientCompanionState.set(payload.roster()));
    }

    public static void handleEducationView(at.koopro.wizardsandbeasts.network.education.EducationViewS2CPayload payload,
                                           IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.client.education.ClientEducationState.set(payload.view()));
    }

    public static void handleApprenticePath(at.koopro.wizardsandbeasts.network.journey.ApprenticePathS2CPayload payload,
                                            IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.client.journey.ClientApprenticePathState.set(payload));
    }

    public static void handleCareerView(at.koopro.wizardsandbeasts.network.career.CareerViewS2CPayload payload,
                                        IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.client.career.ClientCareerState.set(payload.view()));
    }

    public static void handleCareerLadders(at.koopro.wizardsandbeasts.network.career.CareerLaddersS2CPayload payload,
                                           IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.client.career.ClientCareerState.setLadders(payload.ladders()));
    }

    public static void handleLocationView(at.koopro.wizardsandbeasts.network.location.LocationViewS2CPayload payload,
                                          IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.client.location.LocationScreen.receive(payload.view(),
                payload.open()));
    }

    public static void handlePlaceStandings(at.koopro.wizardsandbeasts.network.location.PlaceStandingsS2CPayload payload,
                                            IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.client.location.ClientPlaceStandingState.set(payload));
    }

    // --- skill ---

    public static void handleSkillBonusSync(SkillBonusSyncS2CPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientSkillBonusCache.set(payload.bonusData()));
    }

    public static void handleSkillDataSync(SkillDataSyncS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientSkillDataState.applySync(
                pkt.syncVersion(), pkt.skillPoints(), pkt.totalPointsEarned(), pkt.unlockedSkills(), pkt.respec()));
    }

    public static void handleVocationDataSync(VocationDataSyncS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientVocationCache.applySync(pkt.syncVersion(), pkt.primary()));
    }

    public static void handleSyncVocationDefinitions(
            at.koopro.wizardsandbeasts.network.skill.SyncVocationDefinitionsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.skill.vocation.VocationRegistry
                .setClientDefinitions(payload.vocations()));
    }

    // --- stats ---

    public static void handlePlayerStatsSync(PlayerStatsSyncPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientStatsState.applySync(pkt.data()));
    }

    public static void handleStatLevelUp(
            at.koopro.wizardsandbeasts.network.stats.StatLevelUpS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            at.koopro.wizardsandbeasts.stats.PlayerStat stat =
                    at.koopro.wizardsandbeasts.stats.PlayerStat.fromId(pkt.statId());
            // An id this build does not have: skipped rather than rejected, matching how the stat
            // sync payload treats an unknown stat. A missing celebration beats a dropped connection.
            if (stat != null) {
                at.koopro.wizardsandbeasts.client.stats.ClientStatLevelUps
                        .onLevelUp(stat, pkt.from(), pkt.to(), pkt.sourceKey());
            }
        });
    }

    // --- trinket ---

    public static void handlePensieveOpen(at.koopro.wizardsandbeasts.network.trinket.PensieveOpenS2CPayload pkt,
                                          IPayloadContext ctx) {
        // Routed through the reflection invoker so this common-side class never forces verification-time
        // loading of the client-only PensieveScreen.
        ctx.enqueueWork(() ->
                ClientScreenHooksInvoker.invoke("openPensieveScreen",
                        at.koopro.wizardsandbeasts.network.trinket.PensieveOpenS2CPayload.class, pkt));
    }

    public static void handleOldTrace(at.koopro.wizardsandbeasts.network.story.OldTraceS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> at.koopro.wizardsandbeasts.client.story.OldTraceVfx.play(pkt));
    }

    public static void handleErisedVision(at.koopro.wizardsandbeasts.artefact.erised.ErisedVisionS2CPayload pkt,
                                          IPayloadContext ctx) {
        // Reflection invoker, like the Pensieve: keeps the client-only ErisedScreen out of this common class.
        ctx.enqueueWork(() -> ClientScreenHooksInvoker.invoke("openErisedScreen",
                at.koopro.wizardsandbeasts.artefact.erised.ErisedVisionS2CPayload.class, pkt));
    }

    public static void handleLicenceOpen(at.koopro.wizardsandbeasts.network.ministry.LicenceOpenS2CPayload pkt,
                                         IPayloadContext ctx) {
        // Reflection invoker, like the Pensieve: keeps this common-side class from forcing
        // verification-time loading of the client-only MinistryLicenceScreen.
        ctx.enqueueWork(() ->
                ClientScreenHooksInvoker.invoke("openLicenceScreen", boolean.class, pkt.offHand()));
    }

    public static void handleBusRide(at.koopro.wizardsandbeasts.network.travel.BusRideS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientScreenHooksInvoker.invoke("showBusRide",
                at.koopro.wizardsandbeasts.network.travel.BusRideS2CPayload.Part.class, pkt.part()));
    }

    public static void handleCarriedOff(at.koopro.wizardsandbeasts.network.snatcher.CarriedOffS2CPayload pkt,
                                        IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientScreenHooksInvoker.invoke("showCarriedOff", boolean.class, pkt.waking()));
    }

    public static void handleCourtOpen(at.koopro.wizardsandbeasts.network.ministry.CourtOpenS2CPayload pkt,
                                       IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientScreenHooksInvoker.invoke("openCourtScreen",
                at.koopro.wizardsandbeasts.network.ministry.CourtOpenS2CPayload.class, pkt));
    }

    public static void handleMinistryScreen(at.koopro.wizardsandbeasts.network.ministry.MinistryScreenS2CPayload pkt,
                                            IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            switch (pkt.kind()) {
                case LIFT -> ClientScreenHooksInvoker.invoke("openLiftScreen");
                case GOING_UP -> ClientScreenHooksInvoker.invoke("openBoxDepartureScreen");
                case TELEPHONE -> ClientScreenHooksInvoker.invoke("openTelephoneScreen",
                        net.minecraft.core.BlockPos.class, pkt.pos());
            }
        });
    }

    public static void handleMirrorOpen(at.koopro.wizardsandbeasts.network.trinket.MirrorOpenS2CPayload pkt,
                                        IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientScreenHooksInvoker.invoke("openMirrorViewScreen",
                java.util.UUID.class, pkt.otherUuid(), String.class, pkt.otherName()));
    }

    public static void handleMirrorPrompt(at.koopro.wizardsandbeasts.network.trinket.MirrorPromptS2CPayload pkt,
                                          IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientScreenHooksInvoker.invoke("openMirrorCallScreen",
                java.util.UUID.class, pkt.pairId(), String.class, pkt.twin()));
    }

    public static void handleMirrorSpeech(at.koopro.wizardsandbeasts.network.trinket.MirrorSpeechS2CPayload pkt,
                                          IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientScreenHooksInvoker.invoke("hearMirror",
                String.class, pkt.text(), boolean.class, pkt.own()));
    }

    public static void handleMirrorPresence(at.koopro.wizardsandbeasts.network.trinket.MirrorPresenceS2CPayload pkt,
                                            IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientScreenHooksInvoker.invoke("updateMirrorPresence",
                float.class, pkt.yaw(), float.class, pkt.pitch()));
    }

    public static void handleMirrorClose(at.koopro.wizardsandbeasts.network.trinket.MirrorCloseS2CPayload pkt,
                                         IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientScreenHooksInvoker.invoke("closeMirror", String.class, pkt.reason()));
    }

    public static void handleDiaryReply(at.koopro.wizardsandbeasts.network.trinket.DiaryReplyS2CPayload pkt,
                                        IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (pkt.possess()) {
                ClientScreenHooksInvoker.invoke("openDiaryPossession",
                        net.minecraft.network.chat.Component.class, pkt.line());
            } else {
                ClientScreenHooksInvoker.invoke("appendDiaryReply",
                        net.minecraft.network.chat.Component.class, pkt.line(), int.class, pkt.tier());
            }
        });
    }

    // --- trunk ---

    public static void handlePocketStatus(PocketStatusS2CPayload packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null) {
                minecraft.player.displayClientMessage(Component.literal(packet.message()), true);
            }
        });
    }

    public static void handleTentCompany(at.koopro.wizardsandbeasts.tent.TentCompany company, IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.client.tent.TentViews.accept(company));
    }

    public static void handleTentView(at.koopro.wizardsandbeasts.tent.TentView view, IPayloadContext context) {
        context.enqueueWork(() -> at.koopro.wizardsandbeasts.client.tent.TentViews.accept(view));
    }
}
