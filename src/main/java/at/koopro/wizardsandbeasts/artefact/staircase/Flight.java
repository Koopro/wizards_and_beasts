package at.koopro.wizardsandbeasts.artefact.staircase;

import at.koopro.wizardsandbeasts.block.furniture.ConnectingFurnitureBlock;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A flight of stairs that can turn about its foot: whatever stairs a builder set going up or down from a
 * {@link StaircasePivotBlock}, two blocks out, with the treads beside them, the blocks they rest on and their rails.
 *
 * <p>Measured from the pivot, which lies in the floor of the landing: {@code along} the way the stairs lead and
 * {@code across} to the right of it.
 *
 * @param toward where the stairs lead
 * @param length how many steps
 * @param rises  up, or down
 * @param left   the outermost lane to the left one can walk on, 0 or less
 * @param right  the same to the right, 0 or more
 * @param cells  every block that turns, from the pivot
 */
@NullMarked
public record Flight(Direction toward, int length, boolean rises, int left, int right, List<Cell> cells) {

    public static final int SHORTEST = 3;
    public static final int LONGEST = 14;
    /** The first step is this far from the pivot, so a landing three blocks wide stays where it is. */
    public static final int FIRST = 2;
    private static final int WIDEST = 2;
    private static final double FOOT = 0.3;

