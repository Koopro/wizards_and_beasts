package at.koopro.wizardsandbeasts.network.ministry;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.ministry.building.MinistryLifts;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jspecify.annotations.NullMarked;

/** A button pressed in a Ministry lift. Which cage it was is where the player stands, not what the packet says. */
@NullMarked
public record LiftCallC2SPayload(int level) implements CustomPacketPayload {

    public static final Type<LiftCallC2SPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "lift_call_c2s"));

    public static final StreamCodec<ByteBuf, LiftCallC2SPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LiftCallC2SPayload::level, LiftCallC2SPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(LiftCallC2SPayload packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                MinistryLifts.call(player, packet.level);
            }
        });
    }
}
