package at.koopro.wizardsandbeasts.brew.knowledge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.NullMarked;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * The brewing recipes one player has learned: from a textbook, a loose page, a lesson, or a successful experiment.
 * The basics everyone knows ({@code brew_recipe_sources/basic.json}) are not written here -- they are known by
 * everyone, so a datapack can change them without touching saves.
 *
 * @param brewed batches this player has brought off, whatever they were
 */
@NullMarked
public record BrewRecipeBook(Set<String> known, int brewed) {

    public static final BrewRecipeBook EMPTY = new BrewRecipeBook(Set.of(), 0);

    public static final Codec<BrewRecipeBook> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.listOf().optionalFieldOf("known", List.of()).forGetter(b -> List.copyOf(b.known())),
            Codec.INT.optionalFieldOf("brewed", 0).forGetter(BrewRecipeBook::brewed)
    ).apply(i, (list, brewed) -> new BrewRecipeBook(Set.copyOf(list), brewed)));

    public BrewRecipeBook {
        known = Set.copyOf(new TreeSet<>(known));
        brewed = Math.max(0, brewed);
    }

    public boolean has(String recipeId) {
        return known.contains(recipeId);
    }

    public BrewRecipeBook with(Collection<String> recipeIds) {
        TreeSet<String> next = new TreeSet<>(known);
        next.addAll(recipeIds);
        return new BrewRecipeBook(next, brewed);
    }

    /** The same book after one more good batch. */
    public BrewRecipeBook withBatch() {
        return new BrewRecipeBook(known, brewed + 1);
    }
}
