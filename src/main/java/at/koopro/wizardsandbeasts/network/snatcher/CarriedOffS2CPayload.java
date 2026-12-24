package at.koopro.wizardsandbeasts.network.snatcher;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.NullMarked;

/** Snatchers have somebody: the screen goes black, and with {@code waking} it clears again. */
@NullMarked
public record CarriedOffS2CPayload(boolean waking) implements CustomPacketPayload {

    public static final Type<CarriedOffS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "carried_off"));

    public static final StreamCodec<ByteBuf, CarriedOffS2CPayload> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(CarriedOffS2CPayload::new, CarriedOffS2CPayload::waking);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void send(ServerPlayer player, boolean waking) {
        PacketDistributor.sendToPlayer(player, new CarriedOffS2CPayload(waking));
    }
}
