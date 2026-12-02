package at.koopro.wizardsandbeasts.admin.brew;

import at.koopro.wizardsandbeasts.admin.AdminSettings;
import at.koopro.wizardsandbeasts.admin.access.AdminCapability;
import at.koopro.wizardsandbeasts.admin.access.AdminContext;
import at.koopro.wizardsandbeasts.admin.config.AdminSetting;
import at.koopro.wizardsandbeasts.brew.Brew;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedure;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedures;
import at.koopro.wizardsandbeasts.brew.process.BrewStep;
import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import at.koopro.wizardsandbeasts.brew.Brews;
import at.koopro.wizardsandbeasts.brew.effect.BrewEffect;
import at.koopro.wizardsandbeasts.brew.effect.BrewEffectEntry;
import at.koopro.wizardsandbeasts.brew.tuning.BrewTuning;
import at.koopro.wizardsandbeasts.brew.tuning.BrewTuningService;
import at.koopro.wizardsandbeasts.network.admin.AdminBrewPayloads.BrewSummary;
import at.koopro.wizardsandbeasts.network.admin.AdminSettingDescriptor;
import at.koopro.wizardsandbeasts.network.admin.AdminSpellFact;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reads the effective brew and recipe registries for the Brewing section. Stores nothing: every value comes from
 * {@link Brews} / {@link BrewProcedures} (what the cauldron and the drink use) and the authored copies in
 * {@link BrewTuning}. Edits are settings ({@link BrewSettingProvider}) and never pass through here.
 */
@NullMarked
public final class BrewAdminService {

    private static final String FACT = "admin.wizards_and_beasts.brew_fact.";

    private BrewAdminService() {}

    public static boolean authorised(AdminContext actor) {
        return actor.canRead() && actor.canModify(AdminCapability.CONTENT);
    }

    /** Every brew the server has, in registration order. */
    public static List<BrewSummary> list() {
        List<BrewSummary> out = new ArrayList<>();
        for (Brew brew : Brews.all()) {
            out.add(summary(brew));
        }
        return List.copyOf(out);
    }

    /** The procedures that make {@code brewId}. */
    public static List<BrewProcedure> recipesFor(String brewId) {
        return BrewProcedures.making(brewId);
    }

    static BrewSummary summary(Brew brew) {
        List<BrewProcedure> recipes = recipesFor(brew.id());
        BrewProcedure recipe = recipes.isEmpty() ? null : recipes.get(0);
        Set<String> effects = new LinkedHashSet<>();
        List<String> shown = new ArrayList<>();
        for (BrewEffect.ApplyEffects.EffectSpec spec : drinkEffects(brew)) {
            effects.add(spec.id().toString());
            shown.add(spec.id().getPath() + " " + seconds(spec.duration()));
        }
        Brew authored = BrewTuning.authoredBrew(brew.id());
        return new BrewSummary(brew.id(), brew.displayName(), brew.color(), BrewTuning.enabled(brew.id()),
                recipe == null ? "" : recipe.id(),
                recipe == null ? "" : recipe.strictness().name(),
                recipe == null ? 0 : (int) Math.min(Integer.MAX_VALUE, timedTicks(recipe)),
                recipe == null ? 0 : recipe.steps().size(),
                difficulty(recipe),
                List.copyOf(effects), String.join(", ", shown),
                authored != null && BrewSettingProvider.effectsEditable(authored),
                brew.isSilverBased(),
                !BrewTuning.brewOverride(brew.id()).isEmpty()
                        || recipes.stream().anyMatch(r -> !BrewTuning.procedureOverride(r.id()).isEmpty()));
    }

    /** Every mob effect this brew applies when drunk, across its apply_effects components. */
    public static List<BrewEffect.ApplyEffects.EffectSpec> drinkEffects(Brew brew) {
        List<BrewEffect.ApplyEffects.EffectSpec> out = new ArrayList<>();
        for (BrewEffectEntry entry : brew.components()) {
            if (entry.component() instanceof BrewEffect.ApplyEffects apply) {
                out.addAll(apply.effects());
            }
        }
        return out;
    }

