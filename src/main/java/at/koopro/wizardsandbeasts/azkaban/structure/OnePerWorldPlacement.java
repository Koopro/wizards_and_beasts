package at.koopro.wizardsandbeasts.azkaban.structure;

import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stronghold-style placement that generates <em>exactly one</em> structure per
 * world, pinned to a target biome.
 *
 * <p>The single target chunk is derived deterministically from the level seed
 * and {@code salt}: a random angle plus a random radius inside the
 * {@code [min_chunk_radius, max_chunk_radius]} band picks a candidate point,
 * which is then snapped to the nearest {@code target_biomes} match via
 * {@link net.minecraft.world.level.biome.BiomeSource#findBiomeHorizontal}. Up
 * to {@value #ATTEMPTS} candidates are tried, so a world with any ocean at all
 * is effectively guaranteed a hit. A candidate inside the {@code exclusion_zone}
 * is passed over. The result is cached per level seed —
 * {@code /locate structure} checks this cached target through the shared locator hook.
 *
 * <p>A placement may carry a {@code near_spawn} band as well: in a world that was made since the band existed
 * ({@link NearSpawnWorlds}) the point is picked that far from where the world's spawn is sought instead. An older world
 * keeps the first band, so the one structure it has never moves and is never built twice.
 *
 * <p>Requires the {@code ChunkGeneratorStructureState.biomeSource} access
 * transformer (see {@code META-INF/accesstransformer.cfg}).
 */
public final class OnePerWorldPlacement extends StructurePlacement {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Block radius handed to findBiomeHorizontal around each candidate point. */
    private static final int BIOME_SNAP_RADIUS = 256;
    /** Candidate points tried near the spawn. Cheap ones: each is looked at where it lies, and nothing is searched. */
    private static final int NEAR_ATTEMPTS = 512;
    /** How far to every side of the chunk's corner the ground must fit: a start piece turns about that corner. */
    private static final int NEAR_FOOTPRINT = 12;
    /** Sample at sea level so the multi-noise sampler returns surface biomes, not cave biomes. */
    private static final int SAMPLE_Y = 64;
    /** Candidate points tried before giving up (DFU codec chain is full at 8 fields, so not data-driven). */
    private static final int ATTEMPTS = 64;

    public static final MapCodec<OnePerWorldPlacement> CODEC = RecordCodecBuilder.mapCodec(instance ->
            placementCodec(instance).and(instance.group(
                    RegistryCodecs.homogeneousList(Registries.BIOME)
                            .fieldOf("target_biomes").forGetter((OnePerWorldPlacement p) -> p.targetBiomes),
                    Band.CODEC.forGetter((OnePerWorldPlacement p) -> p.band),
                    Band.CODEC.codec()
                            .optionalFieldOf("near_spawn").forGetter((OnePerWorldPlacement p) -> p.nearSpawn)
            )).apply(instance, OnePerWorldPlacement::new));

    private final HolderSet<Biome> targetBiomes;
    private final Band band;
    private final Optional<Band> nearSpawn;
    /** Whether this world is young enough for {@link #nearSpawn}; said once, before anything asks for the target. */
    private volatile boolean useNearSpawn;

    /** Target chunk per level seed. Placement instances live for a datapack-load. */
    private final Map<Long, ChunkPos> targetBySeed = new ConcurrentHashMap<>();

    public OnePerWorldPlacement(@NonNull Vec3i locateOffset,
                                @NonNull FrequencyReductionMethod frequencyReductionMethod,
                                float frequency,
                                int salt,
                                @NonNull Optional<ExclusionZone> exclusionZone,
                                @NonNull HolderSet<Biome> targetBiomes,
                                @NonNull Band band,
                                @NonNull Optional<Band> nearSpawn) {
        super(locateOffset, frequencyReductionMethod, frequency, salt, exclusionZone);
        this.targetBiomes = targetBiomes;
        this.band = band;
        this.nearSpawn = nearSpawn;
    }

    /** How far out, in chunks, the point is picked. */
    public record Band(int min, int max) {
        static final MapCodec<Band> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.POSITIVE_INT.fieldOf("min_chunk_radius").forGetter(Band::min),
                ExtraCodecs.POSITIVE_INT.fieldOf("max_chunk_radius").forGetter(Band::max)
        ).apply(instance, Band::new));

        public Band {
            max = Math.max(max, min);
        }

        int pick(RandomSource random) {
            return min + random.nextInt(max - min + 1);
        }
    }

    public @NonNull Optional<Band> nearSpawn() {
        return nearSpawn;
    }

    /** Says whether this world uses the {@code near_spawn} band; forgets a target worked out under the other one. */
    public void useNearSpawn(boolean use) {
        if (use != useNearSpawn) {
            useNearSpawn = use;
            targetBySeed.clear();
        }
    }

    @Override
    protected boolean isPlacementChunk(@NonNull ChunkGeneratorStructureState state, int chunkX, int chunkZ) {
        ChunkPos target = targetBySeed.computeIfAbsent(state.getLevelSeed(), seed -> computeTarget(state, seed));
        return target.x == chunkX && target.z == chunkZ;
    }

    /**
     * The one chunk this placement puts its structure in, for this world. Vanilla's placement scan skips this custom
     * type, so the shared locate hook uses this target to resolve the structure.
     */
    public @NonNull ChunkPos target(@NonNull ChunkGeneratorStructureState state) {
        return targetBySeed.computeIfAbsent(state.getLevelSeed(), seed -> computeTarget(state, seed));
    }

    private ChunkPos computeTarget(ChunkGeneratorStructureState state, long seed) {
        if (useNearSpawn && nearSpawn.isPresent()) {
            ChunkPos near = computeNearSpawn(state, seed, nearSpawn.get());
            if (near != null) {
                return near;
            }
            LOGGER.info("[WizardsAndBeasts] no fitting ground near the spawn for salt {}, looking farther out", salt());
        }
        RandomSource random = RandomSource.create(seed ^ (long) salt());
        ChunkPos fallback = null;

        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            int radius = band.pick(random);
            int blockX = (int) Math.round(Math.cos(angle) * radius) * 16 + 8;
            int blockZ = (int) Math.round(Math.sin(angle) * radius) * 16 + 8;
            if (fallback == null) {
                fallback = new ChunkPos(blockX >> 4, blockZ >> 4);
            }

            Pair<BlockPos, Holder<Biome>> hit = state.biomeSource.findBiomeHorizontal(
                    blockX, SAMPLE_Y, blockZ, BIOME_SNAP_RADIUS,
                    targetBiomes::contains, random, state.randomState().sampler());
            if (hit != null) {
                ChunkPos found = new ChunkPos(hit.getFirst());
                if (!isTooCloseToExcluded(state, found)) {
                    return found;
                }
            }
        }

        LOGGER.warn("[WizardsAndBeasts] OnePerWorldPlacement found no target biome in {} attempts "
                + "(seed {}, salt {}); falling back to an unsnapped position — the structure's own "
                + "biome check may reject it.", ATTEMPTS, seed, salt());
        return fallback;
    }

    /**
     * A chunk within {@code near} of the point where vanilla starts looking for this world's spawn, or null when no
     * candidate stands wholly in the target biomes. All of the footprint is asked for, because the structure checks its
     * biome at the middle of the piece, which may lie to any side of the corner, and is not built when that one fails. The spawn itself is settled only after the first chunks exist, and
     * those already ask for this target; it lies at most a few chunks from that point.
     */
    private @Nullable ChunkPos computeNearSpawn(ChunkGeneratorStructureState state, long seed, Band near) {
        RandomSource random = RandomSource.create(seed ^ (long) salt());
        ChunkPos centre = new ChunkPos(state.randomState().sampler().findSpawnPosition());
        for (int attempt = 0; attempt < NEAR_ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            int radius = near.pick(random);
            ChunkPos chunk = new ChunkPos(centre.x + (int) Math.round(Math.cos(angle) * radius),
                    centre.z + (int) Math.round(Math.sin(angle) * radius));
            if (standsInTargetBiomes(state, chunk) && !isTooCloseToExcluded(state, chunk)) {
                return chunk;
            }
        }
        return null;
    }

    private boolean standsInTargetBiomes(ChunkGeneratorStructureState state, ChunkPos chunk) {
        for (int dx = -NEAR_FOOTPRINT; dx <= NEAR_FOOTPRINT; dx += NEAR_FOOTPRINT) {
            for (int dz = -NEAR_FOOTPRINT; dz <= NEAR_FOOTPRINT; dz += NEAR_FOOTPRINT) {
                if (!targetBiomes.contains(state.biomeSource.getNoiseBiome(
                        QuartPos.fromBlock(chunk.getMinBlockX() + dx), QuartPos.fromBlock(SAMPLE_Y),
                        QuartPos.fromBlock(chunk.getMinBlockZ() + dz), state.randomState().sampler()))) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Vanilla would refuse a chunk inside the {@code exclusion_zone} later on; with one target per world that would
     * mean no structure at all, so the search has to walk on to a free one.
     */
    @SuppressWarnings("deprecation")
    private boolean isTooCloseToExcluded(ChunkGeneratorStructureState state, ChunkPos chunk) {
        return exclusionZone()
                .map(zone -> state.hasStructureChunkInRange(zone.otherSet(), chunk.x, chunk.z, zone.chunkCount()))
                .orElse(false);
    }

    @Override
    public @NonNull StructurePlacementType<?> type() {
        return AzkabanStructures.ONE_PER_WORLD_PLACEMENT.get();
    }
}
