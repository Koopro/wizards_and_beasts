package at.koopro.wizardsandbeasts.brew.page;

import at.koopro.wizardsandbeasts.brew.process.BrewStep;
import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a recipe asks for, held against what the brewer carries: the tick boxes in the Brewing Log and its "1 thing
 * missing". Pure, so it is tested without a game.
 *
 * <p>A raw ingredient counts for a prepared one, because the knife and the mortar are the brewer's own next step.
 * Moon-picked is the exception: no tool makes it ({@link PrepForm#MOONPICKED}), so a raw herb does not stand in.
 */
@NullMarked
public final class BrewNeeds {

    /** One ingredient of a recipe, all its additions in the same preparation counted together. */
    public record Need(String item, PrepForm prep, int count) {
    }

    /** How many of an item the brewer carries in exactly that preparation; {@code item} may be a {@code #tag}. */
    @FunctionalInterface
    public interface Carried {
        int count(String item, PrepForm prep);
    }

    private BrewNeeds() {
    }

    /** The recipe's ingredients in the order they first go in. */
    public static List<Need> of(List<BrewStep> steps) {
        Map<String, Need> needs = new LinkedHashMap<>();
        for (BrewStep step : steps) {
            if (step.kind() != BrewStep.Kind.ADD || step.item().isEmpty()) continue;
            String item = step.item().get();
            needs.merge(item + "|" + step.prep(), new Need(item, step.prep(), step.count()),
                    (a, b) -> new Need(a.item(), a.prep(), a.count() + b.count()));
        }
        return List.copyOf(needs.values());
    }

    /** Whether each need is met, in the same order. Raw stock is spent once, never ticked for two needs. */
    public static List<Boolean> met(List<Need> needs, Carried carried) {
        Map<String, Integer> raw = new HashMap<>();
        // what must go in raw takes its share first: it has no other source
        for (Need need : needs) {
            if (need.prep() == PrepForm.RAW) {
                int have = raw.computeIfAbsent(need.item(), i -> carried.count(i, PrepForm.RAW));
                raw.put(need.item(), have - need.count());
            }
        }
        List<Boolean> out = new ArrayList<>(needs.size());
        for (Need need : needs) {
            if (need.prep() == PrepForm.RAW) {
                out.add(carried.count(need.item(), PrepForm.RAW) >= need.count());
                continue;
            }
            int lacking = need.count() - carried.count(need.item(), need.prep());
            if (lacking <= 0 || need.prep() == PrepForm.MOONPICKED) {
                out.add(lacking <= 0);
                continue;
            }
            int have = raw.computeIfAbsent(need.item(), i -> carried.count(i, PrepForm.RAW));
            boolean enough = have >= lacking;
            if (enough) raw.put(need.item(), have - lacking);
            out.add(enough);
        }
        return List.copyOf(out);
    }

    /** How many ingredients are not met. */
    public static int missing(List<Need> needs, Carried carried) {
        return (int) met(needs, carried).stream().filter(m -> !m).count();
    }
}
