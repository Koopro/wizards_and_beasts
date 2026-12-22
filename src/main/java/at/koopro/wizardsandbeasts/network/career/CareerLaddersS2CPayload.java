package at.koopro.wizardsandbeasts.network.career;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.career.Profession;
import at.koopro.wizardsandbeasts.career.track.CareerLadder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

import java.util.HashMap;
import java.util.Map;

/** S→C: the ranks and wages of every career track, for the career leaflets. Sent on joining and after a reload. */
@NullMarked
public record CareerLaddersS2CPayload(Map<Profession, CareerLadder> ladders) implements CustomPacketPayload {

    public static final Type<CareerLaddersS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "career_ladders"));

    private static final StreamCodec<ByteBuf, Profession> PROFESSION = ByteBufCodecs.idMapper(
            ordinal -> Profession.values()[Math.floorMod(ordinal, Profession.values().length)], Profession::ordinal);

    public static final StreamCodec<ByteBuf, CareerLaddersS2CPayload> STREAM_CODEC =
            ByteBufCodecs.<ByteBuf, Profession, CareerLadder, Map<Profession, CareerLadder>>map(
                    HashMap::new, PROFESSION, CareerLadder.STREAM_CODEC, Profession.values().length)
                    .map(CareerLaddersS2CPayload::new, CareerLaddersS2CPayload::ladders);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
