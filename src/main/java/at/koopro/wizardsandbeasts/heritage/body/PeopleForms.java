package at.koopro.wizardsandbeasts.heritage.body;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.heritage.MagicalCondition;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The shapes a people or a condition can take beyond the everyday body (the heritage gate's "forms" button, owner
 * 2026-12-04): a full Veela's fury, a vampire's bat, a werewolf, an Obscurus. Only what that lineage can really
 * become: a half-Veela has no fury (GoF ch. 8), a dhampir no bat.
 */
@NullMarked
public final class PeopleForms {

    private PeopleForms() {}

    public static List<Identifier> of(@Nullable Heritage heritage, @Nullable HeritageVariant variant,
                                      @Nullable MagicalCondition condition) {
        List<Identifier> out = new ArrayList<>();
        if (heritage == Heritage.VEELA && variant == HeritageVariant.VEELA_FULL) {
            out.add(id("veela_harpy"));
        }
        if (heritage == Heritage.VAMPIRE && variant != HeritageVariant.VAMPIRE_DHAMPIR) {
            out.add(id("vampire_bat"));
        }
        if (condition != null) {
            Identifier form = switch (condition) {
                case LYCANTHROPY -> id("werewolf");
                case OBSCURUS -> id("obscurus");
                case VAMPIRISM -> id("vampire_bat");
            };
            if (!out.contains(form)) {
                out.add(form);
            }
        }
        return out;
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
    }
}
