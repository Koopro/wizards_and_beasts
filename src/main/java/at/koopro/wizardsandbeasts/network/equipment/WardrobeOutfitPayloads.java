package at.koopro.wizardsandbeasts.network.equipment;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.equipment.curios.WardrobeMenu;
import at.koopro.wizardsandbeasts.equipment.wardrobe.SavedOutfits;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jspecify.annotations.NullMarked;

/**
 * The wardrobe rail's packets. The client names a place on the rail and, when keeping, a name; which items that means
 * is read from the sender's own open wardrobe on the server.
 */
@NullMarked
public final class WardrobeOutfitPayloads {

    private WardrobeOutfitPayloads() {}

    /** Put outfit {@code index} on, or with {@code keep} put what is worn now by there under {@code name}. */
    public record Request(int index, boolean keep, String name) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(
                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "wardrobe_outfit"));
        public static final StreamCodec<ByteBuf, Request> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Request::index,
                ByteBufCodecs.BOOL, Request::keep,
                ByteBufCodecs.stringUtf8(64), Request::name,
                Request::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record Sync(SavedOutfits outfits) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(
                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "wardrobe_outfits_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> STREAM_CODEC =
                SavedOutfits.STREAM_CODEC.map(Sync::new, Sync::outfits);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Request.TYPE, Request.STREAM_CODEC, (pkt, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer player) || !(player.containerMenu instanceof WardrobeMenu menu)
                    || !menu.stillValid(player) || player.isSpectator()) {
                return;
            }
            if (pkt.keep()) {
                menu.keep(pkt.index(), pkt.name());
                send(player, menu);
            } else {
                menu.wear(pkt.index());
            }
        }));
        registrar.playToClient(Sync.TYPE, Sync.STREAM_CODEC, (pkt, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player().containerMenu instanceof WardrobeMenu menu) {
                menu.setOutfits(pkt.outfits());
            }
        }));
    }

    static void send(ServerPlayer player, WardrobeMenu menu) {
        PacketDistributor.sendToPlayer(player, new Sync(menu.outfits()));
    }
}
