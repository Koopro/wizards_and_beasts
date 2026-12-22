package at.koopro.wizardsandbeasts.network.trinket;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.item.trinket.HowlerItem;
import at.koopro.wizardsandbeasts.network.PacketCodecUtils;
import at.koopro.wizardsandbeasts.owlpost.OwlPostService;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The message a player wrote into a blank Howler.
 *
 * <p>The server seals whichever blank Howler is in the writer's hand; the text is trimmed and capped at
 * {@link HowlerItem#MAX_MESSAGE} there, whatever the client sent. With a recipient the owl takes the letter at once;
 * if it cannot, the sealed letter stays with the writer and they are told why.
 *
 * @param recipient the name on the card, or empty
 */
public record HowlerSealC2SPayload(String text, String recipient) implements CustomPacketPayload {

    public static final Type<HowlerSealC2SPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "howler_seal"));

    public static final StreamCodec<ByteBuf, HowlerSealC2SPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public HowlerSealC2SPayload decode(ByteBuf buf) {
            return new HowlerSealC2SPayload(PacketCodecUtils.readString(buf), PacketCodecUtils.readString(buf));
        }

        @Override
        public void encode(ByteBuf buf, HowlerSealC2SPayload pkt) {
            PacketCodecUtils.writeString(buf, pkt.text);
            PacketCodecUtils.writeString(buf, pkt.recipient);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(HowlerSealC2SPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                seal(player, pkt.text, pkt.recipient);
            }
        });
    }

    /** Seals the blank Howler in the writer's hand and posts it, or hands it back when nobody is named. */
    public static void seal(ServerPlayer player, String text, String recipient) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = player.getItemInHand(hand);
            if (!(held.getItem() instanceof HowlerItem) || HowlerItem.isSealed(held)) {
                continue;
            }
            ItemStack letter = held.copyWithCount(1);
            if (!HowlerItem.seal(letter, player.getGameProfile().name(), text)) {
                return;
            }
            held.shrink(1);
            if (!recipient.isBlank() && post(player, letter, recipient.trim())) {
                return;
            }
            if (player.getItemInHand(hand).isEmpty()) {
                player.setItemInHand(hand, letter);
            } else {
                at.koopro.wizardsandbeasts.util.InventoryHandover.giveOrDrop(player, letter);
            }
            if (recipient.isBlank()) {
                player.displayClientMessage(Component.translatable("item.wizards_and_beasts.howler.sealed")
                        .withStyle(ChatFormatting.RED), true);
            }
            return;
        }
    }

    /** Hands the letter to an owl. False, with the reason told, when the owl does not take it. */
    private static boolean post(ServerPlayer writer, ItemStack letter, String recipient) {
        ServerPlayer target = writer.level().getServer().getPlayerList().getPlayerByName(recipient);
        if (target == null) {
            writer.sendSystemMessage(Component.translatable("item.wizards_and_beasts.howler.unknown", recipient)
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        OwlPostService.SendResult result = OwlPostService.sendStack(writer, target.getUUID(), letter);
        if (!result.ok()) {
            writer.sendSystemMessage(result.message().copy().withStyle(ChatFormatting.RED));
            return false;
        }
        writer.sendSystemMessage(Component.translatable("item.wizards_and_beasts.howler.posted",
                target.getDisplayName(), OwlPostService.FLIGHT_TICKS / 20L).withStyle(ChatFormatting.GOLD));
        return true;
    }
}
