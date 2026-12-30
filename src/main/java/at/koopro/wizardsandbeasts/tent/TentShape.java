package at.koopro.wizardsandbeasts.tent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;

/**
 * The tent from outside, in pixels around the middle of its centre block, entrance to the north: 40 wide, 44 deep,
 * 46 high, low walls and a pitched roof. The canvas is solid, the entrance is open. The tent fills three blocks each
 * way, and each block holds its own cut of the canvas.
 */
@NullMarked
public final class TentShape {

    /** Blocks out from the centre block on each side, and blocks up. */
    public static final int REACH = 1;
    public static final int TALL = 3;

    static final int HALF_WIDTH = 20;
    static final int HALF_DEPTH = 22;
    static final int EAVES = 14;
    static final int RIDGE = 46;
    private static final int CLOTH = 2;
    private static final int STEP = 4;

    private record Box(int x1, int y1, int z1, int x2, int y2, int z2) {}

    private static final List<Box> CANVAS = canvas();

    private TentShape() {}

    /** The middle of the entrance's threshold, on the outer face of the front canvas. */
    public static Vec3 threshold(BlockPos centre, Direction facing) {
        double out = HALF_DEPTH / 16.0;
        return new Vec3(centre.getX() + 0.5 + facing.getStepX() * out, centre.getY(),
                centre.getZ() + 0.5 + facing.getStepZ() * out);
    }

    /** Half the width of the tent at {@code y} pixels up. */
    static int halfWidthAt(int y) {
        return y <= EAVES ? HALF_WIDTH : Math.max(1, HALF_WIDTH * (RIDGE - y) / (RIDGE - EAVES));
    }

    private static List<Box> canvas() {
        int door = (int) (TentPassage.WIDTH * 8);
        int lintel = (int) (TentPassage.HEIGHT * 16);
        List<Box> boxes = new ArrayList<>();
        for (int y = 0; y < RIDGE; ) {
            int top = y < EAVES ? EAVES : Math.min(RIDGE, y + STEP);
            int half = halfWidthAt(y);
            int inner = y < EAVES ? half - CLOTH : Math.max(0, halfWidthAt(top) - CLOTH);
            boxes.add(new Box(-half, y, -HALF_DEPTH, -inner, top, HALF_DEPTH));
            boxes.add(new Box(inner, y, -HALF_DEPTH, half, top, HALF_DEPTH));
            boxes.add(new Box(-half, y, HALF_DEPTH - CLOTH, half, top, HALF_DEPTH));
            if (y >= lintel) {
                boxes.add(new Box(-half, y, -HALF_DEPTH, half, top, -HALF_DEPTH + CLOTH));
            } else if (half > door) {
                boxes.add(new Box(-half, y, -HALF_DEPTH, -door, top, -HALF_DEPTH + CLOTH));
                boxes.add(new Box(door, y, -HALF_DEPTH, half, top, -HALF_DEPTH + CLOTH));
            }
            y = top;
        }
        return boxes;
    }

    /** The canvas inside the block {@code dx, dy, dz} away from the centre block, for a tent that faces {@code facing}. */
    public static VoxelShape cut(int dx, int dy, int dz, Direction facing) {
        VoxelShape shape = Shapes.empty();
        for (Box b : CANVAS) {
            int[] r = turn(b, facing);
            double x1 = Math.max(0, r[0] + 8 - dx * 16);
            double x2 = Math.min(16, r[2] + 8 - dx * 16);
            double z1 = Math.max(0, r[1] + 8 - dz * 16);
            double z2 = Math.min(16, r[3] + 8 - dz * 16);
            double y1 = Math.max(0, b.y1 - dy * 16);
            double y2 = Math.min(16, b.y2 - dy * 16);
            if (x1 < x2 && y1 < y2 && z1 < z2) {
                shape = Shapes.joinUnoptimized(shape,
                        Shapes.box(x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16), BooleanOp.OR);
            }
        }
        return shape.optimize();
    }

    /** {@code x1, z1, x2, z2} of a box after the tent has been turned from north to {@code facing}. */
    private static int[] turn(Box b, Direction facing) {
        return switch (facing) {
            case EAST -> new int[]{-b.z2, b.x1, -b.z1, b.x2};
            case SOUTH -> new int[]{-b.x2, -b.z2, -b.x1, -b.z1};
            case WEST -> new int[]{b.z1, -b.x2, b.z2, -b.x1};
            default -> new int[]{b.x1, b.z1, b.x2, b.z2};
        };
    }
}
