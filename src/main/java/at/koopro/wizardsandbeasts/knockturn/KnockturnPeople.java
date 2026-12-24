package at.koopro.wizardsandbeasts.knockturn;

import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.street.StreetPeople;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The people of one Knockturn Alley: where {@link KnockturnShifts} puts them. {@link StreetPeople} does the rest. */
@NullMarked
public final class KnockturnPeople {

    /** Where somebody stands, in the alley template's coordinates, and which way they look: across the lane. */
    public record Place(BlockPos feet, float yaw) {}

    private static final float EAST = -90.0f;
    private static final float WEST = 90.0f;
    /** The lane is three wide; everybody has a wall behind them and two blocks free beside them. */
    public static final List<Place> PLACES = List.of(
            new Place(new BlockPos(48, 7, 45), EAST), new Place(new BlockPos(50, 7, 49), WEST),
            new Place(new BlockPos(48, 7, 53), EAST), new Place(new BlockPos(50, 7, 57), WEST),
            new Place(new BlockPos(48, 7, 61), EAST), new Place(new BlockPos(50, 7, 65), WEST));
    /** The ground passers-by stroll over, and the ground a wager is fought on. */
    public static final BoundingBox LANE = new BoundingBox(48, 7, 42, 50, 7, 67);

    private final BlockPos origin;
    private final BoundingBox lane;
    private final StreetPeople street;

    /** @param origin where the corner of the alley's template stands */
    public KnockturnPeople(ServerLevel level, BlockPos origin) {
        this.origin = origin.immutable();
        this.lane = LANE.moved(origin.getX(), origin.getY(), origin.getZ());
        this.street = new StreetPeople(level, lane, KnockturnShifts.PLACES + KnockturnShifts.MAX_PASSERS);
    }

    /** Brings the lane to {@code shift}, as far as nobody sees it happen. */
    public void settle(KnockturnShifts.Shift shift) {
        List<StreetPeople.@Nullable Wanted> wanted = new ArrayList<>();
        for (int i = 0; i < KnockturnShifts.PLACES; i++) {
            String trader = shift.traders().get(i);
            wanted.add(trader == null ? null : new StreetPeople.Wanted(trader, origin.offset(PLACES.get(i).feet()),
                    PLACES.get(i).yaw(), null));
        }
        // Each passer-by starts in a third of the lane of their own.
        int third = (LANE.maxZ() - LANE.minZ() + 1) / KnockturnShifts.MAX_PASSERS;
        for (int i = 0; i < shift.passers().size(); i++) {
            int z = LANE.minZ() + third * i
                    + KnockturnShifts.random(0L, shift.index(), 3 + KnockturnShifts.PLACES + i).nextInt(third);
            wanted.add(new StreetPeople.Wanted(shift.passers().get(i), origin.offset(LANE.minX() + 1, LANE.minY(), z),
                    0.0f, lane));
        }
        street.settle(wanted);
    }

    /** Everybody in the lane now. */
    public List<SettlementNpcEntity> people() {
        return street.people();
    }

    /** Sends everybody away, seen or not: the module that keeps them is off. */
    public void clear() {
        street.clear();
    }

    /** Gives the lane up for good. */
    public void close() {
        street.close();
    }
}
