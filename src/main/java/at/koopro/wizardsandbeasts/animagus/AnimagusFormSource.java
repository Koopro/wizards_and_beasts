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
        if (player.getData(at.koopro.wizardsandbeasts.registry.ModAttachments.ANIMAGUS_MASTERY.get()).mishap()) {
            return Optional.of(Component.translatable("message.wizards_and_beasts.animagus.mishap"));
        }
        if (!PlayerAbilityHelper.isAnimagusUnlocked(player)) {
            return Optional.of(Component.translatable("message.wizards_and_beasts.animagus.not_learned"));
        }
        if (!formOf(player).map(form::equals).orElse(false)) {
            return Optional.of(Component.translatable("message.wizards_and_beasts.animagus.not_your_animal"));
        }
        return Optional.empty();
    }

    /**
     * The coat recorded at the first change (from the person's hair and markings); for an Animagus without one, a
     * stable plain coat, never a marked one they did not earn.
     */
    @Override
    public String variantFor(ServerPlayer player, FormDefinition definition) {
        var variants = definition.rig().variants();
        String coat = player.getData(at.koopro.wizardsandbeasts.registry.ModAttachments.ANIMAGUS_MASTERY.get()).coat();
        if (!coat.isEmpty() && variants.contains(coat)) {
            return coat;
        }
        // A marking the form no longer draws (the cat and dog moved onto Mojang's models): the plain coat under it.
        String plainCoat = coat.contains("_") && at.koopro.wizardsandbeasts.animagus.ritual.AnimagusCoat.marked(coat)
                ? coat.substring(0, coat.lastIndexOf('_')) : coat;
        if (!plainCoat.isEmpty() && variants.contains(plainCoat)) {
            return plainCoat;
        }
        var plain = at.koopro.wizardsandbeasts.animagus.ritual.AnimagusCoat.plain(variants);
        return plain.get(Math.floorMod(player.getUUID().hashCode(), plain.size()));
    }

    /**
     * A beginner may not change back at once, and a panicked first change lets the animal mind hold them until dawn
     * (CANON_ANIMAGUS.md §1.3). Only the will is held back: a reversal spell, death or an operator still bring them
     * home.
     */
    @Override
    public Optional<Component> refuseLeave(ServerPlayer player, Identifier form, FormState.Cause cause) {
        if (cause != FormState.Cause.WILL) {
            return Optional.empty();
        }
        var mastery = player.getData(at.koopro.wizardsandbeasts.registry.ModAttachments.ANIMAGUS_MASTERY.get());
        long now = player.level().getGameTime();
        if (!mastery.locked(now)) {
            return Optional.empty();
        }
        return Optional.of(mastery.animalMind()
                ? Component.translatable("message.wizards_and_beasts.animagus.animal_mind")
                : Component.translatable("message.wizards_and_beasts.animagus.beginner",
                        (mastery.lockUntil() - now + 19) / 20));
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
        var masteryType = at.koopro.wizardsandbeasts.registry.ModAttachments.ANIMAGUS_MASTERY.get();
        player.setData(masteryType, player.getData(masteryType).changed(player.level().getGameTime()));
        at.koopro.wizardsandbeasts.education.ExamSittings.practical(player,
                at.koopro.wizardsandbeasts.education.exam.OWLSubject.TRANSFIGURATION);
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
