package at.koopro.wizardsandbeasts.network.animagus;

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

/**
 * A botched Animagus (heritage remake P5e): which animal shows on them and in what colour, to them and everyone
 * tracking them. An empty form clears it.
 */
@NullMarked
public record AnimagusMishapS2CPayload(UUID player, String form, int colour) implements CustomPacketPayload {

    public static final Type<AnimagusMishapS2CPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "animagus_mishap"));

    public static final StreamCodec<ByteBuf, AnimagusMishapS2CPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, AnimagusMishapS2CPayload::player,
            ByteBufCodecs.STRING_UTF8, AnimagusMishapS2CPayload::form,
            ByteBufCodecs.INT, AnimagusMishapS2CPayload::colour,
            AnimagusMishapS2CPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void broadcast(ServerPlayer player, String form, int colour) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new AnimagusMishapS2CPayload(player.getUUID(), form, colour));
    }

    public static void tell(ServerPlayer observer, ServerPlayer target, String form, int colour) {
        PacketDistributor.sendToPlayer(observer, new AnimagusMishapS2CPayload(target.getUUID(), form, colour));
    }
}
