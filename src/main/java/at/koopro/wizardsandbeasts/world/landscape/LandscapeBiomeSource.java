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
            // Worlds made before one of these landscapes came do not name its biome.
            Biome.CODEC.optionalFieldOf("rocky_isles").forGetter(source -> source.rockyIsles),
            Biome.CODEC.optionalFieldOf("highland_heath").forGetter(source -> source.heath),
            Biome.CODEC.optionalFieldOf("highland_pinewood").forGetter(source -> source.pinewood),
            Biome.CODEC.optionalFieldOf("gorge").forGetter(source -> source.gorge),
            Biome.CODEC.optionalFieldOf("gorge_woods").forGetter(source -> source.gorgeWoods),
            Biome.CODEC.optionalFieldOf("ancient_forest").forGetter(source -> source.ancientForest),
            Biome.CODEC.optionalFieldOf("forest_glade").forGetter(source -> source.glade),
            Biome.CODEC.optionalFieldOf("cauldron_mountain").forGetter(source -> source.mountain),
            Biome.CODEC.optionalFieldOf("hidden_valley").forGetter(source -> source.valley),
            Biome.CODEC.optionalFieldOf("underground_lake").forGetter(source -> source.lake)
    ).apply(instance, LandscapeBiomeSource::new));

    /** Height under which the ground around the islands counts as theirs. */
    private static final int BED = 24;

    private final BiomeSource base;
    private final Holder<Biome> seaCliffs;
    private final Optional<Holder<Biome>> rockyIsles;
    private final Optional<Holder<Biome>> heath;
    private final Optional<Holder<Biome>> pinewood;
    private final Optional<Holder<Biome>> gorge;
    private final Optional<Holder<Biome>> gorgeWoods;
    private final Optional<Holder<Biome>> ancientForest;
    private final Optional<Holder<Biome>> glade;
    private final Optional<Holder<Biome>> mountain;
    private final Optional<Holder<Biome>> valley;
    private final Optional<Holder<Biome>> lake;
    /** Looked up on first use, once the tags are there. */
    private volatile @Nullable Map<ResourceKey<Biome>, Holder<Biome>> shallows;

    public LandscapeBiomeSource(BiomeSource base, Holder<Biome> seaCliffs, Optional<Holder<Biome>> rockyIsles,
                                Optional<Holder<Biome>> heath, Optional<Holder<Biome>> pinewood,
                                Optional<Holder<Biome>> gorge, Optional<Holder<Biome>> gorgeWoods,
                                Optional<Holder<Biome>> ancientForest, Optional<Holder<Biome>> glade,
                                Optional<Holder<Biome>> mountain, Optional<Holder<Biome>> valley,
                                Optional<Holder<Biome>> lake) {
        this.base = base;
        this.seaCliffs = seaCliffs;
        this.rockyIsles = rockyIsles;
        this.heath = heath;
        this.pinewood = pinewood;
        this.gorge = gorge;
        this.gorgeWoods = gorgeWoods;
        this.ancientForest = ancientForest;
        this.glade = glade;
        this.mountain = mountain;
        this.valley = valley;
        this.lake = lake;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.of(base.possibleBiomes().stream(), Stream.of(seaCliffs), rockyIsles.stream(), heath.stream(), pinewood.stream(),
                        gorge.stream(), gorgeWoods.stream(), ancientForest.stream(), glade.stream(),
                mountain.stream(), valley.stream(), lake.stream())
                .flatMap(Function.identity());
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
        CavernColumn cavern = landscape.cavern(x, z);
        if (cavern.inside(QuartPos.toBlock(quartY))) {
            return lake.orElse(biome);
        }
        if (cavern.share() > 0.3 + 0.08 * LandNoise.at(cavern.noiseX() / 35, cavern.noiseZ() / 35) && !deep(biome)) {
            return (LandNoise.at(cavern.noiseX() / 55, cavern.noiseZ() / 55) > 0.12 ? heath : gorgeWoods).orElse(seaCliffs);
        }
        CauldronColumn cauldron = landscape.cauldron(x, z);
        if (cauldron.share() > 0.3 + 0.08 * LandNoise.at(cauldron.noiseX() / 35, cauldron.noiseZ() / 35) && !deep(biome)) {
            if (cauldron.valley()) {
                return valley.orElse(seaCliffs);
            }
            // Dark pines up to the tree line outside.
            return cauldron.ring() > 140 && cauldron.cleft() > 14 && cauldron.top() < 142 + 24 * LandNoise.at(cauldron.noiseX() / 40, cauldron.noiseZ() / 40)
                    ? pinewood.orElse(seaCliffs) : mountain.orElse(seaCliffs);
        }
        GlenColumn glen = landscape.glen(x, z);
        if (glen.share() > 0.3 + 0.08 * LandNoise.at(glen.noiseX() / 35, glen.noiseZ() / 35) && !deep(biome)) {
            return highland(glen);
        }
        GorgeColumn cut = landscape.gorge(x, z);
        if (cut.share() > 0.3 + 0.08 * LandNoise.at(cut.noiseX() / 35, cut.noiseZ() / 35) && !deep(biome)) {
            // No trees on the rim, the bridges and the ledges.
            return Math.abs(cut.river()) < 30 + 8 * LandNoise.at(cut.noiseX() / 30, cut.noiseZ() / 30)
                    ? gorge.orElse(seaCliffs) : gorgeWoods.orElse(seaCliffs);
        }
        ForestColumn forest = landscape.forest(x, z);
        if (forest.share() > 0.3 + 0.08 * LandNoise.at(forest.noiseX() / 35, forest.noiseZ() / 35) && !deep(biome)
                && !biome.is(BiomeTags.IS_RIVER)) {
            return forest.glade() < 0 ? glade.orElse(seaCliffs) : ancientForest.orElse(seaCliffs);
        }
        CliffColumn column = landscape.column(x, z);
        double ragged = 0.08 * LandNoise.at(column.noiseX() / 35, column.noiseZ() / 35);
        // All of the raised land is ours, flanks included: no village or shop of the plains belongs on a slope like that.
        // Water, beaches and the biomes of the deep keep to vanilla.
        return column.share() < 0.25 + ragged || wet(biome, column) || deep(biome) ? biome : seaCliffs;
    }

    /** Pines stand in groves near the water and on the low flanks, heath covers the rest. */
    private Holder<Biome> highland(GlenColumn glen) {
        double x = glen.noiseX();
        double z = glen.noiseZ();
        boolean grove = glen.glen() > 0 && glen.top() < CliffColumn.SEA + 46 + 18 * LandNoise.at(x / 40, z / 40)
                && LandNoise.at(x / 75 + 7, z / 75) + 0.3 * LandNoise.at(x / 24, z / 24) > 0.04;
        return grove ? pinewood.orElse(seaCliffs) : heath.orElse(seaCliffs);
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
