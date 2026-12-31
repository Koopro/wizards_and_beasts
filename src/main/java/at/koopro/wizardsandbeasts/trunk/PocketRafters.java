package at.koopro.wizardsandbeasts.trunk;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Beams from wall to wall under a pocket's open top, with the lamps hanging from them. */
final class PocketRafters {

    private static final int EVERY = 4;

    private PocketRafters() {
    }

    /** @param beam the pocket's wall block; a log is laid along the beam */
    static void place(ServerLevel level, BlockPos center, int radius, int beamY, boolean circular, BlockState beam,
                      BlockState lamp) {
        BlockState laid = beam.trySetValue(BlockStateProperties.AXIS, Direction.Axis.X);
        BlockState hanging = lamp.trySetValue(BlockStateProperties.HANGING, true);
        int first = -(radius / EVERY) * EVERY;
        for (int z = first; z <= radius; z += EVERY) {
            for (int x = -radius; x <= radius; x++) {
                if (circular && x * x + z * z >= radius * radius) {
                    continue;
                }
                BlockPos at = new BlockPos(center.getX() + x, beamY, center.getZ() + z);
                level.setBlock(at, laid, 3);
                boolean hatch = x == 0 && z == 0;
                if (x % EVERY == 0 && !hatch) {
                    level.setBlock(at.below(), hanging, 3);
                }
            }
        }
    }
}
