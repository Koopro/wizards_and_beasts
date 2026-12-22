package at.koopro.wizardsandbeasts.network.trinket;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.memory.PensieveService;
import at.koopro.wizardsandbeasts.network.PacketCodecUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What a wizard does with one memory at their Pensieve; the server checks every part of it. */
public record PensieveActionC2SPayload(PensieveService.Action action, String memory) implements CustomPacketPayload {

    public static final Type<PensieveActionC2SPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "pensieve_action"));

    public static final StreamCodec<ByteBuf, PensieveActionC2SPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public PensieveActionC2SPayload decode(ByteBuf buf) {
            PensieveService.Action action =
                    PacketCodecUtils.readEnum(buf, PensieveService.Action.values(), "pensieve-action");
            return new PensieveActionC2SPayload(action, PacketCodecUtils.readString(buf));
        }

        @Override
        public void encode(ByteBuf buf, PensieveActionC2SPayload pkt) {
            buf.writeByte(pkt.action.ordinal());
            PacketCodecUtils.writeString(buf, pkt.memory);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PensieveActionC2SPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player && PensieveService.act(player, pkt.action, pkt.memory)) {
                PensieveOpenS2CPayload.open(player, pkt.memory);
            }
        });
    }
}
