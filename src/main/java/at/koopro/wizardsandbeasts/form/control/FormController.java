package at.koopro.wizardsandbeasts.form.control;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.form.FormSystemAPI;
import at.koopro.wizardsandbeasts.form.constraint.FormConstraintSet;
import at.koopro.wizardsandbeasts.form.def.FormDefinition;
import at.koopro.wizardsandbeasts.form.def.FormDefinitions;
import at.koopro.wizardsandbeasts.form.def.FormShift;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.form.state.LegacyFormMigration;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import at.koopro.wizardsandbeasts.network.form.FormStateS2CPayload;
import at.koopro.wizardsandbeasts.pose.PlayerGesture;
import at.koopro.wizardsandbeasts.pose.PlayerGestures;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.Optional;

/**
 * The one door through which a player's body changes.
 *
 * <p>Runs the state machine {@code HUMAN → SHIFTING_IN → IN_FORM → SHIFTING_OUT → HUMAN} on the
 * {@link FormState} attachment. Asks the form's {@link FormSource} whether a change may happen and tells it when
 * one has; plays the shift the form's definition describes; holds the player still if the shift says so.
 * Death, admin and a module switched off change the body instantly and cannot be refused.
 *
 * <p><b>Bridge (P1.3-P1.5):</b> render, size and hitbox still read the legacy
 * {@code PlayerHeritageData.ActiveForm}, so every settled change is mirrored into it through
 * {@link FormSystemAPI}. The bridge goes when those readers move onto {@link FormState} (P1.5).
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class FormController {

    private static final Logger LOGGER = LogUtils.getLogger();

    private FormController() {}

    /** What a request came to: done, or refused with a sentence for the player. */
    public record Outcome(boolean done, Optional<Component> refusal) {
        static final Outcome DONE = new Outcome(true, Optional.empty());

        static Outcome refused(Component why) {
            return new Outcome(false, Optional.of(why));
        }
    }

    // ── reading ─────────────────────────────────────────────────────────────────────────────────────────────

    public static FormState state(Player player) {
        return player.getData(ModAttachments.FORM_STATE.get());
    }

    /** Whether the player is in {@code form} or changing into or out of it. */
    public static boolean wears(Player player, Identifier form) {
        return state(player).form().map(form::equals).orElse(false);
    }

    /** Whether the player is fully in {@code form}, no change running. */
    public static boolean settledIn(Player player, Identifier form) {
        FormState state = state(player);
        return state.phase() == FormState.Phase.IN_FORM && wears(player, form);
    }

    /** Everything the player's body forbids right now: the form's own constraints plus its source's. */
    public static FormConstraintSet constraints(ServerPlayer player) {
        FormState state = state(player);
        if (state.form().isEmpty()) {
            return FormConstraintSet.NONE;
        }
        Identifier form = state.form().get();
        FormDefinition def = FormDefinitions.get(form);
        if (def == null) {
            return FormConstraintSet.NONE;
        }
        FormSource source = FormSources.ownerOf(form, def);
        return source == null ? def.constraintSet() : def.constraintSet().union(source.extraConstraints(player));
    }

    // ── changing ────────────────────────────────────────────────────────────────────────────────────────────

    /** Begin changing into {@code form} for {@code cause}. Instant for an instant cause or a form with no shift. */
    public static Outcome enter(ServerPlayer player, Identifier form, FormState.Cause cause) {
        FormDefinition def = FormDefinitions.get(form);
        if (def == null) {
            return Outcome.refused(Component.translatable("message.wizards_and_beasts.form.unknown",
                    form.toString()));
        }
        FormState current = state(player);
        if (current.transformed()) {
            return Outcome.refused(Component.translatable(current.phase().shifting()
                    ? "message.wizards_and_beasts.form.busy"
                    : "message.wizards_and_beasts.form.already"));
        }
        FormSource source = FormSources.ownerOf(form, def);
        if (source == null && !cause.instant()) {
            return Outcome.refused(Component.translatable("message.wizards_and_beasts.form.unowned",
                    form.toString()));
        }
        if (source != null && !cause.instant()) {
            Optional<Component> refusal = source.refuseEnter(player, form, cause);
            if (refusal.isPresent()) {
                return Outcome.refused(refusal.get());
            }
        }
        String variant = source == null ? def.rig().variants().getFirst() : source.variantFor(player, def);
        long now = player.level().getGameTime();
        Optional<FormShift> shift = def.shift();
        if (cause.instant() || shift.isEmpty()) {
            settleIn(player, form, def, source, variant, cause);
            return Outcome.DONE;
        }
        FormShift.Leg leg = shift.get().in();
        set(player, FormState.shifting(FormState.Phase.SHIFTING_IN, form, variant, now, leg.ticks(), cause));
        startLeg(player, leg);
        if (source != null) {
            source.onShiftIn(player, def, cause);
        }
        return Outcome.DONE;
    }

    /** Begin changing back to the human body for {@code cause}. */
    public static Outcome leave(ServerPlayer player, FormState.Cause cause) {
        FormState current = state(player);
        if (current.phase() == FormState.Phase.HUMAN) {
            return Outcome.refused(Component.translatable("message.wizards_and_beasts.form.not_transformed"));
        }
        Identifier form = current.form().orElseThrow();
        FormDefinition def = FormDefinitions.get(form);
        if (def == null || cause.instant()) {
            force(player, null, cause);
            return Outcome.DONE;
        }
        if (current.phase() != FormState.Phase.IN_FORM) {
            return Outcome.refused(Component.translatable("message.wizards_and_beasts.form.busy"));
        }
        FormSource source = FormSources.ownerOf(form, def);
        if (source != null) {
            Optional<Component> refusal = source.refuseLeave(player, form, cause);
            if (refusal.isPresent()) {
                return Outcome.refused(refusal.get());
            }
        }
        Optional<FormShift> shift = def.shift();
        if (shift.isEmpty()) {
            settleHuman(player, def, source, cause);
            return Outcome.DONE;
        }
        FormShift.Leg leg = shift.get().out();
        set(player, FormState.shifting(FormState.Phase.SHIFTING_OUT, form, current.variant(),
                player.level().getGameTime(), leg.ticks(), cause));
        startLeg(player, leg);
        if (source != null) {
            source.onShiftOut(player, def, cause);
        }
        return Outcome.DONE;
    }

    /**
     * Put the player straight into {@code form}, or straight back to human when it is null. No refusal, no shift.
     * For death, admin and a module switched off.
     */
    public static void force(ServerPlayer player, @Nullable Identifier form, FormState.Cause cause) {
        FormState current = state(player);
        if (current.form().isPresent()) {
            Identifier old = current.form().get();
            FormDefinition oldDef = FormDefinitions.get(old);
            FormSource oldSource = oldDef == null ? null : FormSources.ownerOf(old, oldDef);
            if (oldDef != null) {
                settleHuman(player, oldDef, oldSource, cause);
            } else {
                set(player, FormState.human(player.level().getGameTime(), cause));
                mirrorHuman(player);
            }
        }
        if (form == null) {
            return;
        }
        FormDefinition def = FormDefinitions.get(form);
        if (def == null) {
            LOGGER.warn("[Forms] force into unknown form {} for {}", form, player.getScoreboardName());
            return;
        }
        FormSource source = FormSources.ownerOf(form, def);
        String variant = source == null ? def.rig().variants().getFirst() : source.variantFor(player, def);
        settleIn(player, form, def, source, variant, cause);
    }

    /**
     * Changes the skin a changed player wears, nothing else: no shift, no source hooks. For admin tools, the
     * showcase, and a source that derives the coat from the person (hair colour) after the fact. False when the
     * player is human or the form has no such variant.
     */
    public static boolean restyle(ServerPlayer player, String variant) {
        FormState current = state(player);
        if (current.form().isEmpty()) {
            return false;
        }
        FormDefinition def = FormDefinitions.get(current.form().get());
        if (def == null || !def.rig().variants().contains(variant)) {
            return false;
        }
        set(player, new FormState(current.form(), variant, current.phase(), current.phaseStart(),
                current.phaseTicks(), current.cause()));
        return true;
    }

    // ── the clock ───────────────────────────────────────────────────────────────────────────────────────────

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            FormState state = state(player);
            if (state.phase().shifting()) {
                tickShift(player, state);
            }
        }
    }

    static void tickShift(ServerPlayer player, FormState state) {
        Identifier form = state.form().orElseThrow();
        FormDefinition def = FormDefinitions.get(form);
        if (def == null) {
            // The definition went away under a running shift (datapack removed): never leave a player stuck.
            force(player, null, FormState.Cause.ADMIN);
            return;
        }
        FormSource source = FormSources.ownerOf(form, def);
        boolean entering = state.phase() == FormState.Phase.SHIFTING_IN;
        long now = player.level().getGameTime();
        if (state.shiftDone(now)) {
            if (entering) {
                settleIn(player, form, def, source, state.variant(), state.cause());
            } else {
                settleHuman(player, def, source, state.cause());
            }
            return;
        }
        def.shift().ifPresent(shift -> {
            if ((entering ? shift.in() : shift.out()).freeze()) {
                player.setDeltaMovement(0.0, Math.min(0.0, player.getDeltaMovement().y), 0.0);
                player.hurtMarked = true;
            }
        });
        if (source != null) {
            source.whileShifting(player, def, state);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && state(player).transformed()) {
            force(player, null, FormState.Cause.DEATH);
        }
    }

    /**
     * Save v2 → v3 on login: a player saved in a legacy form that survives the remake wakes up in its new
     * definition. Idempotent because the bridge keeps {@code ActiveForm} in step: once the player leaves the form
     * the legacy id no longer maps to anything.
     */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || state(player).transformed()) {
            return;
        }
        PlayerHeritageData legacy = player.getData(ModAttachments.HERITAGE_DATA.get());
        LegacyFormMigration.map(legacy.getActiveFormId())
                .filter(form -> FormDefinitions.get(form) != null)
                .ifPresent(form -> force(player, form, FormState.Cause.ADMIN));
    }

    // ── internals ───────────────────────────────────────────────────────────────────────────────────────────

    private static void settleIn(ServerPlayer player, Identifier form, FormDefinition def,
                                 @Nullable FormSource source, String variant, FormState.Cause cause) {
        set(player, FormState.inForm(form, variant, player.level().getGameTime(), cause));
        LegacyFormMigration.legacyIdFor(form).ifPresent(legacyId -> FormSystemAPI.setPlayerForm(player, legacyId));
        if (source != null) {
            source.onEntered(player, def, cause);
        }
    }

    private static void settleHuman(ServerPlayer player, FormDefinition def, @Nullable FormSource source,
                                    FormState.Cause cause) {
        set(player, FormState.human(player.level().getGameTime(), cause));
        // Legacy id first: a source that derives its state from ActiveForm (the Obscurus) must already see the
        // human body when it is told the change is over.
        mirrorHuman(player);
        if (source != null) {
            source.onLeft(player, def, cause);
        }
    }

    /**
     * Mirrors the human body into the legacy ActiveForm, asked for explicitly with {@code NORMAL}: the legacy
     * TransformationState may still say TRANSFORMED here, and the bridge would hand the form straight back.
     */
    private static void mirrorHuman(ServerPlayer player) {
        PlayerHeritageData data = player.getData(ModAttachments.HERITAGE_DATA.get());
        var heritage = data.getSelectedHeritage();
        String human = heritage == null ? "human_default"
                : at.koopro.wizardsandbeasts.heritage.HeritageFormBridge.getDefaultFormId(heritage,
                        data.getSelectedHeritageVariant(), data.getCondition(),
                        at.koopro.wizardsandbeasts.heritage.TransformationState.NORMAL);
        FormSystemAPI.setPlayerForm(player, human);
    }

    private static void startLeg(ServerPlayer player, FormShift.Leg leg) {
        leg.humanClip().map(PlayerGesture::byId).ifPresent(g -> PlayerGestures.play(player, g, leg.ticks()));
        leg.sound().flatMap(BuiltInRegistries.SOUND_EVENT::getOptional).ifPresent(sound ->
                player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 1.0f, 1.0f));
    }

    private static void set(ServerPlayer player, FormState state) {
        player.setData(ModAttachments.FORM_STATE.get(), state);
        player.refreshDimensions();
        FormStateS2CPayload.broadcast(player, state);
    }
}
