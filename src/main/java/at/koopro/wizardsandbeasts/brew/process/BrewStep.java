package at.koopro.wizardsandbeasts.brew.process;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * One line on the board. Exactly one of the five kinds, written flat in JSON:
 * <pre>
 *   {"heat": "medium"}
 *   {"add": "wizards_and_beasts:moonstone", "prep": "powdered", "count": 1}
 *   {"stir": [{"dir": "anticlockwise", "count": 3}]}
 *   {"simmer_seconds": 70}
 *   {"mature_days": 8}
 * </pre>
 * Any step may add {@code "critical": true}, a cue ({@code "colour"}, {@code "vapour"}) and a {@code "prince"}
 * variant: the Half-Blood Prince's better way to do it (HBP9), accepted as correct and worth more. A {@code "_canon"}
 * note is allowed and ignored.
 *
 * <p>Times are written in seconds and days and stored in ticks. One canon minute is written as ten seconds, so the
 * Draught of Peace's "simmer seven minutes" is 70 s; days are Minecraft days (owner 2026-12-01: Veritaserum's moon
 * cycle is Minecraft's eight-day one).
 *
 * @param item  an item id, or {@code #namespace:path} for an item tag
 * @param ticks simmer or mature length in ticks, before the metal's time factor
 */
public record BrewStep(Kind kind, Optional<HeatLevel> heat, Optional<String> item, PrepForm prep, int count,
                       List<StirRun> stir, long ticks, boolean critical, Optional<Cue> cue,
                       Optional<Prince> prince) {

    public static final int TICKS_PER_SECOND = 20;
    public static final long TICKS_PER_DAY = 24000L;

    public enum Kind { HEAT, ADD, STIR, SIMMER, MATURE }

    /** {@code count} stirs one way. */
    public record StirRun(StirDirection dir, int count) {
        public static final Codec<StirRun> CODEC = RecordCodecBuilder.create(i -> i.group(
                StirDirection.CODEC.fieldOf("dir").forGetter(StirRun::dir),
                Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(StirRun::count)
        ).apply(i, StirRun::new));
    }

    /** The Prince's way: a different preparation for an add, or a different stir pattern, and its own cue. */
    public record Prince(Optional<PrepForm> prep, Optional<List<StirRun>> stir, Optional<Integer> colour,
                         Optional<Cue.Vapour> vapour) {
        public static final Codec<Prince> CODEC = RecordCodecBuilder.create(i -> i.group(
                PrepForm.CODEC.optionalFieldOf("prep").forGetter(Prince::prep),
                StirRun.CODEC.listOf().optionalFieldOf("stir").forGetter(Prince::stir),
                Cue.HEX.optionalFieldOf("colour").forGetter(Prince::colour),
                Cue.Vapour.CODEC.optionalFieldOf("vapour").forGetter(Prince::vapour)
        ).apply(i, Prince::new));

        Optional<Cue> cue(Optional<Cue> fallback) {
            if (colour.isEmpty() && vapour.isEmpty()) return fallback;
            int c = colour.orElse(fallback.map(Cue::colour).orElse(Cue.WATER.colour()));
            Cue.Vapour v = vapour.orElse(fallback.map(Cue::vapour).orElse(Cue.Vapour.NONE));
            return Optional.of(new Cue(c, v));
        }
    }

    private record Json(Optional<HeatLevel> heat, Optional<String> add, PrepForm prep, int count,
                        Optional<List<StirRun>> stir, Optional<Integer> simmerSeconds, Optional<Double> matureDays,
                        boolean critical, Optional<Integer> colour, Optional<Cue.Vapour> vapour,
                        Optional<Prince> prince) {
        static final Codec<Json> CODEC = RecordCodecBuilder.create(i -> i.group(
                HeatLevel.CODEC.optionalFieldOf("heat").forGetter(Json::heat),
                Codec.STRING.optionalFieldOf("add").forGetter(Json::add),
                PrepForm.CODEC.optionalFieldOf("prep", PrepForm.RAW).forGetter(Json::prep),
                Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Json::count),
                StirRun.CODEC.listOf().optionalFieldOf("stir").forGetter(Json::stir),
                Codec.intRange(1, 100_000).optionalFieldOf("simmer_seconds").forGetter(Json::simmerSeconds),
                Codec.doubleRange(0.01, 365).optionalFieldOf("mature_days").forGetter(Json::matureDays),
                Codec.BOOL.optionalFieldOf("critical", false).forGetter(Json::critical),
                Cue.HEX.optionalFieldOf("colour").forGetter(Json::colour),
                Cue.Vapour.CODEC.optionalFieldOf("vapour").forGetter(Json::vapour),
                Prince.CODEC.optionalFieldOf("prince").forGetter(Json::prince)
        ).apply(i, Json::new));
    }

    public static final Codec<BrewStep> CODEC = Json.CODEC.flatXmap(BrewStep::fromJson, s -> DataResult.success(s.toJson()));

    private static DataResult<BrewStep> fromJson(Json j) {
        List<Kind> kinds = new ArrayList<>();
        if (j.heat.isPresent()) kinds.add(Kind.HEAT);
        if (j.add.isPresent()) kinds.add(Kind.ADD);
        if (j.stir.isPresent()) kinds.add(Kind.STIR);
        if (j.simmerSeconds.isPresent()) kinds.add(Kind.SIMMER);
        if (j.matureDays.isPresent()) kinds.add(Kind.MATURE);
        if (kinds.size() != 1) {
            return DataResult.error(() -> "a step is exactly one of heat/add/stir/simmer_seconds/mature_days, got " + kinds);
        }
        Kind kind = kinds.get(0);
        if (kind == Kind.STIR && j.stir.get().isEmpty()) return DataResult.error(() -> "stir needs at least one run");
        if (j.prince.isPresent()) {
            Prince p = j.prince.get();
            if (kind == Kind.ADD && p.prep.isEmpty()) return DataResult.error(() -> "a prince add variant needs a prep");
            if (kind == Kind.STIR && p.stir.isEmpty()) return DataResult.error(() -> "a prince stir variant needs a stir");
            if (kind != Kind.ADD && kind != Kind.STIR) return DataResult.error(() -> "only add and stir steps have a prince variant");
        }
        long ticks = switch (kind) {
            case SIMMER -> j.simmerSeconds.get() * (long) TICKS_PER_SECOND;
            case MATURE -> Math.round(j.matureDays.get() * TICKS_PER_DAY);
            default -> 0L;
        };
        Optional<Cue> cue = j.colour.isEmpty() && j.vapour.isEmpty() ? Optional.empty()
                : Optional.of(new Cue(j.colour.orElse(Cue.WATER.colour()), j.vapour.orElse(Cue.Vapour.NONE)));
        return DataResult.success(new BrewStep(kind, j.heat, j.add, j.prep, j.count, j.stir.orElse(List.of()), ticks,
                j.critical, cue, j.prince));
    }

    private Json toJson() {
        return new Json(heat, item, prep, count, kind == Kind.STIR ? Optional.of(stir) : Optional.empty(),
                kind == Kind.SIMMER ? Optional.of((int) (ticks / TICKS_PER_SECOND)) : Optional.empty(),
                kind == Kind.MATURE ? Optional.of(ticks / (double) TICKS_PER_DAY) : Optional.empty(),
                critical, cue.map(Cue::colour), cue.map(Cue::vapour), prince);
    }

    public BrewStep {
        stir = List.copyOf(stir);
    }

    // ---- builders, for tests and code ----------------------------------------------------------------------

    public static BrewStep heat(HeatLevel level) {
        return new BrewStep(Kind.HEAT, Optional.of(level), Optional.empty(), PrepForm.RAW, 1, List.of(), 0, false,
                Optional.empty(), Optional.empty());
    }

    public static BrewStep add(String item, PrepForm prep, int count) {
        return new BrewStep(Kind.ADD, Optional.empty(), Optional.of(item), prep, count, List.of(), 0, false,
                Optional.empty(), Optional.empty());
    }

    public static BrewStep stir(StirDirection dir, int count) {
        return new BrewStep(Kind.STIR, Optional.empty(), Optional.empty(), PrepForm.RAW, 1,
                List.of(new StirRun(dir, count)), 0, false, Optional.empty(), Optional.empty());
    }

    public static BrewStep simmer(long ticks) {
        return new BrewStep(Kind.SIMMER, Optional.empty(), Optional.empty(), PrepForm.RAW, 1, List.of(), ticks, false,
                Optional.empty(), Optional.empty());
    }

    public static BrewStep mature(long ticks) {
        return new BrewStep(Kind.MATURE, Optional.empty(), Optional.empty(), PrepForm.RAW, 1, List.of(), ticks, false,
                Optional.empty(), Optional.empty());
    }

    public BrewStep asCritical() {
        return new BrewStep(kind, heat, item, prep, count, stir, ticks, true, cue, prince);
    }

    public BrewStep withCue(int colour, Cue.Vapour vapour) {
        return new BrewStep(kind, heat, item, prep, count, stir, ticks, critical, Optional.of(new Cue(colour, vapour)), prince);
    }

    public BrewStep withPrince(Prince p) {
        return new BrewStep(kind, heat, item, prep, count, stir, ticks, critical, cue, Optional.of(p));
    }

    /** Total stirs in this step's own (textbook) pattern. */
    public int stirTotal() {
        return stir.stream().mapToInt(StirRun::count).sum();
    }

    /** The direction of the {@code n}th stir (0-based) in a pattern, or null past its end. */
    static StirDirection stirAt(List<StirRun> runs, int n) {
        int i = n;
        for (StirRun r : runs) {
            if (i < r.count()) return r.dir();
            i -= r.count();
        }
        return null;
    }

    static int total(List<StirRun> runs) {
        return runs.stream().mapToInt(StirRun::count).sum();
    }
}
