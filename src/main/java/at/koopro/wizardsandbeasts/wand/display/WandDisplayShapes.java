package at.koopro.wizardsandbeasts.wand.display;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NullMarked;

import java.util.EnumMap;
import java.util.Map;

/** Outlines authored front to the north (as the models are, {@code tools/wand_kit/box/boxkit.py}), turned by facing. */
@NullMarked
final class WandDisplayShapes {

    private WandDisplayShapes() {}

    /** One outline per horizontal facing, from boxes {@code {x0, y0, z0, x1, y1, z1}} in pixels. */
    static Map<Direction, VoxelShape> byFacing(double[]... boxes) {
        Map<Direction, VoxelShape> out = new EnumMap<>(Direction.class);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (double[] b : boxes) {
                double x0 = b[0], y0 = b[1], z0 = b[2], x1 = b[3], y1 = b[4], z1 = b[5];
                shape = Shapes.or(shape, switch (facing) {
                    case EAST -> Block.box(16 - z1, y0, x0, 16 - z0, y1, x1);
                    case SOUTH -> Block.box(16 - x1, y0, 16 - z1, 16 - x0, y1, 16 - z0);
                    case WEST -> Block.box(z0, y0, 16 - x1, z1, y1, 16 - x0);
                    default -> Block.box(x0, y0, z0, x1, y1, z1);
                });
            }
            out.put(facing, shape.optimize());
        }
        return out;
    }
}
