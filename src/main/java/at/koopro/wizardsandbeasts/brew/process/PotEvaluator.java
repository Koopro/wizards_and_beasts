package at.koopro.wizardsandbeasts.brew.process;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;

/**
 * Replays a pot's events against a procedure and a metal and says where the pot stands.
 *
 * <h2>Rules</h2>
 * <ul>
 *   <li><b>Heat</b> is a state, not an action: a {@code heat} step is done the moment the pot's heat equals it.
 *       Turning the dial past other stops is never a slip. Acting while a heat step is still waiting is
 *       {@link Slip.Kind#OUT_OF_ORDER} (Neville's quills on the fire, PS8); if that step wanted the heat off and the
 *       pot is hot, a pewter pot may melt ({@link CauldronMetal#meltChance()}).</li>
 *   <li><b>Simmer</b> counts only while the heat is the level the last heat step set (any heat if none was set),
 *       and only after the pot has settled at a new heat ({@link CauldronMetal#settleTicks()}). Acting before it
 *       is over is {@link Slip.Kind#TOO_SOON}; leaving it boiling far past its time is
 *       {@link Slip.Kind#OVERBREWED}; the heat out for longer than the metal's grace is {@link Slip.Kind#COOLED}.</li>
 *   <li><b>Mature</b> counts game time whatever the heat (Polyjuice's lacewings, CS10; Veritaserum's moon cycle,
 *       OP32).</li>
 *   <li><b>Add</b> takes the step's item (or tag) in the step's preparation, {@code count} times. The Prince's
 *       preparation is also right and worth more.</li>
 *   <li><b>Stir</b> follows the step's pattern. The Prince's pattern is also right; when the textbook pattern is
 *       a beginning of the Prince's (seven anticlockwise, then his one clockwise, HBP9), the step is done at the
 *       textbook's end and the Prince's extra stirs still count if they come next.</li>
 *   <li>A slip costs accuracy by the recipe's {@link Strictness}; a critical slip ruins a N.E.W.T. brew; past the
 *       slip limit the brew is ruined. A forbidden item ruins any brew.</li>
 *   <li>A {@link PotEvent.Bottle} judges the brew: steps left are {@link Slip.Kind#MISSING_STEP} (ruinous unless
 *       the recipe is forgiving and none of them is critical); accuracy under {@link PotState#RUIN_BELOW} ruins it.
 *       Events after a bottle or after ruin are ignored.</li>
 * </ul>
 *
 * <p>Random rolls (melting, a thin import leaking) come from {@code seed} and the event's place in the log, so a
 * replay always gives the same answer.
 */
public final class PotEvaluator {

    /** Accuracy each step done the Prince's way adds. */
    public static final int PRINCE_BONUS = 8;
    /** How far a slip tints the pot towards its failure colour. */
    public static final float SLIP_TINT = 0.2f;

    private PotEvaluator() {
    }

    public static PotState evaluate(BrewProcedure procedure, CauldronMetal metal, List<PotEvent> events, long now,
                                    long seed) {
        Run run = new Run(procedure, metal, seed);
        for (int i = 0; i < events.size(); i++) {
            if (run.closed()) break;
            run.handle(events.get(i), i);
        }
        if (!run.closed()) run.advance(Math.max(now, run.cursor));
        return run.state(now);
    }

    // ------------------------------------------------------------------------------------------------------------

    private static final class Run {
        final BrewProcedure p;
        final CauldronMetal metal;
        final Strictness strict;
        final long seed;

        PotState.Status status = PotState.Status.BREWING;
        int idx;
        long stepStart = Long.MIN_VALUE;
        long firstTime = Long.MIN_VALUE;
        /** The latest time handled; a log is in order, and times before tick 0 are real (a pot aged in a new world). */
        long lastTime = Long.MIN_VALUE;
        int progress;
        // stir tracking within the current step
        int mainPos;
        int princePos;
        boolean mainAlive = true;
        boolean princeAlive;
        boolean princeThisStep;
        // the Prince's stir pattern still extending a finished textbook stir
        List<BrewStep.StirRun> extRuns = List.of();
        int extPos = -1;
        Optional<Cue> extCue = Optional.empty();
        // heat
        HeatLevel heat = HeatLevel.OFF;
        long heatSince = Long.MIN_VALUE;
        HeatLevel setLevel;
        // simmer
        long cursor = Long.MIN_VALUE;
        long simmerAcc;
        boolean cooledFlagged;
        // overbrew after a finished simmer
        long lastSimmerReq = -1;
        long hotAfterSimmer;
        long obCursor;

        final List<Slip> slips = new ArrayList<>();
        int princeUsed;
        int autoStirred;
        long prepSum;
        int prepN;
        Cue cue = Cue.WATER;

