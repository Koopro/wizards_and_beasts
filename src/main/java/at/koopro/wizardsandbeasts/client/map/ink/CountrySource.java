package at.koopro.wizardsandbeasts.client.map.ink;

import at.koopro.wizardsandbeasts.map.MapRelief;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** What the country view asks, in chunk coordinates. */
public interface CountrySource {

    /** How high a chunk lies, or null when the map has not been carried past it. */
    @Nullable
    MapRelief relief(int chunkX, int chunkZ);

    MapGrowth growth(int chunkX, int chunkZ);

    /** Places to draw, in drawing pixels at the scale being painted. */
    List<Place> places();

    /**
     * @param x         middle of the drawing
     * @param y         the line it stands on
     * @param nameWidth room its name takes under it, 0 for none
     */
    record Place(PlaceDrawing drawing, int x, int y, int nameWidth) {
    }
}
