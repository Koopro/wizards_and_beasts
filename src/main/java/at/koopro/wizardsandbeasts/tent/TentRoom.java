package at.koopro.wizardsandbeasts.tent;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The flat inside a tent: a sitting room with a kitchen corner, thirteen blocks square, a room with bunks to the west and
 * a bathroom to the east.
 *
 * <p>Flats lie in the extension realm on the negative side of x, where no trunk's pocket ever is. The sitting room with
 * its walls fits into a single chunk section, so whoever steps in needs one section on the screen before what they look
 * at is there.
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

    /** The whole flat from its westernmost to its easternmost wall; the sitting room starts at 0. */
    static final int WEST = -10;
    static final int EAST = 20;
    private static final int BUNKS_NORTH = 3;
    private static final int BUNKS_SOUTH = 13;
    private static final int BUNKS_DOOR = 8;
    private static final int BATH_NORTH = 6;
    private static final int BATH_SOUTH = 12;
    private static final int BATH_DOOR = 9;
    /** Blocks a flat may take on either side of its sitting room. */
    private static final int ASIDE = 16;

    private static final BlockState HANGING_LANTERN = Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true);

    private TentRoom() {}

    static BlockPos corner(int slot) {
        return new BlockPos(-SPACING * (slot + 1), FLOOR, 0);
    }

    /** The room {@code pos} belongs to, or -1 when it is in no tent. */
    public static int slotAt(BlockPos pos) {
        int column = Math.floorDiv(pos.getX() + ASIDE, SPACING);
        return column < 0 && Math.floorMod(pos.getX() + ASIDE, SPACING) < 3 * ASIDE && pos.getZ() >= 0 && pos.getZ() < 16
                ? -column - 1 : -1;
    }

    /** The middle of the threshold, on the inner face of the north wall. */
    public static Vec3 threshold(int slot) {
        return Vec3.atLowerCornerOf(corner(slot)).add(MIDDLE + 0.5, 1, FRONT + 1);
    }

    /** All of the flat, walls included. */
    public static AABB box(int slot) {
        BlockPos corner = corner(slot);
        return AABB.encapsulatingFullBlocks(corner.offset(WEST, 0, 0), corner.offset(EAST, HIGH - 1, BACK));
    }

    /** Raises and furnishes the flat. */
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
        wing(b, WEST, -1, BUNKS_NORTH, BUNKS_SOUTH, 4, planks);
        doorway(b, 0, BUNKS_DOOR, post);
        wing(b, WIDE, EAST, BATH_NORTH, BATH_SOUTH, 3, null);
        doorway(b, WIDE - 1, BATH_DOOR, post);
        furnish(b);
        bunkRoom(b);
        bathroom(b);
        light(level, slot);
    }

    /**
     * Keeps the room loaded until its lamps shine. Light is worked out some ticks after a block is set, and a chunk
     * nobody stands in is put away before that, for good without its light.
     */
    static void light(ServerLevel level, int slot) {
        BlockPos corner = corner(slot);
        level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, new ChunkPos(corner), 2);
        for (BlockPos pos : BlockPos.betweenClosed(corner.offset(WEST, 0, 0), corner.offset(EAST, HIGH - 1, BACK))) {
            if (level.getBlockState(pos).getLightEmission(level, pos) > 0) {
                level.getLightEngine().checkBlock(pos.immutable());
            }
        }
    }

    /**
     * A room beside the sitting room, its ridge from east to west and one gable open to the sitting room's wall.
     *
     * @param floor what it stands on, or null for tiles
     */
    private static void wing(Builder b, int west, int east, int north, int south, int wall, @Nullable BlockState floor) {
        BlockState canvas = Blocks.WHITE_WOOL.defaultBlockState();
        BlockState post = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        BlockState beam = post.setValue(BlockStateProperties.AXIS, Direction.Axis.X);
        int gable = west < 0 ? west : east;
        int middle = (north + south) / 2;
        for (int z = north; z <= south; z++) {
            int slope = wall + Math.min(z - north, south - z) / 2;
            for (int x = west; x <= east; x++) {
                boolean side = z == north || z == south;
                boolean corner = side && x == gable;
                b.set(x, 0, z, floor != null ? floor
                        : ((x + z & 1) == 0 ? Blocks.SMOOTH_QUARTZ : Blocks.POLISHED_DEEPSLATE).defaultBlockState());
                for (int y = 1; y <= slope; y++) {
                    if (side || x == gable) {
                        b.set(x, y, z, corner ? post : y == 1 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : canvas);
                    }
                }
                b.set(x, slope + 1, z, z == middle ? beam : canvas);
            }
        }
    }

    /** An opening in a side wall of the sitting room, framed like the entrance. */
    private static void doorway(Builder b, int x, int z, BlockState post) {
        for (int y = 1; y <= 2; y++) {
            b.set(x, y, z - 1, post);
            b.set(x, y, z + 1, post);
            b.set(x, y, z, Blocks.AIR.defaultBlockState());
        }
        for (int k = z - 1; k <= z + 1; k++) {
            b.set(x, 3, k, post.setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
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

    /** Perkins's tent as the book has it, in blocks: the sitting room with its kitchen, nothing matching. */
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
        // a settee and a low table where one comes in, nothing of one set
        chair(b, 1, 3, Blocks.CRIMSON_STAIRS.defaultBlockState(), Direction.WEST);
        chair(b, 1, 4, Blocks.CRIMSON_STAIRS.defaultBlockState(), Direction.WEST);
        chair(b, 1, 5, Blocks.CRIMSON_STAIRS.defaultBlockState(), Direction.WEST);
        chair(b, 3, 2, Blocks.WARPED_STAIRS.defaultBlockState(), Direction.NORTH);
        b.set(3, 1, 4, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.HALF, Half.TOP));
        b.set(3, 2, 4, Blocks.POTTED_FERN.defaultBlockState());
        for (int z = 3; z <= 5; z++) {
            b.set(2, 1, z, Blocks.YELLOW_CARPET.defaultBlockState());
        }
        // the way to the bunks
        for (int x = 0; x <= 4; x++) {
            b.set(x, 0, BUNKS_DOOR, Blocks.BROWN_WOOL.defaultBlockState());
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
        // hangings on the canvas
        hanging(b, 1, 4, Blocks.YELLOW_WALL_BANNER, Direction.EAST);
        hanging(b, 1, 12, Blocks.RED_WALL_BANNER, Direction.EAST);
        hanging(b, 13, 11, Blocks.GREEN_WALL_BANNER, Direction.WEST);
        hanging(b, 13, 5, Blocks.PURPLE_WALL_BANNER, Direction.WEST);
        // lanterns on chains from the ridge and the slopes
        lantern(b, MIDDLE, 5);
        lantern(b, MIDDLE, 11);
        lantern(b, 3, 7);
        lantern(b, 11, 9);
    }

    /** Four double bunks round a rug, and somebody's trunk. */
    private static void bunkRoom(Builder b) {
        bunk(b, -9, 4, Direction.SOUTH, Blocks.RED_BED, Blocks.GREEN_BED);
        bunk(b, -9, 12, Direction.NORTH, Blocks.BLUE_BED, Blocks.BROWN_BED);
        bunk(b, -3, 4, Direction.SOUTH, Blocks.YELLOW_BED, Blocks.RED_BED);
        bunk(b, -3, 12, Direction.NORTH, Blocks.GREEN_BED, Blocks.PURPLE_BED);
        for (int x = -7; x <= -1; x++) {
            for (int z = BUNKS_DOOR - 1; z <= BUNKS_DOOR + 1; z++) {
                b.set(x, 0, z, (z == BUNKS_DOOR ? Blocks.BROWN_WOOL : Blocks.GREEN_WOOL).defaultBlockState());
            }
        }
        b.set(-9, 1, BUNKS_DOOR, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        b.set(-9, 2, BUNKS_DOOR, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
        for (int y = 5; y <= 6; y++) {
            b.set(-5, y, BUNKS_DOOR, Blocks.IRON_CHAIN.defaultBlockState());
        }
        b.set(-5, 4, BUNKS_DOOR, HANGING_LANTERN);
    }

    /** Behind a door that shuts: a bath along the wall, a basin with a glass over it, and the other thing. */
    private static void bathroom(Builder b) {
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
        b.set(WIDE - 1, 1, BATH_DOOR, door);
        b.set(WIDE - 1, 2, BATH_DOOR, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
        BlockState rim = Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState().setValue(BlockStateProperties.HALF, Half.TOP);
        int tub = EAST - 1;
        for (int z = 8; z <= 10; z++) {
            b.set(tub, 1, z, Blocks.WATER.defaultBlockState());
            b.set(tub - 1, 1, z, rim.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        }
        b.set(tub, 1, 7, Blocks.SMOOTH_QUARTZ.defaultBlockState());
        b.set(tub, 1, 11, Blocks.SMOOTH_QUARTZ.defaultBlockState());
        b.set(tub, 2, 9, Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        b.set(tub, 2, 11, Blocks.WHITE_CARPET.defaultBlockState());
        b.set(tub, 2, 7, Blocks.POTTED_AZALEA.defaultBlockState());
        b.set(16, 1, 11, Blocks.WATER_CAULDRON.defaultBlockState().setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
        b.set(16, 2, 11, Blocks.LIGHT_GRAY_STAINED_GLASS_PANE.defaultBlockState().setValue(BlockStateProperties.EAST, true)
                .setValue(BlockStateProperties.WEST, true));
        chair(b, 16, 7, Blocks.QUARTZ_STAIRS.defaultBlockState(), Direction.NORTH);
        b.set(16, 1, 9, Blocks.LIGHT_BLUE_CARPET.defaultBlockState());
        b.set(17, 1, 9, Blocks.LIGHT_BLUE_CARPET.defaultBlockState());
        b.set(17, 4, BATH_DOOR, HANGING_LANTERN);
    }

    private static BlockState shelf() {
        return Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(BlockStateProperties.HALF, Half.TOP);
    }

    /** A chair whose back is towards {@code back}. */
    private static void chair(Builder b, int x, int z, BlockState stairs, Direction back) {
        b.set(x, 1, z, stairs.setValue(BlockStateProperties.HORIZONTAL_FACING, back));
    }

    /**
     * Two beds, one over the other, from the pillow at x, z along {@code foot}. The foot has to lie under the higher part
     * of the slope: whoever gets up from the upper bed stands on it.
     */
    private static void bunk(Builder b, int x, int z, Direction foot, Block lower, Block upper) {
        for (int k = 0; k < 2; k++) {
            int bx = x + foot.getStepX() * k;
            int bz = z + foot.getStepZ() * k;
            BedPart part = k == 0 ? BedPart.HEAD : BedPart.FOOT;
            b.set(bx, 1, bz, bed(lower, foot, part));
            b.set(bx, 2, bz, Blocks.OAK_SLAB.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, SlabType.TOP));
            b.set(bx, 3, bz, bed(upper, foot, part));
        }
        // The end board carries the upper bed; it is an open trapdoor flush with both feet.
        for (int y = 1; y <= 3; y++) {
            b.set(x + foot.getStepX() * 2, y, z + foot.getStepZ() * 2, Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, foot).setValue(BlockStateProperties.OPEN, true));
        }
    }

    private static BlockState bed(Block bed, Direction foot, BedPart part) {
        return bed.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, foot.getOpposite())
                .setValue(BlockStateProperties.BED_PART, part);
    }

    private static void hanging(Builder b, int x, int z, Block cloth, Direction into) {
        b.set(x, 5, z, cloth.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, into));
    }

    private static void lantern(Builder b, int x, int z) {
        int top = WALL + Math.min(x, WIDE - 1 - x) / 2;
        for (int y = 5; y <= top; y++) {
            b.set(x, y, z, Blocks.IRON_CHAIN.defaultBlockState());
        }
        b.set(x, 4, z, HANGING_LANTERN);
    }

    private record Builder(ServerLevel level, BlockPos corner) {
        void set(int x, int y, int z, BlockState state) {
            // No neighbour updates: what hangs or leans is placed in any order and must not fall off meanwhile.
            level.setBlock(corner.offset(x, y, z), state, 2 | 16);
        }
    }
}
