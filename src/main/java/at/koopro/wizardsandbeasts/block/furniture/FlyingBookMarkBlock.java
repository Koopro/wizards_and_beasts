package at.koopro.wizardsandbeasts.block.furniture;

import at.koopro.wizardsandbeasts.registry.FurnitureBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Where a flying book belongs. The book used to be this block; now the block only stands in structure templates and in
 * worlds saved before, and the first time it ticks it lets a {@link FlyingBookEntity} go and is gone. A template may
 * thus be placed again (Diagon Alley rebuilds itself) without a second book: the old one of the same spot goes first.
 */
@NullMarked
public class FlyingBookMarkBlock extends FurnitureBlock implements EntityBlock {

    public FlyingBookMarkBlock(BlockBehaviour.Properties properties, Spec spec) {
        super(properties, spec);
    }

    @Override
    protected MapCodec<? extends FlyingBookMarkBlock> codec() {
        return simpleCodec(properties -> new FlyingBookMarkBlock(properties, spec()));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MovingPropBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                           BlockEntityType<T> type) {
        return level.isClientSide() || type != FurnitureBlocks.MOVING_PROP.get() ? null
                : (at, pos, mark, blockEntity) -> letGo((ServerLevel) at, pos, mark);
    }

    private static void letGo(ServerLevel level, BlockPos pos, BlockState mark) {
        level.setBlockAndUpdate(pos, mark.getFluidState().createLegacyBlock());
        FlyingBookEntity.replaceAt(level, pos, mark.getValue(FACING).toYRot());
    }
}
