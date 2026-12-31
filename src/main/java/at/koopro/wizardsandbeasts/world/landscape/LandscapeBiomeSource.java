package at.koopro.wizardsandbeasts.world.landscape;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Another biome source, usually vanilla's, with the landscapes' own biomes laid over it where their land lies. */
public final class LandscapeBiomeSource extends BiomeSource {

    public static final MapCodec<LandscapeBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BiomeSource.CODEC.fieldOf("base").forGetter(source -> source.base),
            Biome.CODEC.fieldOf("sea_cliffs").forGetter(source -> source.seaCliffs),
            // Worlds made before the islands do not name their biome.
            Biome.CODEC.optionalFieldOf("rocky_isles").forGetter(source -> source.rockyIsles)
    ).apply(instance, LandscapeBiomeSource::new));

    /** Height under which the ground around the islands counts as theirs. */
    private static final int BED = 24;

    private final BiomeSource base;
    private final Holder<Biome> seaCliffs;
    private final Optional<Holder<Biome>> rockyIsles;
    /** Looked up on first use, once the tags are there. */
    private volatile @Nullable Map<ResourceKey<Biome>, Holder<Biome>> shallows;

    public LandscapeBiomeSource(BiomeSource base, Holder<Biome> seaCliffs, Optional<Holder<Biome>> rockyIsles) {
        this.base = base;
        this.seaCliffs = seaCliffs;
        this.rockyIsles = rockyIsles;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.of(base.possibleBiomes().stream(), Stream.of(seaCliffs), rockyIsles.stream()).flatMap(Function.identity());
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        Holder<Biome> biome = base.getNoiseBiome(quartX, quartY, quartZ, sampler);
        Landscape landscape = Landscape.of(sampler.continentalness());
        if (landscape == null) {
            return biome;
        }
        int x = QuartPos.toBlock(quartX);
        int z = QuartPos.toBlock(quartZ);
        if (biome.is(BiomeTags.IS_OCEAN)) {
            // Under the sea bed too: the biome there decides about caves, and the ocean's would cut the islands up.
            if (QuartPos.toBlock(quartY) < BED && landscape.shoal(x, z)) {
                return rockyIsles.orElse(seaCliffs);
            }
            if (landscape.isle(x, z).ashore()) {
                return rockyIsles.orElse(seaCliffs);
            }
            return biome.is(BiomeTags.IS_DEEP_OCEAN) && landscape.shoal(x, z) ? shallow(biome) : biome;
        }
        CliffColumn column = landscape.column(x, z);
        double ragged = 0.08 * LandNoise.at(column.noiseX() / 35, column.noiseZ() / 35);
        // All of the raised land is ours, flanks included: no village or shop of the plains belongs on a slope like that.
        // Water, beaches and the biomes of the deep keep to vanilla.
        return column.share() < 0.25 + ragged || wet(biome, column) || deep(biome) ? biome : seaCliffs;
    }

    /** Azkaban and the ocean monuments want the deep; next to the islands there is no room for them. */
    private Holder<Biome> shallow(Holder<Biome> deep) {
        ResourceKey<Biome> key = deep.is(Biomes.DEEP_COLD_OCEAN) ? Biomes.COLD_OCEAN
                : deep.is(Biomes.DEEP_LUKEWARM_OCEAN) ? Biomes.LUKEWARM_OCEAN
                : deep.is(Biomes.DEEP_FROZEN_OCEAN) ? Biomes.FROZEN_OCEAN : Biomes.OCEAN;
        Map<ResourceKey<Biome>, Holder<Biome>> known = shallows;
        if (known == null) {
            known = base.possibleBiomes().stream().filter(biome -> biome.is(BiomeTags.IS_OCEAN))
                    .collect(Collectors.toMap(biome -> biome.unwrapKey().orElseThrow(), Function.identity()));
            shallows = known;
        }
        return known.getOrDefault(key, deep);
    }

    private static boolean wet(Holder<Biome> biome, CliffColumn column) {
        return biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER)
                || biome.is(BiomeTags.IS_BEACH) && (column.inland() < 0 || column.top() < CliffColumn.SEA + 12);
    }

    private static boolean deep(Holder<Biome> biome) {
        return biome.is(Biomes.DEEP_DARK) || biome.is(Biomes.DRIPSTONE_CAVES) || biome.is(Biomes.LUSH_CAVES);
    }
}
