package at.koopro.wizardsandbeasts.settlement.street;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * What one player has done for and with the people in the street. Days count the server's running time, as every board does.
 *
 * @param errandShift  the shift in which they last ran the first-year's errand
 * @param fameDay      the day {@code fame} was earned on
 * @param fame         Public standing the street has given them that day
 * @param interviewDay the day of their last interview
 * @param article      what the reporter made of it
 * @param amuletDay    the day they last handed a counterfeit in at the Ministry
 */
@NullMarked
public record StreetRecord(long errandShift, long fameDay, float fame, long interviewDay, Optional<Article> article,
                           long amuletDay) {

    /**
     * An interview and what came of it.
     *
     * @param question which was asked
     * @param boast    whether they boasted
     * @param shift    the shift it was given in; the next one prints it
     * @param outcome  how it was printed
     */
    public record Article(int question, boolean boast, long shift, Outcome outcome) {
        static final Codec<Article> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("question").forGetter(Article::question),
                Codec.BOOL.fieldOf("boast").forGetter(Article::boast),
                Codec.LONG.fieldOf("shift").forGetter(Article::shift),
                Outcome.CODEC.optionalFieldOf("outcome", Outcome.UNPRINTED).forGetter(Article::outcome)
        ).apply(i, Article::new));

        Article printed(Outcome as) {
            return new Article(question, boast, shift, as);
        }
    }

    /** How an interview reads in the paper. */
    public enum Outcome implements net.minecraft.util.StringRepresentable {
        UNPRINTED, KIND, CRUEL;

        static final Codec<Outcome> CODEC = net.minecraft.util.StringRepresentable.fromEnum(Outcome::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Public standing the street gives one player a day, at the most. */
    public static final float FAME_A_DAY = 3.0f;

    private static final long NEVER = Long.MIN_VALUE;
    public static final StreetRecord EMPTY = new StreetRecord(NEVER, NEVER, 0.0f, NEVER, Optional.empty(), NEVER);

    public static final Codec<StreetRecord> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.optionalFieldOf("errand_shift", NEVER).forGetter(StreetRecord::errandShift),
            Codec.LONG.optionalFieldOf("fame_day", NEVER).forGetter(StreetRecord::fameDay),
            Codec.FLOAT.optionalFieldOf("fame", 0.0f).forGetter(StreetRecord::fame),
            Codec.LONG.optionalFieldOf("interview_day", NEVER).forGetter(StreetRecord::interviewDay),
            Article.CODEC.optionalFieldOf("article").forGetter(StreetRecord::article),
            Codec.LONG.optionalFieldOf("amulet_day", NEVER).forGetter(StreetRecord::amuletDay)
    ).apply(i, StreetRecord::new));

    public StreetRecord ranErrand(long shift) {
        return new StreetRecord(shift, fameDay, fame, interviewDay, article, amuletDay);
    }

    /** How much of {@code wanted} the street may still give today. */
    public float fameLeft(long day, float wanted) {
        return Math.min(wanted, day == fameDay ? Math.max(0.0f, FAME_A_DAY - fame) : FAME_A_DAY);
    }

    public StreetRecord famed(long day, float given) {
        return new StreetRecord(errandShift, day, day == fameDay ? fame + given : given, interviewDay, article, amuletDay);
    }

    public StreetRecord interviewed(long day, Article given) {
        return new StreetRecord(errandShift, fameDay, fame, day, Optional.of(given), amuletDay);
    }

    public StreetRecord printed(Article as) {
        return new StreetRecord(errandShift, fameDay, fame, interviewDay, Optional.of(as), amuletDay);
    }

    public StreetRecord handedIn(long day) {
        return new StreetRecord(errandShift, fameDay, fame, interviewDay, article, day);
    }
}
