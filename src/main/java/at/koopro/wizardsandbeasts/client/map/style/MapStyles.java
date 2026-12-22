package at.koopro.wizardsandbeasts.client.map.style;

import at.koopro.wizardsandbeasts.client.map.ink.MapGrowth;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The loaded biome and place styles.
 *
 * <p>A biome from a mod no pack has styled is the normal state of a modded world, so it is drawn as unremarkable open
 * ground and not as an error.
 */
public final class MapStyles {

    public static final MapBiomeStyle DEFAULT_STYLE = new MapBiomeStyle(List.of(), MapGrowth.BARE);

    private static volatile Map<Identifier, MapBiomeStyle> biomeStyles = Map.of();
    private static volatile Map<Identifier, MapMarkerStyle> markerStyles = Map.of();

    private MapStyles() {
    }

    static void replaceBiomeStyles(Map<Identifier, MapBiomeStyle> loaded) {
        // Turned from "one file, many biomes" into "one biome, one style" once here: the painter asks per tile.
        Map<Identifier, MapBiomeStyle> byBiome = new HashMap<>();
        for (MapBiomeStyle style : loaded.values()) {
            for (Identifier biome : style.biomes()) {
                byBiome.put(biome, style);
            }
        }
        biomeStyles = Map.copyOf(byBiome);
    }

    static void replaceMarkerStyles(Map<Identifier, MapMarkerStyle> loaded) {
        markerStyles = Map.copyOf(loaded);
    }

    public static MapBiomeStyle biome(Identifier biome) {
        return biomeStyles.getOrDefault(biome, DEFAULT_STYLE);
    }

    public static MapMarkerStyle marker(Identifier type) {
        return markerStyles.getOrDefault(type, MapMarkerStyle.FALLBACK);
    }

    public static int biomeStyleCount() {
        return biomeStyles.size();
    }

    public static int markerStyleCount() {
        return markerStyles.size();
    }
}
