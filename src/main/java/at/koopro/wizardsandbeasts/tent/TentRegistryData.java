package at.koopro.wizardsandbeasts.tent;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Every tent of the world and the room that belongs to it. */
@NullMarked
public final class TentRegistryData extends SavedData {

    public static final SavedDataType<TentRegistryData> TYPE = new SavedDataType<>(
            WizardsAndBeastsMod.MODID + "_tents", TentRegistryData::new,
            RecordCodecBuilder.create(i -> i.group(
                    TentRecord.CODEC.listOf().optionalFieldOf("tents", List.of()).forGetter(d -> List.copyOf(d.byId.values())),
                    Codec.INT.optionalFieldOf("nextSlot", 0).forGetter(d -> d.nextSlot)
            ).apply(i, TentRegistryData::new)));

    private final Map<UUID, TentRecord> byId = new HashMap<>();
    private final Map<Integer, UUID> bySlot = new HashMap<>();
    private int nextSlot;

    public TentRegistryData() {
    }

    private TentRegistryData(List<TentRecord> tents, int nextSlot) {
        this.nextSlot = nextSlot;
        for (TentRecord tent : tents) {
            byId.put(tent.id(), tent);
            bySlot.put(tent.slot(), tent.id());
            this.nextSlot = Math.max(this.nextSlot, tent.slot() + 1);
        }
    }

    public static TentRegistryData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public @Nullable TentRecord byId(UUID id) {
        return byId.get(id);
    }

    public @Nullable TentRecord bySlot(int slot) {
        UUID id = bySlot.get(slot);
        return id == null ? null : byId.get(id);
    }

    /** The tent {@code id} now stands here; a tent not heard of yet gets the next free room. */
    public TentRecord stands(UUID id, ServerLevel level, BlockPos pos, Direction facing) {
        TentRecord known = byId.get(id);
        if (known != null && known.pos().equals(pos) && known.facing() == facing
                && known.dimension().equals(level.dimension())) {
            return known;
        }
        TentRecord now = known != null ? known.standing(level.dimension(), pos, facing)
                : new TentRecord(id, nextSlot++, level.dimension(), pos.immutable(), facing, false);
        put(now);
        return now;
    }

    void put(TentRecord tent) {
        byId.put(tent.id(), tent);
        bySlot.put(tent.slot(), tent.id());
        setDirty();
    }
}
