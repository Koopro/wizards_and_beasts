package at.koopro.wizardsandbeasts.network.travel;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.NullMarked;

/** What a rider of the Knight Bus is to see: the board closes, the road goes dark, and it is light again. */
@NullMarked
public record BusRideS2CPayload(Part part) implements CustomPacketPayload {

    public enum Part {
        /** In their seat: the conductor's board closes. */
        ABOARD,
        /** The bus moves off. */
        DARK,
        /** At a stop, theirs or the one they started from. */
        THERE
    }

    public static final Type<BusRideS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "bus_ride"));

    public static final StreamCodec<ByteBuf, BusRideS2CPayload> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
            i -> new BusRideS2CPayload(Part.values()[Math.floorMod(i, Part.values().length)]), packet -> packet.part.ordinal());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void send(ServerPlayer player, Part part) {
        PacketDistributor.sendToPlayer(player, new BusRideS2CPayload(part));
    }
}
