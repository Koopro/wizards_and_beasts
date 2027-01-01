package at.koopro.wizardsandbeasts.azkaban.data;

import net.minecraft.core.UUIDUtil;
import java.util.UUID;
import java.util.Map;
import java.util.HashMap;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.azkaban.inmate.Inmates;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

public final class AzkabanWorldData extends SavedData {

    public static final SavedDataType<AzkabanWorldData> TYPE = new SavedDataType<>(
            WizardsAndBeastsMod.MODID + "_azkaban_world",
            AzkabanWorldData::new,
            RecordCodecBuilder.create(instance -> instance.group(
                    BlockPos.CODEC.optionalFieldOf("fortress_center")
                            .forGetter(d -> Optional.ofNullable(d.fortressCenter)),
                    Codec.BOOL.optionalFieldOf("generated", false)
                            .forGetter(d -> d.generated),
                    Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).optionalFieldOf("cells", Map.of())
                            .forGetter(d -> d.cells),
                    Codec.unboundedMap(Codec.STRING.xmap(Integer::valueOf, String::valueOf), Codec.LONG)
                            .optionalFieldOf("pardons", Map.of()).forGetter(d -> d.pardons)
            ).apply(instance, (centerOpt, gen, cells, pardons) ->
                    new AzkabanWorldData(centerOpt.orElse(null), gen, cells, pardons))));

    private @Nullable BlockPos fortressCenter;
    private boolean generated;
    /** Which cell each prisoner has, online or not. */
    private final Map<UUID, Integer> cells = new HashMap<>();
    /** Cells of the prison's own people who were let go, each with the first shift it is empty in. */
    private final Map<Integer, Long> pardons = new HashMap<>();

    public AzkabanWorldData() {}

    private AzkabanWorldData(@Nullable BlockPos center, boolean generated, Map<UUID, Integer> cells,
                             Map<Integer, Long> pardons) {
        this.fortressCenter = center;
        this.generated = generated;
        this.cells.putAll(cells);
        this.pardons.putAll(pardons);
    }

    public static AzkabanWorldData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /**
     * Cached fortress center, or {@code null} if the structure has not generated
     * yet. Placement is one-per-world ({@code OnePerWorldPlacement}), so
     * {@code /locate structure} resolves the single instance deterministically.
     */
    public @Nullable BlockPos getCenter() {
        return fortressCenter;
    }

    public void setFortressCenter(@NonNull BlockPos center) {
        this.fortressCenter = center;
        this.generated = true;
        setDirty();
    }

    public boolean isGenerated() {
        return generated;
    }

    public boolean cellTakenByAnother(UUID prisoner, int cell) {
        return cells.entrySet().stream().anyMatch(entry -> entry.getValue() == cell && !entry.getKey().equals(prisoner));
    }

    /** Whether some player has {@code cell}. */
    public boolean cellTaken(int cell) {
        return cells.containsValue(cell);
    }

    /**
     * Whoever of the prison's own sat in {@code cell} in {@code week} goes free: nobody is in it from the shift
     * {@code from} to the end of that week. Too late for the week, it changes nothing.
     */
    public void pardon(int cell, long week, long from) {
        if (Inmates.week(from) == week) {
            pardons.values().removeIf(earlier -> Inmates.week(earlier) != week);
            pardons.put(cell, from);
            setDirty();
        }
    }

    /** Takes every pardon back, for scenarios that must leave the prison as they found it. */
    public void forgetPardons() {
        pardons.clear();
        setDirty();
    }

    public boolean pardoned(int cell, long shift) {
        Long from = pardons.get(cell);
        return from != null && shift >= from && Inmates.week(shift) == Inmates.week(from);
    }

    public void assignCell(UUID prisoner, int cell) {
        cells.put(prisoner, cell);
        setDirty();
    }

    public void freeCell(UUID prisoner) {
        if (cells.remove(prisoner) != null) {
            setDirty();
        }
    }
}
