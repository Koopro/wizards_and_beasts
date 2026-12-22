package at.koopro.wizardsandbeasts.network.spell;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.network.PacketCodecUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

import java.util.HashMap;
import java.util.Map;

/**
 * S→C: how much practice each spell has taken today ({@code SpellPractice}), for the Magic page's "22 / 40".
 *
 * @param full  whether {@code today} is every spell practised today (login, a reset) or only the ones that changed
 * @param today spell id to practices taken today
 */
@NullMarked
public record SpellPracticeSyncS2CPayload(boolean full, Map<String, Integer> today) implements CustomPacketPayload {

    public static final Type<SpellPracticeSyncS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "spell_practice_sync"));

    public static final StreamCodec<ByteBuf, SpellPracticeSyncS2CPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SpellPracticeSyncS2CPayload decode(ByteBuf buf) {
            boolean full = buf.readBoolean();
            int count = PacketCodecUtils.readBoundedCount(buf, PacketCodecUtils.MAX_KNOWN_SPELLS, "practice-today");
            Map<String, Integer> today = new HashMap<>(Math.max(8, count));
            for (int i = 0; i < count; i++) {
                String id = PacketCodecUtils.readString(buf);
                today.put(id, PacketCodecUtils.clampNonNegative(buf.readInt()));
            }
            return new SpellPracticeSyncS2CPayload(full, today);
        }

        @Override
        public void encode(ByteBuf buf, SpellPracticeSyncS2CPayload pkt) {
            buf.writeBoolean(pkt.full());
            buf.writeInt(pkt.today().size());
            for (Map.Entry<String, Integer> e : pkt.today().entrySet()) {
                PacketCodecUtils.writeString(buf, e.getKey());
                buf.writeInt(e.getValue());
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
