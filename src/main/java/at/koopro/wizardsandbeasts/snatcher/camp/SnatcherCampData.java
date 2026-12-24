package at.koopro.wizardsandbeasts.snatcher.camp;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What one dimension remembers of its Snatcher camps: where each stands and from which seed it was drawn, until when
 * its gang carries nobody off, and who is their prisoner. Saved, so a prisoner who logs out is one when they return.
 */
@NullMarked
public final class SnatcherCampData extends SavedData {

    /** @param origin the drawing's (0, 0, 0); it is also the camp's name */
    public record Camp(BlockPos origin, long seed, long quietUntil) {
        static final Codec<Camp> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("origin").forGetter(Camp::origin),
                Codec.LONG.fieldOf("seed").forGetter(Camp::seed),
                Codec.LONG.optionalFieldOf("quiet_until", 0L).forGetter(Camp::quietUntil)
        ).apply(i, Camp::new));
    }

    /** @param seen whether the gang knows they are out of the cage */
    public record Captive(UUID player, BlockPos camp, boolean seen) {
        static final Codec<Captive> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("player").forGetter(Captive::player),
                BlockPos.CODEC.fieldOf("camp").forGetter(Captive::camp),
                Codec.BOOL.optionalFieldOf("seen", false).forGetter(Captive::seen)
        ).apply(i, Captive::new));
    }

    public static final SavedDataType<SnatcherCampData> TYPE = new SavedDataType<>(
            WizardsAndBeastsMod.MODID + "_snatcher_camps",
            SnatcherCampData::new,
            RecordCodecBuilder.create(i -> i.group(
                    Camp.CODEC.listOf().optionalFieldOf("camps", List.of()).forGetter(d -> List.copyOf(d.camps.values())),
                    Captive.CODEC.listOf().optionalFieldOf("captives", List.of())
                            .forGetter(d -> List.copyOf(d.captives.values()))
            ).apply(i, SnatcherCampData::new)));

    private final Map<BlockPos, Camp> camps = new LinkedHashMap<>();
    private final Map<UUID, Captive> captives = new HashMap<>();

    public SnatcherCampData() {}

    private SnatcherCampData(List<Camp> camps, List<Captive> captives) {
        camps.forEach(camp -> this.camps.put(camp.origin(), camp));
        captives.forEach(captive -> this.captives.put(captive.player(), captive));
    }

    public static SnatcherCampData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public void remember(BlockPos origin, long seed) {
        BlockPos at = origin.immutable();
        if (camps.putIfAbsent(at, new Camp(at, seed, 0L)) == null) {
            setDirty();
        }
    }

    /** Takes a camp off the record, with whoever it held. */
    public void forget(BlockPos origin) {
        if (camps.remove(origin) != null) {
            captives.values().removeIf(captive -> captive.camp().equals(origin));
            setDirty();
        }
    }

    public @Nullable Camp camp(@Nullable BlockPos origin) {
        return origin == null ? null : camps.get(origin);
    }

    public Collection<Camp> camps() {
        return List.copyOf(camps.values());
    }

    public void quiet(BlockPos origin, long until) {
        Camp camp = camps.get(origin);
        if (camp != null) {
            camps.put(camp.origin(), new Camp(camp.origin(), camp.seed(), until));
            setDirty();
        }
    }

    public @Nullable Captive captive(UUID player) {
        return captives.isEmpty() ? null : captives.get(player);
    }

    public void hold(UUID player, BlockPos camp, boolean seen) {
        Captive captive = new Captive(player, camp, seen);
        if (!captive.equals(captives.put(player, captive))) {
            setDirty();
        }
    }

    public @Nullable Captive release(UUID player) {
        Captive captive = captives.remove(player);
        if (captive != null) {
            setDirty();
        }
        return captive;
    }
}
