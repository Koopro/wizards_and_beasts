package at.koopro.wizardsandbeasts.animagus.ritual;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import org.jspecify.annotations.NullMarked;

import java.util.function.Consumer;

/**
 * "A silver teaspoon of dew from a place that neither sunlight nor human feet have touched for seven full days"
 * (Pottermore Presents, via Wizarding World). Used on a shaded block it marks the spot; used on it again seven days
 * later it takes the dew.
 */
@NullMarked
public class SilverTeaspoonItem extends Item {

    public SilverTeaspoonItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (context.getPlayer() instanceof ServerPlayer player) {
            return AnimagusRitualService.useTeaspoon(player, context.getClickedPos(), context.getHand());
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        tooltipAdder.accept(Component.translatable("item.wizards_and_beasts.silver_teaspoon.hint")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }
}
