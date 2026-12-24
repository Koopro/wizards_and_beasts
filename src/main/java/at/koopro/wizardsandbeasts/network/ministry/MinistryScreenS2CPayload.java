package at.koopro.wizardsandbeasts.network.ministry;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.NullMarked;

/** Opens one of the Ministry building's small screens: the telephone in the street, a lift's buttons, or the box going up. */
@NullMarked
public record MinistryScreenS2CPayload(Kind kind, BlockPos pos) implements CustomPacketPayload {

    public enum Kind { TELEPHONE, LIFT, GOING_UP }

    public static final Type<MinistryScreenS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "ministry_screen"));

    public static final StreamCodec<ByteBuf, MinistryScreenS2CPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(id -> Kind.values()[Math.floorMod(id, Kind.values().length)], Kind::ordinal),
            MinistryScreenS2CPayload::kind,
            BlockPos.STREAM_CODEC, MinistryScreenS2CPayload::pos,
            MinistryScreenS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void open(ServerPlayer player, Kind kind, BlockPos pos) {
        PacketDistributor.sendToPlayer(player, new MinistryScreenS2CPayload(kind, pos));
    }
}
