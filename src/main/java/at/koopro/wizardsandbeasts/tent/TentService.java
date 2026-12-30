package at.koopro.wizardsandbeasts.tent;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModDimensions;
import at.koopro.wizardsandbeasts.trunk.TrunkRegistryData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Walking into a tent and out of it, and showing each side what is on the other.
 *
 * <p>Nothing is clicked: a player who has stepped over the threshold is put at the same spot past the same threshold on
 * the other side, looking and moving the same way.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class TentService {

    /** Within this many blocks of the entrance the other side is shown. */
    private static final double SIGHT = 32.0;
    /** Ticks between two looks at the other side. */
    private static final int LOOK_TICKS = 10;
    /** How deep past the threshold a player still counts as stepping in: the tent's own depth. */
    private static final double STEP_IN = 2.4;
    /** Depth of the doorway in the room's wall, and a little for a fast player. */
    private static final double STEP_OUT = 1.2;

    /** What each player was last shown of a tent, so only a change is sent. */
    private static final Map<UUID, Map<UUID, Integer>> SHOWN = new HashMap<>();
    /** The last picture of a place whose chunks are not loaded. */
    private static final Map<UUID, TentView> ROOMS = new HashMap<>();
    private static final Map<UUID, TentView> OUTSIDES = new HashMap<>();

    private TentService() {}

    /** Called every tick for a tent that stands in a loaded chunk. */
    public static void tickTent(ServerLevel level, UUID id, BlockPos pos, Direction facing) {
        if (!ModuleManager.isEnabled(Module.POCKET_DIMENSIONS) || level.dimension().equals(ModDimensions.EXTENSION_REALM)) {
            return;
        }
        boolean look = (level.getGameTime() + pos.hashCode()) % LOOK_TICKS == 0;
        TentRecord tent = null;
        TentView room = null;
        for (ServerPlayer player : List.copyOf(level.players())) { // whoever steps in leaves the list
            double distance = player.distanceToSqr(Vec3.atBottomCenterOf(pos));
            if (distance > SIGHT * SIGHT) {
                if (look) {
                    forget(player, id);
                }
                continue;
            }
            if (tent == null) {
                tent = TentRegistryData.get(level).stands(id, level, pos, facing);
            }
            if (mayWalk(player) && tent.inward().hasCrossed(player.position(), STEP_IN)) {
                enter(player, level, tent);
            } else if (look) {
                if (room == null) {
                    room = roomView(level, tent);
                }
                show(player, id, room);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel realm)
                || !realm.dimension().equals(ModDimensions.EXTENSION_REALM)) {
            return;
        }
        int slot = TentRoom.slotAt(player.blockPosition());
        TentRecord tent = slot < 0 ? null : TentRegistryData.get(realm).bySlot(slot);
        if (tent == null) {
            return;
        }
        TentPassage out = tent.inward().back();
        if (mayWalk(player) && out.hasCrossed(player.position(), STEP_OUT)) {
            leave(player, realm, tent);
        } else if ((realm.getGameTime() + player.getId()) % LOOK_TICKS == 0) {
            TentView view = outsideView(realm, tent);
            if (view != null) {
                show(player, tent.id(), view);
            }
        }
    }

    private static boolean mayWalk(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isPassenger() && !player.isChangingDimension();
    }

    private static void enter(ServerPlayer player, ServerLevel level, TentRecord tent) {
        ServerLevel realm = level.getServer().getLevel(ModDimensions.EXTENSION_REALM);
        if (realm == null) {
            return;
        }
        furnish(realm, tent);
        // The other ways out of the realm, the counter-charm and the fall into the void, go by this.
        BlockPos doorstep = tent.pos().relative(tent.facing(), 2);
        TrunkRegistryData.get(level).saveReturnPosition(player.getUUID(), doorstep, level.dimension());
        cross(player, realm, tent.inward());
    }

    private static void leave(ServerPlayer player, ServerLevel realm, TentRecord tent) {
        ServerLevel outside = realm.getServer().getLevel(tent.dimension());
        if (outside == null) {
            outside = realm.getServer().overworld();
        }
        TrunkRegistryData.get(realm).clearReturnData(player.getUUID());
        TentPassage out = tent.inward().back();
        Vec3 at = out.carry(player.position());
        if (outside.noCollision(player, player.getBoundingBox().move(at.subtract(player.position())))) {
            cross(player, outside, out);
            return;
        }
        // Built over since the tent was packed up: up to the open sky in front of it.
        BlockPos doorstep = outside.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tent.pos().relative(tent.facing(), 2));
        SHOWN.remove(player.getUUID());
        player.teleport(new TeleportTransition(outside, Vec3.atBottomCenterOf(doorstep), Vec3.ZERO, tent.facing().toYRot(), 0.0f,
                Set.of(), entity -> {}));
    }

    private static void cross(ServerPlayer player, ServerLevel to, TentPassage passage) {
        SHOWN.remove(player.getUUID());
        Vec3 motion = passage.turn(player.getKnownMovement());
        Vec3 at = passage.carry(player.position());
        player.level().playSound(null, player.blockPosition(), SoundEvents.WOOL_STEP, SoundSource.BLOCKS, 0.6f, 0.8f);
        player.teleport(new TeleportTransition(to, at, motion, passage.turnYaw(player.getYRot()), player.getXRot(),
                Set.of(), entity -> {}));
    }

    private static TentRecord furnish(ServerLevel realm, TentRecord tent) {
        if (tent.built()) {
            return tent;
        }
        TentRoom.build(realm, tent.slot());
        TentRecord furnished = tent.furnished();
        TentRegistryData.get(realm).put(furnished);
        return furnished;
    }

    // -- the view -------------------------------------------------------------------------------

    private static @Nullable TentView roomView(ServerLevel level, TentRecord tent) {
        ServerLevel realm = level.getServer().getLevel(ModDimensions.EXTENSION_REALM);
        if (realm == null) {
            return null;
        }
        TentView known = ROOMS.get(tent.id());
        // Nobody inside means nothing changes inside, so an unloaded room is not fetched twice. A new one is, until its
        // lanterns have lit it.
        if (known != null && !known.waitsForLight() && known.passage().equals(tent.inward()) && known.dimension().equals(tent.dimension())
                && !loaded(realm, TentRoom.corner(tent.slot()), TentRoom.corner(tent.slot()))) {
            return known;
        }
        TentView view = TentView.ofRoom(realm, furnish(realm, tent));
        ROOMS.put(tent.id(), view);
        if (view.waitsForLight()) {
            TentRoom.light(realm, tent.slot());
        }
        return view.untilLit();
    }

    private static @Nullable TentView outsideView(ServerLevel realm, TentRecord tent) {
        ServerLevel outside = realm.getServer().getLevel(tent.dimension());
        if (outside == null) {
            return null;
        }
        TentView known = OUTSIDES.get(tent.id());
        BlockPos reach = new BlockPos(28, 0, 28);
        if (known != null && known.passage().equals(tent.inward().back())
                && !loaded(outside, tent.pos().subtract(reach), tent.pos().offset(reach))) {
            return known.under(outside.getSkyDarken());
        }
        TentView view = TentView.ofOutside(outside, realm.dimension(), tent);
        OUTSIDES.put(tent.id(), view);
        return view;
    }

    private static boolean loaded(ServerLevel level, BlockPos from, BlockPos to) {
        return level.hasChunksAt(from, to);
    }

    private static void show(ServerPlayer player, UUID tent, @Nullable TentView view) {
        if (view == null) {
            return;
        }
        int print = view.fingerprint();
        Integer before = SHOWN.computeIfAbsent(player.getUUID(), k -> new HashMap<>()).put(tent, print);
        if (before == null || before != print) {
            PacketDistributor.sendToPlayer(player, view);
        }
    }

    private static void forget(ServerPlayer player, UUID tent) {
        Map<UUID, Integer> shown = SHOWN.get(player.getUUID());
        if (shown != null) {
            shown.remove(tent);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SHOWN.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SHOWN.clear();
        ROOMS.clear();
        OUTSIDES.clear();
    }
}
