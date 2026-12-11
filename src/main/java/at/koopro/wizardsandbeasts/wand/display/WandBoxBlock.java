package at.koopro.wizardsandbeasts.wand.display;

import at.koopro.wizardsandbeasts.item.wand.WandItem;
import at.koopro.wizardsandbeasts.util.InventoryHandover;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * An Ollivanders wand box: a long, narrow card box (the shop's "thousands of narrow boxes", PS ch. 5) with a
 * lift-off lid. Opened, the lid stands on its edge behind the box and the wand lies on a velvet cushion, drawn with
 * its real look ({@code WandDisplayRenderer}).
 *
 * <ul>
 *   <li>Closed: use to open.</li>
 *   <li>Open, with a wand: use to take it out; sneak-use to close the lid over it.</li>
 *   <li>Open, empty: use with a wand to lay it in; use empty-handed to close.</li>
 *   <li>Any dye recolours the velvet.</li>
 * </ul>
 * Broken, the box keeps its wand and velvet (loot {@code copy_components} + {@code copy_state}); the item opens in
 * the hand ({@link WandBoxItem}).
 */
@NullMarked
public class WandBoxBlock extends HorizontalDirectionalBlock implements EntityBlock {

    public static final MapCodec<WandBoxBlock> CODEC = simpleCodec(WandBoxBlock::new);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final EnumProperty<DyeColor> VELVET = EnumProperty.create("velvet", DyeColor.class);
    public static final DyeColor DEFAULT_VELVET = DyeColor.RED;

    private static final double[] BASE = {1, 0, 5, 15, 3, 11};
    private static final Map<Direction, VoxelShape> CLOSED = WandDisplayShapes.byFacing(BASE, new double[] {0, 2, 4, 16, 4, 12});
    private static final Map<Direction, VoxelShape> OPENED = WandDisplayShapes.byFacing(BASE, new double[] {0, 0, 12, 16, 8, 14});

    public WandBoxBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false)
                .setValue(VELVET, DEFAULT_VELVET));
    }

    @Override
    protected MapCodec<? extends WandBoxBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, VELVET);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(OPEN) ? OPENED : CLOSED).get(state.getValue(FACING));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WandDisplayBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof DyeItem dye) {
            if (state.getValue(VELVET) == dye.getDyeColor()) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide()) {
                level.setBlock(pos, state.setValue(VELVET, dye.getDyeColor()), Block.UPDATE_ALL);
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.DYE_USE, SoundSource.BLOCKS, 1f, 1f);
            }
            return InteractionResult.SUCCESS;
        }
        if (stack.getItem() instanceof WandItem && state.getValue(OPEN)
                && level.getBlockEntity(pos) instanceof WandDisplayBlockEntity box && box.wand().isEmpty()) {
            if (!level.isClientSide()) {
                box.hold(stack.consumeAndReturn(1, player));
                level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8f, 1.2f);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WandDisplayBlockEntity box)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        boolean open = state.getValue(OPEN);
        if (open && !box.wand().isEmpty() && !player.isSecondaryUseActive()) {
            InventoryHandover.giveOrDrop(player, box.hold(ItemStack.EMPTY));
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8f, 1.1f);
            return InteractionResult.SUCCESS;
        }
        level.setBlock(pos, state.setValue(OPEN, !open), Block.UPDATE_ALL);
        level.playSound(null, pos, open ? SoundEvents.BOOK_PUT : SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS,
                0.9f, open ? 1.3f : 1.1f);
        return InteractionResult.SUCCESS;
    }

    /** A creative player breaks a box with a wand in it: drop it anyway, as a shulker box does, so no wand is lost. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && player.preventsBlockDrops()
                && level.getBlockEntity(pos) instanceof WandDisplayBlockEntity box && !box.wand().isEmpty()) {
            ItemStack item = new ItemStack(this);
            item.applyComponents(box.collectComponents());
            if (state.getValue(VELVET) != DEFAULT_VELVET) {
                item.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(VELVET, state.getValue(VELVET)));
            }
            ItemEntity drop = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, item);
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
