package at.koopro.wizardsandbeasts.network.brew;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.brew.page.BrewPage;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jspecify.annotations.NullMarked;

/** "Brew this": the brewer picked a recipe on the brewing page. The server checks book, recipe and reach. */
@NullMarked
public record BrewPageChooseC2SPayload(BlockPos pos, int hand, String recipeId) implements CustomPacketPayload {

    public static final Type<BrewPageChooseC2SPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "brew_page_choose"));

    public static final StreamCodec<ByteBuf, BrewPageChooseC2SPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, BrewPageChooseC2SPayload::pos,
            ByteBufCodecs.VAR_INT, BrewPageChooseC2SPayload::hand,
            ByteBufCodecs.STRING_UTF8, BrewPageChooseC2SPayload::recipeId,
            BrewPageChooseC2SPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BrewPageChooseC2SPayload pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) BrewPage.choose(player, pkt.pos(), pkt.hand(), pkt.recipeId());
        });
    }
}
