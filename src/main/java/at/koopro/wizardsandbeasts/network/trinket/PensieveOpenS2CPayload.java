package at.koopro.wizardsandbeasts.network.trinket;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.memory.MemoryEntry;
import at.koopro.wizardsandbeasts.memory.MemoryType;
import at.koopro.wizardsandbeasts.memory.PensieveService;
import at.koopro.wizardsandbeasts.memory.PlayerMemoryData;
import at.koopro.wizardsandbeasts.network.PacketCodecUtils;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * What a Pensieve shows its owner, sent when they open it and again after each thing they do there. The memories live
 * only in the server-side {@code MEMORIES} attachment; this is a snapshot, not a continuous sync.
 *
 * @param patronus   key of the memory held on to for the Patronus, or empty.
 * @param emptyVials how many empty memory vials they carry.
 * @param selected   key of the memory to show in the basin, or empty for whichever the screen likes.
 */
public record PensieveOpenS2CPayload(List<MemoryEntry> memories, String patronus, int emptyVials, String selected)
        implements CustomPacketPayload {

    public static final int MAX_MEMORIES = 256;
    private static final int MAX_WITNESSES = 8;

    public static final Type<PensieveOpenS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "pensieve_open"));

    public static final StreamCodec<ByteBuf, PensieveOpenS2CPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public PensieveOpenS2CPayload decode(ByteBuf buf) {
            List<MemoryEntry> entries = PacketCodecUtils.readList(buf, MAX_MEMORIES, "pensieve-memories",
                    PensieveOpenS2CPayload::readEntry);
            return new PensieveOpenS2CPayload(entries, PacketCodecUtils.readString(buf),
                    PacketCodecUtils.clampNonNegative(buf.readInt()), PacketCodecUtils.readString(buf));
        }

        @Override
        public void encode(ByteBuf buf, PensieveOpenS2CPayload pkt) {
            PacketCodecUtils.writeList(buf, pkt.memories, MAX_MEMORIES, PensieveOpenS2CPayload::writeEntry);
            PacketCodecUtils.writeString(buf, pkt.patronus);
            buf.writeInt(pkt.emptyVials);
            PacketCodecUtils.writeString(buf, pkt.selected);
        }
    };

    private static MemoryEntry readEntry(ByteBuf buf) {
        MemoryType type = PacketCodecUtils.readEnum(buf, MemoryType.values(), "memory-type");
        float intensity = Math.max(0f, Math.min(1f, buf.readFloat()));
        String source = PacketCodecUtils.readString(buf);
        long created = buf.readLong();
        String place = PacketCodecUtils.readString(buf);
        long dayTime = buf.readLong();
        List<String> witnesses = PacketCodecUtils.readList(buf, MAX_WITNESSES, "memory-witnesses",
                PacketCodecUtils::readString);
        String subject = PacketCodecUtils.readString(buf);
        boolean inBasin = buf.readBoolean();
        return new MemoryEntry(type, intensity, source, created, place, dayTime, witnesses, subject, inBasin,
                PacketCodecUtils.readString(buf));
    }

    private static void writeEntry(ByteBuf buf, MemoryEntry entry) {
        buf.writeByte(entry.type().ordinal());
        buf.writeFloat(entry.intensity());
        PacketCodecUtils.writeString(buf, entry.source());
        buf.writeLong(entry.createdGameTime());
        PacketCodecUtils.writeString(buf, entry.place());
        buf.writeLong(entry.dayTime());
        PacketCodecUtils.writeList(buf, entry.witnesses(), MAX_WITNESSES, PacketCodecUtils::writeString);
        PacketCodecUtils.writeString(buf, entry.subject());
        buf.writeBoolean(entry.inBasin());
        PacketCodecUtils.writeString(buf, entry.from());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Opens the player's Pensieve. */
    public static void open(ServerPlayer player) {
        open(player, "");
    }

    /** Opens the player's Pensieve, or shows an open one its new state, with this memory in the basin. */
    public static void open(ServerPlayer player, String selected) {
        PlayerMemoryData data = player.getData(ModAttachments.MEMORIES.get());
        List<MemoryEntry> all = data.memories();
        // The newest ones, if an old save holds more than a packet carries.
        List<MemoryEntry> newest = new ArrayList<>(all.subList(Math.max(0, all.size() - MAX_MEMORIES), all.size()));
        PacketDistributor.sendToPlayer(player,
                new PensieveOpenS2CPayload(newest, data.patronus(), PensieveService.emptyVials(player), selected));
    }
}
