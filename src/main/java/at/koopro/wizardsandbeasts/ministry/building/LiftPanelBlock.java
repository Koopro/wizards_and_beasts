package at.koopro.wizardsandbeasts.ministry.building;

import at.koopro.wizardsandbeasts.block.furniture.FurnitureBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.NullMarked;

/** The brass plate of buttons in a Ministry lift. Using it asks for a level; {@link MinistryLifts} does the rest. */
@NullMarked
public final class LiftPanelBlock extends FurnitureBlock {

    public LiftPanelBlock(Properties properties) {
        super(properties, Spec.wall("academy_notice_board"));
    }

    @Override
    protected MapCodec<LiftPanelBlock> codec() {
        return simpleCodec(LiftPanelBlock::new);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (player instanceof ServerPlayer rider) {
            MinistryLifts.openPanel(rider, pos);
        }
        return InteractionResult.SUCCESS;
    }
}
