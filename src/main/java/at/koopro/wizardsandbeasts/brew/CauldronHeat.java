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

    /**
     * A fire spell (Incendio) aimed at brewing gear: lights an unlit potion burner to low, or the one under a pot,
     * or an unlit campfire. Lighting is not block damage, so it works where a fire spell may not burn anything.
     *
     * @return whether something was lit
     */
    public static boolean light(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (at.koopro.wizardsandbeasts.block.brew.WizardingCauldronBlock.isCauldron(state.getBlock())) {
            pos = pos.below();
            state = level.getBlockState(pos);
        }
        BlockState lit = null;
        if (state.getBlock() instanceof at.koopro.wizardsandbeasts.block.brew.PotionBurnerBlock
                && state.getValue(at.koopro.wizardsandbeasts.block.brew.PotionBurnerBlock.HEAT) == HeatLevel.OFF) {
            lit = state.setValue(at.koopro.wizardsandbeasts.block.brew.PotionBurnerBlock.HEAT, HeatLevel.LOW);
        } else if (CampfireBlock.canLight(state)) {
            lit = state.setValue(CampfireBlock.LIT, true);
        }
        if (lit == null) return false;
        level.setBlockAndUpdate(pos, lit);
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.FIRECHARGE_USE,
                net.minecraft.sounds.SoundSource.BLOCKS, 0.5f, 1.4f);
        return true;
    }

    /** Whether anything under the pot is hot at all. */
    public static boolean hasHeatSource(Level level, BlockPos potPos) {
        return under(level, potPos).isOn();
    }
}
