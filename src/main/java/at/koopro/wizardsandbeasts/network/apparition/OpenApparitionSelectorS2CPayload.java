package at.koopro.wizardsandbeasts.network.apparition;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.apparition.charge.ApparitionRiskReadout;
import at.koopro.wizardsandbeasts.apparition.charge.Destabilization;
import at.koopro.wizardsandbeasts.apparition.splinch.SplinchResolver;
import at.koopro.wizardsandbeasts.client.apparition.state.ClientApparitionPointsState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * Server → client "open the destination selector". Sent only after the server has confirmed the player may
 * actually Apparate, so the screen never opens for someone who would just be refused.
 *
 * @param dangers what works against the player as they stand, as {@link ApparitionRiskReadout#factors} ids
 * @param margin  ticks of slack left on the release, negative when no release lands clean
 */
@NullMarked
public record OpenApparitionSelectorS2CPayload(List<String> dangers, int margin) implements CustomPacketPayload {

    public static final Type<OpenApparitionSelectorS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "open_apparition_selector"));

    public static final StreamCodec<ByteBuf, OpenApparitionSelectorS2CPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.stringUtf8(32).apply(ByteBufCodecs.list(16)), OpenApparitionSelectorS2CPayload::dangers,
                    ByteBufCodecs.VAR_INT, OpenApparitionSelectorS2CPayload::margin,
                    OpenApparitionSelectorS2CPayload::new);

    public static OpenApparitionSelectorS2CPayload of(Destabilization standing) {
        return new OpenApparitionSelectorS2CPayload(ApparitionRiskReadout.factors(standing),
                SplinchResolver.cleanMargin(standing));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenApparitionSelectorS2CPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientApparitionPointsState.openSelector(payload.dangers(), payload.margin()));
    }
}
