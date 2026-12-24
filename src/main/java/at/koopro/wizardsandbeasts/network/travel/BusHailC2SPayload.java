package at.koopro.wizardsandbeasts.network.travel;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.travel.knightbus.KnightBus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jspecify.annotations.NullMarked;

/** The key that holds out the wand hand went down, or up again. The server counts the time and asks everything else. */
@NullMarked
public record BusHailC2SPayload(boolean out) implements CustomPacketPayload {

    public static final Type<BusHailC2SPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "bus_hail"));

    public static final StreamCodec<ByteBuf, BusHailC2SPayload> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(BusHailC2SPayload::new, BusHailC2SPayload::out);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(BusHailC2SPayload packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                KnightBus.hail(player, packet.out);
            }
        });
    }
}
