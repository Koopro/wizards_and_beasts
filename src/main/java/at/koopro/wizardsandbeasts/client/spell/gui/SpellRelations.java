package at.koopro.wizardsandbeasts.client.spell.gui;

import at.koopro.wizardsandbeasts.spell.core.JsonSpell;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.SpellRequirement;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Which spells a spell's card names beside it: the ones its definition is tied to (Rennervate wakes what Stupefy
 * stuns, Lumos Maxima is Lumos grown), read in both directions, then the ones it opens the way to. All of it is what
 * the spell files already say; nothing here is a combination the game would reward.
 */
@NullMarked
final class SpellRelations {

    /** Enough to be of use without turning the card into a list. */
    private static final int MOST = 4;

    private SpellRelations() {}

    /** Up to {@value #MOST} castable spells, the closest ties first. */
    static List<Spell> of(Spell spell) {
        Set<Spell> tied = new LinkedHashSet<>();
        Set<Spell> opened = new LinkedHashSet<>();
        Spell own = relatedTo(spell);
        if (own != null) {
            tied.add(own);
        }
        for (Spell other : Spells.all()) {
            if (relatedTo(other) == spell) {
                tied.add(other);
            } else if (asksFor(other.getRequirement(), spell)) {
                opened.add(other);
            }
        }
        tied.addAll(opened);
        List<Spell> out = new ArrayList<>(MOST);
        for (Spell other : tied) {
            if (other != spell && other.isImplemented() && out.size() < MOST) {
                out.add(other);
            }
        }
        return out;
    }

    private static @Nullable Spell relatedTo(Spell spell) {
        return spell instanceof JsonSpell json
                ? json.definition().relatedSpell().map(id -> Spells.byId(id.toString())).orElse(null)
                : null;
    }

    private static boolean asksFor(SpellRequirement requirement, Spell spell) {
        for (SpellRequirement clause : requirement.clauses()) {
            if (asksFor(clause, spell)) {
                return true;
            }
        }
        String id = requirement.getPrerequisiteId();
        return id != null && Spells.byId(id) == spell;
    }
}
