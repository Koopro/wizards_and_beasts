package at.koopro.wizardsandbeasts.network.trinket;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.network.PacketCodecUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

/** Nobody is calling this mirror: the client may ask whom to call. {@code twin} is who holds the other, if known. */
public record MirrorPromptS2CPayload(UUID pairId, String twin) implements CustomPacketPayload {

    public static final Type<MirrorPromptS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "mirror_prompt"));

    public static final StreamCodec<ByteBuf, MirrorPromptS2CPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public MirrorPromptS2CPayload decode(ByteBuf buf) {
            return new MirrorPromptS2CPayload(PacketCodecUtils.readUUID(buf), PacketCodecUtils.readString(buf));
        }

        @Override
        public void encode(ByteBuf buf, MirrorPromptS2CPayload pkt) {
            PacketCodecUtils.writeUUID(buf, pkt.pairId);
            PacketCodecUtils.writeString(buf, pkt.twin);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
