package at.koopro.wizardsandbeasts.map;

import at.koopro.wizardsandbeasts.map.chart.MapStorey;

import java.util.UUID;

/**
 * One moving dot.
 *
 * <p>{@code storey} tells a dot on the street from one three floors up or down a mineshaft. The server works it out,
 * because it knows the ground where the creature is: a sheep on the hill behind the village is as much "above ground"
 * as one on the green. A person on another floor is drawn pale, since a name moving under your feet is exactly what
 * this artefact is for; beasts on another floor are left out, or every cave bat would be written over the village.
 */
public record TrackedEntityEntry(
        UUID uuid,
        double x,
        double y,
        double z,
        float yaw,
        String displayName,
        byte category,
        MapStorey storey
) {
    public static final byte PLAYER = 0;
    public static final byte HOSTILE = 1;
    public static final byte PASSIVE = 2;
}
