package at.koopro.wizardsandbeasts.client.map.style;

import at.koopro.wizardsandbeasts.client.map.ink.MapGrowth;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * How a biome is drawn on the country view.
 *
 * <p>A client resource under {@code assets/<ns>/map_biome_style/}, because it is appearance only. {@code biomes} lists
 * ids and not a tag: tags are server data and do not load from a resource pack. A biome nobody lists is drawn as bare
 * ground.
 */
public record MapBiomeStyle(List<Identifier> biomes, MapGrowth growth) {

    public static final Codec<MapBiomeStyle> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.listOf().fieldOf("biomes").forGetter(MapBiomeStyle::biomes),
            MapGrowth.CODEC.fieldOf("growth").forGetter(MapBiomeStyle::growth)
    ).apply(instance, MapBiomeStyle::new));
}
