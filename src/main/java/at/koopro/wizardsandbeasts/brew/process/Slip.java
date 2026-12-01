package at.koopro.wizardsandbeasts.brew.process;

/**
 * A mistake at the pot.
 *
 * @param step     the step it happened on (0-based; the step count when the brew was already finished)
 * @param critical whether the step it broke was marked critical
 */
public record Slip(int step, Kind kind, boolean critical) {

    public enum Kind {
        /** Something else went in than the step asks for. */
        WRONG_INGREDIENT,
        /** The right thing, prepared the wrong way. */
        WRONG_PREP,
        /** One more of what the last step wanted (too much rat spleen, PA7). */
        TOO_MUCH,
        /** A stir the wrong way. */
        WRONG_STIR,
        /** Stirred past the count. */
        OVERSTIR,
        /** Acted before the heat was where the step wanted it (quills on the fire, PS8). */
        OUT_OF_ORDER,
        /** Acted before a simmer or maturing was over. */
        TOO_SOON,
        /** Left a finished simmer boiling far too long. */
        OVERBREWED,
        /** The heat dropped out mid-simmer for too long. */
        COOLED,
        /** Bottled with steps left (Harry forgot the hellebore, OP12). */
        MISSING_STEP,
        /** Something that spoils it outright (sugar in Wolfsbane, PA8). */
        FORBIDDEN,
        /** Anything after the brew was finished. */
        EXTRA
    }
}
