package at.koopro.wizardsandbeasts.tent;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.registry.ModDimensions;
import at.koopro.wizardsandbeasts.trunk.TrunkRegistryData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.CanContinueSleepingEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sleeping in a tent. The realm its flat lies in has neither day nor night, so the beds go by the sky over the tent, and
 * whoever is inside counts among the players of the level the tent stands in.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class TentSleep {

    /** What was last said of the sleepers in a level, so it is said only when it changes. */
    private record Count(int asleep, int needed) {}

    private static final Map<ResourceKey<Level>, Count> SAID = new HashMap<>();

    private TentSleep() {}

    /** The tent whose flat this is in, or null. */
    private static @Nullable TentRecord tentAt(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel realm) || !realm.dimension().equals(ModDimensions.EXTENSION_REALM)) {
            return null;
        }
        int slot = TentRoom.slotAt(pos);
        return slot < 0 ? null : TentRegistryData.get(realm).bySlot(slot);
    }

    /** Whether a bed on the spot where the tent stands could be slept in now. */
    private static boolean isBedtime(MinecraftServer server, TentRecord tent) {
        ServerLevel outside = server.getLevel(tent.dimension());
        return outside != null && outside.environmentAttributes().getValue(EnvironmentAttributes.BED_RULE, tent.pos()).canSleep(outside);
    }

    @SubscribeEvent
    public static void onLieDown(CanPlayerSleepEvent event) {
        ServerPlayer player = event.getEntity();
        TentRecord tent = tentAt(event.getLevel(), event.getPos());
        // Too far away or no room over the bed holds in a tent as well; only the hour is asked of the wrong sky.
        if (tent == null || !event.getLevel().environmentAttributes().getValue(EnvironmentAttributes.BED_RULE, event.getPos())
                .asProblem().equals(event.getProblem()) || !isBedtime(player.level().getServer(), tent)) {
            return;
        }
        event.setProblem(player.isCreative() || isSafe(player, event.getPos()) ? null : Player.BedSleepingProblem.NOT_SAFE);
    }

    /** The game asks this only after it has asked for the hour. */
    private static boolean isSafe(ServerPlayer player, BlockPos bed) {
        AABB around = new AABB(Vec3.atBottomCenterOf(bed), Vec3.atBottomCenterOf(bed)).inflate(8.0, 5.0, 8.0);
        return player.level().getEntitiesOfClass(Monster.class, around, monster -> monster.isPreventingPlayerRest(player.level(), player))
                .isEmpty();
    }

    @SubscribeEvent
    public static void onSleepOn(CanContinueSleepingEvent event) {
        if (event.mayContinueSleeping() || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        // A wrong hour and a missing bed come as the same problem.
        BlockPos bed = player.getSleepingPos().orElse(null);
        if (bed == null || !player.level().getBlockState(bed).isBed(player.level(), bed, player)) {
            return;
        }
        TentRecord tent = tentAt(player.level(), player.blockPosition());
        if (tent != null && isBedtime(player.level().getServer(), tent)) {
            event.setContinueSleeping(true);
        }
    }

    /** Somebody who comes back to life in a bunk is as much inside as one who walked in. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            TentRecord tent = tentAt(player.level(), player.blockPosition());
            if (tent != null) {
                TrunkRegistryData.get(player.level()).saveReturnPosition(player.getUUID(), tent.pos().relative(tent.facing(), 2),
                        tent.dimension());
            }
        }
    }

    /** The night has passed because those outside slept: whoever sleeps in a tent there gets up with them, not a night later. */
    @SubscribeEvent
    public static void onNightPassed(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel outside)) {
            return;
        }
        ServerLevel realm = outside.getServer().getLevel(ModDimensions.EXTENSION_REALM);
        if (realm != null) {
            for (ServerPlayer player : List.copyOf(realm.players())) {
                TentRecord tent = player.isSleeping() ? tentAt(realm, player.blockPosition()) : null;
                if (tent != null && tent.dimension().equals(outside.dimension())) {
                    player.stopSleepInBed(false, false);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel realm = server.getLevel(ModDimensions.EXTENSION_REALM);
        if (realm == null || realm.players().isEmpty()) {
            SAID.clear();
            return;
        }
        Map<ResourceKey<Level>, List<ServerPlayer>> guests = new HashMap<>();
        for (ServerPlayer player : realm.players()) {
            TentRecord tent = player.isSpectator() ? null : tentAt(realm, player.blockPosition());
            if (tent != null) {
                guests.computeIfAbsent(tent.dimension(), k -> new ArrayList<>()).add(player);
            }
        }
        SAID.keySet().retainAll(guests.keySet());
        guests.forEach((dimension, inside) -> {
            ServerLevel outside = server.getLevel(dimension);
            if (outside != null) {
                count(outside, inside);
            }
        });
    }

    /** Lets the night pass when enough of those outside and in the tents are asleep. */
    private static void count(ServerLevel outside, List<ServerPlayer> inside) {
        if (inside.stream().noneMatch(LivingEntity::isSleeping)) {
            SAID.remove(outside.dimension()); // the level counts its own sleepers itself
            return;
        }
        List<ServerPlayer> all = new ArrayList<>(inside);
        outside.players().stream().filter(player -> !player.isSpectator()).forEach(all::add);
        int percentage = outside.getGameRules().get(GameRules.PLAYERS_SLEEPING_PERCENTAGE);
        int needed = needed(all.size(), percentage);
        Count now = new Count((int) all.stream().filter(LivingEntity::isSleeping).count(), needed);
        if (!now.equals(SAID.put(outside.dimension(), now))) {
            announce(outside, all, now);
        }
        if (all.stream().filter(Player::isSleepingLongEnough).count() >= needed) {
            passNight(outside, all);
        }
    }

    /** How many of {@code players} must sleep; more than there are when the rule is above a hundred per cent. */
    static int needed(int players, int percentage) {
        return Math.max(1, Mth.ceil(players * percentage / 100.0F));
    }

    private static void announce(ServerLevel outside, List<ServerPlayer> all, Count count) {
        MinecraftServer server = outside.getServer();
        if (!outside.canSleepThroughNights() || server.isSingleplayer() && !server.isPublished()) {
            return;
        }
        Component line = count.asleep() >= count.needed() ? Component.translatable("sleep.skipping_night")
                : Component.translatable("sleep.players_sleeping", count.asleep(), count.needed());
        all.forEach(player -> player.displayClientMessage(line, true));
    }

    /** What a level does when all of its own players have slept. */
    private static void passNight(ServerLevel outside, List<ServerPlayer> all) {
        if (outside.getGameRules().get(GameRules.ADVANCE_TIME)) {
            long tomorrow = outside.getDayTime() + 24000L;
            outside.setDayTime(EventHooks.onSleepFinished(outside, tomorrow - tomorrow % 24000L, outside.getDayTime()));
        }
        all.stream().filter(LivingEntity::isSleeping).forEach(player -> player.stopSleepInBed(false, false));
        outside.updateSleepingPlayerList();
        if (outside.getGameRules().get(GameRules.ADVANCE_WEATHER) && outside.isRaining()) {
            outside.setWeatherParameters(0, 0, false, false);
        }
        SAID.remove(outside.dimension());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SAID.clear();
    }
}
