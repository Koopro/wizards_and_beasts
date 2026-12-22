package at.koopro.wizardsandbeasts.network.trinket;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.artefact.mirror.MirrorSessionManager;
import at.koopro.wizardsandbeasts.network.PacketCodecUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A line spoken into an open two-way mirror. */
public record MirrorSpeakC2SPayload(String text) implements CustomPacketPayload {

    public static final Type<MirrorSpeakC2SPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "mirror_speak"));

    public static final StreamCodec<ByteBuf, MirrorSpeakC2SPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public MirrorSpeakC2SPayload decode(ByteBuf buf) {
            return new MirrorSpeakC2SPayload(PacketCodecUtils.readString(buf));
        }

        @Override
        public void encode(ByteBuf buf, MirrorSpeakC2SPayload pkt) {
            PacketCodecUtils.writeString(buf, pkt.text);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MirrorSpeakC2SPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                MirrorSessionManager.speak(player, pkt.text);
            }
        });
    }
}
