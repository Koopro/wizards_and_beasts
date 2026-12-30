package at.koopro.wizardsandbeasts.block.furniture;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.material.Fluids;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Static pieces in rotated department templates. Wide counters occupy two adjacent cells. */
@NullMarked
public class MinistryFixtureBlock extends FurnitureBlock {
    public MinistryFixtureBlock(BlockBehaviour.Properties properties, Spec spec) {
        super(properties, spec);
    }

    @Override
    protected MapCodec<? extends MinistryFixtureBlock> codec() {
        return simpleCodec(p -> new MinistryFixtureBlock(p, spec()));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    private static boolean fits(Level level, BlockPos pos, BlockState state) {
        return state.getShape(level, pos).max(Direction.Axis.Y) <= 1
                || (pos.getY() < level.getMaxY() && level.getBlockState(pos.above()).canBeReplaced());
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state != null && fits(context.getLevel(), context.getClickedPos(), state) ? state : null;
    }

    public static final class Wide extends MinistryFixtureBlock {
        public static final BooleanProperty SECOND = BooleanProperty.create("second");

        public Wide(BlockBehaviour.Properties properties, Spec spec) {
            super(properties, spec);
            registerDefaultState(defaultBlockState().setValue(SECOND, false));
        }

        @Override
        protected MapCodec<Wide> codec() {
            return simpleCodec(p -> new Wide(p, spec()));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(SECOND);
        }

        private static Direction other(BlockState state) {
            Direction right = state.getValue(FACING).getClockWise();
            return state.getValue(SECOND) ? right.getOpposite() : right;
        }

        @Override
        public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
            BlockState state = super.getStateForPlacement(context);
            if (state == null) return null;
            BlockPos pos = context.getClickedPos().relative(other(state));
            Level level = context.getLevel();
            return level.getWorldBorder().isWithinBounds(pos) && level.getBlockState(pos).canBeReplaced(context)
                    && fits(level, pos, state) && level.isUnobstructed(state, pos,
                    net.minecraft.world.phys.shapes.CollisionContext.empty()) ? state : null;
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
            BlockPos second = pos.relative(other(state));
            level.setBlock(second, state.setValue(SECOND, true)
                    .setValue(WATERLOGGED, level.getFluidState(second).getType() == Fluids.WATER), 3);
        }

        /** Breaking the second half in creative must not make the first one drop. */
        @Override
        public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
            if (!level.isClientSide() && player.preventsBlockDrops() && state.getValue(SECOND)) {
                BlockPos first = pos.relative(other(state));
                BlockState there = level.getBlockState(first);
                if (there.is(this) && !there.getValue(SECOND)) {
                    level.setBlock(first, there.getFluidState().createLegacyBlock(),
                            Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                    level.levelEvent(player, 2001, first, Block.getId(there));
                }
            }
            return super.playerWillDestroy(level, pos, state, player);
        }

        @Override
        protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                         Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
            if (direction == other(state) && !(neighbor.is(this) && neighbor.getValue(FACING) == state.getValue(FACING)
                    && neighbor.getValue(SECOND) != state.getValue(SECOND))) {
                return state.getFluidState().createLegacyBlock();
            }
            return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
        }
    }
}
