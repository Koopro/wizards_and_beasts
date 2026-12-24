package at.koopro.wizardsandbeasts.ministry.building;

import at.koopro.wizardsandbeasts.block.furniture.FurnitureBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.NullMarked;

/**
 * The chair in the middle of Courtroom Ten, its arms covered in chains (GoF ch. 30, OotP ch. 8). Sitting down in it
 * calls the court to order: a wizard with a summons is asked how they plead ({@link Courtroom}).
 */
@NullMarked
public final class ChainedChairBlock extends FurnitureBlock {

    public ChainedChairBlock(Properties properties) {
        super(properties, Spec.seat("knockturn_throne", 0.56f));
    }

    @Override
    protected MapCodec<ChainedChairBlock> codec() {
        return simpleCodec(ChainedChairBlock::new);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        InteractionResult sat = super.useWithoutItem(state, level, pos, player, hit);
        if (sat == InteractionResult.SUCCESS && player instanceof ServerPlayer accused) {
            level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 0.7f);
            Courtroom.callToOrder(accused);
        }
        return sat;
    }
}
