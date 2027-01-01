package at.koopro.wizardsandbeasts.artefact.portrait;

import at.koopro.wizardsandbeasts.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The opening behind a portrait: the wall at its back, as wide as the picture and no more than three high, through to
 * the first place where one can stand. While it is open each of its blocks is a {@link PortraitHoleBlock} that
 * remembers what it was.
 */
@NullMarked
public record PortraitHole(List<BlockPos> blocks, AABB room) {

    /** The thickest wall a portrait can open. */
    public static final int DEEPEST = 3;
    private static final int HIGHEST = 3;

    /** The wall behind {@code painting}, or null when nothing can be opened there. */
    public static @Nullable PortraitHole behind(Painting painting) {
        Level level = painting.level();
        Direction into = painting.getDirection().getOpposite();
        List<BlockPos> first = new ArrayList<>();
        AABB back = painting.getBoundingBox().move(into.getUnitVec3().scale(0.5)).deflate(1.0E-7);
        int floor = BlockPos.containing(back.getMinPosition()).getY();
        BlockPos.betweenClosedStream(back).filter(pos -> pos.getY() < floor + HIGHEST)
                .forEach(pos -> first.add(pos.immutable()));
        List<BlockPos> blocks = new ArrayList<>();
        for (int depth = 0; depth < DEEPEST; depth++) {
            for (BlockPos start : first) {
                BlockPos pos = start.relative(into, depth);
                BlockState state = level.getBlockState(pos);
                if (state.isAir()) {
                    continue;
                }
                if (!canOpen(level, pos, state)) {
                    return null;
                }
                blocks.add(pos);
            }
            if (!blocks.isEmpty() && leadsOn(level, first, into, depth + 1, floor)) {
                AABB room = new AABB(blocks.getFirst());
                for (BlockPos pos : blocks) {
                    room = room.minmax(new AABB(pos));
                }
                return new PortraitHole(List.copyOf(blocks), room);
            }
        }
        return null;
    }

    private static boolean canOpen(Level level, BlockPos pos, BlockState state) {
        return state.is(ModBlocks.PORTRAIT_HOLE) || !state.hasBlockEntity() && state.getDestroySpeed(level, pos) >= 0
                && state.getFluidState().isEmpty();
    }

    /** Whether somebody could stand on the far side of {@code depth} layers of wall. */
    private static boolean leadsOn(Level level, List<BlockPos> first, Direction into, int depth, int floor) {
        for (BlockPos start : first) {
            BlockPos feet = start.relative(into, depth);
            if (start.getY() == floor && passable(level, feet) && passable(level, feet.above())) {
                return true;
            }
        }
        return false;
    }

    private static boolean passable(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    void open(ServerLevel level, long until) {
        for (BlockPos pos : blocks) {
            BlockState was = level.getBlockState(pos);
            if (was.is(ModBlocks.PORTRAIT_HOLE)) {
                continue;
            }
            level.setBlock(pos, ModBlocks.PORTRAIT_HOLE.get().defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (level.getBlockEntity(pos) instanceof PortraitHoleBlockEntity hole) {
                hole.remember(was, until);
            }
        }
    }

    void keepUntil(ServerLevel level, long until) {
        for (BlockPos pos : blocks) {
            if (level.getBlockEntity(pos) instanceof PortraitHoleBlockEntity hole) {
                hole.keepUntil(until);
            }
        }
    }

    boolean isClear(ServerLevel level) {
        return level.getEntitiesOfClass(LivingEntity.class, room.inflate(0.35), e -> !e.isSpectator()).isEmpty();
    }
}
