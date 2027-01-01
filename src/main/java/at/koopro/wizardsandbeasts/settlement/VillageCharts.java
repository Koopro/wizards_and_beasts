package at.koopro.wizardsandbeasts.settlement;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.journey.PathRecord;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.treasure.SiteSearch;
import at.koopro.wizardsandbeasts.treasure.TreasureCharts;
import at.koopro.wizardsandbeasts.util.InventoryHandover;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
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

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * The chart to Hogsmeade an innkeeper finds for somebody who asked where to go: villages lie some two thousand blocks
 * apart, and nothing else says where. Given once. The search takes its turn each tick, as for {@link HamletCharts}; one
 * cut short by a logout starts again the next time they ask.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class VillageCharts {

    public static final TagKey<Structure> VILLAGES = TagKey.create(Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, SettlementNames.HOGSMEADE));
    /** What {@link PathRecord#noting} keeps once the chart is handed over. */
    public static final String GIVEN = "village_chart";
    private static final int SEARCH_RINGS = 4;
    private static final long BUDGET_NANOS = 2_000_000L;

    private static final Map<UUID, SiteSearch.Walk> SEARCHES = new HashMap<>();

    private VillageCharts() {}

    /** Whether this server's worlds can hold the village at all: a datapack may have taken it out. */
    public static boolean exists(MinecraftServer server) {
        return server.overworld().getChunkSource().getGeneratorState().possibleStructureSets().stream()
                .flatMap(set -> set.value().structures().stream())
                .anyMatch(entry -> entry.structure().is(VILLAGES));
    }

    /** Starts looking for the village nearest to {@code player}, unless they have the chart or a search is under way. */
    public static void offer(ServerPlayer player) {
        ServerLevel level = player.level().getServer().overworld();
        if (record(player).heard().contains(GIVEN) || SEARCHES.containsKey(player.getUUID())) {
            return;
        }
        BlockPos from = player.level() == level ? player.blockPosition() : BlockPos.ZERO;
        SiteSearch.Walk walk = TreasureCharts.walk(level, VILLAGES, from, SEARCH_RINGS);
        if (walk != null) {
            SEARCHES.put(player.getUUID(), walk);
        }
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (SEARCHES.isEmpty()) {
            return;
        }
        long deadline = System.nanoTime() + BUDGET_NANOS;
        Iterator<Map.Entry<UUID, SiteSearch.Walk>> searches = SEARCHES.entrySet().iterator();
        while (searches.hasNext() && System.nanoTime() < deadline) {
            Map.Entry<UUID, SiteSearch.Walk> entry = searches.next();
            HamletCharts.advance(entry.getValue(), deadline);
            if (entry.getValue().finished()) {
                searches.remove();
                ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
                SiteSearch.Site found = entry.getValue().found();
                if (player != null && found != null) {
                    give(player, new BlockPos(found.locateX(), 0, found.locateZ()));
                }
            }
        }
    }

    /** Hands over the chart to {@code target}. Open for the game tests. */
    public static void give(ServerPlayer player, BlockPos target) {
        player.setData(ModAttachments.APPRENTICE_PATH.get(), record(player).noting(GIVEN));
        InventoryHandover.giveOrDrop(player, TreasureCharts.draw(player.level().getServer().overworld(), target,
                Component.translatable("item.wizards_and_beasts.village_chart")));
        player.sendSystemMessage(Component.translatable("settlement.wizards_and_beasts.village_chart.given"));
    }

    private static PathRecord record(ServerPlayer player) {
        return player.getData(ModAttachments.APPRENTICE_PATH.get());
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
