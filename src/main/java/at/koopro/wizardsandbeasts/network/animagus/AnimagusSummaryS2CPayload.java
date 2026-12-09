package at.koopro.wizardsandbeasts.network.animagus;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

/**
 * What a player's own sheet and HUD show of their Animagus life (heritage remake P6): ritual stage and its clocks,
 * their animal and coat, the register, practice and holds. Sent to that player only, when it changes.
 */
@NullMarked
public record AnimagusSummaryS2CPayload(String stage, int leafDaysLeft, int recitals, boolean heartbeat,
                                        int dewDaysLeft, String form, String coat, boolean unlocked,
                                        boolean registered, int changes, int lockTicksLeft, boolean animalMind,
                                        boolean mishap) implements CustomPacketPayload {

    public static final AnimagusSummaryS2CPayload EMPTY =
            new AnimagusSummaryS2CPayload("none", 0, 0, false, -1, "", "", false, false, 0, 0, false, false);

    public static final Type<AnimagusSummaryS2CPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "animagus_summary"));

    public static final StreamCodec<ByteBuf, AnimagusSummaryS2CPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, p.stage);
                ByteBufCodecs.VAR_INT.encode(buf, p.leafDaysLeft);
                ByteBufCodecs.VAR_INT.encode(buf, p.recitals);
                ByteBufCodecs.BOOL.encode(buf, p.heartbeat);
                ByteBufCodecs.INT.encode(buf, p.dewDaysLeft);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.form);
                ByteBufCodecs.STRING_UTF8.encode(buf, p.coat);
                ByteBufCodecs.BOOL.encode(buf, p.unlocked);
                ByteBufCodecs.BOOL.encode(buf, p.registered);
                ByteBufCodecs.VAR_INT.encode(buf, p.changes);
                ByteBufCodecs.VAR_INT.encode(buf, p.lockTicksLeft);
                ByteBufCodecs.BOOL.encode(buf, p.animalMind);
                ByteBufCodecs.BOOL.encode(buf, p.mishap);
            },
            buf -> new AnimagusSummaryS2CPayload(
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.BOOL.decode(buf), ByteBufCodecs.INT.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf), ByteBufCodecs.BOOL.decode(buf), ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.BOOL.decode(buf), ByteBufCodecs.BOOL.decode(buf)));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
