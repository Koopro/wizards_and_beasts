package at.koopro.wizardsandbeasts.block.brew;

import at.koopro.wizardsandbeasts.brew.CauldronHeat;
import at.koopro.wizardsandbeasts.brew.process.HeatLevel;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NullMarked;

import java.util.Map;

/**
 * The potion burner bench (brewing remake P3b-2): a wooden bench with a brass gas burner on top and a heat dial on its
 * front, the film's Potions classroom furniture (round pots over gas Bunsen burners, WB Studio Tour). A pot stands on
 * it. Unlike a campfire or lava, its heat is set by hand: an empty hand on the bench turns the dial one stop up,
 * sneaking one stop down (off, low, medium, high). It is the one heat source {@link CauldronHeat} asks for its level.
 *
 * <p>Plain block, no block entity: the dial is a block state, so the flame is part of the model (a blue cross of
 * light-emitting quads, one height per stop) and the client needs nothing synced. Authored facing north, dial in front.
 *
 * <p>Holding anything, a click passes through to the item, so a pot can be set on the bench.
 */
@NullMarked
public class PotionBurnerBlock extends HorizontalDirectionalBlock implements CauldronHeat.Source {

    public static final MapCodec<PotionBurnerBlock> CODEC = simpleCodec(PotionBurnerBlock::new);
    public static final EnumProperty<HeatLevel> HEAT = EnumProperty.create("heat", HeatLevel.class);
    private static final String KEY = "block.wizards_and_beasts.potion_burner.";

    /** Bench top, four legs and the burner nozzle: the north-facing shape. A pot sits on the top. */
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.box(0, 13, 0, 16, 16, 16),
            Block.box(0, 0, 0, 3, 13, 3), Block.box(13, 0, 0, 16, 13, 3),
            Block.box(0, 0, 13, 3, 13, 16), Block.box(13, 0, 13, 16, 13, 16),
            Block.box(3, 3, 2, 13, 4, 14)));

    public PotionBurnerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HEAT, HeatLevel.OFF));
    }

    /** Wood; the flame gives a little blue light, more the higher the dial. */
    public static BlockBehaviour.Properties defaultProperties() {
        return BlockBehaviour.Properties.of().strength(2.0f).sound(SoundType.WOOD).noOcclusion()
                .lightLevel(state -> light(state.getValue(HEAT)));
    }

    static int light(HeatLevel heat) {
        return switch (heat) {
            case OFF -> 0;
            case LOW -> 5;
            case MEDIUM -> 8;
            case HIGH -> 11;
        };
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HEAT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public HeatLevel heat(BlockState state) {
        return state.getValue(HEAT);
    }

    /** One stop up the dial, or down; it does not wrap, so high stays high and off stays off. */
    public static HeatLevel turned(HeatLevel heat, boolean down) {
        int i = heat.ordinal() + (down ? -1 : 1);
        HeatLevel[] all = HeatLevel.values();
        return all[Math.max(0, Math.min(all.length - 1, i))];
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        // Holding something: let the item act (a pot goes on top). Only a bare hand turns the dial.
        return stack.isEmpty() ? InteractionResult.TRY_WITH_EMPTY_HAND : InteractionResult.PASS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        HeatLevel was = state.getValue(HEAT);
        HeatLevel now = turned(was, player.isShiftKeyDown());
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (now != was) {
            level.setBlock(pos, state.setValue(HEAT, now), Block.UPDATE_ALL);
            if (!was.isOn()) {
                level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.35f, 1.6f);
            } else if (!now.isOn()) {
                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3f, 1.8f);
            }
        }
        level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.25f, 1.4f + 0.15f * now.ordinal());
        if (player instanceof ServerPlayer sp) {
            PlayerFeedback.actionBar(sp, Component.translatable(KEY + (now == HeatLevel.HIGH ? "dial.top" : "dial"),
                    Component.translatable(KEY + "heat." + now.getSerializedName())));
        }
        return InteractionResult.SUCCESS;
    }

    /** The gas hisses; on high it now and then throws a spark of blue. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        HeatLevel heat = state.getValue(HEAT);
        if (!heat.isOn()) return;
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.15;
        double z = pos.getZ() + 0.5;
        if (heat == HeatLevel.HIGH && random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME, x + (random.nextDouble() - 0.5) * 0.1, y + 0.1,
                    z + (random.nextDouble() - 0.5) * 0.1, 0, 0.01, 0);
        }
        if (random.nextInt(60) == 0) {
            level.playLocalSound(x, y, z, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.15f + 0.05f * heat.ordinal(),
                    1.6f, false);
        }
    }
}
