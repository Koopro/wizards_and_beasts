package at.koopro.wizardsandbeasts.animagus;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.ability.AnimagusAbilityService;
import at.koopro.wizardsandbeasts.ability.AnimagusTransformService;
import at.koopro.wizardsandbeasts.ability.PlayerAbilityHelper;
import at.koopro.wizardsandbeasts.form.control.FormSource;
import at.koopro.wizardsandbeasts.form.def.FormDefinition;
import at.koopro.wizardsandbeasts.form.def.FormKind;
import at.koopro.wizardsandbeasts.form.sense.FormSenseService;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * An Animagus's animal, on {@code FormController}.
 *
 * <p>Canon (Wizarding World "Animagi"; CANON_ANIMAGUS.md): a learned discipline, changed by will in either direction,
 * into the one animal the person is. So the only cause is {@code WILL}, the player must have completed the change, and
 * the form must be their own animal: the stored Animagus form id is the definition's path ({@code animagus_cat}).
 * Attributes and capabilities (climb, safe landing, night eyes) still come from the {@code animagus_forms} data
 * through {@code AnimagusCapabilityService}; only the body is the controller's.
 */
@NullMarked
public final class AnimagusFormSource implements FormSource {

    public static final AnimagusFormSource INSTANCE = new AnimagusFormSource();

    private AnimagusFormSource() {}

    @Override
    public String id() {
        return "animagus";
    }

    @Override
    public boolean owns(Identifier form, FormDefinition definition) {
        return definition.kind() == FormKind.ANIMAGUS;
    }

    /** The definition id of the player's own animal, from the stored Animagus form id. */
    public static Optional<Identifier> formOf(ServerPlayer player) {
        String stored = PlayerAbilityHelper.getAnimagusFormId(player);
        return stored == null || stored.isBlank()
                ? Optional.empty()
                : Optional.of(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, stored));
    }

    @Override
    public Optional<Component> refuseEnter(ServerPlayer player, Identifier form, FormState.Cause cause) {
        if (!ModuleManager.isEnabled(Module.PLAYER_ABILITIES)) {
            return Optional.of(Component.translatable("message.wizards_and_beasts.animagus.module_off"));
        }
        if (!PlayerAbilityHelper.isAnimagusUnlocked(player)) {
            return Optional.of(Component.translatable("message.wizards_and_beasts.animagus.not_learned"));
        }
        if (!formOf(player).map(form::equals).orElse(false)) {
            return Optional.of(Component.translatable("message.wizards_and_beasts.animagus.not_your_animal"));
        }
        return Optional.empty();
    }

    @Override
    public void onEntered(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
        PlayerAbilityHelper.setCurrentlyTransformed(player, true);
        FormSenseService.apply(player, AnimagusTransformService.sensesFor(player));
        AnimagusFormBinding.resolve(PlayerAbilityHelper.getAnimagusFormId(player))
                .ifPresent(def -> AnimagusCapabilityService.applyAttributes(player, def));
        if (cause.instant()) {
            return;
        }
        at.koopro.wizardsandbeasts.education.ExamSittings.practical(player,
                at.koopro.wizardsandbeasts.owl.OWLSubject.TRANSFIGURATION);
        if (!PlayerAbilityHelper.isAnimagusRegistered(player)) {
            at.koopro.wizardsandbeasts.ministry.law.TraceService.report(
                    player, at.koopro.wizardsandbeasts.ministry.law.MagicalOffence.UNREGISTERED_ANIMAGUS);
        }
    }

    @Override
    public void onLeft(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
        AnimagusFormBinding.resolve(PlayerAbilityHelper.getAnimagusFormId(player))
                .ifPresent(def -> AnimagusCapabilityService.removeAttributes(player, def));
        PlayerAbilityHelper.setCurrentlyTransformed(player, false);
        AnimagusAbilityService.clearPassives(player);
        FormSenseService.clear(player);
    }
}
