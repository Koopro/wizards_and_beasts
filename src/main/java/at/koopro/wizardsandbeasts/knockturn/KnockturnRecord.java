package at.koopro.wizardsandbeasts.knockturn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;

/**
 * What one player has had of Knockturn Alley. Days count the server's running time, as every board does, so neither a bed
 * nor a turned clock brings the next one sooner.
 *
 * @param fortuneDay  the day the seer last told them something
 * @param duelDay     the day of their last wager
 * @param wardUntil   the game time at which the ink on their skin fades
 * @param wardDay     the day the ink last took a spell
 * @param stake       Knuts staked on a duel that has not ended: owed back if the server stops in the middle of it
 * @param chartPaid   Knuts paid for a chart that is still being looked for: owed back likewise
 * @param camps       Snatcher camps they have been given a chart to
 */
@NullMarked
public record KnockturnRecord(long fortuneDay, long duelDay, long wardUntil, long wardDay, long stake, long chartPaid,
                              List<String> camps) {

    private static final long NEVER = -1L;
    public static final KnockturnRecord EMPTY = new KnockturnRecord(NEVER, NEVER, 0L, NEVER, 0L, 0L, List.of());

    public static final Codec<KnockturnRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.optionalFieldOf("fortune_day", NEVER).forGetter(KnockturnRecord::fortuneDay),
            Codec.LONG.optionalFieldOf("duel_day", NEVER).forGetter(KnockturnRecord::duelDay),
            Codec.LONG.optionalFieldOf("ward_until", 0L).forGetter(KnockturnRecord::wardUntil),
            Codec.LONG.optionalFieldOf("ward_day", NEVER).forGetter(KnockturnRecord::wardDay),
            Codec.LONG.optionalFieldOf("stake", 0L).forGetter(KnockturnRecord::stake),
            Codec.LONG.optionalFieldOf("chart_paid", 0L).forGetter(KnockturnRecord::chartPaid),
            Codec.STRING.listOf().optionalFieldOf("camps", List.of()).forGetter(KnockturnRecord::camps)
    ).apply(i, KnockturnRecord::new));

    public KnockturnRecord {
        camps = List.copyOf(camps);
    }

    public KnockturnRecord toldOn(long day) {
        return new KnockturnRecord(day, duelDay, wardUntil, wardDay, stake, chartPaid, camps);
    }

    public KnockturnRecord duelling(long day, long knuts) {
        return new KnockturnRecord(fortuneDay, day, wardUntil, wardDay, knuts, chartPaid, camps);
    }

    public KnockturnRecord settled() {
        return new KnockturnRecord(fortuneDay, duelDay, wardUntil, wardDay, 0L, chartPaid, camps);
    }

    public KnockturnRecord inked(long until) {
        return new KnockturnRecord(fortuneDay, duelDay, until, NEVER, stake, chartPaid, camps);
    }

    public KnockturnRecord wardSpent(long day) {
        return new KnockturnRecord(fortuneDay, duelDay, wardUntil, day, stake, chartPaid, camps);
    }

    public KnockturnRecord chartOwed(long knuts) {
        return new KnockturnRecord(fortuneDay, duelDay, wardUntil, wardDay, stake, knuts, camps);
    }

    public KnockturnRecord charted(String camp) {
        List<String> more = new ArrayList<>(camps);
        more.add(camp);
        return new KnockturnRecord(fortuneDay, duelDay, wardUntil, wardDay, stake, 0L, more);
    }
}
