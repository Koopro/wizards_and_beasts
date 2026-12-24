package at.koopro.wizardsandbeasts.knockturn;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.currency.billing.GringottsBilling;
import at.koopro.wizardsandbeasts.currency.billing.MoneyFlow;
import at.koopro.wizardsandbeasts.diagon.DiagonAlley;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.settlement.HamletCharts;
import at.koopro.wizardsandbeasts.treasure.SiteSearch;
import at.koopro.wizardsandbeasts.treasure.TreasureCharts;
import at.koopro.wizardsandbeasts.util.InventoryHandover;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * The fence's rumour: a chart to the nearest Snatcher camp the customer has none to yet, looked for from the Leaky
 * Cauldron outwards. Paid for when asked; the search takes its turn each tick as the Wayfarer's Chart does, and the money
 * comes back when it finds nothing or is broken off.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class CampCharts {

    private static final TagKey<Structure> CAMPS = TagKey.create(Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "snatcher_camps"));
    /** Camps are 44 chunks apart: eight rings reach some 5,600 blocks. */
    private static final int SEARCH_RINGS = 8;
    private static final long BUDGET_NANOS = 3_000_000L;

    private static final Map<UUID, SiteSearch.Walk> SEARCHES = new HashMap<>();

    private CampCharts() {}

    public static boolean searching(ServerPlayer player) {
        return SEARCHES.containsKey(player.getUUID());
    }

    /** The search for {@code player}'s next camp, or null in a world that has none. */
    static SiteSearch.@Nullable Walk walkFor(ServerPlayer player) {
        ServerLevel overworld = player.level().getServer().overworld();
        BlockPos pub = DiagonAlley.locatePub(overworld);
        KnockturnRecord record = player.getData(ModAttachments.KNOCKTURN.get());
        return TreasureCharts.walk(overworld, CAMPS, pub == null ? overworld.getRespawnData().pos() : pub, SEARCH_RINGS,
                site -> record.camps().contains(site.key()));
    }

    /** Starts a search {@code paid} Knuts were charged for. */
    public static void begin(ServerPlayer player, SiteSearch.Walk walk, long paid) {
        player.setData(ModAttachments.KNOCKTURN.get(), player.getData(ModAttachments.KNOCKTURN.get()).chartOwed(paid));
        SEARCHES.put(player.getUUID(), walk);
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        long deadline = System.nanoTime() + BUDGET_NANOS;
        Iterator<Map.Entry<UUID, SiteSearch.Walk>> searches = SEARCHES.entrySet().iterator();
        while (searches.hasNext() && System.nanoTime() < deadline) {
            Map.Entry<UUID, SiteSearch.Walk> entry = searches.next();
            HamletCharts.advance(entry.getValue(), deadline);
            if (entry.getValue().finished()) {
                searches.remove();
                ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
                if (player != null) {
                    finish(player, entry.getValue().found());
                }
            }
        }
    }

    private static void finish(ServerPlayer player, SiteSearch.@Nullable Site camp) {
        if (camp == null) {
            refund(player);
            player.sendSystemMessage(Component.translatable("knockturn.wizards_and_beasts.chart.none"));
            return;
        }
        InventoryHandover.giveOrDrop(player, TreasureCharts.draw(player.level().getServer().overworld(),
                new BlockPos(camp.locateX(), 0, camp.locateZ()),
                Component.translatable("item.wizards_and_beasts.snatcher_camp_chart")));
        player.setData(ModAttachments.KNOCKTURN.get(),
                player.getData(ModAttachments.KNOCKTURN.get()).charted(camp.key()));
        player.sendSystemMessage(Component.translatable("knockturn.wizards_and_beasts.chart.given"));
    }

    private static void refund(ServerPlayer player) {
        KnockturnRecord record = player.getData(ModAttachments.KNOCKTURN.get());
        if (record.chartPaid() > 0L) {
            GringottsBilling.refund(player, MoneyFlow.ILLICIT_PURCHASE, record.chartPaid());
            player.setData(ModAttachments.KNOCKTURN.get(), record.chartOwed(0L));
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            refund(player); // they left, or the server stopped, while it was being looked for
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SEARCHES.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        SEARCHES.clear();
    }
}
