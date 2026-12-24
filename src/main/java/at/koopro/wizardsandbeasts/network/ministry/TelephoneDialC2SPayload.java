package at.koopro.wizardsandbeasts.network.ministry;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.ministry.building.MinistryBuilding;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jspecify.annotations.NullMarked;

/** A number dialled in the telephone box. {@link MinistryBuilding#dial} checks the box, the reach and the number. */
@NullMarked
public record TelephoneDialC2SPayload(BlockPos box, String digits) implements CustomPacketPayload {

    public static final Type<TelephoneDialC2SPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "telephone_dial_c2s"));

    public static final StreamCodec<ByteBuf, TelephoneDialC2SPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, TelephoneDialC2SPayload::box,
            ByteBufCodecs.stringUtf8(16), TelephoneDialC2SPayload::digits,
            TelephoneDialC2SPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(TelephoneDialC2SPayload packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) {
                MinistryBuilding.dial(player, packet.box, packet.digits);
            }
        });
    }
}
