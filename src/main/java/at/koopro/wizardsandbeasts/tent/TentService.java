package at.koopro.wizardsandbeasts.tent;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.ModDimensions;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import at.koopro.wizardsandbeasts.trunk.TrunkRegistryData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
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
    /** Who is on the other side is told more often, and from less far. */
    private static final int COMPANY_TICKS = 2;
    /** Well within the 300 ticks the ticket lasts. */
    private static final int KEEP_TICKS = 100;
    private static final int REMIND_TICKS = 100;
    /** A little less than a take of the rain lasts, so that one runs into the next. */
    private static final int RAIN_TICKS = 70;
    private static final double COMPANY_SIGHT = 24.0;
    /** How deep past the threshold a player still counts as stepping in: the tent's own depth. */
    private static final double STEP_IN = 2.4;
    /** Depth of the doorway in the room's wall, and a little for a fast player. */
    private static final double STEP_OUT = 1.2;

    /** What each player was last shown of a tent, so only a change is sent. */
    private static final Map<UUID, Map<UUID, Integer>> SHOWN = new HashMap<>();
    /** Whom each player was told of behind each tent's entrance, and with which looks. */
    private static final Map<UUID, Map<UUID, Map<UUID, Integer>>> MET = new HashMap<>();
    private static final Map<UUID, List<TentCompany.Seen>> INSIDE = new HashMap<>();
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
        List<TentCompany.Seen> inside = null;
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
                continue;
            }
            if (look) {
                if (room == null) {
                    room = roomView(level, tent);
                }
                show(player, id, room);
            }
            if (level.getGameTime() % COMPANY_TICKS == 0 && distance < COMPANY_SIGHT * COMPANY_SIGHT) {
                if (inside == null) {
                    inside = companyInside(level, tent);
                }
                introduce(player, tent.id(), tent.inward(), inside);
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
            return;
        }
        if (realm.getGameTime() % KEEP_TICKS == 0) {
            keepOutside(realm, tent);
        }
        if (realm.getGameTime() % RAIN_TICKS == 0) {
            rain(player, realm, tent);
        }
        if (realm.getGameTime() % COMPANY_TICKS == 0) {
            introduce(player, tent.id(), out, companyOutside(realm, tent));
        }
        if ((realm.getGameTime() + player.getId()) % LOOK_TICKS == 0) {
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
        keepOutside(realm, tent);
        cross(player, realm, tent.inward());
    }

    /** While somebody is inside, the country before the tent goes on, and is there at once when they come out. */
    private static void keepOutside(ServerLevel realm, TentRecord tent) {
        ServerLevel outside = realm.getServer().getLevel(tent.dimension());
        if (outside != null) {
            outside.getChunkSource().addTicketWithRadius(TicketType.PORTAL, new ChunkPos(tent.pos()), 3);
        }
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
        forget(player);
        player.teleport(new TeleportTransition(outside, Vec3.atBottomCenterOf(doorstep), Vec3.ZERO, tent.facing().toYRot(), 0.0f,
                Set.of(), entity -> {}));
    }

    private static void cross(ServerPlayer player, ServerLevel to, TentPassage passage) {
        forget(player);
        Vec3 motion = passage.turn(player.getKnownMovement());
        Vec3 at = passage.carry(player.position());
        player.level().playSound(player, player.blockPosition(), ModSounds.TENT_STEP_THROUGH.get(), SoundSource.BLOCKS, 0.6f, 1.0f);
        player.teleport(new TeleportTransition(to, at, motion, passage.turnYaw(player.getYRot()), player.getXRot(),
                Set.of(), entity -> {}));
        to.playSound(null, BlockPos.containing(at), ModSounds.TENT_STEP_THROUGH.get(), SoundSource.BLOCKS, 0.6f, 1.0f);
    }

    /** What falls on the tent is heard in it. */
    private static void rain(ServerPlayer player, ServerLevel realm, TentRecord tent) {
        ServerLevel outside = realm.getServer().getLevel(tent.dimension());
        if (outside != null && outside.isRainingAt(tent.pos().above(TentShape.TALL))) {
            player.connection.send(new ClientboundSoundPacket(ModSounds.TENT_RAIN, SoundSource.WEATHER, player.getX(),
                    player.getEyeY() + 3.0, player.getZ(), 0.35f, 1.0f, realm.getRandom().nextLong()));
        }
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
                && !loaded(realm, TentRoom.corner(tent.slot()).east(TentRoom.WEST), TentRoom.corner(tent.slot()).east(TentRoom.EAST))) {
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

    /** Whoever is in the room. Animals nobody is with stay where they were last seen, as their chunk stands still. */
    private static List<TentCompany.Seen> companyInside(ServerLevel level, TentRecord tent) {
        ServerLevel realm = level.getServer().getLevel(ModDimensions.EXTENSION_REALM);
        AABB flat = TentRoom.box(tent.slot());
        if (realm == null || !realm.areEntitiesLoaded(ChunkPos.asLong(BlockPos.containing(flat.getMinPosition())))
                || !realm.areEntitiesLoaded(ChunkPos.asLong(TentRoom.corner(tent.slot())))
                || !realm.areEntitiesLoaded(ChunkPos.asLong(BlockPos.containing(flat.getMaxPosition()).west()))) {
            return INSIDE.getOrDefault(tent.id(), List.of()).stream().filter(seen -> seen.type() != EntityType.PLAYER).toList();
        }
        List<TentCompany.Seen> now = company(realm, flat, tent.inward());
        INSIDE.put(tent.id(), now);
        return now;
    }

    private static List<TentCompany.Seen> companyOutside(ServerLevel realm, TentRecord tent) {
        ServerLevel outside = realm.getServer().getLevel(tent.dimension());
        if (outside == null) {
            return List.of();
        }
        // In front of the entrance only: what stands beside or behind the tent cannot be seen from it.
        Vec3 out = tent.facing().getUnitVec3();
        AABB front = new AABB(tent.inward().here(), tent.inward().here()).inflate(COMPANY_SIGHT / 2.0, 8.0, COMPANY_SIGHT / 2.0)
                .move(out.scale(COMPANY_SIGHT / 2.0));
        return company(outside, front, tent.inward().back());
    }

    private static List<TentCompany.Seen> company(ServerLevel there, AABB box, TentPassage passage) {
        return there.getEntities((Entity) null, box, TentCompany.Seen::canShow).stream()
                .sorted(Comparator.comparingDouble(entity -> entity.distanceToSqr(passage.there())))
                .limit(TentCompany.MOST).map(TentCompany.Seen::of).toList();
    }

    /** Tells a player who is on the other side; what they look like only when it is news. */
    private static void introduce(ServerPlayer player, UUID tent, TentPassage passage, List<TentCompany.Seen> company) {
        Map<UUID, Map<UUID, Integer>> tents = MET.computeIfAbsent(player.getUUID(), k -> new HashMap<>());
        Map<UUID, Integer> before = tents.getOrDefault(tent, Map.of());
        if (before.isEmpty() && company.isEmpty()) {
            return;
        }
        // Told again now and then, in case the client has forgotten them.
        int again = (int) (player.level().getGameTime() / REMIND_TICKS);
        Map<UUID, Integer> now = new HashMap<>();
        List<TentCompany.Seen> told = new ArrayList<>();
        for (TentCompany.Seen seen : company) {
            int print = seen.looksPrint() * 31 + again;
            now.put(seen.id(), print);
            told.add(Integer.valueOf(print).equals(before.get(seen.id())) ? seen.withoutLooks() : seen);
        }
        tents.put(tent, now);
        PacketDistributor.sendToPlayer(player, new TentCompany(player.level().dimension(), passage.here(), told));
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

    private static void forget(ServerPlayer player) {
        SHOWN.remove(player.getUUID());
        MET.remove(player.getUUID());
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
        MET.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SHOWN.clear();
        ROOMS.clear();
        MET.clear();
        INSIDE.clear();
        OUTSIDES.clear();
    }
}
