package at.koopro.wizardsandbeasts.ministry.building;

import at.koopro.wizardsandbeasts.ministry.building.blueprint.CourtReliefs;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * One cell of the two golden groups or of a fireplace's grille; each model reaches up to a block beyond its own. No
 * collision here: hidden barriers stand inside the figures ({@link CourtReliefs#figures} is drawn with them).
 */
public final class MinistryReliefBlock extends Block {
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, CourtReliefs.COUNT - 1);

    public MinistryReliefBlock(Properties properties) {
        super(properties.noCollision().noOcclusion().lightLevel(s -> s.getValue(PART) < CourtReliefs.FIGURES ? 13 : 7));
    }

    /** The jets are part of the models; here they break the water, and can be heard. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        int part = state.getValue(PART);
        for (CourtReliefs.Splash splash : CourtReliefs.SPLASHES) {
            if (splash.part() != part) {
                continue;
            }
            double x = pos.getX() + splash.x();
            double y = pos.getY() + splash.y();
            double z = pos.getZ() + splash.z();
            for (int i = 0; i < 6; i++) {
                level.addParticle(ParticleTypes.SPLASH, x + random.nextGaussian() * 0.12, y,
                        z + random.nextGaussian() * 0.12, 0, 0.1, 0);
            }
            if (random.nextInt(4) == 0) {
                level.playLocalSound(x, y, z, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS,
                        0.25f + random.nextFloat() * 0.2f, 0.9f + random.nextFloat() * 0.3f, false);
            }
        }
    }

    @Override
    protected MapCodec<MinistryReliefBlock> codec() {
        return simpleCodec(MinistryReliefBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }
}
