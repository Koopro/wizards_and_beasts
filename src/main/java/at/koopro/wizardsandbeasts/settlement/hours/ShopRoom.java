package at.koopro.wizardsandbeasts.settlement.hours;

import at.koopro.wizardsandbeasts.block.furniture.DousableLanternBlock;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The room a post's person keeps, read from the world: its doors, its lamps and the places a customer can stand at. The
 * templates need say nothing about it, and a shop somebody has rebuilt is read as it is now.
 *
 * <p>Found by walking the open space from behind the counter, never through a door and never further than {@link #REACH}
 * steps, so a hole in a wall costs a few hundred reads and no more. Done when a shop opens or shuts, not while it is open.
 *
 * @param front the lower half of the street door; null for a stall without one
 * @param doors every outer door, lower halves, the front one among them
 * @param lamps what lights the shop floor
 * @param spots where a customer stands, each beside something to look at
 */
@NullMarked
public record ShopRoom(@Nullable BlockPos front, List<BlockPos> doors, List<BlockPos> lamps, List<Spot> spots) {

    public static final ShopRoom NONE = new ShopRoom(null, List.of(), List.of(), List.of());

    /** How many steps from the counter still belong to the shop. */
    public static final int REACH = 16;
    /** How far above the door the lamps of the shop floor hang; the rooms upstairs keep their own light. */
    private static final int STOREY = 5;
    /** A customer leaves the keeper this much room. */
    private static final int ELBOW_ROOM = 2;
    private static final int MOST_CELLS = 4000;

    /** @param faces the way to whatever stands there to be looked at */
    public record Spot(BlockPos feet, Direction faces) {}

    /** Reads the room round {@code post}, the block under its person's feet. */
    public static ShopRoom read(ServerLevel level, BlockPos post) {
        BlockPos start = post.above();
        List<BlockPos> doors = new ArrayList<>();
        Map<BlockPos, Integer> steps = walk(level, start, doors);
        // The counter stands away from the street: of two doors, the nearer one is the back door.
        BlockPos front = doors.isEmpty() ? null : doors.getLast();
        int storey = Math.max(front == null ? start.getY() : front.getY(), start.getY()) + STOREY;
        Direction inward = front == null ? null : level.getBlockState(front).getValue(DoorBlock.FACING);
        List<BlockPos> lamps = new ArrayList<>();
        List<Spot> spots = new ArrayList<>();
        for (BlockPos at : steps.keySet()) {
            if (front == null || inward == null || at.getY() > storey || behind(front, inward, at) <= 0) {
                continue; // the window's own lamps stay on, and so does the street's
            }
            lamp(level, at, lamps);
            for (Direction direction : Direction.values()) {
                lamp(level, at.relative(direction), lamps);
            }
            if (at.getY() == front.getY() && at.distManhattan(start) > ELBOW_ROOM && behind(front, inward, at) > 1) {
                Direction faces = wares(level, steps, at);
                if (faces != null) {
                    spots.add(new Spot(at, faces));
                }
            }
        }
        spots.sort(java.util.Comparator.comparing(Spot::feet));
        return new ShopRoom(front, List.copyOf(doors), lamps.stream().distinct().toList(), List.copyOf(spots));
    }

    /** Every cell the person keeps, on all floors {@link #REACH} steps get to. */
    public static Set<BlockPos> cells(ServerLevel level, BlockPos post) {
        return walk(level, post.above(), new ArrayList<>()).keySet();
    }

    /** The open space from {@code start} on, with the steps to each cell; the doors it ends at go to {@code doors}. */
    private static Map<BlockPos, Integer> walk(ServerLevel level, BlockPos start, List<BlockPos> doors) {
        Map<BlockPos, Integer> steps = new HashMap<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        steps.put(start, 0);
        queue.add(start);
        while (!queue.isEmpty() && steps.size() < MOST_CELLS) {
            BlockPos at = queue.poll();
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof DoorBlock) {
                if (state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                    doors.add(at);
                }
                continue;
            }
            int step = steps.get(at);
            if (step == REACH) {
                continue;
            }
            for (Direction direction : Direction.values()) {
                BlockPos next = at.relative(direction);
                if (!steps.containsKey(next) && level.isLoaded(next) && passes(level, next)) {
                    steps.put(next, step + 1);
                    queue.add(next);
                }
            }
        }
        return steps;
    }

    /** How far {@code at} lies behind the door, on the shop's side of it. */
    private static int behind(BlockPos door, Direction inward, BlockPos at) {
        return (at.getX() - door.getX()) * inward.getStepX() + (at.getZ() - door.getZ()) * inward.getStepZ();
    }

    /** The cell before a door, out in the street. */
    public static BlockPos outside(BlockPos door, BlockState state) {
        return door.relative(state.getValue(DoorBlock.FACING).getOpposite());
    }

    /** The cell behind it. */
    public static BlockPos inside(BlockPos door, BlockState state) {
        return door.relative(state.getValue(DoorBlock.FACING));
    }

    private static boolean passes(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof DoorBlock || state.getBlock() instanceof LanternBlock
                || state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    /** Which way there is something to look at from {@code feet}, or null where nobody can stand or there is nothing. */
    private static @Nullable Direction wares(ServerLevel level, Map<BlockPos, Integer> room, BlockPos feet) {
        if (!room.containsKey(feet.above()) || level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty()
                || !level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()) {
            return null;
        }
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos shelf = feet.relative(direction);
            if (!room.containsKey(shelf) && !level.getBlockState(shelf).isAir()) {
                return direction;
            }
        }
        return null;
    }

    private static void lamp(ServerLevel level, BlockPos pos, List<BlockPos> lamps) {
        BlockState state = level.getBlockState(pos);
        if (burning(state) != null || doused(state) != null) {
            lamps.add(pos);
        }
    }

    /** Puts every lamp of the shop floor out, or lights it again. Lamps already so are left alone. */
    public void light(ServerLevel level, boolean on) {
        for (BlockPos pos : lamps) {
            BlockState state = level.isLoaded(pos) ? level.getBlockState(pos) : null;
            BlockState next = state == null ? null : on ? burning(state) : doused(state);
            if (next != null && next != state) {
                level.setBlock(pos, next, Block.UPDATE_CLIENTS);
            }
        }
    }

    /** {@code state} put out; null for what is not a lamp or already out. */
    private static @Nullable BlockState doused(BlockState state) {
        if (state.is(Blocks.LANTERN)) {
            return hung(state, ModBlocks.UNLIT_LANTERN.get());
        }
        if (state.is(Blocks.SOUL_LANTERN)) {
            return hung(state, ModBlocks.UNLIT_SOUL_LANTERN.get());
        }
        if (state.is(Blocks.JACK_O_LANTERN)) {
            return Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, state.getValue(CarvedPumpkinBlock.FACING));
        }
        if (state.getBlock() instanceof DousableLanternBlock && state.getValue(DousableLanternBlock.LIT)) {
            return state.setValue(DousableLanternBlock.LIT, false);
        }
        return state.getBlock() instanceof AbstractCandleBlock && state.getValue(AbstractCandleBlock.LIT)
                ? state.setValue(AbstractCandleBlock.LIT, false) : null;
    }

    /** {@code state} lit; null for what is not a lamp or already burns. */
    private static @Nullable BlockState burning(BlockState state) {
        if (state.is(ModBlocks.UNLIT_LANTERN.get())) {
            return hung(state, Blocks.LANTERN);
        }
        if (state.is(ModBlocks.UNLIT_SOUL_LANTERN.get())) {
            return hung(state, Blocks.SOUL_LANTERN);
        }
        if (state.is(Blocks.CARVED_PUMPKIN)) {
            return Blocks.JACK_O_LANTERN.defaultBlockState().setValue(CarvedPumpkinBlock.FACING, state.getValue(CarvedPumpkinBlock.FACING));
        }
        if (state.getBlock() instanceof DousableLanternBlock && !state.getValue(DousableLanternBlock.LIT)) {
            return state.setValue(DousableLanternBlock.LIT, true);
        }
        return state.getBlock() instanceof AbstractCandleBlock && !state.getValue(AbstractCandleBlock.LIT)
                ? state.setValue(AbstractCandleBlock.LIT, true) : null;
    }

    private static BlockState hung(BlockState from, Block to) {
        return to.defaultBlockState().setValue(LanternBlock.HANGING, from.getValue(LanternBlock.HANGING))
                .setValue(LanternBlock.WATERLOGGED, from.getValue(LanternBlock.WATERLOGGED));
    }
}
