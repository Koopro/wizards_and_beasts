package at.koopro.wizardsandbeasts.network.brew;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * Opens the brewing page beside the pot at {@code pos}: the recipes in the book held in {@code hand}, and whether it is
 * the Prince's copy (his margin notes). The page then reads the pot itself, live, from its synced block entity.
 */
@NullMarked
public record BrewPageOpenS2CPayload(BlockPos pos, int hand, List<String> recipes, boolean prince)
        implements CustomPacketPayload {

    public static final Type<BrewPageOpenS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "brew_page_open"));

    public static final StreamCodec<ByteBuf, BrewPageOpenS2CPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, BrewPageOpenS2CPayload::pos,
            ByteBufCodecs.VAR_INT, BrewPageOpenS2CPayload::hand,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(256)), BrewPageOpenS2CPayload::recipes,
            ByteBufCodecs.BOOL, BrewPageOpenS2CPayload::prince,
            BrewPageOpenS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BrewPageOpenS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> at.koopro.wizardsandbeasts.client.brew.gui.BrewPageScreen.open(pkt));
    }
}
