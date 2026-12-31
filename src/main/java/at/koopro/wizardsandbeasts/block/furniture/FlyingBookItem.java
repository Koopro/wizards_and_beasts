package at.koopro.wizardsandbeasts.block.furniture;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jspecify.annotations.NullMarked;

/** Let go against a block, the book takes off and makes that spot its own. It never places its block. */
@NullMarked
public class FlyingBookItem extends BlockItem {

    public FlyingBookItem(Block mark, Properties properties) {
        super(mark, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        if (!context.canPlace() || !context.getLevel().getFluidState(pos).isEmpty()) {
            return InteractionResult.FAIL;
        }
        if (context.getLevel() instanceof ServerLevel level) {
            FlyingBookEntity book = FlyingBookEntity.release(level, pos, context.getHorizontalDirection().getOpposite().toYRot());
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1f, 1f);
            level.gameEvent(context.getPlayer(), GameEvent.ENTITY_PLACE, book.position());
            context.getItemInHand().consume(1, context.getPlayer());
        }
        return InteractionResult.SUCCESS;
    }
}
