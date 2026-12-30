package at.koopro.wizardsandbeasts.tent;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NullMarked;

import java.util.UUID;

/**
 * One tent: which room is its own ({@code slot}), and where it stands or last stood, so whoever is inside still comes
 * out somewhere when it has been packed up. {@code built} says the room has been furnished; it is done once and never
 * again, so what players change inside stays.
 */
@NullMarked
public record TentRecord(UUID id, int slot, ResourceKey<Level> dimension, BlockPos pos, Direction facing, boolean built) {

    public static final Codec<TentRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(TentRecord::id),
            Codec.INT.fieldOf("slot").forGetter(TentRecord::slot),
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(TentRecord::dimension),
            BlockPos.CODEC.fieldOf("pos").forGetter(TentRecord::pos),
            Direction.CODEC.fieldOf("facing").forGetter(TentRecord::facing),
            Codec.BOOL.optionalFieldOf("built", false).forGetter(TentRecord::built)
    ).apply(i, TentRecord::new));

    public TentRecord standing(ResourceKey<Level> dimension, BlockPos pos, Direction facing) {
        return new TentRecord(id, slot, dimension, pos.immutable(), facing, built);
    }

    public TentRecord furnished() {
        return new TentRecord(id, slot, dimension, pos, facing, true);
    }

    /** From outside, through the entrance, into the room. */
    public TentPassage inward() {
        return new TentPassage(TentShape.threshold(pos, facing), facing.getOpposite(),
                TentRoom.threshold(slot), TentRoom.INTO);
    }
}
