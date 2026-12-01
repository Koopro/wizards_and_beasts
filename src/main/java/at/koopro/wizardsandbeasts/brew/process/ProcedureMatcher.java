package at.koopro.wizardsandbeasts.brew.process;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Which recipes a pot could still be brewing when nobody chose one: an experiment (owner decision 2026-10-22:
 * brewing something you were never taught is allowed, riskier, and teaches you the recipe if it comes out).
 *
 * <p>A recipe is still possible while the pot's events replay against it without a single slip. The pot keeps
 * guessing as long as more than one is possible; the first to be finished and bottled is what it was.
 */
public final class ProcedureMatcher {

    private ProcedureMatcher() {
    }

    public record Candidate(BrewProcedure procedure, PotState state) {
    }

    /** Recipes the events fit without a slip, furthest along first. Recipes needing another pot are left out. */
    public static List<Candidate> candidates(Collection<BrewProcedure> all, CauldronMetal metal, List<PotEvent> events,
                                             long now, long seed) {
        List<Candidate> out = new ArrayList<>();
        for (BrewProcedure p : all) {
            if (p.requires().isPresent() && p.requires().get() != metal) continue;
            PotState s = PotEvaluator.evaluate(p, metal, events, now, seed);
            if (s.slips().isEmpty() && !s.status().spoiled()) out.add(new Candidate(p, s));
        }
        out.sort(Comparator.comparingDouble((Candidate c) -> -(c.state().step() / (double) c.state().steps()))
                .thenComparing(c -> c.procedure().id()));
        return out;
    }
}
