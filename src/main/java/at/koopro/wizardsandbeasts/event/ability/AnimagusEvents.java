package at.koopro.wizardsandbeasts.event.ability;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.ability.AnimagusAbilityService;
import at.koopro.wizardsandbeasts.ability.AnimagusTransformService;
import at.koopro.wizardsandbeasts.ability.PlayerAbilityHelper;
import at.koopro.wizardsandbeasts.form.FormSystemAPI;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Server-side Animagus lifecycle:
 * <ul>
 *   <li>The ritual that makes an Animagus lives in {@code animagus.ritual} (heritage remake P5).</li>
 *   <li>While in beast form, the player cannot use items or interact with blocks
 *       (a beast holds no wand), but may still melee — claw and bite.</li>
 *   <li>Death forces a revert out of beast form.</li>
 * </ul>
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class AnimagusEvents {

    private AnimagusEvents() {}

    /**
     * Death ends the transformation, body and all.
     *
     * <p>{@code forceRevert} clears the transformed flag and the passives; it does not touch the
     * <em>form</em>, which lives on the heritage attachment. That attachment is {@code copyOnDeath} and
     * {@code FormLifecycleHandler.onRespawn} faithfully re-applies whatever form it finds, so before
     * this a wizard who died as a cat respawned still shaped like one, with
     * {@code currentlyTransformed} false underneath — a body no toggle could get them out of, because
     * the toggle believed they were already human.
     */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            boolean wasBeast = AnimagusTransformService.isInBeastForm(player);
            AnimagusTransformService.forceRevert(player);
            if (wasBeast) {
                FormSystemAPI.resetToDefault(player);
            }
        }
    }

    /** Refreshes per-form passive abilities each server tick while in beast form. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!isLockedBeastForm(player)) return;
        // Switching the module off mid-session must not leave a beast stranded in its body waiting
        // for a key press that is itself gated. Their chosen form id survives the revert.
        if (AnimagusTransformService.revertIfModuleDisabled(player)) return;
        AnimagusAbilityService.tick(player, PlayerAbilityHelper.getAnimagusFormId(player));
        // Capability-driven behaviour, from the form's own datapack file rather than a switch on its id.
        at.koopro.wizardsandbeasts.animagus.AnimagusFormBinding
                .resolve(PlayerAbilityHelper.getAnimagusFormId(player))
                .ifPresent(def -> at.koopro.wizardsandbeasts.animagus.AnimagusCapabilityService
                        .tickClimb(player, def));
    }

    /** Cat form lands on its feet — no fall damage. */
    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!isLockedBeastForm(player)) return;
        if (AnimagusAbilityService.negatesFallDamage(player, PlayerAbilityHelper.getAnimagusFormId(player))) {
            event.setCanceled(true);
        }
    }

    /** True when the player is currently in their Animagus beast form. */
    private static boolean isLockedBeastForm(ServerPlayer player) {
        return AnimagusTransformService.isInBeastForm(player);
    }
}
