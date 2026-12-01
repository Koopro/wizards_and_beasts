package at.koopro.wizardsandbeasts.brew.process;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Writes the event log of somebody who follows a procedure exactly, textbook or the Prince's way. */
final class PerfectBrewer {

    private PerfectBrewer() {
    }

    static List<PotEvent> run(BrewProcedure p, CauldronMetal metal, boolean prince, long start) {
        List<PotEvent> out = new ArrayList<>();
        long t = start;
        HeatLevel heat = HeatLevel.OFF;
        out.add(new PotEvent.Heat(t, heat));
        for (BrewStep s : p.steps()) {
            t += 5;
            switch (s.kind()) {
                case HEAT -> {
                    heat = s.heat().orElseThrow();
                    out.add(new PotEvent.Heat(t, heat));
                }
                case ADD -> {
                    PrepForm prep = prince && s.prince().flatMap(BrewStep.Prince::prep).isPresent()
                            ? s.prince().get().prep().get() : s.prep();
                    String item = s.item().orElseThrow();
                    Set<String> tags = item.startsWith("#") ? Set.of(item.substring(1)) : Set.of();
                    for (int i = 0; i < s.count(); i++) {
                        out.add(new PotEvent.Add(t, item.startsWith("#") ? "test:donor" : item, tags, prep,
                                prep == PrepForm.RAW || prep == PrepForm.MOONPICKED ? -1 : 70));
                        t += 2;
                    }
                }
                case STIR -> {
                    List<BrewStep.StirRun> runs = prince && s.prince().flatMap(BrewStep.Prince::stir).isPresent()
                            ? s.prince().get().stir().get() : s.stir();
                    for (BrewStep.StirRun r : runs) {
                        for (int i = 0; i < r.count(); i++) {
                            out.add(new PotEvent.Stir(t, r.dir()));
                            t += 2;
                        }
                    }
                }
                case SIMMER -> t += metal.settleTicks() + metal.scaled(s.ticks()) + 1;
                case MATURE -> t += metal.scaled(s.ticks()) + 1;
            }
        }
        // take it off the heat before bottling so a long last simmer is never overbrewed by the test's own pause
        out.add(new PotEvent.Bottle(t + 5));
        return out;
    }
}
