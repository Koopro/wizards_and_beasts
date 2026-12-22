package at.koopro.wizardsandbeasts.network.trinket;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Riddle's written reply. {@code possess} flips the client into the possession takeover screen. */
public record DiaryReplyS2CPayload(Component line, int tier, boolean possess) implements CustomPacketPayload {

    public static final Type<DiaryReplyS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "diary_reply"));

    public static final StreamCodec<ByteBuf, DiaryReplyS2CPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public DiaryReplyS2CPayload decode(ByteBuf buf) {
            Component line = ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.decode(buf);
            int tier = buf.readInt();
            boolean possess = buf.readBoolean();
            return new DiaryReplyS2CPayload(line, tier, possess);
        }

        @Override
        public void encode(ByteBuf buf, DiaryReplyS2CPayload pkt) {
            ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.encode(buf, pkt.line);
            buf.writeInt(pkt.tier);
            buf.writeBoolean(pkt.possess);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
