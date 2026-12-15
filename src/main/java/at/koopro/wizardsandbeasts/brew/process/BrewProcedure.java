package at.koopro.wizardsandbeasts.brew.process;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A potion recipe as an ordered list of steps ({@code data/<ns>/brew_procedures/<id>.json}).
 *
 * @param id        the file's id; not in the JSON
 * @param brew      the {@code brews/} id the pot makes
 * @param grade     school year it is taught in (1-7); decides {@link Strictness}. Masterworks nobody teaches
 *                  (Felix, Polyjuice, Wolfsbane) are 7.
 * @param family    pure (healing, calming) or dark brews react to a silver pot; plain does not care
 * @param steps     the board, in order
 * @param failure   how this brew goes wrong
 * @param forbidden items that spoil it whenever they go in (sugar in Wolfsbane, PA8)
 * @param requires  a pot it can only be brewed in, if any
 * @param doses     bottles a full batch gives
 */
public record BrewProcedure(String id, String brew, int grade, Family family, List<BrewStep> steps,
                            Failure failure, List<String> forbidden, Optional<CauldronMetal> requires, int doses) {

    public static final int DEFAULT_DOSES = 3;

    public enum Family implements StringRepresentable {
        PLAIN, PURE, DARK;

        public static final Codec<Family> CODEC = StringRepresentable.fromEnum(Family::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** How a ruined batch goes, extending {@code BrewMishap}'s melt, boil-over and smoke with a congealed sludge. */
    public enum FailureKind implements StringRepresentable {
        SMOKE, BOIL_OVER, MELT, CONGEAL;

        public static final Codec<FailureKind> CODEC = StringRepresentable.fromEnum(FailureKind::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * @param splash what a boil-over does to whoever it splashes: {@code "boils"} (PS8), {@code "swelling"} (CS11),
     *               or nothing
     */
    public record Failure(FailureKind kind, int colour, Optional<String> splash) {
        public static final Failure DEFAULT = new Failure(FailureKind.SMOKE, 0x6A6A6A, Optional.empty());

        public static final Codec<Failure> CODEC = RecordCodecBuilder.create(i -> i.group(
                FailureKind.CODEC.fieldOf("kind").forGetter(Failure::kind),
                Cue.HEX.optionalFieldOf("colour", 0x6A6A6A).forGetter(Failure::colour),
                Codec.STRING.optionalFieldOf("splash").forGetter(Failure::splash)
        ).apply(i, Failure::new));
    }

    public static final int MAX_ADDITIONS = 16;
    public static final int MAX_RECIPES = 512;

    private static DataResult<List<BrewStep>> validateSteps(List<BrewStep> steps) {
        if (steps.isEmpty()) return DataResult.error(() -> "A procedure must include at least one step");
        long additions = steps.stream().filter(step -> step.kind() == BrewStep.Kind.ADD).count();
        return additions <= MAX_ADDITIONS ? DataResult.success(steps)
                : DataResult.error(() -> "Too many additions (" + additions + "), maximum " + MAX_ADDITIONS);
    }

    /** The JSON body; the id comes from the file path. */
    public static final Codec<BrewProcedure> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("brew").forGetter(BrewProcedure::brew),
            Codec.intRange(1, 7).fieldOf("grade").forGetter(BrewProcedure::grade),
            Family.CODEC.optionalFieldOf("family", Family.PLAIN).forGetter(BrewProcedure::family),
            BrewStep.CODEC.listOf().validate(BrewProcedure::validateSteps).fieldOf("steps").forGetter(BrewProcedure::steps),
            Failure.CODEC.optionalFieldOf("failure", Failure.DEFAULT).forGetter(BrewProcedure::failure),
            Codec.STRING.listOf().optionalFieldOf("forbidden", List.of()).forGetter(BrewProcedure::forbidden),
            CauldronMetal.CODEC.optionalFieldOf("requires").forGetter(BrewProcedure::requires),
            Codec.intRange(1, 16).optionalFieldOf("doses", DEFAULT_DOSES).forGetter(BrewProcedure::doses)
    ).apply(i, (brew, grade, family, steps, failure, forbidden, requires, doses) ->
            new BrewProcedure("", brew, grade, family, steps, failure, forbidden, requires, doses)));

    public BrewProcedure {
        steps = List.copyOf(steps);
        forbidden = List.copyOf(forbidden);
        if (steps.isEmpty()) throw new IllegalArgumentException("procedure " + id + " has no steps");
    }

    public BrewProcedure withId(String newId) {
        return new BrewProcedure(newId, brew, grade, family, steps, failure, forbidden, requires, doses);
    }

    public Strictness strictness() {
        return Strictness.forGrade(grade);
    }

    /** Whether an item spoils this brew outright. */
    public boolean forbids(String item, java.util.Set<String> tags) {
        for (String f : forbidden) {
            if (Ingredients.matches(f, item, tags)) return true;
        }
        return false;
    }
}
