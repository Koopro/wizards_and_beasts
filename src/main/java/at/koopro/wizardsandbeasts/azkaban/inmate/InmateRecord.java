package at.koopro.wizardsandbeasts.azkaban.inmate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What one player has had to do with Azkaban's prisoners.
 *
 * @param petition     the petition they carry for one
 * @param petitionWeek the week they last took one in
 * @param truthDay     the day an old prisoner last told them something for chocolate, by the server's running time
 * @param whispered    whether one has whispered to them in this sentence of their own
 * @param betrayed     the Auror Office's cases the Death Eater has given away to them, the last few
 */
@NullMarked
public record InmateRecord(Optional<Petition> petition, long petitionWeek, long truthDay, boolean whispered,
                           List<Long> betrayed) {

    /**
     * A petition on its way to the Ministry.
     *
     * @param cell the cell of whoever wrote it
     * @param week the week they wrote it in: another week, another prisoner
     */
    public record Petition(int cell, long week) {
        static final Codec<Petition> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("cell").forGetter(Petition::cell),
                Codec.LONG.fieldOf("week").forGetter(Petition::week)
        ).apply(i, Petition::new));
    }

    private static final int REMEMBERED = 32;
    private static final long NEVER = Long.MIN_VALUE;
    public static final InmateRecord EMPTY = new InmateRecord(Optional.empty(), NEVER, NEVER, false, List.of());

    public static final Codec<InmateRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
            Petition.CODEC.optionalFieldOf("petition").forGetter(InmateRecord::petition),
            Codec.LONG.optionalFieldOf("petition_week", NEVER).forGetter(InmateRecord::petitionWeek),
            Codec.LONG.optionalFieldOf("truth_day", NEVER).forGetter(InmateRecord::truthDay),
            Codec.BOOL.optionalFieldOf("whispered", false).forGetter(InmateRecord::whispered),
            Codec.LONG.listOf().optionalFieldOf("betrayed", List.of()).forGetter(InmateRecord::betrayed)
    ).apply(i, InmateRecord::new));

    public InmateRecord {
        betrayed = List.copyOf(betrayed);
    }

    public InmateRecord carrying(Petition written) {
        return new InmateRecord(Optional.of(written), written.week(), truthDay, whispered, betrayed);
    }

    public InmateRecord handedIn() {
        return new InmateRecord(Optional.empty(), petitionWeek, truthDay, whispered, betrayed);
    }

    public InmateRecord told(long day) {
        return new InmateRecord(petition, petitionWeek, day, whispered, betrayed);
    }

    public InmateRecord withWhispered(boolean heard) {
        return new InmateRecord(petition, petitionWeek, truthDay, heard, betrayed);
    }

    public InmateRecord heardOf(long caseId) {
        List<Long> cases = new ArrayList<>(betrayed);
        cases.add(caseId);
        return new InmateRecord(petition, petitionWeek, truthDay, whispered,
                cases.subList(Math.max(0, cases.size() - REMEMBERED), cases.size()));
    }
}
