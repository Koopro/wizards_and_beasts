package at.koopro.wizardsandbeasts.network.map;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.map.MapSession;
import at.koopro.wizardsandbeasts.map.MapSessions;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Which part of the parchment the reader has pulled in front of them, so that only its sheets are sent.
 *
 * <p>Asks for nothing the map does not already hold: a chunk it was never carried past has no sheet to send.
 */
public record MapLookC2SPayload(int chunkX, int chunkZ, int radius) implements CustomPacketPayload {

    public static final Type<MapLookC2SPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "map_look"));

    public static final StreamCodec<ByteBuf, MapLookC2SPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public MapLookC2SPayload decode(ByteBuf buf) {
            return new MapLookC2SPayload(buf.readInt(), buf.readInt(), buf.readUnsignedByte());
        }

        @Override
        public void encode(ByteBuf buf, MapLookC2SPayload pkt) {
            buf.writeInt(pkt.chunkX);
            buf.writeInt(pkt.chunkZ);
            buf.writeByte(pkt.radius);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MapLookC2SPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                MapSession session = MapSessions.get(player.getUUID());
                if (session != null) {
                    session.lookAt(pkt.chunkX, pkt.chunkZ, pkt.radius);
                }
            }
        });
    }
}
