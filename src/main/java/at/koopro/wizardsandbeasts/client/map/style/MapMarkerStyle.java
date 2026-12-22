package at.koopro.wizardsandbeasts.client.map.style;

import at.koopro.wizardsandbeasts.client.map.ink.PlaceDrawing;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * How a kind of place is drawn and named.
 *
 * <p>Client resource, {@code assets/<ns>/map_marker_style/}. The server only sends a type id; here it becomes a
 * drawing and a name.
 *
 * @param drawing what stands there on the country view
 * @param name    translation key for a place that carries no name of its own
 * @param heading written large in the Marauders' hand, for the places everybody knows by name
 */
public record MapMarkerStyle(PlaceDrawing drawing, String name, boolean heading) {

    public static final Codec<MapMarkerStyle> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            PlaceDrawing.CODEC.optionalFieldOf("drawing", PlaceDrawing.NONE).forGetter(MapMarkerStyle::drawing),
            Codec.STRING.fieldOf("name").forGetter(MapMarkerStyle::name),
            Codec.BOOL.optionalFieldOf("heading", false).forGetter(MapMarkerStyle::heading)
    ).apply(instance, MapMarkerStyle::new));

    /** What an unknown kind of place falls back to: a name and nothing else. */
    public static final MapMarkerStyle FALLBACK = new MapMarkerStyle(
            PlaceDrawing.NONE, "map.wizards_and_beasts.marker.unknown", false);
}
