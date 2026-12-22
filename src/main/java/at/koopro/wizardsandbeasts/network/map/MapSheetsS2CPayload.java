package at.koopro.wizardsandbeasts.network.map;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.network.PacketCodecUtils;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * A handful of close-view sheets, in the packed form they are stored in.
 *
 * <p>The dimension travels with them so that sheets still under way when the holder steps through a portal are thrown
 * away instead of drawn into another world.
 */
public record MapSheetsS2CPayload(Identifier dimension, List<Packed> sheets) implements CustomPacketPayload {

    /** Sheets in one packet, which is also how many an open map is sent a tick. */
    public static final int MAX_SHEETS = 12;
    /** A sheet with every cell different and all its names still packs into this. */
    private static final int MAX_SHEET_BYTES = 8192;

    public record Packed(long key, byte[] bytes) {
    }

    public static final Type<MapSheetsS2CPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "map_sheets"));

    private static final Identifier OVERWORLD = Identifier.fromNamespaceAndPath("minecraft", "overworld");

    public static final StreamCodec<ByteBuf, MapSheetsS2CPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public MapSheetsS2CPayload decode(ByteBuf buf) {
            Identifier dimension = PacketCodecUtils.readIdentifier(buf, OVERWORLD);
            return new MapSheetsS2CPayload(dimension, PacketCodecUtils.readList(buf, MAX_SHEETS, "map-sheets",
                    in -> new Packed(in.readLong(), PacketCodecUtils.readBytes(in, MAX_SHEET_BYTES, "map-sheet"))));
        }

        @Override
        public void encode(ByteBuf buf, MapSheetsS2CPayload pkt) {
            PacketCodecUtils.writeIdentifier(buf, pkt.dimension);
            PacketCodecUtils.writeList(buf, pkt.sheets, MAX_SHEETS, (out, sheet) -> {
                out.writeLong(sheet.key());
                PacketCodecUtils.writeBytes(out, sheet.bytes(), MAX_SHEET_BYTES, "map-sheet");
            });
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
