package at.koopro.wizardsandbeasts.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The settlements a player has reached, and whether they have been given a chart to one: theirs alone, kept across
 * deaths.
 *
 * @param sites   site keys, in the order found
 * @param charted a Wayfarer's Chart has been handed over
 * @param spots   where the keeper of a location was last dealt with, by location id; so the planner can point there
 */
@NullMarked
public record KnownPlaces(List<String> sites, boolean charted, Map<String, GlobalPos> spots) {

    public static final KnownPlaces EMPTY = new KnownPlaces(List.of(), false, Map.of());

    public static final Codec<KnownPlaces> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().optionalFieldOf("sites", List.of()).forGetter(KnownPlaces::sites),
            Codec.BOOL.optionalFieldOf("charted", false).forGetter(KnownPlaces::charted),
            Codec.unboundedMap(Codec.STRING, GlobalPos.CODEC).optionalFieldOf("spots", Map.of())
                    .forGetter(KnownPlaces::spots)
    ).apply(i, KnownPlaces::new));

    public KnownPlaces {
        sites = List.copyOf(sites);
        spots = Map.copyOf(spots);
    }

    public boolean has(String site) {
        return sites.contains(site);
    }

    public KnownPlaces with(String site) {
        if (has(site)) {
            return this;
        }
        List<String> next = new ArrayList<>(sites);
        next.add(site);
        return new KnownPlaces(next, charted, spots);
    }

    public KnownPlaces withChart() {
        return new KnownPlaces(sites, true, spots);
    }

    /** This place's keeper stands at {@code spot}. */
    public KnownPlaces at(String place, GlobalPos spot) {
        if (spot.equals(spots.get(place))) {
            return this;
        }
        Map<String, GlobalPos> next = new LinkedHashMap<>(spots);
        next.put(place, spot);
        return new KnownPlaces(sites, charted, next);
    }
}
