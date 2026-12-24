package at.koopro.wizardsandbeasts.knockturn;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The people of one lane: puts a shift's traders and passers-by into the world and takes them out again.
 *
 * <p>None of them is ever saved. They are copies of what {@link KnockturnShifts} says, so a restart, a reload or a turned
 * clock cannot leave one behind or bring one twice. {@link #settle} compares who stands there with who should and changes
 * only what nobody is near enough to see.
 */
@NullMarked
public final class KnockturnPeople {

    /** Nobody comes or goes with a player this near. */
    public static final double UNSEEN = 24.0;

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

    private static final List<KnockturnPeople> LANES = new ArrayList<>();

    private static final class Standing {
        private final String role;
        private @Nullable SettlementNpcEntity npc;
        /** Their place is kept while they are off duelling. */
        private boolean away;

        private Standing(String role) {
            this.role = role;
        }

        private boolean here() {
            return away || npc != null && !npc.isRemoved();
        }
    }

    private final ServerLevel level;
    private final BlockPos origin;
    private final @Nullable Standing[] standing = new Standing[KnockturnShifts.PLACES + KnockturnShifts.MAX_PASSERS];
    /** Places found empty on purpose: the next one there must not step out of thin air before a player's eyes. */
    private final boolean[] vacant = new boolean[standing.length];

    /** @param origin where the corner of the alley's template stands */
    public KnockturnPeople(ServerLevel level, BlockPos origin) {
        this.level = level;
        this.origin = origin.immutable();
        LANES.add(this);
    }

    private static @Nullable String wanted(KnockturnShifts.Shift shift, int i) {
        if (i < KnockturnShifts.PLACES) {
            return shift.traders().get(i);
        }
        int walker = i - KnockturnShifts.PLACES;
        return walker < shift.passers().size() ? shift.passers().get(walker) : null;
    }

    private BlockPos feet(KnockturnShifts.Shift shift, int i) {
        if (i < KnockturnShifts.PLACES) {
            return origin.offset(PLACES.get(i).feet());
        }
        // Each passer-by starts in a third of the lane of their own.
        int third = (LANE.maxZ() - LANE.minZ() + 1) / KnockturnShifts.MAX_PASSERS;
        int z = LANE.minZ() + third * (i - KnockturnShifts.PLACES)
                + KnockturnShifts.random(0L, shift.index(), 3 + i).nextInt(third);
        return origin.offset(LANE.minX() + 1, LANE.minY(), z);
    }

    /** Brings the lane to {@code shift}, as far as nobody sees it happen. */
    public void settle(KnockturnShifts.Shift shift) {
        for (int i = 0; i < standing.length; i++) {
            Standing one = standing[i];
            if (one != null && !one.here()) {
                standing[i] = null; // unloaded with its chunk, or taken away by a command: the place is simply free
                one = null;
            }
            String wanted = wanted(shift, i);
            if (one != null && !one.away && !one.role.equals(wanted) && one.npc != null
                    && !watched(one.npc.blockPosition())) {
                one.npc.discard();
                standing[i] = null;
            }
        }
        for (int i = 0; i < standing.length; i++) {
            String wanted = wanted(shift, i);
            if (standing[i] != null) {
                continue;
            }
            BlockPos feet = feet(shift, i);
            if (wanted == null || stands(wanted)) {
                vacant[i] = true;
            } else if (level.isPositionEntityTicking(feet) && !(vacant[i] && watched(feet))) {
                Standing one = new Standing(wanted);
                one.npc = place(wanted, i, feet);
                if (one.npc != null) {
                    standing[i] = one;
                    vacant[i] = false;
                }
            }
        }
    }

    private @Nullable SettlementNpcEntity place(String role, int i, BlockPos feet) {
        boolean trades = i < KnockturnShifts.PLACES;
        SettlementNpcEntity npc = SettlementNpcEntity.visitor(level, WizardsAndBeastsMod.MODID + ":" + role, feet,
                trades ? PLACES.get(i).yaw() : 0.0f,
                trades ? null : LANE.moved(origin.getX(), origin.getY(), origin.getZ()));
        return npc != null && level.addFreshEntity(npc) ? npc : null;
    }

    private boolean stands(String role) {
        for (Standing one : standing) {
            if (one != null && one.role.equals(role)) {
                return true;
            }
        }
        return false;
    }

    private boolean watched(BlockPos pos) {
        return level.players().stream().anyMatch(player -> !player.isSpectator()
                && player.blockPosition().closerThan(pos, UNSEEN));
    }

    /** Everybody in the lane now. */
    public List<SettlementNpcEntity> people() {
        List<SettlementNpcEntity> people = new ArrayList<>();
        for (Standing one : standing) {
            if (one != null && one.npc != null && !one.npc.isRemoved()) {
                people.add(one.npc);
            }
        }
        return people;
    }

    /** Sends everybody away, seen or not: the module that keeps them is off. */
    public void clear() {
        people().forEach(SettlementNpcEntity::discard);
        java.util.Arrays.fill(standing, null);
        java.util.Arrays.fill(vacant, false);
    }

    /** Gives the lane up for good. */
    public void close() {
        clear();
        LANES.remove(this);
    }

    /** Somebody leaves their place for a while; it is kept for them. Nothing happens for people of no lane. */
    static void stepOut(SettlementNpcEntity npc) {
        for (KnockturnPeople lane : LANES) {
            for (Standing one : lane.standing) {
                if (one != null && one.npc == npc) {
                    one.away = true;
                    one.npc = null;
                }
            }
        }
    }

    /** Back again, as {@code npc}. False when no lane kept the place: it was cleared meanwhile. */
    static boolean stepBack(SettlementNpcEntity npc) {
        for (KnockturnPeople lane : LANES) {
            for (Standing one : lane.standing) {
                if (one != null && one.away && lane.level == npc.level()
                        && npc.roleId().equals(WizardsAndBeastsMod.MODID + ":" + one.role)) {
                    one.away = false;
                    one.npc = npc;
                    return true;
                }
            }
        }
        return false;
    }

    /** The lane {@code npc} belongs to, as ground in the world, or null. */
    static @Nullable BoundingBox ground(SettlementNpcEntity npc) {
        for (KnockturnPeople lane : LANES) {
            for (Standing one : lane.standing) {
                if (one != null && one.npc == npc) {
                    return LANE.moved(lane.origin.getX(), lane.origin.getY(), lane.origin.getZ());
                }
            }
        }
        return null;
    }
}
