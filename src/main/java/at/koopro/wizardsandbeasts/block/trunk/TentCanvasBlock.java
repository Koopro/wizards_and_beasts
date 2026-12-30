package at.koopro.wizardsandbeasts.block.trunk;

import at.koopro.wizardsandbeasts.registry.ModBlockEntities;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.registry.ModDimensions;
import at.koopro.wizardsandbeasts.tent.TentShape;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Perkins's tent: a plain two-man tent from outside, a furnished room inside. This block is the middle of its floor and
 * holds which room is its own; {@link TentPartBlock} fills the other blocks it takes up. See
 * {@link at.koopro.wizardsandbeasts.tent.TentService} for walking in.
 */
public final class TentCanvasBlock extends AbstractTentBlock {

    public static final MapCodec<TentCanvasBlock> CODEC = simpleCodec(TentCanvasBlock::new);

    public TentCanvasBlock(BlockBehaviour.@NonNull Properties properties) {
        super(properties);
    }

    @Override
    protected @NonNull MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(@NonNull BlockPos pos, @NonNull BlockState state) {
        return new TentBlockEntity(ModBlockEntities.TENT_CANVAS.get(), pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            @NonNull Level level, @NonNull BlockState state, @NonNull BlockEntityType<T> type) {
        return level.isClientSide() ? null
                : createTickerHelper(type, ModBlockEntities.TENT_CANVAS.get(), TentBlockEntity::serverTick);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(@NonNull BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state != null && !context.getLevel().dimension().equals(ModDimensions.EXTENSION_REALM)
                && hasRoom(context, state.getValue(FACING)) ? state : null;
    }

    private static boolean hasRoom(BlockPlaceContext context, Direction facing) {
        Level level = context.getLevel();
        BlockPos centre = context.getClickedPos();
        for (BlockPos pos : cells(centre)) {
            if (level.isOutsideBuildHeight(pos) || !level.getBlockState(pos).canBeReplaced()
                    || !level.isUnobstructed(partAt(centre, pos, facing), pos, CollisionContext.empty())) {
                return false;
            }
        }
        return beastAt(level, centre) == null;
    }

    /** The canvas is hollow, so a beast standing there would end up in its walls. */
    private static @Nullable LivingEntity beastAt(Level level, BlockPos centre) {
        List<LivingEntity> there = level.getEntitiesOfClass(LivingEntity.class, new AABB(centre).inflate(1, 0, 1).expandTowards(0, 2, 0),
                beast -> !(beast instanceof Player));
        return there.isEmpty() ? null : there.getFirst();
    }

    /** Tells whoever could not pitch the tent why, and marks the blocks that stand in its way. */
    static Component whyNot(ServerLevel level, BlockPos centre, ServerPlayer player) {
        DustParticleOptions red = new DustParticleOptions(0xD03A2A, 1.4f);
        boolean blocked = false;
        for (BlockPos pos : cells(centre)) {
            if (!level.getBlockState(pos).canBeReplaced()) {
                blocked = true;
                // wide enough to come out of the block on every side
                level.sendParticles(player, red, true, false, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 24, 0.4, 0.4, 0.4, 0.0);
            }
        }
        LivingEntity beast = beastAt(level, centre);
        return beast != null && !blocked ? Component.translatable("message.wizards_and_beasts.tent.beast", beast.getDisplayName())
                : Component.translatable("message.wizards_and_beasts.tent.no_room");
    }

    @Override
    public void setPlacedBy(@NonNull Level level, @NonNull BlockPos pos, @NonNull BlockState state,
                            @Nullable LivingEntity placer, @NonNull ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            raise(level, pos, state.getValue(FACING));
        }
    }

    /** Puts the tent's other blocks up wherever nothing is in the way. */
    static void raise(Level level, BlockPos centre, Direction facing) {
        for (BlockPos pos : cells(centre)) {
            if (!pos.equals(centre) && level.getBlockState(pos).canBeReplaced()) {
                level.setBlock(pos, partAt(centre, pos, facing), 2);
            }
        }
    }

    /** Takes down everything that belongs to the tent around {@code centre}. */
    static void strike(ServerLevel level, BlockPos centre) {
        for (BlockPos pos : cells(centre)) {
            BlockState there = level.getBlockState(pos);
            if (there.getBlock() instanceof TentPartBlock && TentPartBlock.centreOf(there, pos).equals(centre)
                    || pos.equals(centre) && there.getBlock() instanceof TentCanvasBlock) {
                level.removeBlock(pos.immutable(), false);
            }
        }
    }

    private static Iterable<BlockPos> cells(BlockPos centre) {
        int r = TentShape.REACH;
        return BlockPos.betweenClosed(centre.offset(-r, 0, -r), centre.offset(r, TentShape.TALL - 1, r));
    }

    private static BlockState partAt(BlockPos centre, BlockPos pos, Direction facing) {
        BlockPos off = pos.subtract(centre);
        return ModBlocks.TENT_PART.get().at(off.getX(), off.getY(), off.getZ(), facing);
    }

    @Override
    protected void affectNeighborsAfterRemoval(@NonNull BlockState state, @NonNull ServerLevel level, @NonNull BlockPos pos,
                                               boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        strike(level, pos);
    }

    @Override
    protected @NonNull InteractionResult useWithoutItem(@NonNull BlockState state, @NonNull Level level,
                                                        @NonNull BlockPos pos, @NonNull Player player,
                                                        @NonNull BlockHitResult hit) {
        return InteractionResult.PASS;
    }

    @Override
    protected @NonNull VoxelShape getShape(@NonNull BlockState state, @NonNull BlockGetter level, @NonNull BlockPos pos,
                                           @NonNull CollisionContext context) {
        return TentShape.cut(0, 0, 0, state.getValue(FACING));
    }
}