    public record Cell(BlockPos offset, BlockState state) {
        static final Codec<Cell> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("offset").forGetter(Cell::offset),
                BlockState.CODEC.fieldOf("state").forGetter(Cell::state)).apply(i, Cell::new));
    }

    public static final Codec<Flight> CODEC = RecordCodecBuilder.create(i -> i.group(
            Direction.CODEC.fieldOf("toward").forGetter(Flight::toward),
            Codec.INT.fieldOf("length").forGetter(Flight::length),
            Codec.BOOL.fieldOf("rises").forGetter(Flight::rises),
            Codec.INT.fieldOf("left").forGetter(Flight::left),
            Codec.INT.fieldOf("right").forGetter(Flight::right),
            Cell.CODEC.listOf().fieldOf("cells").forGetter(Flight::cells)).apply(i, Flight::new));

    // -- finding one --------------------------------------------------------------------------------------------------

    /** The flight that starts at {@code pivot}, or null when there is none, or something on it cannot be moved. */
    public static @Nullable Flight at(Level level, BlockPos pivot) {
        for (Direction toward : Direction.Plane.HORIZONTAL) {
            for (boolean rises : new boolean[] {true, false}) {
                int length = 0;
                while (length < LONGEST && isStep(level, pivot, toward, rises, FIRST + length, 0)) {
                    length++;
                }
                if (length >= SHORTEST) {
                    return gather(level, pivot, toward, rises, length);
                }
            }
        }
        return null;
    }

    private static BlockPos place(BlockPos pivot, Direction toward, int along, int across, int up) {
        return pivot.relative(toward, along).relative(toward.getClockWise(), across).above(up);
    }

    /** Height of the step {@code along} the flight above the pivot, as a block. */
    private static int stepUp(boolean rises, int along) {
        return rises ? along - FIRST + 1 : FIRST - along;
    }

    private static boolean isStep(BlockGetter level, BlockPos pivot, Direction toward, boolean rises, int along, int across) {
        BlockState state = level.getBlockState(place(pivot, toward, along, across, stepUp(rises, along)));
        return state.getBlock() instanceof StairBlock && state.getValue(StairBlock.HALF) == Half.BOTTOM
                && state.getValue(StairBlock.FACING) == (rises ? toward : toward.getOpposite());
    }

    private static @Nullable Flight gather(Level level, BlockPos pivot, Direction toward, boolean rises, int length) {
        List<Cell> cells = new ArrayList<>();
        for (int across = -WIDEST; across <= WIDEST; across++) {
            for (int along = FIRST; along < FIRST + length; along++) {
                int step = stepUp(rises, along);
                boolean stair = isStep(level, pivot, toward, rises, along, across);
                // the first step up lies on the landing, and the landing stays
                for (int up = rises && along == FIRST ? step : step - 1; up <= step + 1; up++) {
                    BlockPos pos = place(pivot, toward, along, across, up);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || !(up <= step && stair) && !isTrim(state)) {
                        continue;
                    }
                    if (state.hasBlockEntity() || state.getDestroySpeed(level, pos) < 0 || !state.getFluidState().isEmpty()) {
                        return null;
                    }
                    cells.add(new Cell(pos.subtract(pivot), state));
                }
            }
        }
        return new Flight(toward, length, rises, -lanes(level, pivot, toward, rises, length, -1),
                lanes(level, pivot, toward, rises, length, 1), List.copyOf(cells));
    }

    /** How many lanes beside the middle one can be walked from end to end, on that side. */
    private static int lanes(Level level, BlockPos pivot, Direction toward, boolean rises, int length, int side) {
        int lanes = 0;
        while (lanes < WIDEST && isLane(level, pivot, toward, rises, length, side * (lanes + 1))) {
            lanes++;
        }
        return lanes;
    }

    private static boolean isLane(Level level, BlockPos pivot, Direction toward, boolean rises, int length, int across) {
        for (int along = FIRST; along < FIRST + length; along++) {
            BlockState above = level.getBlockState(place(pivot, toward, along, across, stepUp(rises, along) + 1));
            if (!isStep(level, pivot, toward, rises, along, across) || !above.isAir() && !(above.getBlock() instanceof CarpetBlock)) {
                return false;
            }
        }
        return true;
    }

    /** Rails, and what lies or stands on stairs; a wall the flight merely leans against is not taken along. */
    private static boolean isTrim(BlockState state) {
        return state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS) || state.getBlock() instanceof WallBlock || state.getBlock() instanceof StairBlock
                || state.getBlock() instanceof SlabBlock || state.getBlock() instanceof IronBarsBlock
                || state.getBlock() instanceof CarpetBlock || state.getBlock() instanceof LanternBlock
                || state.getBlock() instanceof ConnectingFurnitureBlock;
    }

    // -- turning it ---------------------------------------------------------------------------------------------------

    public static Rotation quarter(int turns) {
        return switch (Math.floorMod(turns, 4)) {
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** The same flight, {@code turns} quarter turns further round, clockwise from above. */
    public Flight turned(int turns) {
        Rotation rotation = quarter(turns);
        List<Cell> moved = new ArrayList<>(cells.size());
        for (Cell cell : cells) {
            moved.add(new Cell(cell.offset().rotate(rotation), cell.state().rotate(rotation)));
        }
        return new Flight(rotation.rotate(toward), length, rises, left, right, List.copyOf(moved));
    }

    /** Whether the far end, {@code turns} quarter turns on, comes to rest at a floor one can stand on. */
    public boolean landsSomewhere(BlockGetter level, BlockPos pivot, int turns) {
        Direction there = quarter(turns).rotate(toward);
        BlockPos floor = place(pivot, there, FIRST + length, 0, rises ? length : -length);
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                && level.getBlockState(floor.above()).getCollisionShape(level, floor.above()).isEmpty()
                && level.getBlockState(floor.above(2)).getCollisionShape(level, floor.above(2)).isEmpty();
    }

    /** Whether nothing stands in the way of a turn, nor where it ends. */
    public boolean hasRoom(BlockGetter level, BlockPos pivot, int turns) {
        Map<BlockPos, BlockState> own = byPlace(pivot);
        for (Cell cell : turned(turns).cells()) {
            BlockPos pos = pivot.offset(cell.offset());
            if (!own.containsKey(pos) && !level.getBlockState(pos).canBeReplaced()) {
                return false;
            }
        }
        int steps = Math.abs(turns) * 15;
        for (int step = 1; step < steps; step++) {
            double angle = Math.PI / 2 * turns * step / steps;
            for (int along = FIRST; along < FIRST + length; along++) {
                for (int across = left - 1; across <= right + 1; across++) {
                    Vec3 at = turn(local(along, across), angle).add(0.5, 0, 0.5);
                    int up = stepUp(rises, along);
                    for (int y = up; y <= up + 2; y++) {
                        BlockPos pos = BlockPos.containing(pivot.getX() + at.x, pivot.getY() + y, pivot.getZ() + at.z);
                        if (!own.containsKey(pos) && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                            return false;
                        }
                    }
                }
            }
        }
        return true;
    }

    public Map<BlockPos, BlockState> byPlace(BlockPos pivot) {
        Map<BlockPos, BlockState> map = new HashMap<>();
        cells.forEach(cell -> map.put(pivot.offset(cell.offset()), cell.state()));
        return map;
    }

    /** A point of the flight, from the middle of the pivot. */
    private Vec3 local(double along, double across) {
        Direction side = toward.getClockWise();
        return new Vec3(toward.getStepX() * along + side.getStepX() * across, 0, toward.getStepZ() * along + side.getStepZ() * across);
    }

    /** {@code v} turned by {@code angle} radians, clockwise from above, as {@link Rotation#CLOCKWISE_90} does. */
    public static Vec3 turn(Vec3 v, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new Vec3(v.x * cos - v.z * sin, v.y, v.x * sin + v.z * cos);
    }

    // -- standing on it -----------------------------------------------------------------------------------------------

    /** How far {@code point}, taken from the middle of the pivot's top and turned back, is along the flight. */
    public double along(Vec3 point) {
        return point.x * toward.getStepX() + point.z * toward.getStepZ();
    }

    public double across(Vec3 point) {
        Direction side = toward.getClockWise();
        return point.x * side.getStepX() + point.z * side.getStepZ();
    }

    public boolean covers(double along, double across) {
        return along > FIRST - 0.5 - FOOT && along < FIRST + length - 0.5 + FOOT
                && across > left - 0.5 - FOOT && across < right + 0.5 + FOOT;
    }

    /**
     * The height somebody stands at, above the pivot's top: that of the highest half step under either foot, as in
     * the blocks.
     */
    public double surface(double along) {
        return Math.max(halfStep(along - FOOT), halfStep(along + FOOT));
    }

    private double halfStep(double along) {
        double in = Math.clamp(along - (FIRST - 0.5), 0.0, length - 1.0E-4);
        int step = (int) in;
        boolean far = in - step >= 0.5;
        return rises ? step + (far ? 1.0 : 0.5) : -step - (far ? 0.5 : 0.0);
    }

    /** {@code across}, kept between the rails. */
    public double between(double across) {
        return Math.clamp(across, left - 0.5 + FOOT, right + 0.5 - FOOT);
    }

    public double end() {
        return FIRST + length - 0.5;
    }
}
