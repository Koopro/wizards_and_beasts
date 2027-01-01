package at.koopro.wizardsandbeasts.artefact.staircase;

import at.koopro.wizardsandbeasts.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The stone a moving staircase turns about, set in the middle of a landing three blocks wide. Stairs that start beside
 * the landing belong to it. It sends them round when it pleases, when somebody is on them, when it is touched and when
 * it gets a redstone signal.
 */
@NullMarked
public final class StaircasePivotBlock extends BaseEntityBlock {

    public static final MapCodec<StaircasePivotBlock> CODEC = simpleCodec(StaircasePivotBlock::new);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public StaircasePivotBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(POWERED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && server.getBlockEntity(pos) instanceof StaircasePivotBlockEntity pivot) {
            StaircasePivotBlockEntity.Answer answer = pivot.turn(server);
            if (answer != StaircasePivotBlockEntity.Answer.TURNS) {
                player.displayClientMessage(Component.translatable("staircase.wizards_and_beasts." + answer.key()), true);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block by, @Nullable Orientation orientation, boolean moved) {
        boolean signal = level.hasNeighborSignal(pos);
        if (level instanceof ServerLevel server && signal != state.getValue(POWERED)) {
            level.setBlock(pos, state.setValue(POWERED, signal), Block.UPDATE_CLIENTS);
            if (signal && level.getBlockEntity(pos) instanceof StaircasePivotBlockEntity pivot) {
                pivot.turn(server);
            }
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StaircasePivotBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel
                ? createTickerHelper(type, ModBlockEntities.STAIRCASE_PIVOT.get(), (lvl, pos, st, pivot) -> pivot.tick((ServerLevel) lvl))
                : null;
    }
}
