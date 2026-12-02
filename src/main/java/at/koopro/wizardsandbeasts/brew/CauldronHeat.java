package at.koopro.wizardsandbeasts.brew;

import at.koopro.wizardsandbeasts.brew.process.HeatLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.NullMarked;

/**
 * How hot the thing under a cauldron is (brewing remake: heat is a level, not a yes or no).
 *
 * <p>Vanilla heat gives a fixed level: a lit campfire is low, open fire medium, lava and magma high. The potion
 * burner bench (the film's gas Bunsen burners, Studio Tour) is the one source with a dial; it reports its own level
 * through {@link Source}. The list stays short and physical, and has no block tag, so a datapack cannot make a pot
 * boil on a chest.
 */
@NullMarked
public final class CauldronHeat {

    /** A block that sets its own heat (the potion burner bench). */
    public interface Source {
        HeatLevel heat(BlockState state);
    }

    private CauldronHeat() {
    }

    /** The heat {@code below} gives a pot standing on it. */
    public static HeatLevel levelOf(BlockState below) {
        if (below.getBlock() instanceof Source source) return source.heat(below);
        if (below.is(Blocks.LAVA) || below.is(Blocks.MAGMA_BLOCK)) return HeatLevel.HIGH;
        if (below.is(Blocks.FIRE) || below.is(Blocks.SOUL_FIRE)) return HeatLevel.MEDIUM;
        if (below.getBlock() instanceof CampfireBlock && below.getValue(CampfireBlock.LIT)) return HeatLevel.LOW;
        return HeatLevel.OFF;
    }

    /** The heat under the pot at {@code potPos}. */
    public static HeatLevel under(Level level, BlockPos potPos) {
        return levelOf(level.getBlockState(potPos.below()));
    }

    /** Whether anything under the pot is hot at all. */
    public static boolean hasHeatSource(Level level, BlockPos potPos) {
        return under(level, potPos).isOn();
    }
}
