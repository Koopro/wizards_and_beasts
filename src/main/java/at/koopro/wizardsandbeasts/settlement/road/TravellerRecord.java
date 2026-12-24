package at.koopro.wizardsandbeasts.settlement.road;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * What one player has done with travellers.
 *
 * @param copied    the species whose notes a Magizoologist has paid for; each is paid once, ever
 * @param hermitDay the day a hermit last gave them his notes, counted by the server's running time as every board does
 */
@NullMarked
public record TravellerRecord(Set<Identifier> copied, long hermitDay) {

    /** Days between two spells from hermits. */
    public static final int HERMIT_DAYS = 7;

    private static final long NEVER = Long.MIN_VALUE;
    public static final TravellerRecord EMPTY = new TravellerRecord(Set.of(), NEVER);

    public static final Codec<TravellerRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
            Identifier.CODEC.listOf().xmap(list -> Set.copyOf(list), List::copyOf).optionalFieldOf("copied", Set.of())
                    .forGetter(TravellerRecord::copied),
            Codec.LONG.optionalFieldOf("hermit_day", NEVER).forGetter(TravellerRecord::hermitDay)
    ).apply(i, TravellerRecord::new));

    public TravellerRecord {
        copied = Set.copyOf(copied);
    }

    public TravellerRecord sold(List<Identifier> species) {
        Set<Identifier> all = new LinkedHashSet<>(copied);
        all.addAll(species);
        return new TravellerRecord(all, hermitDay);
    }

    /** How many days until a hermit gives this player anything again; 0 for now. */
    public int hermitWait(long day) {
        return hermitDay == NEVER ? 0 : (int) Math.clamp(hermitDay + HERMIT_DAYS - day, 0, HERMIT_DAYS);
    }

    public TravellerRecord taught(long day) {
        return new TravellerRecord(copied, day);
    }
}
