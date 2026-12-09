package at.koopro.wizardsandbeasts.animagus.registry;

import at.koopro.wizardsandbeasts.ability.PlayerAbilityHelper;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.location.LocationService;
import at.koopro.wizardsandbeasts.location.LocationServices;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * The Registry's two counter services at a Ministry clerk (GoF ch. 26: register with the Improper Use of Magic Office,
 * giving your animal and markings). {@code animagus_registration} puts an Animagus on it, free; {@code animagus_register}
 * reads the public register to anyone.
 */
@NullMarked
public final class AnimagusRegistryServices {

    private AnimagusRegistryServices() {}

    public static void register(LocationServices.Sink sink) {
        sink.register("animagus_registration", new Registration());
        sink.register("animagus_register", new Reading());
    }

    static final class Registration implements LocationService {
        @Override
        public Quote quote(ServerPlayer player, Use use) {
            if (!PlayerAbilityHelper.isAnimagusUnlocked(player)) {
                return Quote.no(Component.translatable("animagus.wizards_and_beasts.registry.not_animagus"));
            }
            if (PlayerAbilityHelper.isAnimagusRegistered(player)) {
                return Quote.no(Component.translatable("animagus.wizards_and_beasts.registry.already"));
            }
            return Quote.yes(Component.translatable("animagus.wizards_and_beasts.registry.quote",
                    AnimagusRegister.describe(String.valueOf(PlayerAbilityHelper.getAnimagusFormId(player)),
                            player.getData(at.koopro.wizardsandbeasts.registry.ModAttachments.ANIMAGUS_MASTERY.get())
                                    .coat())));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            if (PlayerAbilityHelper.isAnimagusRegistered(player) || !AnimagusRegister.register(player)) {
                return false;
            }
            PlayerFeedback.unlocked(player, Component.translatable("animagus.wizards_and_beasts.registry.done"),
                    Component.translatable("animagus.wizards_and_beasts.registry.done.body"));
            return true;
        }
    }

    static final class Reading implements LocationService {
        @Override
        public Quote quote(ServerPlayer player, Use use) {
            int n = AnimagusRegister.get(player.level().getServer()).entries().size();
            return Quote.yes(Component.translatable("animagus.wizards_and_beasts.registry.read_quote", n));
        }

        @Override
        public boolean perform(ServerPlayer player, Use use) {
            List<AnimagusRegister.Entry> entries = AnimagusRegister.get(player.level().getServer()).entries();
            player.sendSystemMessage(Component.translatable("animagus.wizards_and_beasts.registry.heading",
                    entries.size()).withStyle(ChatFormatting.GOLD));
            if (entries.isEmpty()) {
                player.sendSystemMessage(Component.translatable("animagus.wizards_and_beasts.registry.empty")
                        .withStyle(ChatFormatting.GRAY));
            }
            for (AnimagusRegister.Entry e : entries) {
                player.sendSystemMessage(Component.literal(e.name() + ": ").withStyle(ChatFormatting.WHITE)
                        .append(AnimagusRegister.describe(e.form(), e.coat()).withStyle(ChatFormatting.GRAY)));
            }
            return true;
        }
    }
}
