package at.koopro.wizardsandbeasts.block.trunk;

import at.koopro.wizardsandbeasts.registry.ModDimensions;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/** The tent, packed up. Pitched, its entrance is at the block that was clicked and it reaches away from the player. */
@NullMarked
public final class TentItem extends BlockItem {

    public TentItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public @Nullable BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        return BlockPlaceContext.at(context, context.getClickedPos().relative(context.getHorizontalDirection()), Direction.UP);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        InteractionResult result = super.place(context);
        if (result == InteractionResult.FAIL && context.getPlayer() != null && !context.getLevel().isClientSide()) {
            boolean realm = context.getLevel().dimension().equals(ModDimensions.EXTENSION_REALM);
            context.getPlayer().displayClientMessage(Component.translatable(realm
                    ? "message.wizards_and_beasts.tent.inside_realm" : "message.wizards_and_beasts.tent.no_room")
                    .withStyle(ChatFormatting.GRAY), true);
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> adder,
                                TooltipFlag flag) {
        super.appendHoverText(stack, context, display, adder, flag);
        adder.accept(Component.translatable("block.wizards_and_beasts.tent_canvas.desc").withStyle(ChatFormatting.GRAY));
    }
}
