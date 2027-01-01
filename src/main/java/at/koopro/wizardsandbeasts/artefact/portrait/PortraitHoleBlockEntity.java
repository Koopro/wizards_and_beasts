package at.koopro.wizardsandbeasts.artefact.portrait;

import at.koopro.wizardsandbeasts.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.NullMarked;

/** The block a {@link PortraitHoleBlock} stands in for, and when it comes back. Saved, so a world closed meanwhile keeps its wall. */
@NullMarked
public final class PortraitHoleBlockEntity extends BlockEntity {

    private BlockState was = Blocks.AIR.defaultBlockState();
    private long until;

    public PortraitHoleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PORTRAIT_HOLE.get(), pos, state);
    }

    void remember(BlockState state, long until) {
        this.was = state;
        this.until = until;
        setChanged();
    }

    void keepUntil(long until) {
        this.until = until;
        setChanged();
    }

    void closeWhenDue(ServerLevel level) {
        if (level.getGameTime() < until || !level.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition)).isEmpty()) {
            return;
        }
        level.setBlock(worldPosition, was, Block.UPDATE_ALL);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("was", BlockState.CODEC, was);
        output.putLong("until", until);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        was = input.read("was", BlockState.CODEC).orElse(Blocks.AIR.defaultBlockState());
        until = input.getLongOr("until", 0L);
    }
}
