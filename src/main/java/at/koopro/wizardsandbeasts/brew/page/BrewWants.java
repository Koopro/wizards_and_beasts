package at.koopro.wizardsandbeasts.brew.page;

import at.koopro.wizardsandbeasts.brew.knowledge.BrewKnowledge;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedure;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedures;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the potions a player knows ask for: each ingredient, and every tool, with the name of the easiest potion that
 * needs it. A shop uses it to say what a jar is good for. Ingredients named by a tag are left out, since no one item
 * is meant.
 */
@NullMarked
public final class BrewWants {

    private BrewWants() {}

    public static Map<Identifier, Component> of(ServerPlayer player) {
        List<BrewProcedure> known = BrewProcedures.all().stream()
                .filter(recipe -> BrewKnowledge.knows(player, recipe.id()))
                .sorted(Comparator.comparingInt(BrewProcedure::grade).thenComparing(BrewProcedure::id))
                .toList();
        Map<Identifier, Component> out = new HashMap<>();
        for (BrewProcedure recipe : known) {
            List<BrewNeeds.Need> needs = new ArrayList<>(BrewNeeds.of(recipe.steps()));
            needs.addAll(BrewNeeds.tools(recipe.steps(), (item, prep) -> 0)); // as for somebody with empty hands
            for (BrewNeeds.Need need : needs) {
                Identifier item = Identifier.tryParse(need.item());
                if (item != null) {
                    out.putIfAbsent(item, BrewKnowledge.name(recipe.id()));
                }
            }
        }
        return out;
    }
}
