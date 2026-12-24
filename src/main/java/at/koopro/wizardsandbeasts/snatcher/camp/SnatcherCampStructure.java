package at.koopro.wizardsandbeasts.snatcher.camp;

import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.snatcher.camp.blueprint.CampBlueprint;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import org.jspecify.annotations.NullMarked;

import java.util.Arrays;
import java.util.Optional;

/**
 * A Snatcher camp in the woods: {@link CampBlueprint} set down on ground that is level enough and dry.
 *
 * <p>Generation needs the creatures (for the pens) and the spells (without them its people would only stand there); a
 * camp that was generated stays when either is switched off. Its generation step is the last one, after the trees: the
 * clearing is cut into the wood as it grew, where trees planted later would stand in the tents.
 */
@NullMarked
public final class SnatcherCampStructure extends Structure {

    public static final MapCodec<SnatcherCampStructure> CODEC = simpleCodec(SnatcherCampStructure::new);

    /** Ground that rises or falls more than this between two of the sampled spots is refused. */
    static final int MAX_RELIEF = 5;

    public SnatcherCampStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    public StructureType<?> type() {
        return SnatcherCamps.CAMP.get();
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if (!ModuleManager.isEnabled(Module.CREATURES) || !ModuleManager.isEnabled(Module.WANDS_AND_SPELLS)) {
            return Optional.empty();
        }
        ChunkPos chunk = context.chunkPos();
        ChunkGenerator generator = context.chunkGenerator();
        LevelHeightAccessor height = context.heightAccessor();
        RandomState random = context.randomState();
        int middleX = chunk.getMiddleBlockX();
        int middleZ = chunk.getMiddleBlockZ();
        // The cheap answer first: a search asks this of hundreds of chunks, and most fail on biome alone.
        if (!biomes().contains(context.biomeSource().getNoiseBiome(QuartPos.fromBlock(middleX),
                QuartPos.fromBlock(generator.getSeaLevel() + 8), QuartPos.fromBlock(middleZ), random.sampler()))) {
            return Optional.empty();
        }
        int half = CampBlueprint.SIZE / 2;
        int[] heights = new int[9];
        int next = 0;
        for (int dx = -half; dx <= half; dx += half) {
            for (int dz = -half; dz <= half; dz += half) {
                int x = middleX + dx;
                int z = middleZ + dz;
                int surface = generator.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, height, random);
                if (surface != generator.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, height, random)) {
                    return Optional.empty();
                }
                heights[next++] = surface;
            }
        }
        if (!level(heights)) {
            return Optional.empty();
        }
        BlockPos origin = new BlockPos(middleX - half, heights[heights.length / 2], middleZ - half);
        long seed = context.seed() ^ chunk.toLong() * 0x9E3779B97F4A7C15L;
        return Optional.of(new GenerationStub(origin.offset(half, 0, half),
                builder -> builder.addPiece(new SnatcherCampPiece(origin, seed))));
    }

    /** Whether the sampled heights are close enough together; sorts them, so that the middle one is the median. */
    static boolean level(int[] heights) {
        Arrays.sort(heights);
        return heights[heights.length - 1] - heights[0] <= MAX_RELIEF;
    }
}
