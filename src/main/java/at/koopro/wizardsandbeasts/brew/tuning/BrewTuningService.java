package at.koopro.wizardsandbeasts.brew.tuning;

import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedure;
import at.koopro.wizardsandbeasts.brew.process.HeatLevel;
import at.koopro.wizardsandbeasts.brew.CauldronHeat;
import at.koopro.wizardsandbeasts.network.brew.BrewDataSyncPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.NullMarked;

import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * The server side of brew administration: the only writer of {@link BrewTuningData}, the thing that republishes
 * the effective registries and resends them to clients, and the one reading of the global brewing rules
 * ({@code Config}) that the cauldron consults. Server thread only.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class BrewTuningService {

    private BrewTuningService() {}

    public static void updateBrew(MinecraftServer server, String brewId, UnaryOperator<BrewOverride> change) {
        BrewTuningData data = BrewTuningData.get(server);
        data.putBrew(brewId, change.apply(data.brew(brewId)));
        publish(server, data);
    }

    public static void updateRecipe(MinecraftServer server, String recipeId, UnaryOperator<ProcedureOverride> change) {
        BrewTuningData data = BrewTuningData.get(server);
        data.putRecipe(recipeId, change.apply(data.recipe(recipeId)));
        publish(server, data);
    }

    /** Re-registers the effective brews and recipes and sends them to every client (the existing brew sync). */
    private static void publish(MinecraftServer server, BrewTuningData data) {
        BrewTuning.publishOverrides(data.brews(), data.recipes());
        BrewDataSyncPayload.broadcast(server);
    }

    // ── global rules, read at the cauldron's own decision points ──

    /** Whether a cauldron may start a new brew at all. */
    public static boolean brewingEnabled() {
        return Config.brewingEnabled;
    }

    /** The procedure a pot brews by now: its simmering and maturing divided by the speed rule. */
    public static BrewProcedure forBrewing(BrewProcedure procedure) {
        return BrewTuning.scaled(procedure, 1.0 / Math.max(0.1, Config.brewSpeedMultiplier));
    }

    /**
     * The heat a pot at {@code potPos} is on. With the heat-source rule off, a pot with nothing under it counts as
     * on a medium flame, so every recipe that wants medium heat can be brewed anywhere.
     */
    public static HeatLevel heatUnder(Level level, BlockPos potPos) {
        HeatLevel heat = CauldronHeat.under(level, potPos);
        return heat == HeatLevel.OFF && !Config.brewRequireHeatSource ? HeatLevel.MEDIUM : heat;
    }

    /**
     * How much the pot's mistakes cost (the {@code brewFailureMultiplier} rule): the accuracy a bottle lost to slips,
     * scaled. 0 forgives every slip that did not ruin the brew; 2 doubles the cost.
     */
    public static int scaledAccuracy(int accuracy) {
        if (accuracy >= 100) return accuracy;
        double lost = (100 - accuracy) * Math.max(0.0, Config.brewFailureMultiplier);
        return (int) Math.max(0, Math.round(100 - lost));
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        BrewTuningData data = BrewTuningData.get(event.getServer());
        BrewTuning.publishOverrides(data.brews(), data.recipes());
    }

    /** A world closing takes its overrides with it; the registries go back to what the datapacks define. */
    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        BrewTuning.publishOverrides(Map.of(), Map.of());
    }
}
