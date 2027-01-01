package at.koopro.wizardsandbeasts.block.furniture;

import com.mojang.serialization.MapCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jspecify.annotations.NullMarked;

import java.util.function.ToIntFunction;

/**
 * A lantern that can be put out: by a shopkeeper at closing time, and by a Deluminator, which knows every block by
 * {@link BlockStateProperties#LIT}. It burns unless told otherwise, so those placed before it could go out still do.
 */
@NullMarked
public class DousableLanternBlock extends LanternBlock {

    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public DousableLanternBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, true));
    }

    /** {@code light} while it burns, for {@code Properties.lightLevel}. */
    public static ToIntFunction<BlockState> light(int light) {
        return state -> state.getValue(LIT) ? light : 0;
    }

    @Override
    public MapCodec<? extends LanternBlock> codec() {
        return simpleCodec(DousableLanternBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }
}
