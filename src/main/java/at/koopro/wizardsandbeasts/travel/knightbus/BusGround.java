package at.koopro.wizardsandbeasts.travel.knightbus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Where a bus can stand. It changes no block: it wants dry, level ground under the sky, a bus long and a bus wide. */
@NullMarked
public final class BusGround {

    /** Half the width and half the length of the bus. */
    static final double HALF_WIDTH = 1.35;
    static final double HALF_LENGTH = 3.6;
    /** From its middle: back to the platform, and out to the kerb. */
    static final double PLATFORM_BACK = 2.9;
    static final double KERB = 2.3;
    private static final int[] HEADINGS = {0, 180, 45, -45, 135, -135, 90, -90};
    private static final int REACH = 40;

    /**
     * A bus at a stop.
     *
     * @param middle on the ground, under the middle of the bus
     * @param yaw    the way it faces
     * @param kerb   before its platform, on its left
     */
    public record Stand(Vec3 middle, float yaw, Vec3 kerb) {}

    private BusGround() {}

    static Vec3 ahead(float yaw) {
        return Vec3.directionFromRotation(0.0f, yaw);
    }

    /** The kerb side: the bus drives on the left, and its platform is on that side. */
    static Vec3 left(float yaw) {
        return Vec3.directionFromRotation(0.0f, yaw - 90.0f);
    }

    /** A stand whose platform is before {@code feet}, turned across the way they look if it can be; null for none. */
    public static @Nullable Stand beside(ServerLevel level, Vec3 feet, float lookYaw) {
        float first = Math.round((lookYaw - 90.0f) / 45.0f) * 45.0f;
        for (int out = 0; out <= 3; out++) {
            for (int turn : HEADINGS) {
                float yaw = Mth.wrapDegrees(first + turn);
                Vec3 middle = feet.subtract(left(yaw).scale(KERB + out)).add(ahead(yaw).scale(PLATFORM_BACK));
                Stand stand = stand(level, middle, yaw, false);
                if (stand != null && Math.abs(stand.middle().y - feet.y) <= 3.0) {
                    return stand;
                }
            }
        }
        return null;
    }

    /** The stand nearest to {@code aim} that is on open ground, not on a roof; null if there is none within reach. */
    public static @Nullable Stand near(ServerLevel level, BlockPos aim) {
        for (int far = 0; far <= REACH; far += 2) {
            int around = far == 0 ? 1 : 16;
            for (int i = 0; i < around; i++) {
                double angle = 2.0 * Math.PI * i / around;
                double x = aim.getX() + 0.5 + Math.cos(angle) * far;
                double z = aim.getZ() + 0.5 + Math.sin(angle) * far;
                for (int turn = 0; turn < 4; turn++) {
                    Stand stand = stand(level, new Vec3(x, 0, z), turn * 90.0f, true);
                    if (stand != null) {
                        return stand;
                    }
                }
            }
        }
        return null;
    }

    private static @Nullable Stand stand(ServerLevel level, Vec3 middle, float yaw, boolean natural) {
        Vec3 ahead = ahead(yaw);
        Vec3 left = left(yaw);
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int along = -2; along <= 2; along++) {
            for (int across = -1; across <= 1; across++) {
                Vec3 at = middle.add(ahead.scale(along * HALF_LENGTH / 2.0)).add(left.scale(across * HALF_WIDTH));
                Integer y = top(level, at, natural);
                if (y == null) {
                    return null;
                }
                low = Math.min(low, y);
                high = Math.max(high, y);
            }
        }
        Vec3 kerb = middle.subtract(ahead.scale(PLATFORM_BACK)).add(left.scale(KERB));
        Integer step = top(level, kerb, natural);
        if (high - low > 1 || step == null || Math.abs(step - high) > 1
                || !clear(level, BlockPos.containing(kerb.x, step, kerb.z))) {
            return null;
        }
        return new Stand(new Vec3(middle.x, high, middle.z), yaw, new Vec3(Mth.floor(kerb.x) + 0.5, step, Mth.floor(kerb.z) + 0.5));
    }

    /** The height of dry ground at {@code at}, or null where there is none or its chunk is not there. */
    private static @Nullable Integer top(ServerLevel level, Vec3 at, boolean natural) {
        BlockPos column = BlockPos.containing(at);
        if (level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(column.getX()),
                SectionPos.blockToSectionCoord(column.getZ())) == null) {
            return null;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
        BlockPos ground = new BlockPos(column.getX(), y - 1, column.getZ());
        BlockState state = level.getBlockState(ground);
        if (y <= level.getMinY() || !state.getFluidState().isEmpty()
                || state.getCollisionShape(level, ground).isEmpty()) {
            return null;
        }
        boolean open = state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(BlockTags.TERRACOTTA) || state.is(Blocks.GRAVEL) || state.is(Blocks.SNOW_BLOCK)
                || state.is(Blocks.DIRT_PATH);
        return natural && !open ? null : y;
    }

    private static boolean clear(Level level, BlockPos feet) {
        return level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
    }

    /** The ground under a bus on its way at {@code at}; {@code level} height between its ends where that is a house or a pit. */
    static double under(Level level, Vec3 at) {
        if (!level.hasChunkAt(BlockPos.containing(at))) {
            return at.y;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
        return Math.abs(y - at.y) <= 3.0 ? y : at.y;
    }
}
