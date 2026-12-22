package at.koopro.wizardsandbeasts.artefact.mirror;

import org.jspecify.annotations.Nullable;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.feedback.NoticeKind;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import at.koopro.wizardsandbeasts.item.trinket.TwoWayMirrorItem;
import at.koopro.wizardsandbeasts.network.trinket.MirrorCloseS2CPayload;
import at.koopro.wizardsandbeasts.network.trinket.MirrorOpenS2CPayload;
import at.koopro.wizardsandbeasts.network.trinket.MirrorPresenceS2CPayload;
import at.koopro.wizardsandbeasts.network.trinket.MirrorSpeechS2CPayload;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import at.koopro.wizardsandbeasts.util.PlayerScopedState;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Calls and open connections between Two-Way Mirrors. Saying the right name makes the other mirror warm; nothing opens
 * on the other side until its holder takes the mirror up themselves ({@link #answer}). An open connection links exactly
 * two online players at any range and lasts until one of them puts the mirror away, loses it or leaves.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class MirrorSessionManager {

    /** How often (ticks) the partner's live look direction is pushed to each viewer. */
    private static final int PRESENCE_INTERVAL = 5;

    /** Bidirectional player→partner links. Both directions are always kept in sync. */
    private static final Map<UUID, UUID> PARTNER = new HashMap<>();
    /**
     * The pair id each session was opened on, under both players. A player can carry several mirrors, so
     * "the first mirror found" is not a stable answer to "do they still hold the one they connected on".
     */
    private static final Map<UUID, UUID> SESSION_PAIR = new HashMap<>();

    /** How long a mirror stays warm, how often it says so, and how much can be said at once and how fast. */
    private static final int RING_TICKS = 600;
    private static final int RING_EVERY = 60;
    public static final int MAX_WORDS = 100;
    private static final long SPEAK_EVERY = 5L;

    /** A call nobody has answered yet, kept under the caller. */
    private record Call(UUID target, UUID pairId, int expires) {}

    private static final Map<UUID, Call> CALLS = new HashMap<>();
    private static final PlayerScopedState<Long> LAST_WORD = PlayerScopedState.create("mirror-speech");

    private static final String KEY = "mirror.wizards_and_beasts.";

    private MirrorSessionManager() {}

    /** Checks a call and, if the name is right, makes the twin warm. Two who call each other at once are connected. */
    public static void requestConnect(ServerPlayer caller, UUID pairId, String spokenName) {
        MinecraftServer server = caller.level().getServer();
        if (server == null || pairId == null) {
            return;
        }
        if (!holdsPairedMirror(caller, pairId)) {
            caller.displayClientMessage(Component.translatable(KEY + "not_held")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        ServerPlayer target = findHolder(server, pairId, caller.getUUID());
        if (target == null) {
            caller.displayClientMessage(Component.translatable(KEY + "dark")
                    .withStyle(ChatFormatting.DARK_GRAY), true);
            return;
        }
        if (!target.getName().getString().equalsIgnoreCase(spokenName.trim())) {
            caller.displayClientMessage(Component.translatable(KEY + "wrong_name")
                    .withStyle(ChatFormatting.DARK_GRAY), true);
            return;
        }
        if (isConnected(target.getUUID())) {
            caller.displayClientMessage(Component.translatable(KEY + "busy").withStyle(ChatFormatting.DARK_GRAY), true);
            return;
        }
        if (answer(caller, pairId)) {
            return;
        }
        CALLS.put(caller.getUUID(), new Call(target.getUUID(), pairId, server.getTickCount() + RING_TICKS));
        caller.displayClientMessage(Component.translatable(KEY + "calling", target.getName())
                .withStyle(ChatFormatting.GRAY), true);
        PlayerFeedback.toast(target, NoticeKind.WARN, Component.translatable(KEY + "warm"),
                Component.translatable(KEY + "warm.body", caller.getName()));
        ring(target);
    }

    /** The holder takes up a mirror. If someone is calling through it, they are connected; whether someone was. */
    public static boolean answer(ServerPlayer holder, UUID pairId) {
        MinecraftServer server = holder.level().getServer();
        for (Map.Entry<UUID, Call> entry : CALLS.entrySet()) {
            Call call = entry.getValue();
            ServerPlayer caller = server.getPlayerList().getPlayer(entry.getKey());
            if (call.target().equals(holder.getUUID()) && call.pairId().equals(pairId) && caller != null
                    && holdsPairedMirror(caller, pairId) && holdsPairedMirror(holder, pairId)) {
                CALLS.remove(entry.getKey());
                CALLS.remove(holder.getUUID());
                open(caller, holder, pairId);
                return true;
            }
        }
        return false;
    }

    /** Says something through an open mirror; both sides see the words as they were heard. */
    public static void speak(ServerPlayer speaker, String text) {
        UUID partnerId = PARTNER.get(speaker.getUUID());
        String words = StringUtil.filterText(text).strip();
        if (partnerId == null || words.isEmpty()
                || !PlayerScopedState.throttle(LAST_WORD, speaker, speaker.level().getGameTime(), SPEAK_EVERY)) {
            return;
        }
        ServerPlayer partner = speaker.level().getServer().getPlayerList().getPlayer(partnerId);
        if (partner == null) {
            return;
        }
        String heard = words.length() > MAX_WORDS ? words.substring(0, MAX_WORDS) : words;
        PacketDistributor.sendToPlayer(speaker, new MirrorSpeechS2CPayload(heard, true));
        PacketDistributor.sendToPlayer(partner, new MirrorSpeechS2CPayload(heard, false));
    }

    private static void ring(ServerPlayer target) {
        target.level().playSound(null, target.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                0.5f, 1.4f);
    }

    /** Keeps the warm mirrors ringing and lets the unanswered ones go cold. */
    private static void tickCalls(MinecraftServer server) {
        Iterator<Map.Entry<UUID, Call>> calls = CALLS.entrySet().iterator();
        while (calls.hasNext()) {
            Map.Entry<UUID, Call> entry = calls.next();
            Call call = entry.getValue();
            ServerPlayer caller = server.getPlayerList().getPlayer(entry.getKey());
            ServerPlayer target = server.getPlayerList().getPlayer(call.target());
            int left = call.expires() - server.getTickCount();
            if (caller == null || target == null || left <= 0) {
                calls.remove();
                if (caller != null) {
                    caller.displayClientMessage(Component.translatable(KEY + "dark")
                            .withStyle(ChatFormatting.DARK_GRAY), true);
                }
            } else if (left % RING_EVERY == 0) {
                ring(target);
            }
        }
    }

    private static void open(ServerPlayer a, ServerPlayer b, UUID pairId) {
        end(a.getUUID(), a.level().getServer(), null);
        end(b.getUUID(), b.level().getServer(), null);
        PARTNER.put(a.getUUID(), b.getUUID());
        PARTNER.put(b.getUUID(), a.getUUID());
        SESSION_PAIR.put(a.getUUID(), pairId);
        SESSION_PAIR.put(b.getUUID(), pairId);
        a.level().playSound(null, a.blockPosition(), ModSounds.MIRROR_CONNECT.get(), SoundSource.PLAYERS, 0.6f, 1.0f);
        b.level().playSound(null, b.blockPosition(), ModSounds.MIRROR_CONNECT.get(), SoundSource.PLAYERS, 0.6f, 1.0f);
        nameTwin(a, pairId, b);
        nameTwin(b, pairId, a);
        PacketDistributor.sendToPlayer(a, new MirrorOpenS2CPayload(b.getUUID(), b.getName().getString()));
        PacketDistributor.sendToPlayer(b, new MirrorOpenS2CPayload(a.getUUID(), a.getName().getString()));
    }

    /** From now on the mirror knows whose face it showed. */
    private static void nameTwin(ServerPlayer holder, UUID pairId, ServerPlayer other) {
        ItemStack mirror = mirrorOf(holder, pairId);
        if (!mirror.isEmpty()) {
            mirror.set(ModDataComponents.MIRROR_RECIPIENT_NAME.get(), Optional.of(other.getName().getString()));
        }
    }

    /** Whether {@code playerId} is currently in a mirror session. */
    public static boolean isConnected(UUID playerId) {
        return PARTNER.containsKey(playerId);
    }

    /** Ends the session for {@code playerId} (and its partner). {@code reason} is the key of what both are told, or null for nothing. */
    public static void end(UUID playerId, MinecraftServer server, String reason) {
        UUID partnerId = PARTNER.remove(playerId);
        if (partnerId == null) {
            return;
        }
        PARTNER.remove(partnerId);
        SESSION_PAIR.remove(playerId);
        SESSION_PAIR.remove(partnerId);
        if (reason != null && server != null) {
            notifyClose(server, playerId, reason);
            notifyClose(server, partnerId, reason);
        }
    }

    private static void notifyClose(MinecraftServer server, UUID playerId, String reason) {
        ServerPlayer player = server.getPlayerList().getPlayer(playerId);
        if (player != null) {
            PacketDistributor.sendToPlayer(player, new MirrorCloseS2CPayload(reason));
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!CALLS.isEmpty()) {
            tickCalls(server);
        }
        if (PARTNER.isEmpty()) {
            return;
        }
        // Snapshot keys: end() mutates PARTNER. Process each pair once (lower uuid drives).
        for (UUID id : new java.util.ArrayList<>(PARTNER.keySet())) {
            UUID partnerId = PARTNER.get(id);
            if (partnerId == null || id.compareTo(partnerId) > 0) {
                continue;
            }
            ServerPlayer a = server.getPlayerList().getPlayer(id);
            ServerPlayer b = server.getPlayerList().getPlayer(partnerId);
            if (a == null || b == null) {
                end(id, server, KEY + "closed.fades");
                continue;
            }
            UUID sessionPair = SESSION_PAIR.get(id);
            if (sessionPair == null || !holdsPairedMirror(a, sessionPair) || !holdsPairedMirror(b, sessionPair)) {
                end(id, server, KEY + "closed.lost");
                continue;
            }
            if (server.getTickCount() % PRESENCE_INTERVAL == 0) {
                PacketDistributor.sendToPlayer(a, new MirrorPresenceS2CPayload(b.getYRot(), b.getXRot()));
                PacketDistributor.sendToPlayer(b, new MirrorPresenceS2CPayload(a.getYRot(), a.getXRot()));
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CALLS.remove(player.getUUID());
            end(player.getUUID(), player.level().getServer(), KEY + "closed.gone");
        }
    }

    private static boolean holdsPairedMirror(ServerPlayer player, UUID pairId) {
        return !mirrorOf(player, pairId).isEmpty();
    }

    /** The mirror of this pair among everything the player carries, or empty. */
    private static ItemStack mirrorOf(ServerPlayer player, UUID pairId) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof TwoWayMirrorItem && stack.getOrDefault(ModDataComponents.MIRROR_PAIR_ID.get(),
                    Optional.<UUID>empty()).filter(pairId::equals).isPresent()) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static @Nullable ServerPlayer findHolder(MinecraftServer server, UUID pairId, UUID exclude) {
        for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
            if (candidate.getUUID().equals(exclude)) {
                continue;
            }
            if (holdsPairedMirror(candidate, pairId)) {
                return candidate;
            }
        }
        return null;
    }
}
