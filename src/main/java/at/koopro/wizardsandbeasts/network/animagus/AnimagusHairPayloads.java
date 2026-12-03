package at.koopro.wizardsandbeasts.network.animagus;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

/**
 * The server asks, at the Animagus drink, what colour the drinker's hair is; their client reads it from its own skin
 * and answers (heritage remake P5c). Only the drinker's coat depends on it, so a client that lies only lies about
 * its own animal's colour.
 */
@NullMarked
public final class AnimagusHairPayloads {

    private AnimagusHairPayloads() {}

    public record Request() implements CustomPacketPayload {
        public static final Type<Request> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "animagus_hair_request"));
        public static final StreamCodec<ByteBuf, Request> STREAM_CODEC = StreamCodec.unit(new Request());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** RGB, or -1 when the skin could not be read. */
    public record Answer(int rgb) implements CustomPacketPayload {
        public static final Type<Answer> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "animagus_hair"));
        public static final StreamCodec<ByteBuf, Answer> STREAM_CODEC =
                ByteBufCodecs.INT.map(Answer::new, Answer::rgb);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
