package at.koopro.wizardsandbeasts.house;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.network.ClientScreenHooksInvoker;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * The Hat speaks.
 *
 * @param house    where it leans
 * @param sure     whether it is too sure to be argued with
 * @param deeds    what it has seen in the wizard, heaviest first
 * @param creature translation key of a creature that trusts them, or empty
 */
public record SortingOfferS2CPayload(String house, boolean sure, List<SortingRules.Deed> deeds, String creature)
        implements CustomPacketPayload {

    public static final Type<SortingOfferS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "sorting_offer"));

    private static final StreamCodec<ByteBuf, SortingRules.Deed> DEED = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(32), SortingRules.Deed::id,
            ByteBufCodecs.VAR_INT, SortingRules.Deed::amount,
            SortingRules.Deed::new);

    public static final StreamCodec<ByteBuf, SortingOfferS2CPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.stringUtf8(32), SortingOfferS2CPayload::house,
            ByteBufCodecs.BOOL, SortingOfferS2CPayload::sure,
            DEED.apply(ByteBufCodecs.list(SortingRules.MAX_DEEDS)), SortingOfferS2CPayload::deeds,
            ByteBufCodecs.stringUtf8(128), SortingOfferS2CPayload::creature,
            SortingOfferS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(SortingOfferS2CPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> ClientScreenHooksInvoker.invoke("openSortingScreen",
                SortingOfferS2CPayload.class, pkt));
    }
}
