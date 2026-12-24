package at.koopro.wizardsandbeasts.travel.knightbus;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSentences;
import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSite;
import at.koopro.wizardsandbeasts.currency.billing.GringottsBilling;
import at.koopro.wizardsandbeasts.currency.billing.MoneyFlow;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.item.wand.WandItem;
import at.koopro.wizardsandbeasts.location.LocationService;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.network.travel.BusRideS2CPayload;
import at.koopro.wizardsandbeasts.pose.PlayerGesture;
import at.koopro.wizardsandbeasts.pose.PlayerGestures;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.snatcher.camp.SnatcherCampData;
import com.mojang.logging.LogUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.stats.Stats;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Knight Bus's rules: who it comes for, who it takes and where to, and the ride itself.
 *
 * <p>A ride has two halves. On board the rider sits in the bus, seen by everybody, and may still get off for nothing. When
 * it leaves they pay, their screen goes dark, and with the bang they are back at the kerb they started from, unseen and
 * out of harm's way, until the other end has been loaded and a place to stand has been found there. So somebody who is
 * cut off on the way is at one end or the other, never between, and whoever does not get there has their money back.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class KnightBus {

    /** The place the conductor keeps ({@code locations/knight_bus.json}). */
    public static final Identifier LOCATION = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "knight_bus");
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String KEY = "knight_bus.wizards_and_beasts.";

    /** The wand hand is held out this long. */
    public static final int HAIL_TICKS = 40;
    /** The darkness lasts at least this long. */
    static final int RIDE_TICKS = 80;
    /** An end that has not been loaded by then is not there. */
    static final int GIVE_UP_TICKS = 600;
    private static final int FIGHT_TICKS = 200;
    private static final int LOOK_TICKS = 40;
    private static final int LOADED = 3;
    /** This close to a place is having been there. */
    private static final int NEAR = 6;
    private static final double ISLAND = 400.0;

    private static final class Ride {
        final int bus;
        final BusStop stop;
        final BusFare fare;
        final Vec3 from;
        final float yaw;
        boolean dark;
        /** The bus is away and the rider at the kerb, unseen. */
        boolean away;
        boolean paid;
        int ticks;

        Ride(int bus, BusStop stop, BusFare fare, ServerPlayer rider) {
            this.bus = bus;
            this.stop = stop;
            this.fare = fare;
            this.from = rider.position();
            this.yaw = rider.getYRot();
        }
    }

    private static final Map<UUID, Integer> HAILING = new HashMap<>();
    private static final Map<UUID, Ride> RIDES = new HashMap<>();
    private static final Map<UUID, BusFare> FARES = new HashMap<>();
    /** When a player last struck somebody or was struck; vanilla forgets it after five seconds. */
    private static final Map<UUID, Integer> FOUGHT = new HashMap<>();

    private KnightBus() {}

    /** Whether the bus runs in this world at all. */
    public static boolean runs() {
        return ModuleManager.isEnabled(Module.KNIGHT_BUS) && ModuleManager.isEnabled(Module.SETTLEMENTS);
    }

    private static BusPass pass(ServerPlayer player) {
        return player.getData(ModAttachments.BUS_PASS.get());
    }

    private static Component why(String reason, Object... with) {
        return Component.translatable(KEY + "refuse." + reason, with);
    }

    private static void tell(ServerPlayer player, Component line) {
        PlayerFeedback.actionBar(player, line.copy().withStyle(ChatFormatting.RED));
    }

    // ---- hailing it

    /** The wand hand goes out, or down again. */
    public static void hail(ServerPlayer player, boolean out) {
        if (!out) {
            if (HAILING.remove(player.getUUID()) != null) {
                PlayerGestures.stop(player, PlayerGesture.HAIL);
            }
            return;
        }
        if (HAILING.containsKey(player.getUUID())) {
            return;
        }
        Component refusal = notHere(player);
        if (refusal != null) {
            tell(player, refusal);
            return;
        }
        HAILING.put(player.getUUID(), player.level().getServer().getTickCount());
        PlayerGestures.play(player, PlayerGesture.HAIL);
    }

    /** Why it would not come for {@code player} where they stand, or null if it would. */
    public static @Nullable Component notHere(ServerPlayer player) {
        if (!runs()) {
            return why("closed");
        }
        if (!(player.getMainHandItem().getItem() instanceof WandItem) || player.isUsingItem() || player.isSpectator()) {
            return why("wand");
        }
        Component refusal = notThem(player);
        if (refusal != null) {
            return refusal;
        }
        if (!player.level().canSeeSky(player.blockPosition().above())) {
            return why("roof");
        }
        return player.level().getEntitiesOfClass(KnightBusEntity.class, player.getBoundingBox().inflate(32.0)).isEmpty()
                ? null : why("here");
    }

    /** Why it does not take {@code player} at all just now, or null if it does. No licence, no age and no warrant is on the list. */
    public static @Nullable Component notThem(ServerPlayer player) {
        ServerLevel level = player.level();
        if (level.dimension() != Level.OVERWORLD || !player.isAlive() || RIDES.containsKey(player.getUUID())) {
            return why("place");
        }
        if (SnatcherCampData.get(level).captive(player.getUUID()) != null || AzkabanSentences.inCustody(player)
                || onTheIsland(player)) {
            return why("captive");
        }
        if (fought(player)) {
            return why("fight");
        }
        if (player.isPassenger() || player.isVehicle()) {
            return why("mount");
        }
        if (!Leashable.leashableLeashedTo(player).isEmpty()) {
            return why("lead");
        }
        long wait = pass(player).restLeft(level.getGameTime());
        return wait > 0 ? why("wait", (wait + 1199) / 1200) : null;
    }

    private static boolean onTheIsland(ServerPlayer player) {
        AzkabanSite site = AzkabanSentences.isFugitive(player) ? AzkabanSite.of(player.level().getServer()) : null;
        return site != null && player.position().subtract(Vec3.atCenterOf(site.origin())).horizontalDistance() < ISLAND;
    }

    private static boolean fought(ServerPlayer player) {
        Integer last = FOUGHT.get(player.getUUID());
        return last != null && player.level().getServer().getTickCount() - last < FIGHT_TICKS;
    }

    /** BANG. Returns the bus, or null, and says why, when there is nowhere for it to stand. */
    public static @Nullable KnightBusEntity summon(ServerPlayer player) {
        BusGround.Stand stand = BusGround.beside(player.level(), player.position(), player.getYRot());
        if (stand == null) {
            tell(player, why("ground"));
            return null;
        }
        return KnightBusEntity.come(player.level(), stand, true);
    }

    // ---- the board

    public static BusFare fare(ServerPlayer player) {
        return FARES.getOrDefault(player.getUUID(), BusFare.SEAT);
    }

    static void turnFare(ServerPlayer player) {
        FARES.put(player.getUUID(), fare(player).next());
    }

    /** Where {@code stop} is for {@code player}; null for somewhere they have not been. */
    public static @Nullable BlockPos where(ServerPlayer player, BusStop stop) {
        return switch (stop) {
            case SPAWN -> {
                var spawn = player.level().getServer().overworld().getRespawnData();
                yield spawn.dimension() == Level.OVERWORLD ? spawn.pos() : null;
            }
            case BED -> {
                ServerPlayer.RespawnConfig bed = player.getRespawnConfig();
                yield bed != null && bed.respawnData().dimension() == Level.OVERWORLD ? bed.respawnData().pos() : null;
            }
            default -> pass(player).stops().get(stop.id());
        };
    }

    /** What the board says against {@code stop}: they do not know it, or cannot pay for it. Null for nothing. */
    static @Nullable Component cannot(ServerPlayer player, BusStop stop) {
        if (where(player, stop) == null) {
            return stop == BusStop.BED ? why("bed") : why("unknown");
        }
        return LocationService.Use.billed()
                && player.getData(ModAttachments.VAULT_DATA.get()).getTotalInKnuts() < fare(player).knuts() ? why("money") : null;
    }

    /** Takes a seat for {@code stop}. Nothing is paid until the bus leaves. */
    static boolean board(ServerPlayer player, KnightBusEntity bus, BusStop stop) {
        Component refusal = runs() ? cannot(player, stop) : why("closed");
        if (refusal == null) {
            refusal = notThem(player);
        }
        if (refusal == null && !bus.takesRiders()) {
            refusal = why("full");
        }
        if (refusal != null) {
            tell(player, refusal);
            return false;
        }
        Ride ride = new Ride(bus.getId(), stop, fare(player), player);
        if (!player.startRiding(bus, true, true)) {
            return false;
        }
        RIDES.put(player.getUUID(), ride);
        bus.boarded();
        BusRideS2CPayload.send(player, BusRideS2CPayload.Part.ABOARD);
        return true;
    }

    // ---- the ride

    /** The bus moves off: whoever sits in it pays, and sees no more of the road. */
    static void departs(KnightBusEntity bus) {
        for (ServerPlayer rider : riders(bus)) {
            Ride ride = RIDES.get(rider.getUUID());
            if (ride == null) {
                rider.stopRiding();
                continue;
            }
            if (LocationService.Use.billed()) {
                if (!GringottsBilling.charge(rider, MoneyFlow.LOCATION_SERVICE, ride.fare.knuts())) {
                    RIDES.remove(rider.getUUID());
                    rider.stopRiding();
                    tell(rider, why("money"));
                    continue;
                }
                ride.paid = true;
            }
            ride.dark = true;
            BusRideS2CPayload.send(rider, BusRideS2CPayload.Part.DARK);
        }
    }

    /** With the bang the riders are out of everybody's sight, at the kerb where they got on. */
    static void vanishes(KnightBusEntity bus) {
        for (ServerPlayer rider : riders(bus)) {
            Ride ride = RIDES.get(rider.getUUID());
            rider.stopRiding();
            if (ride != null) {
                ride.away = true;
                put(rider, ride.from, ride.yaw);
                rider.setInvisible(true);
            }
        }
    }

    private static List<ServerPlayer> riders(KnightBusEntity bus) {
        return bus.getPassengers().stream().filter(ServerPlayer.class::isInstance).map(ServerPlayer.class::cast).toList();
    }

    private static void put(ServerPlayer rider, Vec3 to, float yaw) {
        rider.teleportTo(rider.level(), to.x, to.y, to.z, Set.<Relative>of(), yaw, 0.0f, false);
        rider.setDeltaMovement(Vec3.ZERO);
        rider.fallDistance = 0.0;
    }

    /** Whether {@code player} is between two stops, where nothing can touch them. */
    public static boolean underWay(ServerPlayer player) {
        Ride ride = RIDES.get(player.getUUID());
        return ride != null && ride.dark;
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int now = server.getTickCount();
        if (!HAILING.isEmpty()) {
            for (Map.Entry<UUID, Integer> one : List.copyOf(HAILING.entrySet())) {
                ServerPlayer player = server.getPlayerList().getPlayer(one.getKey());
                Component refusal = player == null ? null : notHere(player);
                if (player == null || refusal != null || now - one.getValue() >= HAIL_TICKS) {
                    HAILING.remove(one.getKey());
                    if (refusal != null) {
                        PlayerGestures.stop(player, PlayerGesture.HAIL);
                        tell(player, refusal);
                    } else if (player != null) {
                        summon(player);
                    }
                }
            }
        }
        for (Map.Entry<UUID, Ride> one : List.copyOf(RIDES.entrySet())) {
            ServerPlayer rider = server.getPlayerList().getPlayer(one.getKey());
            if (rider == null || go(rider, one.getValue())) {
                RIDES.remove(one.getKey());
            }
        }
        if (now % LOOK_TICKS == 0 && runs()) {
            server.overworld().players().forEach(KnightBus::lookAround);
        }
    }

    /** One tick of a ride; true when it is over. */
    private static boolean go(ServerPlayer rider, Ride ride) {
        if (!ride.away) {
            if (rider.getVehicle() instanceof KnightBusEntity bus && bus.getId() == ride.bus) {
                return false;
            }
            // Off again before it left, or it is gone some other way.
            end(rider, ride, null);
            return true;
        }
        BlockPos to = where(rider, ride.stop);
        ServerLevel level = rider.level();
        if (to == null || !rider.isAlive() || level.dimension() != Level.OVERWORLD || ride.ticks > GIVE_UP_TICKS) {
            end(rider, ride, why("failed"));
            return true;
        }
        ChunkPos chunk = new ChunkPos(to);
        if (ride.ticks++ % 100 == 0) {
            level.getChunkSource().addTicketWithRadius(TicketType.PORTAL, chunk, LOADED);
        }
        if (ride.ticks < RIDE_TICKS || !loaded(level, chunk)) {
            return false;
        }
        BusGround.Stand stand = BusGround.near(level, to);
        if (stand == null) {
            end(rider, ride, why("failed"));
            return true;
        }
        rider.setInvisible(rider.hasEffect(MobEffects.INVISIBILITY));
        put(rider, stand.kerb(), stand.yaw() - 90.0f);
        if (level.getEntitiesOfClass(KnightBusEntity.class, new AABB(stand.middle(), stand.middle()).inflate(4.0)).isEmpty()) {
            KnightBusEntity.come(level, stand, false);
        }
        rider.setData(ModAttachments.BUS_PASS.get(), pass(rider).rode(level.getGameTime()));
        if (ride.fare == BusFare.CHOCOLATE) {
            rider.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
            rider.setTicksFrozen(0);
        } else if (ride.fare == BusFare.BED) {
            rider.resetStat(Stats.CUSTOM.get(Stats.TIME_SINCE_REST));
        }
        BusRideS2CPayload.send(rider, BusRideS2CPayload.Part.THERE);
        return true;
    }

    private static boolean loaded(ServerLevel level, ChunkPos middle) {
        for (int x = -LOADED; x <= LOADED; x++) {
            for (int z = -LOADED; z <= LOADED; z++) {
                if (level.getChunkSource().getChunkNow(middle.x + x, middle.z + z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    /** The ride is over at the end it began at. */
    private static void end(ServerPlayer rider, Ride ride, @Nullable Component line) {
        if (ride.paid) {
            GringottsBilling.refund(rider, MoneyFlow.LOCATION_SERVICE, ride.fare.knuts());
        }
        if (ride.away) {
            rider.setInvisible(rider.hasEffect(MobEffects.INVISIBILITY));
        }
        if (ride.dark) {
            BusRideS2CPayload.send(rider, BusRideS2CPayload.Part.THERE);
        }
        if (line != null) {
            LOGGER.info("[Knight Bus] could not stop at {} for {} after {} ticks", ride.stop.id(), rider.getName().getString(), ride.ticks);
            tell(rider, line);
        }
    }

    // ---- places seen

    private static void lookAround(ServerPlayer player) {
        ServerLevel level = player.level();
        var structures = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
        for (var start : level.structureManager().startsForStructure(player.chunkPosition(), structure -> stopOf(structures, structure) != null)) {
            BusStop stop = stopOf(structures, start.getStructure());
            if (stop != null && start.getBoundingBox().inflatedBy(NEAR).isInside(player.blockPosition())) {
                BlockPos middle = start.getBoundingBox().getCenter();
                if (!middle.equals(pass(player).stops().get(stop.id()))) {
                    player.setData(ModAttachments.BUS_PASS.get(), pass(player).been(stop, middle));
                }
            }
        }
    }

    private static @Nullable BusStop stopOf(Registry<Structure> structures, Structure structure) {
        ResourceKey<Structure> key = structures.getResourceKey(structure).orElse(null);
        for (BusStop stop : BusStop.values()) {
            if (key != null && key.equals(stop.structure())) {
                return stop;
            }
        }
        return null;
    }

    // ---- what comes between

    @SubscribeEvent
    static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && underWay(player)
                && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onHurt(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof LivingEntity by && by != event.getEntity() && event.getNewDamage() > 0.0f) {
            for (LivingEntity one : new LivingEntity[]{by, event.getEntity()}) {
                if (one instanceof ServerPlayer player) {
                    FOUGHT.put(player.getUUID(), player.level().getServer().getTickCount());
                }
            }
        }
    }

    /** Whoever is cut off on the way stays where they got on, with their money; before the player is saved. */
    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        breakOff(player);
        HAILING.remove(player.getUUID());
        FARES.remove(player.getUUID());
        FOUGHT.remove(player.getUUID());
    }

    /** A server that stops saves its players before it lets them go. */
    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        event.getServer().getPlayerList().getPlayers().forEach(KnightBus::breakOff);
    }

    private static void breakOff(ServerPlayer player) {
        Ride ride = RIDES.remove(player.getUUID());
        if (ride != null) {
            player.stopRiding();
            player.snapTo(ride.from.x, ride.from.y, ride.from.z, ride.yaw, 0.0f);
            end(player, ride, null);
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        HAILING.clear();
        RIDES.clear();
        FARES.clear();
        FOUGHT.clear();
    }
}
