package at.koopro.wizardsandbeasts.ministry.building;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * What the world remembers about the Ministry: which layout its pocket was built from, and where the telephone box in
 * the street stands (the last one anybody came down in), so the way out leads back to it. Kept on the overworld.
 */
@NullMarked
public final class MinistryBuildingData extends SavedData {

    public static final SavedDataType<MinistryBuildingData> TYPE = new SavedDataType<>(
            WizardsAndBeastsMod.MODID + "_ministry_building",
            MinistryBuildingData::new,
            RecordCodecBuilder.create(instance -> instance.group(
                    Codec.INT.optionalFieldOf("built", 0).forGetter(d -> d.built),
                    GlobalPos.CODEC.optionalFieldOf("box").forGetter(d -> Optional.ofNullable(d.box)),
                    Direction.CODEC.optionalFieldOf("box_facing", Direction.SOUTH).forGetter(d -> d.boxFacing)
            ).apply(instance, (built, box, facing) -> new MinistryBuildingData(built, box.orElse(null), facing))));

    private int built;
    private @Nullable GlobalPos box;
    private Direction boxFacing = Direction.SOUTH;

    public MinistryBuildingData() {}

    private MinistryBuildingData(int built, @Nullable GlobalPos box, Direction boxFacing) {
        this.built = built;
        this.box = box;
        this.boxFacing = boxFacing;
    }

    public static MinistryBuildingData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** The layout the pocket was built at; 0 when it never was. */
    public int built() {
        return built;
    }

    public void markBuilt(int layout) {
        built = layout;
        setDirty();
    }

    /** The lower half of the telephone box in the street. */
    public @Nullable GlobalPos box() {
        return box;
    }

    public Direction boxFacing() {
        return boxFacing;
    }

    public void rememberBox(GlobalPos where, Direction facing) {
        if (!where.equals(box) || facing != boxFacing) {
            box = where;
            boxFacing = facing;
            setDirty();
        }
    }
}
