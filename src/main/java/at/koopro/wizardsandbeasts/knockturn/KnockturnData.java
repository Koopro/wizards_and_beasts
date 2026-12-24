package at.koopro.wizardsandbeasts.knockturn;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.NullMarked;

import java.util.HashMap;
import java.util.Map;

/**
 * What the world remembers about Knockturn Alley: in which shift a ware there is only one of was last sold. Who stands
 * there is not kept, {@link KnockturnShifts} works it out.
 */
@NullMarked
public final class KnockturnData extends SavedData {

    public static final SavedDataType<KnockturnData> TYPE = new SavedDataType<>(
            WizardsAndBeastsMod.MODID + "_knockturn_alley",
            KnockturnData::new,
            RecordCodecBuilder.create(i -> i.group(
                    Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("sold", Map.of()).forGetter(d -> d.sold)
            ).apply(i, KnockturnData::new)));

    private final Map<String, Long> sold;

    public KnockturnData() {
        this(Map.of());
    }

    private KnockturnData(Map<String, Long> sold) {
        this.sold = new HashMap<>(sold);
    }

    public static KnockturnData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** Whether the one piece {@code desk} has in this shift is gone. */
    public boolean sold(String desk, long shift) {
        return sold.getOrDefault(desk, Long.MIN_VALUE) == shift;
    }

    public void sell(String desk, long shift) {
        sold.put(desk, shift);
        setDirty();
    }
}
