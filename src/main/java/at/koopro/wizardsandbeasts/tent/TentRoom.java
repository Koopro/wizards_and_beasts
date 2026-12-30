package at.koopro.wizardsandbeasts.tent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;

/**
 * The room inside a tent: thirteen blocks square, five high at the walls and eight under the ridge.
 *
 * <p>Rooms lie in the extension realm on the negative side of x, where no trunk's pocket ever is. A room with its
 * walls fits into a single chunk section, so whoever steps in needs one section on the screen before the whole room is
 * there.
 */
@NullMarked
public final class TentRoom {

    private static final int SPACING = 512;
    static final int FLOOR = 64;
    /** The entrance is in the north wall; one walks in to the south. */
    public static final Direction INTO = Direction.SOUTH;

    /** Walls included: x 0 to 14, z 1 to 15. z 0 closes the doorway off behind the threshold. */
    static final int WIDE = 15;
    static final int DEEP = 15;
    static final int MIDDLE = 7;
    static final int FRONT = 1;
    static final int BACK = 15;
    static final int WALL = 5;
    static final int HIGH = 10;

    private TentRoom() {}

    static BlockPos corner(int slot) {
        return new BlockPos(-SPACING * (slot + 1), FLOOR, 0);
    }

    /** The room {@code pos} belongs to, or -1 when it is in no tent. */
    public static int slotAt(BlockPos pos) {
        int column = Math.floorDiv(pos.getX(), SPACING);
        return column < 0 && Math.floorMod(pos.getX(), SPACING) < 16 && pos.getZ() >= 0 && pos.getZ() < 16
                ? -column - 1 : -1;
    }

    /** The middle of the threshold, on the inner face of the north wall. */
    public static Vec3 threshold(int slot) {
        return Vec3.atLowerCornerOf(corner(slot)).add(MIDDLE + 0.5, 1, FRONT + 1);
    }

    /** Raises and furnishes the room. */
    public static void build(ServerLevel level, int slot) {
        Builder b = new Builder(level, corner(slot));
        BlockState canvas = Blocks.WHITE_WOOL.defaultBlockState();
        BlockState post = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        BlockState planks = Blocks.SPRUCE_PLANKS.defaultBlockState();
        for (int x = 0; x < WIDE; x++) {
            int slope = WALL + Math.min(x, WIDE - 1 - x) / 2;
            for (int z = FRONT; z <= BACK; z++) {
                boolean side = x == 0 || x == WIDE - 1;
                boolean gable = z == FRONT || z == BACK;
                boolean frame = side ? (z - FRONT) % 7 == 0 : x == MIDDLE - 4 || x == MIDDLE + 4;
                b.set(x, 0, z, planks);
                for (int y = 1; y <= slope; y++) {
                    if (side || gable) {
                        b.set(x, y, z, frame ? post : y == 1 ? planks : canvas);
                    }
                }
                b.set(x, slope + 1, z, x == MIDDLE ? post.setValue(BlockStateProperties.AXIS, Direction.Axis.Z) : canvas);
            }
        }
        entrance(b, post);
        furnish(b);
        light(level, slot);
    }