        Run(BrewProcedure p, CauldronMetal metal, long seed) {
            this.p = p;
            this.metal = metal;
            this.strict = p.strictness();
            this.seed = seed;
        }

        boolean closed() {
            return status == PotState.Status.BOTTLED || status.spoiled();
        }

        BrewStep step() {
            return p.steps().get(idx);
        }

        boolean done() {
            return idx >= p.steps().size();
        }

        // ---- events -------------------------------------------------------------------------------------------

        void handle(PotEvent e, int index) {
            long t = e.time();
            if (firstTime == Long.MIN_VALUE) {
                firstTime = t;
                stepStart = t;
                cursor = t;
                heatSince = t;
                obCursor = t;
            }
            t = Math.max(t, lastTime);          // a log is in order; a clock that ran backwards changes nothing
            lastTime = t;
            advance(t);
            if (closed()) return;
            switch (e) {
                case PotEvent.Heat h -> {
                    integrateOverbrew(t);
                    heat = h.level();
                    heatSince = t;
                    advance(t);
                }
                case PotEvent.Add a -> {
                    integrateOverbrew(t);
                    checkOverbrew();
                    clearExt();
                    if (closed()) return;
                    if (p.forbids(a.item(), a.tags())) {
                        slip(Slip.Kind.FORBIDDEN, true);
                        status = PotState.Status.RUINED;
                        return;
                    }
                    if (a.prep() != PrepForm.RAW && a.prepQuality() >= 0) {
                        prepSum += a.prepQuality();
                        prepN++;
                    }
                    if (!forceTimeSteps(t, index)) return;
                    onAdd(a, t);
                }
                case PotEvent.Stir s -> {
                    integrateOverbrew(t);
                    checkOverbrew();
                    if (closed()) return;
                    if (extend(s.dir())) return;
                    if (!forceTimeSteps(t, index)) return;
                    onStir(s.dir(), t);
                }
                case PotEvent.Bottle b -> {
                    integrateOverbrew(t);
                    checkOverbrew();
                    if (closed()) return;
                    bottle(t);
                }
            }
        }

        /**
         * An add or stir arrived while a heat, simmer, mature or self-stir step was still waiting: that step is
         * slipped and passed. Returns false when the slip ended the brew.
         */
        boolean forceTimeSteps(long t, int index) {
            while (!done() && !closed()) {
                BrewStep s = step();
                switch (s.kind()) {
                    case HEAT -> {
                        boolean hotBlunder = s.heat().orElseThrow() == HeatLevel.OFF && heat.isOn();
                        slip(Slip.Kind.OUT_OF_ORDER, s.critical());
                        if (hotBlunder && metal.meltChance() > 0 && roll(index * 7919L + 13) < metal.meltChance()) {
                            status = PotState.Status.MELTED;
                        }
                        if (closed()) return false;
                        complete(t, s.cue());
                    }
                    case SIMMER, MATURE -> {
                        slip(Slip.Kind.TOO_SOON, s.critical());
                        if (closed()) return false;
                        complete(t, s.cue());
                    }
                    case STIR, ADD -> {
                        // a hand step: the action is judged against it (a hand stir takes over a self-stirring pot)
                        return true;
                    }
                }
            }
            return !closed();
        }

        void onAdd(PotEvent.Add a, long t) {
            if (done()) {
                slip(Slip.Kind.EXTRA, false);
                return;
            }
            BrewStep s = step();
            boolean wantedHere = s.kind() == BrewStep.Kind.ADD
                    && Ingredients.matches(s.item().orElseThrow(), a.item(), a.tags());
            if (!wantedHere) {
                BrewStep prev = idx > 0 ? p.steps().get(idx - 1) : null;
                boolean again = prev != null && prev.kind() == BrewStep.Kind.ADD
                        && Ingredients.matches(prev.item().orElseThrow(), a.item(), a.tags());
                if (again) {
                    slip(Slip.Kind.TOO_MUCH, prev.critical() || s.critical());
                } else if (s.kind() != BrewStep.Kind.ADD) {
                    slip(Slip.Kind.OUT_OF_ORDER, s.critical());
                } else {
                    slip(Slip.Kind.WRONG_INGREDIENT, s.critical());
                }
                return;
            }
            if (a.prep() == s.prep()) {
                // textbook
            } else if (s.prince().flatMap(BrewStep.Prince::prep).filter(pp -> pp == a.prep()).isPresent()) {
                princeThisStep = true;
            } else {
                slip(Slip.Kind.WRONG_PREP, s.critical());
                if (closed()) return;
            }
            progress++;
            if (progress >= s.count()) {
                if (princeThisStep) {
                    princeUsed++;
                    complete(t, s.prince().orElseThrow().cue(s.cue()));
                } else {
                    complete(t, s.cue());
                }
            }
        }

