package at.koopro.wizardsandbeasts.item.trinket;

import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public class TwoWayMirrorItem extends Item {

    public TwoWayMirrorItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        tooltipAdder.accept(Component.translatable("item.wizards_and_beasts.two_way_mirror.tooltip")
                .withStyle(ChatFormatting.ITALIC, ChatFormatting.DARK_GRAY));
        Optional<UUID> pairId = stack.getOrDefault(ModDataComponents.MIRROR_PAIR_ID.get(), Optional.empty());
        Optional<String> recipientName = stack.getOrDefault(ModDataComponents.MIRROR_RECIPIENT_NAME.get(), Optional.empty());
        if (pairId.isPresent()) {
            tooltipAdder.accept(recipientName
                    .map(name -> Component.translatable("item.wizards_and_beasts.two_way_mirror.paired", name))
                    .orElseGet(() -> Component.translatable("item.wizards_and_beasts.two_way_mirror.paired_unknown"))
                    .withStyle(ChatFormatting.AQUA));
        } else {
            tooltipAdder.accept(Component.translatable("item.wizards_and_beasts.two_way_mirror.unpaired")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!ModuleManager.isEnabled(Module.ARTEFACTS)) {
            return InteractionResult.FAIL;
        }
        ItemStack stack = player.getItemInHand(hand);

        // Sneak-use attunes/links the pair (server-authoritative).
        if (player.isShiftKeyDown()) {
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                at.koopro.wizardsandbeasts.artefact.mirror.MirrorPairing.attune(serverPlayer, stack, level.getGameTime());
            }
            return InteractionResult.SUCCESS;
        }

        Optional<UUID> pairId = stack.getOrDefault(ModDataComponents.MIRROR_PAIR_ID.get(), Optional.empty());
        if (pairId.isEmpty()) {
            if (!level.isClientSide()) {
                player.displayClientMessage(Component.translatable("mirror.wizards_and_beasts.attune.none")
                        .withStyle(ChatFormatting.DARK_GRAY), true);
            }
            return InteractionResult.SUCCESS;
        }

        // Only the server knows whether the twin is calling: then this answers it, otherwise it asks whom to call.
        if (player instanceof net.minecraft.server.level.ServerPlayer holder) {
            at.koopro.wizardsandbeasts.pose.PlayerGestures.play(player, at.koopro.wizardsandbeasts.pose.PlayerGesture.HOLD_UP);
            if (!at.koopro.wizardsandbeasts.artefact.mirror.MirrorSessionManager.answer(holder, pairId.get())) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(holder,
                        new at.koopro.wizardsandbeasts.network.trinket.MirrorPromptS2CPayload(pairId.get(),
                                stack.getOrDefault(ModDataComponents.MIRROR_RECIPIENT_NAME.get(),
                                        Optional.<String>empty()).orElse("")));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
