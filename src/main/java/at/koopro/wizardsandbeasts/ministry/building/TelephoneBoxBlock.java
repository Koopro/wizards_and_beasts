package at.koopro.wizardsandbeasts.ministry.building;

import at.koopro.wizardsandbeasts.block.furniture.TallFurnitureBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.NullMarked;

/**
 * The visitors' entrance to the Ministry: a red telephone box in a shabby street (OotP ch. 7). In the street it answers
 * with its telephone, and whoever dials six, two, four, four, two sinks into the Atrium; the box that stands in the
 * Atrium takes them up again. The rules are {@link MinistryBuilding}'s.
 */
@NullMarked
public final class TelephoneBoxBlock extends TallFurnitureBlock {

    public TelephoneBoxBlock(Properties properties) {
        super(properties, Spec.of("telephone_box"));
    }

    @Override
    protected String shapeKey(BlockState state) {
        return "library_bookshelf_single";
    }

    @Override
    protected MapCodec<TelephoneBoxBlock> codec() {
        return simpleCodec(TelephoneBoxBlock::new);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (player instanceof ServerPlayer visitor) {
            BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
            if (level.dimension() == MinistryBuilding.LEVEL) {
                MinistryDepartures.goUp(visitor, lower);
            } else {
                MinistryBuilding.liftReceiver(visitor, lower);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
