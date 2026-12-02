package at.koopro.wizardsandbeasts.admin.brew;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The ids brew and recipe values are addressed by, all in this mod's namespace:
 * <pre>
 * brew/&lt;ns&gt;/&lt;brew&gt;/enabled            brew/&lt;ns&gt;/&lt;brew&gt;/effects
 * brew_recipe/&lt;ns&gt;/&lt;recipe&gt;/time_scale  brew_recipe/&lt;ns&gt;/&lt;recipe&gt;/grade
 * </pre>
 * A recipe is a brewing procedure (brew.process.BrewProcedure, brewing remake 2026-12-02); its old heat-time,
 * failure, tier and ingredient-count settings went with the old recipe format.
 * <pre>
 * </pre>
 * The property is always the last path segment (up to its first dot), so {@code AdminLangKeys} finds one shared
 * text per property, as for spells, heritages and creatures.
 */
@NullMarked
public final class BrewSettingIds {

    public static final String BREW = "brew/";
    public static final String RECIPE = "brew_recipe/";
    public static final String ENABLED = "enabled";
    public static final String EFFECTS = "effects";
    public static final String TIME_SCALE = "time_scale";
    public static final String GRADE = "grade";

    private BrewSettingIds() {}

    public enum Kind { BREW, RECIPE }

    /**
     * @param target   the brew or recipe id, {@code ns:path}
     * @param property the property, e.g. {@code time_scale}
     * @param item     unused since the remake; always null
     */
    public record Parsed(Kind kind, String target, String property, @Nullable String item) {}

    public static Identifier brew(String brewId, String property) {
        return of(BREW, brewId, property);
    }

    public static Identifier recipe(String recipeId, String property) {
        return of(RECIPE, recipeId, property);
    }


    private static Identifier of(String prefix, String targetId, String property) {
        Identifier target = Identifier.parse(targetId);
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
                prefix + target.getNamespace() + "/" + target.getPath() + "/" + property);
    }

    public static @Nullable Parsed parse(Identifier id) {
        if (!WizardsAndBeastsMod.MODID.equals(id.getNamespace())) {
            return null;
        }
        String path = id.getPath();
        Kind kind;
        String rest;
        if (path.startsWith(RECIPE)) {
            kind = Kind.RECIPE;
            rest = path.substring(RECIPE.length());
        } else if (path.startsWith(BREW)) {
            kind = Kind.BREW;
            rest = path.substring(BREW.length());
        } else {
            return null;
        }
        int firstSlash = rest.indexOf('/');
        int lastSlash = rest.lastIndexOf('/');
        if (firstSlash <= 0 || lastSlash <= firstSlash) {
            return null;
        }
        String target = rest.substring(0, firstSlash) + ":" + rest.substring(firstSlash + 1, lastSlash);
        String last = rest.substring(lastSlash + 1);
        return new Parsed(kind, target, last, null);
    }

    public static boolean isBrewSetting(Identifier id) {
        return parse(id) != null;
    }
}
