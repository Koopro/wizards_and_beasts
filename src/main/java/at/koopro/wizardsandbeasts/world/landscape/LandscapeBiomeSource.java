package at.koopro.wizardsandbeasts.world.landscape;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;

import java.util.stream.Stream;

/** Another biome source, usually vanilla's, with the landscapes' own biomes laid over it where their land lies. */
public final class LandscapeBiomeSource extends BiomeSource {

    public static final MapCodec<LandscapeBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BiomeSource.CODEC.fieldOf("base").forGetter(source -> source.base),
            Biome.CODEC.fieldOf("sea_cliffs").forGetter(source -> source.seaCliffs)
    ).apply(instance, LandscapeBiomeSource::new));

    private final BiomeSource base;
    private final Holder<Biome> seaCliffs;

    public LandscapeBiomeSource(BiomeSource base, Holder<Biome> seaCliffs) {
        this.base = base;
        this.seaCliffs = seaCliffs;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.concat(base.possibleBiomes().stream(), Stream.of(seaCliffs));
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        Holder<Biome> biome = base.getNoiseBiome(quartX, quartY, quartZ, sampler);
        Landscape landscape = Landscape.of(sampler.continentalness());
        if (landscape == null) {
            return biome;
        }
        CliffColumn column = landscape.column(QuartPos.toBlock(quartX), QuartPos.toBlock(quartZ));
        double ragged = 0.08 * LandNoise.at(column.noiseX() / 35, column.noiseZ() / 35);
        // All of the raised land is ours, flanks included: no village or shop of the plains belongs on a slope like that.
        // Water, beaches and the biomes of the deep keep to vanilla.
        return column.share() < 0.25 + ragged || wet(biome, column) || deep(biome) ? biome : seaCliffs;
    }

    private static boolean wet(Holder<Biome> biome, CliffColumn column) {
        return biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER)
                || biome.is(BiomeTags.IS_BEACH) && (column.inland() < 0 || column.top() < CliffColumn.SEA + 12);
    }

    private static boolean deep(Holder<Biome> biome) {
        return biome.is(Biomes.DEEP_DARK) || biome.is(Biomes.DRIPSTONE_CAVES) || biome.is(Biomes.LUSH_CAVES);
    }
}
