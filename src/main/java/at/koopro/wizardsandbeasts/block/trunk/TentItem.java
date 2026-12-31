package at.koopro.wizardsandbeasts.block.trunk;

import at.koopro.wizardsandbeasts.registry.ModDimensions;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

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
        if (result == InteractionResult.FAIL && context.getPlayer() instanceof ServerPlayer player) {
            BlockPlaceContext put = updatePlacementContext(context);
            Component why = context.getLevel().dimension().equals(ModDimensions.EXTENSION_REALM) || put == null
                    ? Component.translatable("message.wizards_and_beasts.tent.inside_realm")
                    : TentCanvasBlock.whyNot(player.level(), put.getClickedPos(), player);
            player.displayClientMessage(why.copy().withStyle(ChatFormatting.GRAY), true);
        }
        return result;
    }
}
