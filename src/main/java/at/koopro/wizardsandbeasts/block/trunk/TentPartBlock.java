package at.koopro.wizardsandbeasts.block.trunk;

import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.tent.TentShape;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NonNull;

/**
 * One of the blocks around a tent's middle: not drawn, but the canvas can be walked against and struck there. The offset
 * from the middle is in the state, so no block entity is needed.
 */
public final class TentPartBlock extends Block {

    public static final MapCodec<TentPartBlock> CODEC = simpleCodec(TentPartBlock::new);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final IntegerProperty X = IntegerProperty.create("x", 0, 2 * TentShape.REACH);
    private static final IntegerProperty Y = IntegerProperty.create("y", 0, TentShape.TALL - 1);
    private static final IntegerProperty Z = IntegerProperty.create("z", 0, 2 * TentShape.REACH);

    private final java.util.function.Function<BlockState, VoxelShape> shapes;

    public TentPartBlock(BlockBehaviour.@NonNull Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(X, 0).setValue(Y, 0).setValue(Z, 0));
        shapes = getShapeForEachState(state -> TentShape.cut(state.getValue(X) - TentShape.REACH, state.getValue(Y),
                state.getValue(Z) - TentShape.REACH, state.getValue(FACING)));
    }

    @Override
    protected @NonNull MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.@NonNull Builder<Block, BlockState> builder) {
        builder.add(FACING, X, Y, Z);
    }

    BlockState at(int dx, int dy, int dz, Direction facing) {
        return defaultBlockState().setValue(FACING, facing).setValue(X, dx + TentShape.REACH).setValue(Y, dy)
                .setValue(Z, dz + TentShape.REACH);
    }

    static BlockPos centreOf(BlockState state, BlockPos pos) {
        return pos.offset(TentShape.REACH - state.getValue(X), -state.getValue(Y), TentShape.REACH - state.getValue(Z));
    }

    @Override
    protected @NonNull VoxelShape getShape(@NonNull BlockState state, @NonNull BlockGetter level, @NonNull BlockPos pos,
                                           @NonNull CollisionContext context) {
        return shapes.apply(state);
    }

    @Override
    protected @NonNull RenderShape getRenderShape(@NonNull BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected boolean propagatesSkylightDown(@NonNull BlockState state) {
        return true;
    }

    @Override
    public @NonNull BlockState playerWillDestroy(@NonNull Level level, @NonNull BlockPos pos, @NonNull BlockState state,
                                                 @NonNull Player player) {
        if (player.isCreative() && level.getBlockEntity(centreOf(state, pos)) instanceof TentBlockEntity tent) {
            tent.leaveNothing();
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void affectNeighborsAfterRemoval(@NonNull BlockState state, @NonNull ServerLevel level, @NonNull BlockPos pos,
                                               boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        BlockPos centre = centreOf(state, pos);
        if (level.getBlockState(centre).getBlock() instanceof TentCanvasBlock) {
            level.removeBlock(centre, false);
        }
    }

    @Override
    protected @NonNull ItemStack getCloneItemStack(@NonNull LevelReader level, @NonNull BlockPos pos,
                                                   @NonNull BlockState state, boolean includeData) {
        return new ItemStack(ModBlocks.TENT_CANVAS_ITEM.get());
    }
}
