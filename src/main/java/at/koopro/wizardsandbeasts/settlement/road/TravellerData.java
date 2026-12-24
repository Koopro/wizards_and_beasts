package at.koopro.wizardsandbeasts.settlement.road;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.NullMarked;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the world remembers of its travellers, for one shift and no longer: which squares they were driven from, and how
 * much of what they carry is sold. Who is on the road is not kept, {@link Road} works it out.
 */
@NullMarked
public final class TravellerData extends SavedData {

    public static final SavedDataType<TravellerData> TYPE = new SavedDataType<>(
            WizardsAndBeastsMod.MODID + "_travellers",
            TravellerData::new,
            RecordCodecBuilder.create(i -> i.group(
                    Codec.LONG.optionalFieldOf("shift", Long.MIN_VALUE).forGetter(d -> d.shift),
                    Codec.STRING.listOf().optionalFieldOf("gone", List.of()).forGetter(d -> List.copyOf(d.gone)),
                    Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("sold", Map.of()).forGetter(d -> d.sold)
            ).apply(i, TravellerData::new)));

    private long shift;
    private final Set<String> gone;
    private final Map<String, Integer> sold;

    public TravellerData() {
        this(Long.MIN_VALUE, List.of(), Map.of());
    }

    private TravellerData(long shift, List<String> gone, Map<String, Integer> sold) {
        this.shift = shift;
        this.gone = new HashSet<>(gone);
        this.sold = new HashMap<>(sold);
    }

    public static TravellerData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** Whether the traveller of {@code cell} has Disapparated for the rest of {@code now}. */
    public boolean gone(Road.Cell cell, long now) {
        return shift == now && gone.contains(cell.key());
    }

    public void leave(Road.Cell cell, long now) {
        turn(now);
        gone.add(cell.key());
        setDirty();
    }

    /** How many of {@code ware} the traveller of {@code cell} has sold in {@code now}. */
    public int sold(Road.Cell cell, String ware, long now) {
        return shift == now ? sold.getOrDefault(cell.key() + "|" + ware, 0) : 0;
    }

    public void sell(Road.Cell cell, String ware, int count, long now) {
        turn(now);
        sold.merge(cell.key() + "|" + ware, count, Integer::sum);
        setDirty();
    }

    /** Another shift, other people: nothing of the last one is kept. */
    private void turn(long now) {
        if (shift != now) {
            shift = now;
            gone.clear();
            sold.clear();
        }
    }
}
