package at.koopro.wizardsandbeasts.ministry.building;

import at.koopro.wizardsandbeasts.block.furniture.FurnitureBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/**
 * One golden figure of the Fountain of Magical Brethren. The three tall ones (wizard, witch, centaur) are drawn from one
 * block below their own to one above it, so they stand on the block two below; the goblin and the house-elf stand on
 * the block under them.
 *
 * <p>Water springs from the wands, the centaur's arrow, the point of the goblin's hat and the elf's ears (OotP ch. 7).
 * The jet is only particles, from {@code (x, y, z)} of a figure that looks north.
 */
@NullMarked
public final class FountainStatueBlock extends FurnitureBlock {

    private static final List<double[]> TALL = List.of(new double[] {3, -16, 3, 13, 28, 13});
    private static final List<double[]> SHORT = List.of(new double[] {3, 0, 3, 13, 22, 13});

    private final boolean tall;
    private final Vec3 spout;

    public FountainStatueBlock(Properties properties, boolean tall, double x, double y, double z) {
        super(properties, Spec.of("wizard_statue_lower"));
        this.tall = tall;
        this.spout = new Vec3(x, y, z);
    }

    @Override
    protected MapCodec<FountainStatueBlock> codec() {
        return simpleCodec(p -> new FountainStatueBlock(p, tall, spout.x, spout.y, spout.z));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return rotated(tall ? TALL : SHORT, state.getValue(FACING));
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double dx = spout.x - 0.5;
        double dz = spout.z - 0.5;
        Direction facing = state.getValue(FACING);
        double x = switch (facing) {
            case EAST -> -dz;
            case SOUTH -> -dx;
            case WEST -> dz;
            default -> dx;
        };
        double z = switch (facing) {
            case EAST -> dx;
            case SOUTH -> -dz;
            case WEST -> -dx;
            default -> dz;
        };
        for (int i = 0; i < 3; i++) {
            level.addParticle(ParticleTypes.FALLING_WATER, pos.getX() + 0.5 + x + random.nextGaussian() * 0.03,
                    pos.getY() + spout.y, pos.getZ() + 0.5 + z + random.nextGaussian() * 0.03, 0, 0, 0);
        }
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.SPLASH, pos.getX() + 0.5 + x, pos.getY() + spout.y,
                    pos.getZ() + 0.5 + z, x * 0.3, 0.1, z * 0.3);
        }
    }
}
