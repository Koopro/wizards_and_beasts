package at.koopro.wizardsandbeasts.wand.display;

import at.koopro.wizardsandbeasts.util.InventoryHandover;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.NullMarked;

import java.util.function.Consumer;

/**
 * The wand box in hand. Placed against a block it is a box; used in the air it opens: the wand goes to the player
 * and the empty box stays.
 */
@NullMarked
public class WandBoxItem extends BlockItem {

    public WandBoxItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack box = player.getItemInHand(hand);
        ItemStack wand = WandBoxes.contents(box);
        if (wand.isEmpty()) {
            return super.use(level, player, hand);
        }
        if (!level.isClientSide()) {
            ItemStack empty = box.copyWithCount(1);
            empty.remove(DataComponents.CONTAINER);
            // The empty box takes the hand slot first: given first, the wand could land in the slot the box just
            // left and be overwritten by it.
            if (box.getCount() == 1) {
                player.setItemInHand(hand, empty);
            } else {
                box.shrink(1);
                InventoryHandover.giveOrDrop(player, empty);
            }
            InventoryHandover.giveOrDrop(player, wand);
            level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.9f, 1.1f);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        ItemStack wand = WandBoxes.contents(stack);
        if (wand.isEmpty()) {
            tooltip.accept(Component.translatable("item.wizards_and_beasts.wand_box.empty").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.accept(Component.translatable("item.wizards_and_beasts.wand_box.holds", wand.getHoverName())
                    .withStyle(ChatFormatting.GRAY));
            tooltip.accept(Component.translatable("item.wizards_and_beasts.wand_box.open_hint")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
