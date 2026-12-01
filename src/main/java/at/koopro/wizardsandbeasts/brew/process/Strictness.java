package at.koopro.wizardsandbeasts.brew.process;

/**
 * How unforgiving a recipe is, from its school year (owner, 2026-12-01: forgiving for the early years, strict for
 * N.E.W.T.).
 *
 * <ul>
 *   <li>{@link #FORGIVING}, years 1-4: a slip costs accuracy and never ruins the brew by itself. A critical slip
 *       costs a lot. (A pewter pot can still melt on a hot blunder: that is the metal, not the grade.)</li>
 *   <li>{@link #OWL}, year 5: slips cost more and the third ruins it.</li>
 *   <li>{@link #NEWT}, year 6+ and the unschooled masterworks: a wrong critical step ruins it, the third slip
 *       ruins it.</li>
 * </ul>
 *
 * @param slipCost     accuracy lost per ordinary slip
 * @param criticalCost accuracy lost per critical slip when it does not ruin
 * @param slipLimit    slips allowed before the brew is ruined; {@link Integer#MAX_VALUE} for none
 * @param criticalRuins whether one critical slip ruins the brew
 */
public enum Strictness {
    FORGIVING(8, 25, Integer.MAX_VALUE, false),
    OWL(10, 30, 2, false),
    NEWT(12, 0, 2, true);

    private final int slipCost;
    private final int criticalCost;
    private final int slipLimit;
    private final boolean criticalRuins;

    Strictness(int slipCost, int criticalCost, int slipLimit, boolean criticalRuins) {
        this.slipCost = slipCost;
        this.criticalCost = criticalCost;
        this.slipLimit = slipLimit;
        this.criticalRuins = criticalRuins;
    }

    public static Strictness forGrade(int grade) {
        if (grade <= 4) return FORGIVING;
        if (grade == 5) return OWL;
        return NEWT;
    }

    public int slipCost() {
        return slipCost;
    }

    public int criticalCost() {
        return criticalCost;
    }

    /** Slips that may happen before the next one ruins the brew. */
    public int slipLimit() {
        return slipLimit;
    }

    public boolean criticalRuins() {
        return criticalRuins;
    }
}
