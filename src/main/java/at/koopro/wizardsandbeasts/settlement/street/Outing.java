package at.koopro.wizardsandbeasts.settlement.street;

import at.koopro.wizardsandbeasts.entity.wizard.WizardCasting;
import at.koopro.wizardsandbeasts.settlement.hours.ShopDoors;
import at.koopro.wizardsandbeasts.settlement.hours.ShopRoom;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.post.SettlementPostBlockEntity;
import at.koopro.wizardsandbeasts.travel.TravelItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * What somebody strolling down a shopping street came for. Between turns up and down they go into a shop that is open,
 * look at what it has, settle with whoever keeps it and come out again, now and then with a parcel; or two of them stop
 * and talk. Rain sends them in sooner and keeps them there.
 *
 * <p>Looked at twice a second and only for people who are in the world, which means near a player ({@link StreetPeople}).
 * Nothing here is saved: neither are they.
 */
@NullMarked
public final class Outing {

    /** How often {@link #look} is to be called, in ticks. */
    public static final int LOOK_TICKS = 10;
    /** The street doors somebody sees from where they stand. */
    private static final double SEES = 15.0;
    /** The same with the rain coming down. */
    private static final double SEES_IN_RAIN = 24.0;
    private static final double EARSHOT = 9.0;
    /** As many customers as a shop floor takes. */
    static final int MOST_IN_A_SHOP = 3;
    private static final double WALK = 0.5;
    private static final double HURRY = 0.75;

    private enum Doing { STROLLING, GOING_IN, BROWSING, PAYING, COMING_OUT, TALKING, GOING_HOME, AT_THE_BACK, DISAPPARATING }

    private final SettlementNpcEntity who;
    private Doing doing = Doing.STROLLING;
    private long until;
    private @Nullable SettlementPostBlockEntity shop;
    private @Nullable SettlementNpcEntity friend;
    /** Where somebody who stands has their place, while they are on the way to it. */
    private @Nullable BlockPos place;

    public Outing(SettlementNpcEntity who) {
        this.who = who;
        this.until = who.level().getGameTime() + 40 + who.getRandom().nextInt(300);
    }

    /** Whether they have something better to do than to stroll. */
    public boolean busy() {
        return doing != Doing.STROLLING;
    }

    /** The shop whose customer they are now, from the moment they make for its door. */
    public @Nullable SettlementPostBlockEntity shop() {
        return shop;
    }

    @Override
    public String toString() {
        return doing + (shop == null ? "" : " at " + shop.role()) + " until " + until;
    }

    public void look(ServerLevel level) {
        long now = level.getGameTime();
        boolean rain = level.getServer().overworld().isRaining();
        switch (doing) {
            case STROLLING -> {
                if (now >= until || rain && until - now > 60) {
                    until = now + 200 + who.getRandom().nextInt(300);
                    if (!(rain || who.getRandom().nextInt(5) < 3 ? goIn(level, rain) : talk(level, now))) {
                        // Nothing open and nobody about: another turn up and down.
                        until = now + 100 + who.getRandom().nextInt(200);
                    }
                }
            }
            case BROWSING -> {
                SettlementPostBlockEntity in = shop;
                if (in == null || !in.serves()) {
                    comeOut(level, rain); // closing time
                } else if (now >= until && !rain) {
                    pay(in, now);
                } else if (now >= until - 100 && who.getRandom().nextInt(8) == 0) {
                    browse(level, in, WALK); // along the shelf
                }
            }
            case PAYING -> {
                if (now >= until) {
                    comeOut(level, rain);
                }
            }
            case TALKING -> {
                SettlementNpcEntity other = friend;
                if (now >= until || other == null || other.isRemoved() || other.distanceToSqr(who) > 36.0) {
                    done(now);
                } else if (who.getRandom().nextInt(6) == 0) {
                    who.nod();
                }
            }
            case AT_THE_BACK -> {
                if (!StreetPeople.seen(level, who.getEyePosition())) {
                    who.discard();
                } else if (now >= until) {
                    vanish(now);
                }
            }
            case DISAPPARATING -> {
                if (now >= until) {
                    WizardCasting.crack(level, who.position());
                    who.discard();
                }
            }
            case GOING_IN, COMING_OUT, GOING_HOME -> { }
        }
    }

    // ---- coming and going

    /** Whether they are on their way home and no longer one of the street. */
    public boolean leaving() {
        return doing == Doing.GOING_HOME || doing == Doing.AT_THE_BACK || doing == Doing.DISAPPARATING;
    }

    /**
     * Ends their day: into the nearest open shop, whose fire or back door takes them home, and out of sight there. With
     * every shop shut they Disapparate where they stand.
     */
    public void leave(ServerLevel level) {
        long now = level.getGameTime();
        doing = Doing.GOING_HOME;
        friend = null;
        who.gaze(null);
        SettlementPostBlockEntity near = ShopDoors.open(level, who.blockPosition(), SEES_IN_RAIN).stream()
                .filter(post -> !post.room().spots().isEmpty() && StreetPeople.customers(post) < MOST_IN_A_SHOP)
                .min(java.util.Comparator.comparingDouble(post -> post.getBlockPos().distSqr(who.blockPosition()))).orElse(null);
        BlockPos door = near == null ? null : near.room().front();
        BlockState state = door == null ? null : level.getBlockState(door);
        if (near == null || door == null || !(state.getBlock() instanceof DoorBlock)) {
            vanish(now);
            return;
        }
        shop = near;
        BlockPos back = near.room().spots().stream().map(ShopRoom.Spot::feet)
                .max(java.util.Comparator.comparingDouble(door::distSqr)).orElseThrow();
        who.follow(List.of(ShopRoom.outside(door, state), ShopRoom.inside(door, state), back), WALK, arrived -> {
            if (arrived) {
                doing = Doing.AT_THE_BACK;
                until = level.getGameTime() + 400;
            } else {
                vanish(level.getGameTime());
            }
        });
    }

