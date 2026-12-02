package at.koopro.wizardsandbeasts.brew.process;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;

/**
 * What a pot is, read from its events: the recipe it is following (chosen, or the one an experiment narrowed to) and
 * where that stands. Pure; the cauldron block entity asks this every time it needs to know.
 *
 * @param procedure  the recipe; null for plain water or a muddle that fits nothing
 * @param state      where it stands against {@code procedure}; null when there is none
 * @param chosen     the brewer picked the recipe (on the brewing page); false for an experiment
 * @param candidates how many recipes an experiment still fits (1 once it is certain)
 * @param muddled    things went in and no recipe fits them: whatever this is, it will not bottle
 */
public record PotReading(@Nullable BrewProcedure procedure, @Nullable PotState state, boolean chosen, int candidates,
                         boolean muddled) {

    public static final PotReading WATER = new PotReading(null, null, false, 0, false);

    /** Whether anything but heat has happened to the pot. */
    public static boolean touched(List<PotEvent> events) {
        for (PotEvent e : events) {
            if (!(e instanceof PotEvent.Heat)) return true;
        }
        return false;
    }

    /**
     * @param chosenId the recipe the brewer chose, or null for an experiment
     */
    public static PotReading read(Collection<BrewProcedure> all, CauldronMetal metal, List<PotEvent> events, long now,
                                  long seed, @Nullable String chosenId) {
        if (!touched(events)) return WATER;
        if (chosenId != null) {
            for (BrewProcedure p : all) {
                if (p.id().equals(chosenId)) {
                    return new PotReading(p, PotEvaluator.evaluate(p, metal, events, now, seed), true, 1, false);
                }
            }
        }
        List<ProcedureMatcher.Candidate> c = ProcedureMatcher.candidates(all, metal, events, now, seed);
        if (c.isEmpty()) return new PotReading(null, null, false, 0, true);
        ProcedureMatcher.Candidate best = c.get(0);
        return new PotReading(best.procedure(), best.state(), false, c.size(), false);
    }
}
