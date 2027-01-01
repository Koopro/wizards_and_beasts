package at.koopro.wizardsandbeasts.network.story;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.network.ClientPayloadHandlers;
import at.koopro.wizardsandbeasts.world.story.OldTrace;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jspecify.annotations.NullMarked;

/** Server to everyone close by: what Appare Vestigium shows at an old place. The client draws it out of gold dust. */
@NullMarked
public record OldTraceS2CPayload(BlockPos mark, Direction facing, OldTrace trace) implements CustomPacketPayload {

    public static final Type<OldTraceS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "old_trace"));

    public static final StreamCodec<ByteBuf, OldTraceS2CPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, OldTraceS2CPayload::mark,
            Direction.STREAM_CODEC, OldTraceS2CPayload::facing,
            ByteBufCodecs.fromCodec(OldTrace.CODEC), OldTraceS2CPayload::trace,
            OldTraceS2CPayload::new);

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, STREAM_CODEC, ClientPayloadHandlers::handleOldTrace);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
