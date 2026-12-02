package at.koopro.wizardsandbeasts.brew.page;

import at.koopro.wizardsandbeasts.block.brew.CauldronBlockEntity;
import at.koopro.wizardsandbeasts.brew.knowledge.KnownRecipesView;
import at.koopro.wizardsandbeasts.brew.knowledge.PotionRecipeItem;
import at.koopro.wizardsandbeasts.brew.knowledge.RecipeSources;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.network.brew.BrewPageOpenS2CPayload;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.spell.learning.book.SpellBooks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * The brewing page (brewing remake P5): a potions textbook opened beside the cauldron. Right-click the pot with the
 * book; the page lists the book's recipes, the brewer picks one, and from then on it reads the pot and ticks the steps
 * off. The acts stay in the world (owner 2026-12-01: hybrid, the screen is the open textbook).
 *
 * <p>Which books: every {@link PotionRecipeItem} (the textbooks and loose recipe pages) and the Half-Blood Prince's
 * copy of Advanced Potion-Making (HBP9), a spell textbook here, which also shows his notes in the margin.
 *
 * <p>The screen judges nothing it acts on: choosing a recipe goes back through {@link #choose}, which checks the book
 * is still in that hand, still holds the recipe and the pot is in reach.
 */
@NullMarked
public final class BrewPage {

    /** The Prince's book is a copy of Libatius Borage's N.E.W.T. text (HBP9). */
    public static final String PRINCE_BOOK = "half_blood_princes_potion_book";
    private static final String PRINCE_TEXT = "advanced_potion_making";
    private static final double REACH = 6.0;
    private static final String KEY = "brew.wizards_and_beasts.page.";

    private BrewPage() {
    }

    /** The Half-Blood Prince's annotated copy. */
    public static boolean isPrince(ItemStack stack) {
        String book = stack.get(ModDataComponents.SPELL_BOOK.get());
        return book != null && PRINCE_BOOK.equals(SpellBooks.path(book));
    }

    /** Whether {@code stack} opens the brewing page at a pot. */
    public static boolean isBook(ItemStack stack) {
        return stack.getItem() instanceof PotionRecipeItem || isPrince(stack);
    }

    /** The recipes the page shows for {@code stack}; {@code server} reads the data, the client its synced copy. */
    public static List<String> recipesIn(ItemStack stack, boolean server) {
        if (isPrince(stack)) {
            return server ? RecipeSources.recipes(Identifier.fromNamespaceAndPath("wizards_and_beasts", PRINCE_TEXT))
                    : KnownRecipesView.book(PRINCE_TEXT);
        }
        return stack.getItem() instanceof PotionRecipeItem ? PotionRecipeItem.recipesIn(stack, server) : List.of();
    }

    /** Opens the page for {@code player} at the pot at {@code pos}, with the book in {@code hand}. */
    public static void open(ServerPlayer player, BlockPos pos, InteractionHand hand) {
        ItemStack book = player.getItemInHand(hand);
        List<String> recipes = recipesIn(book, true);
        if (recipes.isEmpty()) {
            PlayerFeedback.actionBar(player, Component.translatable(KEY + "blank"));
            return;
        }
        PacketDistributor.sendToPlayer(player, new BrewPageOpenS2CPayload(pos, hand.ordinal(), recipes, isPrince(book)));
    }

    /** The brewer picked {@code recipeId} on the page. */
    public static void choose(ServerPlayer player, BlockPos pos, int hand, String recipeId) {
        if (hand < 0 || hand >= InteractionHand.values().length) return;
        if (player.distanceToSqr(pos.getCenter()) > REACH * REACH) return;
        ItemStack book = player.getItemInHand(InteractionHand.values()[hand]);
        if (!isBook(book) || !recipesIn(book, true).contains(recipeId)) return;
        if (!(player.level().getBlockEntity(pos) instanceof CauldronBlockEntity pot)) return;
        CauldronBlockEntity.ChooseResult result = pot.choose(recipeId, player);
        if (result != CauldronBlockEntity.ChooseResult.CHOSEN) {
            PlayerFeedback.actionBar(player, Component.translatable(KEY + "refused."
                    + result.name().toLowerCase(java.util.Locale.ROOT)));
        }
    }
}
