package at.koopro.wizardsandbeasts.tent;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What can be seen through a tent's entrance: the blocks on the far side and the light on them, as the server has them.
 * The client owns no part of the other place, so it is sent this picture of it.
 *
 * @param dimension where the viewer is
 * @param passage   the doorway, from the viewer's side
 * @param min       the box's lowest corner, in the far place
 * @param palette   block states, as registry ids; the first is air
 * @param cells     one palette index a block, x fastest, then z, then y
 * @param light     sky light in the high half of each byte, block light in the low half
 * @param fittings what signs, banners and the like show, by the number of their cell
 * @param darken    how far the sky over there is darkened, 0 at noon to 11 at night; -1 when no sky is to be seen
 */
@NullMarked
public record TentView(ResourceKey<Level> dimension, TentPassage passage, BlockPos min, int sizeX, int sizeY, int sizeZ,
                       int[] palette, byte[] cells, byte[] light, Int2ObjectMap<CompoundTag> fittings,
                       Holder<Biome> biome, int darken)
        implements CustomPacketPayload {

    public static final Type<TentView> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "tent_view"));
    private static final int MAX_CELLS = 1 << 15;
    /** About what the lanterns give the middle of the room. */
    private static final byte LAMPLIGHT = 12;
    private static final int MAX_PALETTE = 256;
    private static final int MAX_FITTINGS = 64;
    private static final StreamCodec<RegistryFriendlyByteBuf, Holder<Biome>> BIOME = ByteBufCodecs.holderRegistry(Registries.BIOME);

    /** How far out one sees from inside. */
    private static final int OUT_ASIDE = 15;
    public static final int OUT_DEEP = 28;
    private static final int OUT_BELOW = 5;
    private static final int OUT_ABOVE = 12;

    public static final StreamCodec<RegistryFriendlyByteBuf, TentView> STREAM_CODEC =
            StreamCodec.of((buf, view) -> view.write(buf), TentView::read);

    /** The room, as seen from in front of the tent. */
    public static TentView ofRoom(ServerLevel realm, TentRecord tent) {
        BlockPos corner = TentRoom.corner(tent.slot());
        return take(realm, tent.dimension(), tent.inward(), corner.offset(TentRoom.WEST, 0, TentRoom.FRONT + 1),
                TentRoom.EAST - TentRoom.WEST + 1, TentRoom.HIGH, TentRoom.DEEP - 1, false);
    }

    /** The country in front of the tent, as seen from the room. */
    static TentView ofOutside(ServerLevel outside, ResourceKey<Level> realm, TentRecord tent) {
        Direction out = tent.facing();
        Direction side = out.getClockWise();
        BlockPos near = tent.pos().relative(out).relative(side, -OUT_ASIDE).below(OUT_BELOW);
        BlockPos far = tent.pos().relative(out, OUT_DEEP).relative(side, OUT_ASIDE).above(OUT_ABOVE);
        BlockPos min = BlockPos.min(near, far);
        BlockPos max = BlockPos.max(near, far);
        return take(outside, realm, tent.inward().back(), min, max.getX() - min.getX() + 1, max.getY() - min.getY() + 1,
                max.getZ() - min.getZ() + 1, outside.dimensionType().hasSkyLight());
    }

    private static TentView take(ServerLevel level, ResourceKey<Level> viewer, TentPassage passage, BlockPos min,
                                 int sx, int sy, int sz, boolean sky) {
        byte[] cells = new byte[sx * sy * sz];
        byte[] light = new byte[cells.length];
        List<BlockState> palette = new ArrayList<>();
        Object2IntOpenHashMap<BlockState> index = new Object2IntOpenHashMap<>();
        index.defaultReturnValue(-1);
        palette.add(Blocks.AIR.defaultBlockState());
        index.put(palette.getFirst(), 0);
        Int2ObjectMap<CompoundTag> fittings = new Int2ObjectOpenHashMap<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int i = 0;
        for (int y = 0; y < sy; y++) {
            for (int z = 0; z < sz; z++) {
                for (int x = 0; x < sx; x++, i++) {
                    at.setWithOffset(min, x, y, z);
                    BlockState state = level.getBlockState(at);
                    if (!state.isAir()) {
                        int id = index.getInt(state);
                        if (id < 0 && palette.size() < MAX_PALETTE) {
                            id = palette.size();
                            palette.add(state);
                            index.put(state, id);
                        }
                        cells[i] = (byte) Math.max(0, id);
                        if (state.hasBlockEntity() && fittings.size() < MAX_FITTINGS && level.getBlockEntity(at) instanceof BlockEntity fitting) {
                            CompoundTag tag = fitting.getUpdateTag(level.registryAccess());
                            if (!tag.isEmpty()) {
                                fittings.put(i, tag);
                            }
                        }
                    }
                    light[i] = (byte) (level.getBrightness(LightLayer.SKY, at) << 4 | level.getBrightness(LightLayer.BLOCK, at));
                }
            }
        }
        return new TentView(viewer, passage, min, sx, sy, sz, palette.stream().mapToInt(Block::getId).toArray(), cells, light, fittings,
                level.getBiome(BlockPos.containing(passage.there())), sky ? level.getSkyDarken() : -1);
    }

    /** The same country under the sky as it is now. */
    TentView under(int skyDarken) {
        return darken < 0 || darken == skyDarken ? this
                : new TentView(dimension, passage, min, sizeX, sizeY, sizeZ, palette, cells, light, fittings, biome, skyDarken);
    }

    public BlockState stateAt(int x, int y, int z) {
        return x < 0 || y < 0 || z < 0 || x >= sizeX || y >= sizeY || z >= sizeZ ? Blocks.AIR.defaultBlockState()
                : Block.stateById(palette[cells[index(x, y, z)] & 0xFF]);
    }

    public int index(int x, int y, int z) {
        return (y * sizeZ + z) * sizeX + x;
    }

    /** Whether any lamp shines in it. */
    public boolean lit() {
        for (byte packed : light) {
            if ((packed & 15) > 0) {
                return true;
            }
        }
        return false;
    }

    /** Whether a lamp hangs in it that does not shine: each room of a flat has a chunk of its own to be lit in. */
    public boolean waitsForLight() {
        for (int i = 0; i < cells.length; i++) {
            if (cells[i] != 0 && (light[i] & 15) == 0 && Block.stateById(palette[cells[i] & 255]).getLightEmission() > 0) {
                return true;
            }
        }
        return false;
    }

    /** With an even lamplight, for the moment after furnishing in which the lanterns hang but do not shine yet. */
    TentView untilLit() {
        if (!waitsForLight()) {
            return this;
        }
        byte[] even = new byte[light.length];
        Arrays.fill(even, LAMPLIGHT);
        return new TentView(dimension, passage, min, sizeX, sizeY, sizeZ, palette, cells, even, fittings, biome, darken);
    }

    /** Equal for two pictures that look the same. */
    int fingerprint() {
        int hash = Arrays.hashCode(palette);
        hash = hash * 31 + Arrays.hashCode(cells);
        hash = hash * 31 + Arrays.hashCode(light);
        hash = hash * 31 + fittings.hashCode();
        return hash * 31 * 31 + darken * 31 + passage.hashCode();
    }

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceKey(dimension);
        writeEnd(buf, passage.here(), passage.into());
        writeEnd(buf, passage.there(), passage.thereInto());
        buf.writeBlockPos(min);
        buf.writeByte(sizeX);
        buf.writeByte(sizeY);
        buf.writeByte(sizeZ);
        buf.writeVarIntArray(palette);
        buf.writeByteArray(cells);
        buf.writeByteArray(light);
        buf.writeVarInt(fittings.size());
        fittings.int2ObjectEntrySet().forEach(fitting -> {
            buf.writeVarInt(fitting.getIntKey());
            buf.writeNbt(fitting.getValue());
        });
        BIOME.encode(buf, biome);
        buf.writeByte(darken);
    }

    private static TentView read(RegistryFriendlyByteBuf buf) {
        ResourceKey<Level> dimension = buf.readResourceKey(Registries.DIMENSION);
        TentPassage passage = new TentPassage(readVec(buf), Direction.from2DDataValue(buf.readByte()),
                readVec(buf), Direction.from2DDataValue(buf.readByte()));
        BlockPos min = buf.readBlockPos();
        int sx = buf.readUnsignedByte();
        int sy = buf.readUnsignedByte();
        int sz = buf.readUnsignedByte();
        int[] palette = buf.readVarIntArray(MAX_PALETTE);
        byte[] cells = buf.readByteArray(MAX_CELLS);
        byte[] light = buf.readByteArray(MAX_CELLS);
        if (cells.length != sx * sy * sz || light.length != cells.length) {
            throw new io.netty.handler.codec.DecoderException("Tent view of " + sx + "x" + sy + "x" + sz + " carries "
                    + cells.length + " blocks and " + light.length + " lights");
        }
        Int2ObjectMap<CompoundTag> fittings = new Int2ObjectOpenHashMap<>();
        for (int left = Math.min(MAX_FITTINGS, buf.readVarInt()); left > 0; left--) {
            int cell = buf.readVarInt();
            CompoundTag tag = buf.readNbt();
            if (tag != null) {
                fittings.put(cell, tag);
            }
        }
        return new TentView(dimension, passage, min, sx, sy, sz, palette, cells, light, fittings, BIOME.decode(buf), buf.readByte());
    }

    private static void writeEnd(RegistryFriendlyByteBuf buf, Vec3 at, Direction into) {
        buf.writeDouble(at.x);
        buf.writeDouble(at.y);
        buf.writeDouble(at.z);
        buf.writeByte(into.get2DDataValue());
    }

    private static Vec3 readVec(RegistryFriendlyByteBuf buf) {
        return new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
