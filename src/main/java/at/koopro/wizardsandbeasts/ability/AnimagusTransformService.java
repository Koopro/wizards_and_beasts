package at.koopro.wizardsandbeasts.ability;

import at.koopro.wizardsandbeasts.animagus.AnimagusCapability;
import at.koopro.wizardsandbeasts.animagus.AnimagusCapabilityService;
import at.koopro.wizardsandbeasts.animagus.AnimagusFormBinding;
import at.koopro.wizardsandbeasts.form.constraint.FormConstraintSet;
import at.koopro.wizardsandbeasts.form.sense.FormSense;
import at.koopro.wizardsandbeasts.form.sense.FormSenseService;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.skill.SkillSystemAPI;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;

/**
 * Server-side gameplay logic for the Animagus ability: toggling between the
 * wizard's human form and their chosen beast form, and choosing which beast.
 * <p>
 * Transformation reuses the server-authoritative form system
 * (FormController); this service only
 * gates the action on Animagus state and tracks {@code currentlyTransformed}.
 */
public final class AnimagusTransformService {

    public static final String ABILITY_ID = "animagus";

    private AnimagusTransformService() {}

    /**
     * True while the player is wearing a beast's body.
     *
     * <p>The standing condition for every constraint and sense below, and the same test
     * {@code AnimagusEvents} used to spell out inline at five call sites.
     */
    public static boolean isInBeastForm(ServerPlayer player) {
        return PlayerAbilityHelper.isCurrentlyTransformed(player)
                && AnimagusForms.isAnimagusForm(PlayerAbilityHelper.getAnimagusFormId(player));
    }

    /**
     * The Animagus contribution to {@link at.koopro.wizardsandbeasts.form.constraint.FormConstraints}.
     *
     * <p>{@link FormConstraintSet#BEAST_HANDS} and never {@link FormConstraintSet#FERAL}: an Animagus
     * transformation is voluntary in both directions and must stay that way. The set deliberately omits
     * {@code NO_VOLUNTARY_EXIT}, so {@link #toggleTransform} keeps working exactly as it always has —
     * the discipline is a wizard choosing to be a beast, not a wizard trapped in one.
     */
    public static FormConstraintSet constraintsFor(ServerPlayer player) {
        return isInBeastForm(player) ? FormConstraintSet.BEAST_HANDS : FormConstraintSet.NONE;
    }

    /**
     * The Animagus contribution to {@link at.koopro.wizardsandbeasts.form.sense.FormSenses}, read from
     * the form's datapack capabilities.
     *
     * <p>This is the <b>first consumer of {@link AnimagusCapability} outside the flight validation</b>.
     * Capabilities were declared in {@code data/&lt;ns&gt;/animagus_forms/*.json}, loaded, validated, synced
     * to the client and read by nothing: the per-form behaviour in {@code AnimagusAbilityService} is a
     * hardcoded switch on the form id instead. Senses at least are now genuinely data-driven, so adding
     * {@code "NIGHT_VISION"} to a form's capability list has an effect.
     *
     * <p>A form with no datapack definition contributes nothing rather than guessing — see
     * {@link AnimagusFormBinding}, which resolves to empty for exactly that case.
     */
    public static Set<FormSense> sensesFor(ServerPlayer player) {
        if (!isInBeastForm(player)) {
            return Set.of();
        }
        return AnimagusFormBinding.resolve(PlayerAbilityHelper.getAnimagusFormId(player))
                .<Set<FormSense>>map(def -> {
                    EnumSet<FormSense> senses = EnumSet.noneOf(FormSense.class);
                    if (def.hasCapability(AnimagusCapability.NIGHT_VISION)) {
                        senses.add(FormSense.NIGHT_EYES);
                    }
                    if (def.hasCapability(AnimagusCapability.SCENT_TRACK)) {
                        senses.add(FormSense.SCENT_TRACK);
                    }
                    if (def.hasCapability(AnimagusCapability.KEEN_SIGHT)) {
                        senses.add(FormSense.KEEN_SIGHT);
                    }
                    return senses;
                })
                .orElseGet(Set::of);
    }

    /** True if the player has the Animagus skill ability (capability to perform the ritual). */
    public static boolean hasAnimagusSkill(ServerPlayer player) {
        return SkillSystemAPI.hasAbility(player, ABILITY_ID);
    }

    /** True if the player has completed the ritual and may transform. */
    /** Whether the player's animal has a heritage_form definition, so FormController owns the change. */
    public static boolean onController(ServerPlayer player) {
        return at.koopro.wizardsandbeasts.animagus.AnimagusFormSource.formOf(player)
                .map(id -> at.koopro.wizardsandbeasts.form.def.FormDefinitions.get(id) != null)
                .orElse(false);
    }

    public static boolean canTransform(ServerPlayer player) {
        return ModuleManager.isEnabled(Module.PLAYER_ABILITIES)
                && PlayerAbilityHelper.isAnimagusUnlocked(player)
                && PlayerAbilityHelper.getAnimagusFormId(player) != null;
    }

