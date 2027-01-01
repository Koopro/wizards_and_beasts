package at.koopro.wizardsandbeasts.settlement.street;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.hours.ShopDoors;
import at.koopro.wizardsandbeasts.settlement.hours.ShopRoom;
import at.koopro.wizardsandbeasts.settlement.post.SettlementPostBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The people of one street: puts a shift's people into the world and takes them out again. Knockturn Alley, Diagon Alley
 * and every Hogsmeade have one each.
 *
 * <p>None of them is ever saved. They are copies of what the shift says, so a restart, a reload or a turned clock cannot
 * leave one behind or bring one twice. {@link #settle} compares who is there with who should be and changes only what
 * nobody is near enough to see, or, in a street {@linkplain #withShops() with shops}, what can happen through their doors.
 */
@NullMarked
public final class StreetPeople {

    /** Nobody comes or goes with a player this near. */
    public static final double UNSEEN = 24.0;

    /**
     * Somebody a shift wants.
     *
     * @param role the role's id, without its namespace
     * @param feet where they come in, in the world; null when there is no ground for them now
     * @param yaw  which way somebody looks who stands
     * @param walk the ground they stroll over; null for somebody who stands
     */
    public record Wanted(String role, @Nullable BlockPos feet, float yaw, @Nullable BoundingBox walk) {}

    /** How far off the shops are that somebody comes out of or goes home through. */
    private static final double SHOPS = 40.0;
    /** One in so many looks somebody comes or goes before a player's eyes: a street empties one by one. */
    private static final int ONE_IN = 3;

    private static final List<StreetPeople> STREETS = new ArrayList<>();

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
    private final @Nullable BoundingBox ground;
    private final @Nullable Standing[] standing;
    /** Places found empty on purpose: the next one there must not step out of thin air before a player's eyes. */
    private final boolean[] vacant;
    private boolean shops;

    /**
     * @param ground the street's floor, for a wager to be fought on; null where nobody duels
     * @param places the most people a shift can want
     */
    public StreetPeople(ServerLevel level, @Nullable BoundingBox ground, int places) {
        this.level = level;
        this.ground = ground;
        this.standing = new Standing[places];
        this.vacant = new boolean[places];
        STREETS.add(this);
    }

    /** This street's people come out of its shops and go home through them, so its shifts change with a player in it too. */
    public StreetPeople withShops() {
        shops = true;
        return this;
    }

    /** Brings the street to {@code wanted}, one entry to a place and null for an empty one, as far as nobody sees it. */
    public void settle(List<@Nullable Wanted> wanted) {
        boolean turn = shops && level.getRandom().nextInt(ONE_IN) == 0;
        for (int i = 0; i < standing.length; i++) {
            Standing one = standing[i];
            if (one != null && !one.here()) {
                // Unloaded with its chunk, the place is simply free. Struck and gone, it stays empty while anybody looks.
                vacant[i] |= one.npc != null && one.npc.getRemovalReason() == Entity.RemovalReason.DISCARDED;
                standing[i] = null;
                one = null;
            }
            Wanted next = at(wanted, i);
            if (one != null && !one.away && !(next != null && one.role.equals(next.role())) && one.npc != null
                    && !one.npc.leaving()) {
                if (!watched(one.npc.blockPosition())) {
                    one.npc.discard();
                    standing[i] = null;
                } else if (turn) {
                    one.npc.leave();
                    turn = false;
                }
            }
        }
        for (int i = 0; i < standing.length; i++) {
            if (standing[i] != null) {
                continue;
            }
            Wanted next = at(wanted, i);
            if (next == null || stands(next.role())) {
                vacant[i] = true;
            } else if (next.feet() != null && level.isPositionEntityTicking(next.feet())) {
                if (vacant[i] && watched(next.feet())) {
                    if (turn && outOfAShop(i, next)) {
                        turn = false;
                    }
                    continue;
                }
                Standing one = new Standing(next.role());
                one.npc = place(next, next.feet());
                if (one.npc != null) {
                    standing[i] = one;
                    vacant[i] = false;
                }
            }
        }
    }

    /** Lets somebody come out of an open shop, from a corner no player sees into. */
    private boolean outOfAShop(int i, Wanted next) {
        List<SettlementPostBlockEntity> open = ShopDoors.open(level, next.feet(), SHOPS).stream()
                .filter(post -> customers(post) < Outing.MOST_IN_A_SHOP).toList();
        if (open.isEmpty()) {
            return false;
        }
        SettlementPostBlockEntity shop = open.get(level.getRandom().nextInt(open.size()));
        ShopRoom.Spot corner = shop.room().spots().stream().filter(spot -> !seen(level, spot.feet().getCenter().add(0.0, 1.0, 0.0)))
                .findAny().orElse(null);
        if (corner == null) {
            return false;
        }
        Standing one = new Standing(next.role());
        one.npc = place(next, next.feet());
        if (one.npc == null) {
            return false;
        }
        one.npc.arriveFrom(shop, corner.feet(), next.feet());
        standing[i] = one;
        vacant[i] = false;
        return true;
    }

    /** Whether any player has {@code point} in plain view, through a window too. */
    static boolean seen(ServerLevel level, Vec3 point) {
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.getEyePosition().closerThan(point, 64.0)
                    && level.clip(new ClipContext(player.getEyePosition(), point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player))
                            .getType() == HitResult.Type.MISS) {
                return true;
            }
        }
        return false;
    }

    private static @Nullable Wanted at(List<@Nullable Wanted> wanted, int i) {
        return i < wanted.size() ? wanted.get(i) : null;
    }

    private @Nullable SettlementNpcEntity place(Wanted one, BlockPos feet) {
        SettlementNpcEntity npc = SettlementNpcEntity.visitor(level, WizardsAndBeastsMod.MODID + ":" + one.role(), feet,
                one.yaw(), one.walk());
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

    /** How many people of any street are in {@code shop} or on their way in. */
    static int customers(SettlementPostBlockEntity shop) {
        int customers = 0;
        for (StreetPeople street : STREETS) {
            for (SettlementNpcEntity npc : street.people()) {
                if (npc.outing() != null && npc.outing().shop() == shop) {
                    customers++;
                }
            }
        }
        return customers;
    }

    /** Everybody in the street now. */
    public List<SettlementNpcEntity> people() {
        List<SettlementNpcEntity> people = new ArrayList<>();
        for (Standing one : standing) {
            if (one != null && one.npc != null && !one.npc.isRemoved()) {
                people.add(one.npc);
            }
        }
        return people;
    }

    /** Sends everybody away, seen or not: the module that keeps them is off, or nobody is left to see them. */
    public void clear() {
        people().forEach(SettlementNpcEntity::discard);
        java.util.Arrays.fill(standing, null);
        java.util.Arrays.fill(vacant, false);
    }

    /** Gives the street up for good. */
    public void close() {
        clear();
        STREETS.remove(this);
    }

    /** Somebody leaves their place for a while; it is kept for them. Nothing happens for people of no street. */
    public static void stepOut(SettlementNpcEntity npc) {
        for (StreetPeople street : STREETS) {
            for (Standing one : street.standing) {
                if (one != null && one.npc == npc) {
                    one.away = true;
                    one.npc = null;
                }
            }
        }
    }

    /** Back again, as {@code npc}. False when no street kept the place: it was cleared meanwhile. */
    public static boolean stepBack(SettlementNpcEntity npc) {
        for (StreetPeople street : STREETS) {
            for (Standing one : street.standing) {
                if (one != null && one.away && street.level == npc.level()
                        && npc.roleId().equals(WizardsAndBeastsMod.MODID + ":" + one.role)) {
                    one.away = false;
                    one.npc = npc;
                    return true;
                }
            }
        }
        return false;
    }

    /** The floor of the street {@code npc} belongs to, in the world, or null. */
    public static @Nullable BoundingBox ground(SettlementNpcEntity npc) {
        for (StreetPeople street : STREETS) {
            for (Standing one : street.standing) {
                if (one != null && one.npc == npc) {
                    return street.ground;
                }
            }
        }
        return null;
    }
}
