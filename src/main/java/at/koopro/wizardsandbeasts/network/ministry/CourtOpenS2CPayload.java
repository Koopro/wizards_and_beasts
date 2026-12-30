package at.koopro.wizardsandbeasts.network.ministry;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * The accused sits down and the charges are read. Every line arrives worded, so the client learns nothing of the case
 * that the court does not say aloud.
 */
@NullMarked
public record CourtOpenS2CPayload(List<Charge> charges) implements CustomPacketPayload {

    /** More than this many charges are not read out one by one. */
    public static final int MAX_CHARGES = 6;

    /**
     * @param act    what was done, and before whom
     * @param proven whether the evidence on file would carry the charge
     */
    public record Charge(Component act, boolean proven) {
        static final StreamCodec<ByteBuf, Charge> STREAM_CODEC = StreamCodec.composite(
                ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC, Charge::act,
                ByteBufCodecs.BOOL, Charge::proven,
                Charge::new);
    }

    public static final Type<CourtOpenS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "court_open"));

    public static final StreamCodec<ByteBuf, CourtOpenS2CPayload> STREAM_CODEC = Charge.STREAM_CODEC
            .apply(ByteBufCodecs.list(MAX_CHARGES)).map(CourtOpenS2CPayload::new, CourtOpenS2CPayload::charges);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