        void onStir(StirDirection dir, long t) {
            if (done()) {
                BrewStep last = p.steps().get(p.steps().size() - 1);
                slip(last.kind() == BrewStep.Kind.STIR ? Slip.Kind.OVERSTIR : Slip.Kind.EXTRA, false);
                return;
            }
            BrewStep s = step();
            if (s.kind() != BrewStep.Kind.STIR) {
                BrewStep prev = idx > 0 ? p.steps().get(idx - 1) : null;
                slip(prev != null && prev.kind() == BrewStep.Kind.STIR ? Slip.Kind.OVERSTIR : Slip.Kind.OUT_OF_ORDER,
                        s.critical());
                return;
            }
            List<BrewStep.StirRun> princeRuns = s.prince().flatMap(BrewStep.Prince::stir).orElse(List.of());
            if (progress == 0) {
                princeAlive = !princeRuns.isEmpty();
            }
            boolean mainOk = mainAlive && BrewStep.stirAt(s.stir(), mainPos) == dir;
            boolean princeOk = princeAlive && BrewStep.stirAt(princeRuns, princePos) == dir;
            if (!mainOk && !princeOk) {
                slip(Slip.Kind.WRONG_STIR, s.critical());
                return;
            }
            progress++;
            if (mainOk) mainPos++;
            else mainAlive = false;
            if (princeOk) princePos++;
            else princeAlive = false;
            if (princeAlive && princePos == BrewStep.total(princeRuns)) {
                princeUsed++;
                complete(t, s.prince().orElseThrow().cue(s.cue()));
                return;
            }
            if (mainAlive && mainPos == BrewStep.total(s.stir())) {
                Optional<Cue> princeCue = s.prince().map(pr -> pr.cue(s.cue())).orElse(Optional.empty());
                List<BrewStep.StirRun> keep = princeAlive ? princeRuns : List.of();
                int keepPos = princePos;
                complete(t, s.cue());
                if (!keep.isEmpty()) {
                    extRuns = keep;
                    extPos = keepPos;
                    extCue = princeCue;
                }
            }
        }

        /** The Prince's stir pattern carrying on past a finished textbook stir. True when this stir was his. */
        boolean extend(StirDirection dir) {
            if (extPos < 0) return false;
            if (BrewStep.stirAt(extRuns, extPos) == dir) {
                extPos++;
                if (extPos == BrewStep.total(extRuns)) {
                    princeUsed++;
                    extCue.ifPresent(c -> cue = c);
                    clearExt();
                }
                return true;
            }
            clearExt();
            return false;
        }

        void clearExt() {
            extRuns = List.of();
            extPos = -1;
            extCue = Optional.empty();
        }

        void bottle(long t) {
            clearExt();
            if (!done()) {
                boolean anyCritical = false;
                for (int i = idx; i < p.steps().size(); i++) anyCritical |= p.steps().get(i).critical();
                int missing = p.steps().size() - idx;
                if (anyCritical || strict != Strictness.FORGIVING) {
                    slip(Slip.Kind.MISSING_STEP, true);
                    status = PotState.Status.RUINED;
                    return;
                }
                for (int i = 0; i < missing && !closed(); i++) slip(Slip.Kind.MISSING_STEP, false);
                if (closed()) return;
            }
            status = accuracy(true) < PotState.RUIN_BELOW ? PotState.Status.RUINED : PotState.Status.BOTTLED;
        }

        // ---- time ---------------------------------------------------------------------------------------------

        void advance(long t) {
            while (!closed() && !done()) {
                BrewStep s = step();
                switch (s.kind()) {
                    case HEAT -> {
                        if (heat != s.heat().orElseThrow()) {
                            cursor = Math.max(cursor, t);
                            return;
                        }
                        complete(Math.max(stepStart, heatSince), s.cue());
                    }
                    case SIMMER -> {
                        long required = metal.scaled(s.ticks());
                        boolean ok = setLevel == null ? heat.isOn() : heat == setLevel;
                        long from = Math.max(cursor, stepStart);
                        if (ok) {
                            long start = Math.max(from, heatSince + metal.settleTicks());
                            long gain = Math.max(0L, t - start);
                            if (simmerAcc + gain >= required) {
                                long doneAt = start + (required - simmerAcc);
                                lastSimmerReq = required;
                                complete(doneAt, s.cue());
                                hotAfterSimmer = 0;
                                obCursor = doneAt;
                                continue;
                            }
                            simmerAcc += gain;
                        } else {
                            long since = Math.max(stepStart, heatSince);
                            if (!cooledFlagged && t - since > metal.coolGraceTicks()) {
                                cooledFlagged = true;
                                slip(Slip.Kind.COOLED, s.critical());
                            }
                        }
                        cursor = Math.max(cursor, t);
                        return;
                    }
                    case MATURE -> {
                        long required = metal.scaled(s.ticks());
                        if (t - stepStart >= required) {
                            lastSimmerReq = -1;
                            complete(stepStart + required, s.cue());
                            continue;
                        }
                        cursor = Math.max(cursor, t);
                        return;
                    }
                    case STIR -> {
                        if (metal.autoStir() && progress == 0) {
                            long need = (long) s.stirTotal() * CauldronMetal.AUTO_STIR_TICKS;
                            if (t - stepStart >= need) {
                                autoStirred++;
                                complete(stepStart + need, s.cue());
                                continue;
                            }
                        }
                        cursor = Math.max(cursor, t);
                        return;
                    }
                    case ADD -> {
                        cursor = Math.max(cursor, t);
                        return;
                    }
                }
            }
        }

