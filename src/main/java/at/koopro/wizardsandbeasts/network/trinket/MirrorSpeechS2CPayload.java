package at.koopro.wizardsandbeasts.network.trinket;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.network.PacketCodecUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** A line heard through the mirror; {@code own} when it is the reader's, come back as the other heard it. */
public record MirrorSpeechS2CPayload(String text, boolean own) implements CustomPacketPayload {

    public static final Type<MirrorSpeechS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "mirror_speech"));

    public static final StreamCodec<ByteBuf, MirrorSpeechS2CPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public MirrorSpeechS2CPayload decode(ByteBuf buf) {
            return new MirrorSpeechS2CPayload(PacketCodecUtils.readString(buf), buf.readBoolean());
        }

        @Override
        public void encode(ByteBuf buf, MirrorSpeechS2CPayload pkt) {
            PacketCodecUtils.writeString(buf, pkt.text);
            buf.writeBoolean(pkt.own);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
