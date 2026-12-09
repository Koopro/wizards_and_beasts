package at.koopro.wizardsandbeasts.network.heritage;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.NullMarked;

import java.util.UUID;

/** A Metamorphmagus's chosen hair colour (ARGB, or -1 for their own hair), to them and everyone tracking them. */
@NullMarked
public record MetamorphHairS2CPayload(UUID player, int colour) implements CustomPacketPayload {

    public static final Type<MetamorphHairS2CPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "metamorph_hair"));

    public static final StreamCodec<ByteBuf, MetamorphHairS2CPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, MetamorphHairS2CPayload::player,
            ByteBufCodecs.INT, MetamorphHairS2CPayload::colour,
            MetamorphHairS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void broadcast(ServerPlayer player, int colour) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new MetamorphHairS2CPayload(player.getUUID(), colour));
    }

    public static void tell(ServerPlayer observer, ServerPlayer target, int colour) {
        PacketDistributor.sendToPlayer(observer, new MetamorphHairS2CPayload(target.getUUID(), colour));
    }
}
