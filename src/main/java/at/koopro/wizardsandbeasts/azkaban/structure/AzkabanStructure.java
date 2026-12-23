package at.koopro.wizardsandbeasts.azkaban.structure;

import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.AzkabanBlueprint;
import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import org.jspecify.annotations.NonNull;

import java.util.Optional;

/**
 * Azkaban: a bare rock in the North Sea with the three-cornered tower of the films on it, drawn afresh for each world.
 *
 * <p>The drawing itself is {@link AzkabanBlueprint}; this class only says where it stands. Its heights hang on the sea,
 * not on the ground, so the pier always ends just above the water.
 */
public final class AzkabanStructure extends Structure {

    public static final MapCodec<AzkabanStructure> CODEC = simpleCodec(AzkabanStructure::new);

    public AzkabanStructure(@NonNull StructureSettings settings) {
        super(settings);
    }

    @Override
    public @NonNull StructureType<?> type() {
        return AzkabanStructures.AZKABAN_FORTRESS.get();
    }

    /** Middle of the shaft at floor height: the point the rest of the mod calls Azkaban. */
    static BlockPos center(BlockPos origin) {
        return origin.offset(AzkabanBlueprint.CENTER_X, AzkabanBlueprint.CENTER_Y, AzkabanBlueprint.CENTER_Z);
    }

    /** The end of the pier, given the centre: where a visitor arrives. */
    public static BlockPos pier(BlockPos center) {
        return center.offset(AzkabanBlueprint.PIER_X - AzkabanBlueprint.CENTER_X,
                AzkabanBlueprint.PIER_Y - AzkabanBlueprint.CENTER_Y, AzkabanBlueprint.PIER_Z - AzkabanBlueprint.CENTER_Z);
    }

    public static BlockPos centerIn(ChunkPos chunk, int seaLevel) {
        return center(origin(chunk, seaLevel));
    }

    /** Where the drawing's (0, 0, 0) lies when the structure starts in this chunk. */
    static BlockPos origin(ChunkPos chunk, int seaLevel) {
        // The sea's surface block is one below the sea level.
        return new BlockPos(chunk.getMiddleBlockX() - AzkabanBlueprint.CENTER_X, seaLevel - 1 - Canvas.SEA,
                chunk.getMiddleBlockZ() - AzkabanBlueprint.CENTER_Z);
    }

    @Override
    protected @NonNull Optional<GenerationStub> findGenerationPoint(@NonNull GenerationContext context) {
        // Registration is always present; the AZKABAN module gates generation only.
        if (!ModuleManager.isEnabled(Module.AZKABAN)) {
            return Optional.empty();
        }
        ChunkPos chunk = context.chunkPos();
        BlockPos origin = origin(chunk, context.chunkGenerator().getSeaLevel());
        long seed = context.seed() ^ chunk.toLong() * 0x9E3779B97F4A7C15L;
        BlockPos center = center(origin);
        return Optional.of(new GenerationStub(center, builder -> builder.addPiece(new AzkabanPiece(origin, seed))));
    }
}
