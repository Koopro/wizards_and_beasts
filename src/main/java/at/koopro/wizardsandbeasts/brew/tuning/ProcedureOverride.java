package at.koopro.wizardsandbeasts.brew.tuning;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * An administrator's override of one brewing procedure (brewing remake, 2026-12-02). Empty fields mean "as the
 * datapack defines it". The steps themselves are data and not overridable: a recipe can be made quicker or slower
 * and more or less forgiving, never turned into a different recipe.
 *
 * <p>Replaces the old recipe override (heat time, failure chance, cauldron tier, ingredient counts), none of which
 * exists in a step recipe. A world's stored old overrides decode as empty and are dropped.
 *
 * @param timeScale every simmer and maturing takes this many times as long (0.1-10)
 * @param grade     the school year it counts as, which sets how forgiving it is (1-7)
 */
@NullMarked
public record ProcedureOverride(Optional<Double> timeScale, Optional<Integer> grade) {

    public static final ProcedureOverride NONE = new ProcedureOverride(Optional.empty(), Optional.empty());

    public static final Codec<ProcedureOverride> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.doubleRange(0.1, 10).optionalFieldOf("timeScale").forGetter(ProcedureOverride::timeScale),
            Codec.intRange(1, 7).optionalFieldOf("grade").forGetter(ProcedureOverride::grade)
    ).apply(i, ProcedureOverride::new));

    public boolean isEmpty() {
        return timeScale.isEmpty() && grade.isEmpty();
    }

    public ProcedureOverride withTimeScale(Optional<Double> value) {
        return new ProcedureOverride(value, grade);
    }

    public ProcedureOverride withGrade(Optional<Integer> value) {
        return new ProcedureOverride(timeScale, value);
    }
}
