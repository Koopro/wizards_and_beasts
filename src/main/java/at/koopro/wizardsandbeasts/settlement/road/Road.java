package at.koopro.wizardsandbeasts.settlement.road;

import at.koopro.wizardsandbeasts.settlement.street.Shifts;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/**
 * Who is on the road, worked out and never kept. The Overworld lies in squares of {@link Cell#SIZE} blocks; for every
 * square and every shift the world's seed says whether a traveller crosses it, and which.
 */
@NullMarked
public final class Road {

    public static final String HEALER = "traveller_healer";
    public static final String MAGIZOOLOGIST = "traveller_magizoologist";
    public static final String CURSE_BREAKER = "traveller_curse_breaker";
    public static final String PEDLAR = "traveller_pedlar";
    public static final String HERMIT = "traveller_hermit";
    /** Out of Azkaban, and never drawn like the others: see {@link #who(long, Cell, long, Land, boolean)}. */
    public static final String ESCAPEE = "azkaban_escapee";

    /** The four met anywhere on dry land. */
    private static final List<String> WAYFARERS = List.of(HEALER, MAGIZOOLOGIST, CURSE_BREAKER, PEDLAR);
    private static final List<String> WILD_FOLK = List.of(HEALER, MAGIZOOLOGIST, CURSE_BREAKER, PEDLAR, HERMIT);
    public static final List<String> EVERYBODY = List.of(HEALER, MAGIZOOLOGIST, CURSE_BREAKER, PEDLAR, HERMIT, ESCAPEE);
    /** One in so many of those in wild country is somebody who ought to be in Azkaban. */
    static final int ESCAPEE_ODDS = 12;

    /** What lies in the middle of a square, as far as a traveller cares. */
    public enum Land {
        /** Sea or river: nobody walks there. */
        WATER,
        OPEN,
        /** Forest, taiga, mountains, swamp: where a hermit lives. */
        WILD
    }

    /** One square of the Overworld. */
    public record Cell(int x, int z) {

        public static final int SIZE = 512;

        public static Cell of(BlockPos pos) {
            return new Cell(Math.floorDiv(pos.getX(), SIZE), Math.floorDiv(pos.getZ(), SIZE));
        }

        public BlockPos middle() {
            return new BlockPos(x * SIZE + SIZE / 2, 0, z * SIZE + SIZE / 2);
        }

        /** {@code box} cut off at the square's edges, so nobody walks out of it. */
        public BoundingBox within(BoundingBox box) {
            return new BoundingBox(Math.max(box.minX(), x * SIZE), box.minY(), Math.max(box.minZ(), z * SIZE),
                    Math.min(box.maxX(), x * SIZE + SIZE - 1), box.maxY(), Math.min(box.maxZ(), z * SIZE + SIZE - 1));
        }

        /** The world's seed made this square's own. */
        long seed(long world) {
            return world ^ x * 0x632BE59BD9B4E019L ^ z * 0xD1342543DE82EF95L;
        }

        /** The name the square goes by in {@link TravellerData}. */
        public String key() {
            return x + "," + z;
        }
    }

    /** The eight ways somebody can be, and {@link #NEAR} for somebody just outside. */
    public enum Way {
        SOUTH, SOUTH_WEST, WEST, NORTH_WEST, NORTH, NORTH_EAST, EAST, SOUTH_EAST, NEAR;

        private static final double CLOSE = 96.0;

        public static Way from(BlockPos here, BlockPos there) {
            double x = there.getX() - here.getX();
            double z = there.getZ() - here.getZ();
            if (Math.hypot(x, z) < CLOSE) {
                return NEAR;
            }
            // Zero is south and a quarter turn is west, as a player's own compass has it.
            return values()[Math.floorMod(Math.round(Math.toDegrees(Math.atan2(-x, z)) / 45.0), 8)];
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private Road() {}

    /**
     * The same with {@code escapees} about: some of those who would be met in wild country are the man in a stolen cloak
     * instead. Everybody else is where they are without him.
     */
    public static @Nullable String who(long world, Cell cell, long shift, Land land, boolean escapees) {
        String usual = who(world, cell, shift, land);
        return usual != null && escapees && land == Land.WILD && random(world, cell, shift, 46).nextInt(ESCAPEE_ODDS) == 0
                ? ESCAPEE : usual;
    }

    /** Who crosses {@code cell} in this shift, or null: about every other square has somebody. */
    public static @Nullable String who(long world, Cell cell, long shift, Land land) {
        Random random = random(world, cell, shift, 40);
        if (random.nextBoolean() || land == Land.WATER) {
            return null;
        }
        List<String> there = land == Land.WILD ? WILD_FOLK : WAYFARERS;
        return there.get(random.nextInt(there.size()));
    }

    /** The dice of one square in one shift, a separate set for every {@code use}. */
    public static Random random(long world, Cell cell, long shift, int use) {
        return Shifts.random(cell.seed(world), shift, use);
    }

    /** {@code count} different keys of {@code weights}, drawn by weight; all of them when there are no more. */
    public static List<String> draw(Random random, Map<String, Float> weights, int count) {
        Map<String, Float> left = new TreeMap<>(weights);
        List<String> drawn = new ArrayList<>();
        while (drawn.size() < count && !left.isEmpty()) {
            double roll = random.nextDouble() * left.values().stream().mapToDouble(Float::doubleValue).sum();
            String one = null;
            for (Map.Entry<String, Float> entry : left.entrySet()) {
                one = entry.getKey();
                roll -= entry.getValue();
                if (roll < 0.0) {
                    break;
                }
            }
            left.remove(one);
            drawn.add(one);
        }
        return drawn;
    }
}