    private void vanish(long now) {
        who.halt();
        doing = Doing.DISAPPARATING;
        until = now + 30;
    }

    /** Begins their time in the street at the back of {@code from}; {@code to} is their place if they keep one. */
    public void arrive(ServerLevel level, SettlementPostBlockEntity from, @Nullable BlockPos to) {
        shop = from;
        place = to;
        comeOut(level, false);
    }

    // ---- shops

    private boolean goIn(ServerLevel level, boolean rain) {
        List<SettlementPostBlockEntity> open = ShopDoors.open(level, who.blockPosition(), rain ? SEES_IN_RAIN : SEES).stream()
                .filter(post -> !post.room().spots().isEmpty() && StreetPeople.customers(post) < MOST_IN_A_SHOP).toList();
        if (open.isEmpty()) {
            return false;
        }
        SettlementPostBlockEntity chosen = open.get(who.getRandom().nextInt(open.size()));
        BlockPos door = chosen.room().front();
        BlockState state = door == null ? null : level.getBlockState(door);
        if (state == null || !(state.getBlock() instanceof DoorBlock)) {
            return false;
        }
        shop = chosen;
        doing = Doing.GOING_IN;
        who.follow(List.of(ShopRoom.outside(door, state), ShopRoom.inside(door, state)), rain ? HURRY : WALK, arrived -> {
            if (!arrived || !chosen.serves()) {
                done(level.getGameTime());
                return;
            }
            doing = Doing.BROWSING;
            until = level.getGameTime() + 240 + who.getRandom().nextInt(360);
            browse(level, chosen, WALK);
        });
        return true;
    }

    private void browse(ServerLevel level, SettlementPostBlockEntity in, double speed) {
        List<ShopRoom.Spot> spots = in.room().spots();
        if (spots.isEmpty()) {
            return;
        }
        ShopRoom.Spot next = spots.get(who.getRandom().nextInt(spots.size()));
        who.follow(List.of(next.feet()), speed, arrived -> who.gaze(arrived ? shelf(next) : null));
    }

    /** A point on the shelf they stand before, somewhere between knee and eye. */
    private Vec3 shelf(ShopRoom.Spot at) {
        RandomSource random = who.getRandom();
        return Vec3.atBottomCenterOf(at.feet().relative(at.faces())).add(0.0, 0.6 + random.nextDouble(), 0.0);
    }

    private void pay(SettlementPostBlockEntity in, long now) {
        doing = Doing.PAYING;
        until = now + 50;
        if (in.person() instanceof SettlementNpcEntity keeper && keeper.distanceToSqr(who) < 144.0) {
            who.gaze(keeper.getEyePosition());
            keeper.attend(who, 60);
            if (who.getMainHandItem().isEmpty() && who.getRandom().nextBoolean()) {
                who.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(TravelItems.COURIER_PARCEL.get()));
                who.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
                keeper.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            }
        }
    }

    private void comeOut(ServerLevel level, boolean rain) {
        doing = Doing.COMING_OUT;
        who.gaze(null);
        BlockPos door = shop == null ? null : shop.room().front();
        BlockState state = door == null ? null : level.getBlockState(door);
        if (state == null || !(state.getBlock() instanceof DoorBlock)) {
            done(level.getGameTime());
            return;
        }
        BlockPos out = ShopRoom.outside(door, state);
        who.follow(List.of(ShopRoom.inside(door, state), out, out.relative(state.getValue(DoorBlock.FACING).getOpposite())),
                rain ? HURRY : WALK, arrived -> done(level.getGameTime()));
    }

    // ---- talk

    private boolean talk(ServerLevel level, long now) {
        SettlementNpcEntity other = level.getEntitiesOfClass(SettlementNpcEntity.class, who.getBoundingBox().inflate(EARSHOT, 2.0, EARSHOT),
                npc -> npc != who && npc.outing() != null && !npc.outing().busy()).stream()
                .min(java.util.Comparator.comparingDouble(who::distanceToSqr)).orElse(null);
        if (other == null || other.outing() == null) {
            return false;
        }
        int ticks = 200 + who.getRandom().nextInt(240);
        Vec3 apart = who.position().subtract(other.position()).multiply(1.0, 0.0, 1.0);
        Vec3 beside = other.position().add(apart.lengthSqr() < 1.0e-4 ? new Vec3(1.5, 0.0, 0.0) : apart.normalize().scale(1.6));
        other.outing().listen(who, now + ticks + 60);
        doing = Doing.TALKING;
        friend = other;
        until = now + ticks;
        who.follow(List.of(BlockPos.containing(beside)), WALK, arrived -> who.gazeAt(other));
        return true;
    }

    private void listen(SettlementNpcEntity to, long until) {
        doing = Doing.TALKING;
        friend = to;
        this.until = until;
        who.halt();
        who.gazeAt(to);
    }

    private void done(long now) {
        if (place != null && shop != null) {
            shop = null;
            BlockPos at = place;
            who.follow(List.of(at), WALK, arrived -> {
                if (!arrived) {
                    who.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
                }
                who.keepPlace();
            });
            return;
        }
        doing = Doing.STROLLING;
        shop = null;
        friend = null;
        who.gaze(null);
        until = now + 300 + who.getRandom().nextInt(500);
    }
}
