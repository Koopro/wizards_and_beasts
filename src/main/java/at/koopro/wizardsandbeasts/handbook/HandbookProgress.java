package at.koopro.wizardsandbeasts.handbook;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.network.handbook.HandbookProgressPayload;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.NullMarked;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Keeps each reader's {@link PlayerHandbookData} true, on the server.
 *
 * <p>Locked entries open on advancements, so the whole of unlocking is event-driven: an advancement earned opens what
 * names it ({@link #onAdvancement}), and a join or a datapack reload sweeps every locked entry once, which covers
 * advancements earned before an entry existed. Nothing runs per tick.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class HandbookProgress {

    private HandbookProgress() {}

    public static PlayerHandbookData get(ServerPlayer player) {
        return player.getData(ModAttachments.HANDBOOK_DATA.get());
    }

    private static void set(ServerPlayer player, PlayerHandbookData data) {
        player.setData(ModAttachments.HANDBOOK_DATA.get(), data);
    }

    /**
     * The locked entries of {@code book} this reader has earned but does not yet hold, given which advancements they
     * have done. Pure, so the rule can be tested without a server.
     */
    public static Set<Identifier> earned(HandbookBook book, PlayerHandbookData data,
                                         java.util.function.Predicate<Identifier> advancementDone) {
        Set<Identifier> out = new LinkedHashSet<>();
        for (HandbookEntry entry : book.entries()) {
            if (entry.unlockedBy().isEmpty() || data.unlocked().contains(entry.id())) {
                continue;
            }
            if (advancementDone.test(entry.unlockedBy().get())) {
                out.add(entry.id());
            }
        }
        return out;
    }

    /** Opens what the reader has earned and tells them; {@code announce} shows a memo for each new entry. */
    public static void sweep(ServerPlayer player, boolean announce) {
        MinecraftServer server = player.level().getServer();
        PlayerHandbookData data = get(player);
        Set<Identifier> earned = earned(HandbookBook.server(), data, id -> {
            AdvancementHolder holder = server.getAdvancements().get(id);
            return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
        });
        if (!earned.isEmpty()) {
            data = data.withUnlocked(earned);
            set(player, data);
        }
        sync(player, data, announce ? List.copyOf(earned) : List.of());
    }

    public static void sync(ServerPlayer player) {
        sync(player, get(player), List.of());
    }

    private static void sync(ServerPlayer player, PlayerHandbookData data, List<Identifier> announce) {
        PacketDistributor.sendToPlayer(player, new HandbookProgressPayload(data, announce));
    }

    /** The reader opened {@code entry}. Ignored for an entry that does not exist or that they may not read. */
    public static void markRead(ServerPlayer player, Identifier entryId) {
        PlayerHandbookData data = get(player);
        HandbookBook.server().entry(entryId).filter(data::canRead).ifPresent(entry -> {
            PlayerHandbookData next = data.withRead(entry.id());
            if (next != data) {
                set(player, next);
                sync(player, next, List.of());
            }
        });
    }

    /** Lays or lifts a ribbon. Only on an entry the reader can read: a ribbon in a redacted page marks nothing. */
    public static void toggleBookmark(ServerPlayer player, Identifier entryId) {
        PlayerHandbookData data = get(player);
        HandbookBook.server().entry(entryId).filter(data::canRead).ifPresent(entry -> {
            PlayerHandbookData next = data.toggleBookmark(entry.id());
            set(player, next);
            sync(player, next, List.of());
        });
    }

    @SubscribeEvent
    public static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Identifier earned = event.getAdvancement().id();
        if (HandbookBook.server().unlockAdvancements().contains(earned)) {
            sweep(player, true);
        }
    }

    /** On join and on {@code /reload}: the book may have changed, and so may what this reader has earned. */
    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        event.getRelevantPlayers().forEach(player -> sweep(player, false));
    }
}
