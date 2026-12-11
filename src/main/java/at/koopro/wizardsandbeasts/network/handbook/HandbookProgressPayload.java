package at.koopro.wizardsandbeasts.network.handbook;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.handbook.PlayerHandbookData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * Server → client: this reader's handbook progress, and the entries that have just been opened to them, which the
 * client announces with a Ministry memo.
 */
public record HandbookProgressPayload(PlayerHandbookData data, List<Identifier> announce) implements CustomPacketPayload {
    public static final Type<HandbookProgressPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "handbook_progress"));

    private static final Codec<HandbookProgressPayload> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            PlayerHandbookData.CODEC.fieldOf("data").forGetter(HandbookProgressPayload::data),
            Identifier.CODEC.listOf().fieldOf("announce").forGetter(HandbookProgressPayload::announce)
    ).apply(instance, HandbookProgressPayload::new));

    public static final StreamCodec<ByteBuf, HandbookProgressPayload> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