    /**
     * Toggles the player between beast form and their default (human/heritage) form.
     * Provides action-bar feedback for every rejection.
     */
    public static void toggleTransform(ServerPlayer player) {
        if (!ModuleManager.isEnabled(Module.PLAYER_ABILITIES)) {
            // Disabling the module must not trap anyone mid-form: reverting is still allowed, only
            // transforming is blocked. Returning unconditionally here soft-locked a beast into its body.
            revertIfModuleDisabled(player);
            return;
        }
        // Every Animagus changes through FormController since the heritage remake P7 (the hawk was the last on the
        // old transition path). An animal without a body definition cannot be taken at all.
        if (!onController(player)) {
            var controller = at.koopro.wizardsandbeasts.form.control.FormController.state(player);
            if (controller.transformed()) {
                at.koopro.wizardsandbeasts.form.control.FormController.leave(player,
                        at.koopro.wizardsandbeasts.form.state.FormState.Cause.WILL);
                return;
            }
            feedback(player, PlayerAbilityHelper.isAnimagusUnlocked(player)
                    ? "Your animal has no body in this world yet." : "You have not completed the Animagus transformation.",
                    ChatFormatting.GRAY);
            return;
        }
        var controlled = at.koopro.wizardsandbeasts.form.control.FormController.state(player).transformed()
                ? at.koopro.wizardsandbeasts.form.control.FormController.leave(player,
                        at.koopro.wizardsandbeasts.form.state.FormState.Cause.WILL)
                : at.koopro.wizardsandbeasts.form.control.FormController.enter(player,
                        at.koopro.wizardsandbeasts.animagus.AnimagusFormSource.formOf(player).orElseThrow(),
                        at.koopro.wizardsandbeasts.form.state.FormState.Cause.WILL);
        controlled.refusal().ifPresent(why -> player.displayClientMessage(
                why.copy().withStyle(ChatFormatting.GRAY), true));
    }

    /**
     * Drops the player out of beast form because the module went away, keeping their chosen
     * {@code animagusFormId} so re-enabling the module restores them intact. Returns true if a
     * revert happened. Safe to call every tick — it is a no-op unless the module is off <em>and</em>
     * the player is transformed.
     */
    public static boolean revertIfModuleDisabled(ServerPlayer player) {
        if (ModuleManager.isEnabled(Module.PLAYER_ABILITIES)) {
            return false;
        }
        if (!PlayerAbilityHelper.isCurrentlyTransformed(player)) {
            return false;
        }
        revert(player);
        return true;
    }

    /** Reverts the player to their default form. Safe to call when not transformed. */
    public static void revert(ServerPlayer player) {
        if (at.koopro.wizardsandbeasts.form.control.FormController.state(player).form()
                .map(id -> at.koopro.wizardsandbeasts.form.def.FormDefinitions.get(id) != null
                        && at.koopro.wizardsandbeasts.form.def.FormDefinitions.get(id).kind()
                        == at.koopro.wizardsandbeasts.form.def.FormKind.ANIMAGUS)
                .orElse(false)) {
            at.koopro.wizardsandbeasts.form.control.FormController.force(player, null,
                    ModuleManager.isEnabled(Module.PLAYER_ABILITIES)
                            ? at.koopro.wizardsandbeasts.form.state.FormState.Cause.ADMIN
                            : at.koopro.wizardsandbeasts.form.state.FormState.Cause.MODULE_OFF);
            return;
        }
        if (PlayerAbilityHelper.isCurrentlyTransformed(player)) {
            // A flag left from the old transition path with no form behind it: clear it.
            forceRevert(player);
        }
    }

    /**
     * Forces the player out of beast form without animation — used on death and
     * other hard state resets where a transition is inappropriate.
     */
    public static void forceRevert(ServerPlayer player) {
        AnimagusFormBinding.resolve(PlayerAbilityHelper.getAnimagusFormId(player))
                .ifPresent(def -> AnimagusCapabilityService.removeAttributes(player, def));
        if (PlayerAbilityHelper.isCurrentlyTransformed(player)) {
            PlayerAbilityHelper.setCurrentlyTransformed(player, false);
        }
        AnimagusAbilityService.clearPassives(player);
        FormSenseService.clear(player);
    }

    /**
     * Sets the player's chosen beast form. Rejected while transformed (you must be
     * human to register a different form).
     *
     * @param beastOrId either a beast key ({@code "stag"}) or full id ({@code "animagus_stag"})
     * @return the resolved form id, or null if invalid / rejected
     */
    @Nullable
    public static String setForm(ServerPlayer player, String beastOrId) {
        if (PlayerAbilityHelper.isCurrentlyTransformed(player)) {
            feedback(player, "Revert to human form before changing your Animagus form.", ChatFormatting.RED);
            return null;
        }
        String resolved = AnimagusForms.resolve(beastOrId);
        if (resolved == null) {
            feedback(player, "Unknown Animagus form: " + beastOrId, ChatFormatting.RED);
            return null;
        }
        PlayerAbilityHelper.setAnimagusFormId(player, resolved);
        return resolved;
    }

    private static void feedback(ServerPlayer player, String msg, ChatFormatting color) {
        player.displayClientMessage(Component.literal(msg).withStyle(color), true);
    }
}
