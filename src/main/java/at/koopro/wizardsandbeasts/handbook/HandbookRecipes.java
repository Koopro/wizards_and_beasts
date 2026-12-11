package at.koopro.wizardsandbeasts.handbook;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The crafting recipes a handbook page shows, drawn from the server's own recipe manager when the book is sent.
 *
 * <p>A client in 1.21 is not sent the recipes themselves, so a page cannot look one up on its own; and copying the
 * ingredients into the page would let the two drift apart. The server therefore sketches each recipe a page names
 * (which items may go in which slot, and what comes out) and sends the sketches with the book.
 */
@NullMarked
public final class HandbookRecipes {

    private HandbookRecipes() {}

    /**
     * One crafting recipe as a page draws it.
     *
     * @param width  the grid's width: the recipe's own for a shaped recipe, three for a shapeless one
     * @param slots  each slot's accepted items, row by row; an empty list is an empty slot
     */
    public record Sketch(int width, List<List<Identifier>> slots, Identifier result, int count, boolean shapeless) {
        public static final Codec<Sketch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("width").forGetter(Sketch::width),
                Identifier.CODEC.listOf().listOf().fieldOf("slots").forGetter(Sketch::slots),
                Identifier.CODEC.fieldOf("result").forGetter(Sketch::result),
                Codec.INT.fieldOf("count").forGetter(Sketch::count),
                Codec.BOOL.fieldOf("shapeless").forGetter(Sketch::shapeless)
        ).apply(instance, Sketch::new));
    }

    public static final Codec<Map<Identifier, Sketch>> MAP_CODEC = Codec.unboundedMap(Identifier.CODEC, Sketch.CODEC);

    /** Sketches every recipe a page of {@code book} names. A recipe that does not exist, or is not crafting, is left out. */
    public static Map<Identifier, Sketch> sketch(MinecraftServer server, HandbookBook book) {
        Map<Identifier, Sketch> out = new LinkedHashMap<>();
        for (HandbookEntry entry : book.entries()) {
            for (HandbookPage page : entry.pages()) {
                if (page instanceof HandbookPage.Recipe recipe && !out.containsKey(recipe.recipeId())) {
                    sketchOf(server, recipe.recipeId()).ifPresent(s -> out.put(recipe.recipeId(), s));
                }
            }
        }
        return out;
    }

    private static Optional<Sketch> sketchOf(MinecraftServer server, Identifier id) {
        Optional<RecipeHolder<?>> holder = server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id));
        if (holder.isEmpty()) {
            return Optional.empty();
        }
        Recipe<?> recipe = holder.get().value();
        List<List<Identifier>> slots = new ArrayList<>();
        int width;
        boolean shapeless;
        ItemStack result;
        if (recipe instanceof ShapedRecipe shaped) {
            width = shaped.getWidth();
            shapeless = false;
            for (Optional<Ingredient> slot : shaped.getIngredients()) {
                slots.add(slot.map(HandbookRecipes::items).orElse(List.of()));
            }
            result = shaped.assemble(CraftingInput.EMPTY, server.registryAccess());
        } else if (recipe instanceof ShapelessRecipe loose) {
            width = 3;
            shapeless = true;
            for (Ingredient ingredient : loose.placementInfo().ingredients()) {
                slots.add(items(ingredient));
            }
            result = loose.assemble(CraftingInput.EMPTY, server.registryAccess());
        } else {
            return Optional.empty();
        }
        if (result.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Sketch(width, slots, BuiltInRegistries.ITEM.getKey(result.getItem()), result.getCount(), shapeless));
    }

    private static List<Identifier> items(Ingredient ingredient) {
        List<Identifier> ids = new ArrayList<>();
        ingredient.items().forEach((Holder<net.minecraft.world.item.Item> item) ->
                item.unwrapKey().ifPresent(key -> ids.add(key.identifier())));
        return ids;
    }
}