    /** A label from the school year it is taught in: the grade is what makes a recipe hard (and how unforgiving). */
    public static String difficulty(@Nullable BrewProcedure recipe) {
        if (recipe == null) {
            return "UNBREWABLE";
        }
        int g = recipe.grade();
        return g <= 2 ? "BASIC" : g <= 4 ? "STANDARD" : g == 5 ? "ADVANCED" : "MASTER";
    }

    /** Every simmer and maturing step, as tuned, in ticks. */
    public static long timedTicks(BrewProcedure recipe) {
        long total = 0;
        for (BrewStep step : recipe.steps()) {
            total += step.ticks();
        }
        return total;
    }

    private static String duration(long ticks) {
        return ticks >= 24000 ? String.format(Locale.ROOT, "%.1f days", ticks / 24000.0) : seconds((int) ticks);
    }

    private static String seconds(int ticks) {
        return ticks % 20 == 0 ? (ticks / 20) + "s" : String.format(Locale.ROOT, "%.1fs", ticks / 20.0);
    }

    // ── detail ──

    public record Detail(BrewSummary summary, List<AdminSpellFact> recipe, List<String> components,
                         List<AdminSettingDescriptor> settings) {}

    public static @Nullable Detail detail(String brewId, AdminContext viewer) {
        Brew brew = Brews.byId(brewId);
        if (brew == null) {
            return null;
        }
        List<AdminSpellFact> facts = new ArrayList<>();
        List<AdminSettingDescriptor> settings = new ArrayList<>();
        add(settings, BrewSettingIds.brew(brew.id(), BrewSettingIds.ENABLED), viewer);
        add(settings, BrewSettingIds.brew(brew.id(), BrewSettingIds.EFFECTS), viewer);
        for (BrewProcedure recipe : recipesFor(brew.id())) {
            facts.add(new AdminSpellFact(FACT + "recipe", recipe.id(), false));
            facts.add(new AdminSpellFact(FACT + "grade", recipe.grade() + " · " + recipe.strictness().name().toLowerCase(Locale.ROOT), false));
            facts.add(new AdminSpellFact(FACT + "steps", String.valueOf(recipe.steps().size()), false));
            List<String> ingredients = new ArrayList<>();
            for (BrewStep step : recipe.steps()) {
                if (step.kind() == BrewStep.Kind.ADD) {
                    ingredients.add(step.count() + "× " + step.item().orElse("?")
                            + (step.prep() == PrepForm.RAW ? "" : " (" + step.prep().getSerializedName() + ")"));
                }
            }
            facts.add(new AdminSpellFact(FACT + "ingredients", String.join(", ", ingredients), false));
            facts.add(new AdminSpellFact(FACT + "effective_time", duration(timedTicks(recipe)), false));
            recipe.requires().ifPresent(m -> facts.add(new AdminSpellFact(FACT + "requires", m.getSerializedName(), false)));
            add(settings, BrewSettingIds.recipe(recipe.id(), BrewSettingIds.TIME_SCALE), viewer);
            add(settings, BrewSettingIds.recipe(recipe.id(), BrewSettingIds.GRADE), viewer);
        }
        if (recipesFor(brew.id()).isEmpty()) {
            facts.add(new AdminSpellFact(FACT + "recipe", FACT + "no_recipe", true));
        }
        if (brew.isSilverBased()) {
            facts.add(new AdminSpellFact(FACT + "silver", brew.silverVariant(), false));
        }
        List<String> components = new ArrayList<>();
        for (BrewEffectEntry entry : brew.components()) {
            components.add(entry.component().type().getSerializedName() + " · " + entry.phase().getSerializedName());
        }
        return new Detail(summary(brew), List.copyOf(facts), List.copyOf(components), List.copyOf(settings));
    }

    private static void add(List<AdminSettingDescriptor> out, Identifier id, AdminContext viewer) {
        AdminSetting<?> setting = AdminSettings.registry().get(id);
        if (setting != null) {
            out.add(AdminSettingDescriptor.of(setting, viewer));
        }
    }
}
