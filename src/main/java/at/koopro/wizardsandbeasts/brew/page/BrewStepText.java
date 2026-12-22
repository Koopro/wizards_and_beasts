package at.koopro.wizardsandbeasts.brew.page;

import at.koopro.wizardsandbeasts.brew.process.BrewStep;
import at.koopro.wizardsandbeasts.brew.process.HeatLevel;
import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import at.koopro.wizardsandbeasts.brew.process.Strictness;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.Locale;

/**
 * A recipe step written out the way the board in the Potions dungeon has it ("Add 2 powdered moonstone",
 * "Stir anticlockwise 7 times", "Simmer 70 seconds"). One writer for the brewing page and the JEI view, so the two never
 * disagree about what a step says.
 */
@NullMarked
public final class BrewStepText {

    private static final String KEY = "brew.wizards_and_beasts.step.";

    private BrewStepText() {
    }

    /** The step as the board says it. */
    public static Component line(BrewStep step) {
        return switch (step.kind()) {
            case HEAT -> {
                HeatLevel heat = step.heat().orElse(HeatLevel.MEDIUM);
                yield heat == HeatLevel.OFF ? Component.translatable(KEY + "heat_off")
                        : Component.translatable(KEY + "heat", heatName(heat));
            }
            case ADD -> Component.translatable(step.count() > 1 ? KEY + "add_many" : KEY + "add",
                    ingredient(step.item().orElse(""), step.prep()), step.count());
            case STIR -> stirs(step.stir());
            case SIMMER -> Component.translatable(KEY + "simmer", duration(step.ticks()));
            case MATURE -> Component.translatable(KEY + "mature", duration(step.ticks()));
        };
    }

    /** The Half-Blood Prince's margin note for this step (HBP9), or null when he left this one alone. */
    public static @org.jspecify.annotations.Nullable Component princeNote(BrewStep step) {
        if (step.prince().isEmpty()) return null;
        BrewStep.Prince prince = step.prince().get();
        if (prince.prep().isPresent()) {
            return Component.translatable(KEY + "prince.prep", prepVerb(prince.prep().get()), prepVerb(step.prep()));
        }
        if (prince.stir().isPresent()) {
            return Component.translatable(KEY + "prince.stir", stirs(prince.stir().get()));
        }
        return null;
    }

    /** "Stir anticlockwise 7 times, then clockwise once". */
    public static Component stirs(List<BrewStep.StirRun> runs) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < runs.size(); i++) {
            BrewStep.StirRun run = runs.get(i);
            Component one = Component.translatable(switch (run.count()) {
                case 1 -> KEY + "run_once";
                case 2 -> KEY + "run_twice";
                default -> KEY + "run";
            },
                    Component.translatable(KEY + "dir." + run.dir().getSerializedName()), run.count());
            out.append(i == 0 ? one : Component.translatable(KEY + "then", one));
        }
        return Component.translatable(KEY + "stir", out);
    }

    /** "powdered moonstone", or the bare name when it goes in as it comes. */
    public static Component ingredient(String item, PrepForm prep) {
        Component name = itemName(item);
        return prep == PrepForm.RAW ? name
                : Component.translatable(KEY + "prepared", prepAdjective(prep), name);
    }

    public static Component itemName(String item) {
        if (item.startsWith("#")) {
            String path = item.substring(item.indexOf(':') + 1);
            return Component.translatableWithFallback("tag.item." + item.substring(1).replace(':', '.'),
                    path.replace('_', ' '));
        }
        Identifier id = Identifier.tryParse(item);
        Item it = id == null ? null : BuiltInRegistries.ITEM.getValue(id);
        return it == null ? Component.literal(item) : new ItemStack(it).getHoverName();
    }

    /** The stack the step wants, for an icon (an empty stack for a tag). */
    public static ItemStack stack(String item) {
        if (item.startsWith("#")) return ItemStack.EMPTY;
        Identifier id = Identifier.tryParse(item);
        Item it = id == null ? null : BuiltInRegistries.ITEM.getValue(id);
        return it == null ? ItemStack.EMPTY : new ItemStack(it);
    }

    public static Component prepAdjective(PrepForm prep) {
        return Component.translatable(KEY + "prep." + prep.getSerializedName());
    }

    private static Component prepVerb(PrepForm prep) {
        return Component.translatable(KEY + "verb." + prep.getSerializedName());
    }

    public static Component heatName(HeatLevel heat) {
        return Component.translatable("block.wizards_and_beasts.potion_burner.heat." + heat.getSerializedName());
    }

    /** "70 seconds", "3 minutes", "2 days": game time, as the brewer waits it. */
    public static Component duration(long ticks) {
        if (ticks >= BrewStep.TICKS_PER_DAY) {
            double days = ticks / (double) BrewStep.TICKS_PER_DAY;
            String n = days == Math.rint(days) ? Integer.toString((int) days) : String.format(Locale.ROOT, "%.1f", days);
            return Component.translatable(KEY + "days", n);
        }
        if (ticks >= 1200 && ticks % 1200 == 0) return Component.translatable(KEY + "minutes", ticks / 1200);
        return Component.translatable(KEY + "seconds", Math.max(1, ticks / 20));
    }

    /** "O.W.L., fifth year · forgiving: slips cost quality" */
    public static Component grade(int grade, Strictness strictness) {
        return Component.translatable(KEY + "grade", Component.translatable(KEY + "year." + grade),
                Component.translatable(KEY + "strictness." + strictness.name().toLowerCase(Locale.ROOT)));
    }
}
