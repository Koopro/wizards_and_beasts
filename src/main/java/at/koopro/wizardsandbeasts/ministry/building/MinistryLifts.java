package at.koopro.wizardsandbeasts.ministry.building;

import at.koopro.wizardsandbeasts.ministry.building.blueprint.MinistryBlueprint;
import at.koopro.wizardsandbeasts.network.ministry.MinistryScreenS2CPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * The Ministry's three lifts. Each has a cage on every level from one to nine; a ride rattles for as many moments as
 * there are levels to pass, then everybody still standing in the cage stands in the same place of the same cage on the
 * level that was asked for, and a cool voice says which it is (OotP ch. 7). No lift goes to level ten: the way to the
 * courtrooms is down the steps from level nine.
 *
 * <p>Rides are held in memory only: a server that stops mid-ride leaves the riders in the cage they got into.
 */
@NullMarked
public final class MinistryLifts {

    private static final int BASE_TICKS = 20;
    private static final int TICKS_PER_LEVEL = 5;

    private record Ride(MinistryBlueprint.Cage from, MinistryBlueprint.Cage to, long arrives) {}

    private static final Map<Integer, Ride> RIDES = new HashMap<>();

    private MinistryLifts() {}

    /** The cage a spot lies in, or null. */
    public static MinistryBlueprint.@Nullable Cage cageAt(Vec3 at) {
        for (MinistryBlueprint.Cage cage : MinistryBuilding.blueprint().cages()) {
            if (box(cage).contains(at)) {
                return cage;
            }
        }
        return null;
    }

    private static AABB box(MinistryBlueprint.Cage cage) {
        MinistryBlueprint.Spot at = cage.at();
        return new AABB(at.x() - 1, at.y() - 0.1, at.z() - 1, at.x() + 2, at.y() + 3, at.z() + 2);
    }

    static void openPanel(ServerPlayer rider, BlockPos panel) {
        if (rider.level().dimension() == MinistryBuilding.LEVEL && cageAt(rider.position()) != null) {
            MinistryScreenS2CPayload.open(rider, MinistryScreenS2CPayload.Kind.LIFT, panel);
        }
    }

    /** Somebody in a cage pressed a button. Nothing the client says is believed but the number. */
    public static boolean call(ServerPlayer rider, int level) {
        if (rider.level().dimension() != MinistryBuilding.LEVEL || level < 1 || level > MinistryBlueprint.LEVELS) {
            return false;
        }
        MinistryBlueprint.Cage from = cageAt(rider.position());
        if (from == null || from.level() == level || RIDES.containsKey(from.lift())) {
            return false;
        }
        MinistryBlueprint.Cage to = cage(level, from.lift());
        ServerLevel pocket = rider.level();
        RIDES.put(from.lift(), new Ride(from, to, pocket.getServer().getTickCount() + BASE_TICKS
                + (long) TICKS_PER_LEVEL * Math.abs(level - from.level())));
        pocket.playSound(null, MinistryBuilding.pos(from.at()), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 0.8f);
        return true;
    }

    private static MinistryBlueprint.Cage cage(int level, int lift) {
        return MinistryBuilding.blueprint().cages().stream()
                .filter(cage -> cage.level() == level && cage.lift() == lift).findFirst().orElseThrow();
    }

    static void tick(MinecraftServer server) {
        if (RIDES.isEmpty()) {
            return;
        }
        ServerLevel pocket = server.getLevel(MinistryBuilding.LEVEL);
        if (pocket == null) {
            RIDES.clear();
            return;
        }
        long now = server.getTickCount();
        Iterator<Ride> rides = RIDES.values().iterator();
        while (rides.hasNext()) {
            Ride ride = rides.next();
            if (now < ride.arrives()) {
                if (now % 5 == 0) {
                    pocket.playSound(null, MinistryBuilding.pos(ride.from().at()), SoundEvents.CHAIN_STEP,
                            SoundSource.BLOCKS, 0.9f, 0.6f + 0.1f * (now % 3));
                }
                continue;
            }
            rides.remove();
            arrive(pocket, ride);
        }
    }

    private static void arrive(ServerLevel pocket, Ride ride) {
        MinistryBlueprint.Spot from = ride.from().at();
        MinistryBlueprint.Spot to = ride.to().at();
        Vec3 shift = new Vec3(to.x() - from.x(), to.y() - from.y(), to.z() - from.z());
        for (ServerPlayer rider : pocket.getEntitiesOfClass(ServerPlayer.class, box(ride.from()))) {
            Vec3 there = rider.position().add(shift);
            rider.teleportTo(pocket, there.x, there.y, there.z, Set.<Relative>of(), rider.getYRot(), rider.getXRot(), false);
            rider.fallDistance = 0;
            rider.sendSystemMessage(Component.translatable("ministry.wizards_and_beasts.lift.level." + ride.to().level())
                    .withStyle(ChatFormatting.GOLD));
        }
        BlockPos at = MinistryBuilding.pos(to);
        pocket.playSound(null, at, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.8f, 1.2f);
        pocket.playSound(null, at, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.8f, 0.8f);
    }
}
