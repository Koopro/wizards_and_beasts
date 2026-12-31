package at.koopro.wizardsandbeasts.network.azkaban;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSentences;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * Tells a prisoner's own client which door they are locked behind, or that they are behind none. The server decides what
 * a hand on it does; the client only has to know not to swing it open before the answer comes.
 *
 * @param door lower half of the door
 */
@NullMarked
public record AzkabanCellSyncPayload(Optional<BlockPos> door) implements CustomPacketPayload {

    public static final Type<AzkabanCellSyncPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "azkaban_cell_sync"));

    public static final StreamCodec<ByteBuf, AzkabanCellSyncPayload> STREAM_CODEC =
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC).map(AzkabanCellSyncPayload::new, AzkabanCellSyncPayload::door);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void syncToPlayer(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player,
                new AzkabanCellSyncPayload(Optional.ofNullable(AzkabanSentences.lockedDoor(player))));
    }
}
