package at.koopro.wizardsandbeasts.animagus.mishap;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.ability.PlayerAbilityHelper;
import at.koopro.wizardsandbeasts.animagus.ritual.AnimagusCoat;
import at.koopro.wizardsandbeasts.animagus.ritual.AnimagusMastery;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.network.animagus.AnimagusMishapS2CPayload;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jspecify.annotations.NullMarked;

/**
 * The Animagus change gone wrong (CANON_ANIMAGUS.md §1.3): "permanent half-human, half-animal mutations, no known
 * cure" (Wizarding World, quoting Pottermore Presents). In game: the animal's ears and tail stay on the human body,
 * in the coat's colour, and the animal itself never comes. Only an operator can lift it; there is no in-game cure.
 *
 * <p>Hard to reach by accident: only a murky mouthful, drunk after a warning.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class AnimagusMishap {

    private AnimagusMishap() {}

    public static boolean has(ServerPlayer player) {
        return player.getData(ModAttachments.ANIMAGUS_MASTERY.get()).mishap();
    }

    /** The brew was wrong and they drank it: the change half-happens and stops. */
    public static void befall(ServerPlayer player, String form, String coat) {
        var type = ModAttachments.ANIMAGUS_MASTERY.get();
        player.setData(type, player.getData(type).withCoat(coat).withMishap(true));
        PlayerAbilityHelper.setAnimagusUnlocked(player, false);
        PlayerAbilityHelper.setAnimagusFormId(player, form);
        player.hurtServer(player.level(), player.damageSources().magic(), 6.0f);
        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 300, 0, false, false, true));
        player.level().playSound(null, player.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.PLAYERS,
                0.6f, 0.6f);
        PlayerFeedback.toast(player, NoticeKind.FAIL,
                Component.translatable("animagus.wizards_and_beasts.mishap.title"),
                Component.translatable("animagus.wizards_and_beasts.mishap.body"));
        sync(player);
    }

    /** An operator's cure: the body is the person's own again. They are no Animagus either. */
    public static void cure(ServerPlayer player) {
        var type = ModAttachments.ANIMAGUS_MASTERY.get();
        player.setData(type, player.getData(type).withMishap(false));
        sync(player);
    }

    private static void sync(ServerPlayer player) {
        AnimagusMishapS2CPayload.broadcast(player, formShown(player), colour(player));
    }

    static String formShown(ServerPlayer player) {
        if (!has(player)) {
            return "";
        }
        String form = PlayerAbilityHelper.getAnimagusFormId(player);
        return form == null ? "" : form;
    }

    static int colour(ServerPlayer player) {
        AnimagusMastery mastery = player.getData(ModAttachments.ANIMAGUS_MASTERY.get());
        int c = AnimagusCoat.colourOf(mastery.coat());
        return c < 0 ? 0x7A6450 : c;
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer && event.getTarget() instanceof ServerPlayer target
                && has(target)) {
            AnimagusMishapS2CPayload.tell(observer, target, formShown(target), colour(target));
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && has(player)) {
            sync(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && has(player)) {
            sync(player);
        }
    }
}
