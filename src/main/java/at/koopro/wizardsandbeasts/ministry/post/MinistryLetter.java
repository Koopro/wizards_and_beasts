package at.koopro.wizardsandbeasts.ministry.post;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.util.InventoryHandover;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * A Ministry letter on paper: a written book in an envelope of our own, so a summons with its way and its deadline can
 * be read again after the chat has forgotten it. For the letters a wizard has to act on; everything else goes through
 * {@link MinistryPost#send}.
 */
@NullMarked
public final class MinistryLetter {

    private static final Identifier MODEL = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "ministry_letter");
    private static final String KEY = "ministry.wizards_and_beasts.post.";

    private MinistryLetter() {}

    /** Hands over the letter and says in one line that it has come. Each of {@code pages} is a page of its own. */
    public static void send(ServerPlayer recipient, Component subject, List<Component> pages) {
        InventoryHandover.giveOrDrop(recipient, write(subject, pages));
        recipient.sendSystemMessage(Component.literal("\u2709 ").withStyle(ChatFormatting.GOLD)
                .append(subject.copy().withStyle(ChatFormatting.YELLOW)));
        recipient.sendSystemMessage(Component.translatable(KEY + "arrived").withStyle(ChatFormatting.GRAY));
        recipient.level().playSound(null, recipient.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS,
                0.7f, 1.0f);
    }

    /** The letter itself: the first page under the Ministry's heading, the rest as they come. */
    public static ItemStack write(Component subject, List<Component> pages) {
        MutableComponent first = Component.empty()
                .append(Component.translatable(KEY + "header").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD))
                .append("\n").append(subject.copy().withStyle(ChatFormatting.UNDERLINE)).append("\n\n")
                .append(pages.getFirst());
        List<Filterable<Component>> bound = new java.util.ArrayList<>();
        bound.add(Filterable.passThrough(first));
        pages.stream().skip(1).map(Filterable::<Component>passThrough).forEach(bound::add);
        ItemStack letter = new ItemStack(Items.WRITTEN_BOOK);
        letter.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Ministry letter"),
                "Ministry of Magic", 0, bound, true));
        letter.set(DataComponents.CUSTOM_NAME, subject.copy().withStyle(style -> style.withItalic(false)));
        letter.set(DataComponents.ITEM_MODEL, MODEL);
        letter.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
        return letter;
    }

    public static boolean isLetter(ItemStack stack) {
        return MODEL.equals(stack.get(DataComponents.ITEM_MODEL));
    }

    /** A line in a letter that does something when it is clicked. */
    public static Component reply(Component label, String command) {
        return label.copy().withStyle(style -> style.withColor(ChatFormatting.DARK_BLUE).withUnderlined(true)
                .withClickEvent(new ClickEvent.RunCommand(command)));
    }
}
