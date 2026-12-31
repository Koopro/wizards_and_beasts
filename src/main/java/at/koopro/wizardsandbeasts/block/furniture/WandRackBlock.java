package at.koopro.wizardsandbeasts.block.furniture;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NullMarked;

/**
 * A wall of pigeonholes with a wand box in nearly every one, sixteen to the block. Its front looks out of a wall or,
 * put against a ceiling, down: at Ollivanders the boxes go on overhead.
 */
@NullMarked
public class WandRackBlock extends Block {

    public static final EnumProperty<Direction> FACING =
            EnumProperty.create("facing", Direction.class, facing -> facing != Direction.UP);

    private static final Map<Direction, VoxelShape> BACKS = Map.of(
            Direction.NORTH, box(0, 0, 15, 16, 16, 16), Direction.SOUTH, box(0, 0, 0, 16, 16, 1),
            Direction.WEST, box(15, 0, 0, 16, 16, 16), Direction.EAST, box(0, 0, 0, 1, 16, 16),
            Direction.DOWN, box(0, 15, 0, 16, 16, 16));

    public WandRackBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends WandRackBlock> codec() {
        return simpleCodec(WandRackBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace() == Direction.DOWN ? Direction.DOWN
                : context.getHorizontalDirection().getOpposite());
    }

    /** The front is a row of holes, so only the back hides what lies behind; else one sees through at the corners. */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state) {
        return BACKS.get(state.getValue(FACING));
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
