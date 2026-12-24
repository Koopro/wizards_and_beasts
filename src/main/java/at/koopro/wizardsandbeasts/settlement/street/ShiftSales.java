package at.koopro.wizardsandbeasts.settlement.street;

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
 * What the world remembers about its streets: in which shift a ware there is only one of was last sold. Who stands there
 * is not kept, {@link Shifts} works it out. The file keeps the name it had when only Knockturn Alley used it.
 */
@NullMarked
public final class ShiftSales extends SavedData {

    public static final SavedDataType<ShiftSales> TYPE = new SavedDataType<>(
            WizardsAndBeastsMod.MODID + "_knockturn_alley",
            ShiftSales::new,
            RecordCodecBuilder.create(i -> i.group(
                    Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("sold", Map.of()).forGetter(d -> d.sold)
            ).apply(i, ShiftSales::new)));

    private final Map<String, Long> sold;

    public ShiftSales() {
        this(Map.of());
    }

    private ShiftSales(Map<String, Long> sold) {
        this.sold = new HashMap<>(sold);
    }

    public static ShiftSales get(MinecraftServer server) {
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