        void complete(long at, Optional<Cue> stepCue) {
            BrewStep s = step();
            if (s.kind() == BrewStep.Kind.HEAT) setLevel = s.heat().orElseThrow();
            if (s.kind() != BrewStep.Kind.SIMMER) {
                // only a simmer that has just finished can be overbrewed
                if (s.kind() == BrewStep.Kind.MATURE) lastSimmerReq = -1;
            }
            stepCue.ifPresent(c -> cue = c);
            idx++;
            stepStart = at;
            cursor = at;
            progress = 0;
            mainPos = 0;
            princePos = 0;
            mainAlive = true;
            princeAlive = false;
            princeThisStep = false;
            simmerAcc = 0;
            cooledFlagged = false;
            if (done() && status == PotState.Status.BREWING) status = PotState.Status.READY;
        }

        void integrateOverbrew(long t) {
            if (lastSimmerReq > 0 && heat.isOn() && t > obCursor) hotAfterSimmer += t - obCursor;
            obCursor = Math.max(obCursor, t);
        }

        void checkOverbrew() {
            if (lastSimmerReq <= 0) return;
            long limit = Math.round((metal.overbrewTolerance() - 1.0) * lastSimmerReq);
            boolean over = hotAfterSimmer > limit;
            lastSimmerReq = -1;
            hotAfterSimmer = 0;
            if (over) slip(Slip.Kind.OVERBREWED, false);
        }

        // ---- scoring ------------------------------------------------------------------------------------------

        void slip(Slip.Kind kind, boolean critical) {
            slips.add(new Slip(idx, kind, critical));
            if (critical && strict.criticalRuins()) {
                status = PotState.Status.RUINED;
                return;
            }
            if (slips.size() > strict.slipLimit()) status = PotState.Status.RUINED;
        }

        int accuracy(boolean withMetal) {
            int a = 100;
            for (Slip s : slips) a -= s.critical() ? strict.criticalCost() : strict.slipCost();
            a += PRINCE_BONUS * princeUsed;
            a -= CauldronMetal.AUTO_STIR_COST * autoStirred;
            if (prepN > 0) {
                double avg = prepSum / (double) prepN;
                a += (int) Math.max(-5, Math.min(5, Math.round((avg - 70) / 6.0)));
            }
            if (withMetal) a += metal.bonusFor(p.family());
            return Math.max(0, Math.min(130, a));
        }

        double roll(long salt) {
            return new SplittableRandom(seed * 0x9E3779B97F4A7C15L + salt).nextDouble();
        }

        int doses(long end) {
            int doses = p.doses();
            if (metal.leakChancePerDay() > 0 && firstTime != Long.MIN_VALUE) {
                long days = Math.max(0, (end - firstTime) / BrewStep.TICKS_PER_DAY);
                for (long d = 0; d < days && doses > 1; d++) {
                    if (roll(1_000_003L + d) < metal.leakChancePerDay()) doses--;
                }
            }
            return doses;
        }

        PotState state(long now) {
            long end = Math.max(now, lastTime);
            long wait = 0;
            Optional<HeatLevel> want = Optional.ofNullable(setLevel);
            if (!done() && !closed()) {
                BrewStep s = step();
                switch (s.kind()) {
                    case SIMMER -> wait = Math.max(0, metal.scaled(s.ticks()) - simmerAcc);
                    case MATURE -> wait = Math.max(0, metal.scaled(s.ticks()) - (end - stepStart));
                    case HEAT -> want = s.heat();
                    default -> {
                    }
                }
            }
            Cue shown;
            if (status.spoiled()) {
                shown = new Cue(p.failure().colour(), Cue.Vapour.SMOKE);
            } else {
                float k = Math.min(1f, slips.size() * SLIP_TINT);
                shown = new Cue(Cue.blend(cue.colour(), p.failure().colour(), k), cue.vapour());
            }
            boolean judged = status == PotState.Status.BOTTLED || status == PotState.Status.READY;
            return new PotState(status, idx, p.steps().size(), progress, wait, want, slips, accuracy(judged),
                    princeUsed, shown, doses(end));
        }
    }
}