    /**
     * Keeps the room loaded until its lamps shine. Light is worked out some ticks after a block is set, and a chunk
     * nobody stands in is put away before that, for good without its light.
     */
    static void light(ServerLevel level, int slot) {
        BlockPos corner = corner(slot);
        level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, new ChunkPos(corner), 1);
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(WIDE - 1, HIGH - 1, BACK))) {
            if (level.getBlockState(pos).getLightEmission(level, pos) > 0) {
                level.getLightEngine().checkBlock(pos.immutable());
            }
        }
    }

    private static void entrance(Builder b, BlockState post) {
        for (int y = 1; y <= 2; y++) {
            b.set(MIDDLE - 1, y, FRONT, post);
            b.set(MIDDLE + 1, y, FRONT, post);
            b.set(MIDDLE, y, FRONT, Blocks.AIR.defaultBlockState());
            b.set(MIDDLE, y, FRONT - 1, Blocks.BARRIER.defaultBlockState());
        }
        for (int x = MIDDLE - 1; x <= MIDDLE + 1; x++) {
            b.set(x, 3, FRONT, post.setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        }
        b.set(MIDDLE, 0, FRONT - 1, Blocks.BARRIER.defaultBlockState());
        b.set(MIDDLE, 3, FRONT - 1, Blocks.BARRIER.defaultBlockState());
    }

    /** Perkins's tent as the book has it, in blocks: a sitting room, a kitchen and bunks, nothing matching. */
    private static void furnish(Builder b) {
        for (int z = 2; z <= 11; z++) {
            for (int x = MIDDLE - 1; x <= MIDDLE + 1; x++) {
                b.set(x, 0, z, (x == MIDDLE ? Blocks.RED_WOOL : Blocks.BROWN_WOOL).defaultBlockState());
            }
        }
        // the table, with four chairs of three woods
        for (int z = 8; z <= 9; z++) {
            for (int x = MIDDLE - 1; x <= MIDDLE + 1; x++) {
                b.set(x, 1, z, Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP));
            }
        }
        chair(b, MIDDLE - 2, 8, Blocks.DARK_OAK_STAIRS.defaultBlockState(), Direction.WEST);
        chair(b, MIDDLE - 2, 9, Blocks.BIRCH_STAIRS.defaultBlockState(), Direction.WEST);
        chair(b, MIDDLE + 2, 8, Blocks.ACACIA_STAIRS.defaultBlockState(), Direction.EAST);
        chair(b, MIDDLE + 2, 9, Blocks.DARK_OAK_STAIRS.defaultBlockState(), Direction.EAST);
        b.set(MIDDLE, 2, 8, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 3)
                .setValue(BlockStateProperties.LIT, true));
        b.set(MIDDLE + 1, 2, 9, Blocks.FLOWER_POT.defaultBlockState());
        // two bunks along the west wall, one bed over the other
        for (int z : new int[]{3, 8}) {
            for (int y : new int[]{1, 3}) {
                bed(b, z, y, (y == 1 ? Blocks.RED_CARPET : Blocks.GREEN_CARPET).defaultBlockState());
            }
            for (int y = 1; y <= 4; y++) {
                b.set(1, y, z - 1, Blocks.SPRUCE_FENCE.defaultBlockState());
                b.set(1, y, z + 3, Blocks.SPRUCE_FENCE.defaultBlockState());
            }
        }
        // the kitchen in the south-east corner
        b.set(13, 1, 14, Blocks.WATER_CAULDRON.defaultBlockState().setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
        b.set(12, 1, 14, Blocks.SMOKER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        b.set(11, 1, 14, Blocks.CRAFTING_TABLE.defaultBlockState());
        b.set(10, 1, 14, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        b.set(13, 1, 13, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.WEST));
        for (int x = 11; x <= 13; x++) {
            b.set(x, 3, 14, shelf());
        }
        // books at the back, and along the east wall
        for (int x = 1; x <= 4; x++) {
            for (int y = 1; y <= 3; y++) {
                b.set(x, y, 14, Blocks.BOOKSHELF.defaultBlockState());
            }
        }
        for (int z = 4; z <= 6; z++) {
            b.set(13, 1, z, Blocks.BOOKSHELF.defaultBlockState());
            b.set(13, 2, z, Blocks.BOOKSHELF.defaultBlockState());
        }
        b.set(13, 3, 5, Blocks.POTTED_FERN.defaultBlockState());
        chair(b, 11, 5, Blocks.CRIMSON_STAIRS.defaultBlockState(), Direction.WEST);
        // lanterns on chains from the ridge and the slopes
        lantern(b, MIDDLE, 5);
        lantern(b, MIDDLE, 11);
        lantern(b, 3, 7);
        lantern(b, 11, 9);
    }

    private static BlockState shelf() {
        return Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(BlockStateProperties.HALF, Half.TOP);
    }

    /** A chair whose back is towards {@code back}. */
    private static void chair(Builder b, int x, int z, BlockState stairs, Direction back) {
        b.set(x, 1, z, stairs.setValue(BlockStateProperties.HORIZONTAL_FACING, back));
    }

    /** Boards three long with a blanket over them and a pillow at the head. */
    private static void bed(Builder b, int z, int y, BlockState blanket) {
        for (int k = 0; k < 3; k++) {
            b.set(1, y, z + k, Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP));
            b.set(1, y + 1, z + k, k == 0 ? Blocks.WHITE_CARPET.defaultBlockState() : blanket);
        }
    }

    private static void lantern(Builder b, int x, int z) {
        int top = WALL + Math.min(x, WIDE - 1 - x) / 2;
        for (int y = 5; y <= top; y++) {
            b.set(x, y, z, Blocks.IRON_CHAIN.defaultBlockState());
        }
        b.set(x, 4, z, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
    }

    private record Builder(ServerLevel level, BlockPos corner) {
        void set(int x, int y, int z, BlockState state) {
            // No neighbour updates: what hangs or leans is placed in any order and must not fall off meanwhile.
            level.setBlock(corner.offset(x, y, z), state, 2 | 16);
        }
    }
}
