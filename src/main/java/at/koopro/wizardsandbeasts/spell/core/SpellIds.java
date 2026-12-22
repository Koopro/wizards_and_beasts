package at.koopro.wizardsandbeasts.spell.core;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.resources.Identifier;

public final class SpellIds {
    private SpellIds() {}

    public static boolean matches(String id, String baseId) {
        if (id == null || baseId == null) return false;
        return baseId.equals(id) || (WizardsAndBeastsMod.MODID + ":" + baseId).equals(id);
    }

    public static String namespaced(String baseId) {
        return WizardsAndBeastsMod.MODID + ":" + baseId;
    }

    /** The spell's full id. Java spells carry a bare one ("protego"), data spells already a namespaced one. */
    public static Identifier key(String id) {
        return Identifier.parse(id.indexOf(':') < 0 ? namespaced(id) : id);
    }
}
