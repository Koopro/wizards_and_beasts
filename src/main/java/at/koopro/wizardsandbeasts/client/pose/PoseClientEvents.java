package at.koopro.wizardsandbeasts.client.pose;

import at.koopro.wizardsandbeasts.pose.ClientPoseState;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jspecify.annotations.NullMarked;

/**
 * Client lifecycle for the pose layer: pass registration, the tick clock, and teardown.
 *
 * <p>Registration happens at client setup rather than in a static initialiser so the order the
 * passes go in is one visible list in one place. Priority decides who wins a contested part, so the
 * registration order does not matter — but the list is the only enumeration of what can pose a
 * player, and it is worth being able to read it.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class PoseClientEvents {

    private PoseClientEvents() {}

    private static final ItemUsePosePass ITEM_USE = new ItemUsePosePass();
    private static final FlightPosePass FLIGHT = new FlightPosePass();
    private static final CastPosePass CAST = new CastPosePass();
    private static final WandReadyPass WAND_READY = new WandReadyPass();
    private static final GesturePosePass GESTURE = new GesturePosePass();
    private static final MovementPosePass MOVEMENT = new MovementPosePass();
    private static final ApparitionPosePass APPARITION = new ApparitionPosePass();
    private static final at.koopro.wizardsandbeasts.client.heritage.appearance.HeritageProportionPass
            HERITAGE_PROPORTION =
            new at.koopro.wizardsandbeasts.client.heritage.appearance.HeritageProportionPass();

    /**
     * Registered unconditionally, per the module contract: registration never branches on whether a
     * module is enabled. {@code PlayerPoseLayer.run} does the gating, so a disabled module means the
     * passes are present and never consulted.
     */
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            PlayerPoseLayer.get().register(ITEM_USE);
            PlayerPoseLayer.get().register(FLIGHT);
            PlayerPoseLayer.get().register(CAST);
            PlayerPoseLayer.get().register(WAND_READY);
            PlayerPoseLayer.get().register(GESTURE);
            PlayerPoseLayer.get().register(MOVEMENT);
            PlayerPoseLayer.get().register(APPARITION);
            PlayerPoseLayer.get().register(HERITAGE_PROPORTION);
        });
    }

    /**
     * The one tick clock for every procedural pass.
     *
     * <p>{@code Post} rather than {@code Pre} so the timers advance after the player's own tick has
     * settled this tick's flying flag and key state. On {@code Pre} the pass would ramp against the
     * previous tick's input, which is a one-tick lag on every transition — small, but it is free to
     * not have it.
     */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        FLIGHT.tick();
        // The cast pass keeps no timers, but finished casts still have to be dropped: an entity that
        // casts and then leaves render distance is never read again and would sit in the map.
        long now = ClientCastAnimationState.clientTick();
        ClientCastAnimationState.tick(now);
        ITEM_USE.sweep(now);
        WAND_READY.sweep(now);
        GESTURE.sweep(now);
        MOVEMENT.sweep(now);
        ClientGestureState.tick(now);
        at.koopro.wizardsandbeasts.client.broom.BroomRiderPoseHandler.sweep(now);
    }

    /**
     * Drops the synced overrides on disconnect.
     *
     * <p>{@link ClientPoseState} is keyed by UUID with no world scoping, so without this a player
     * left flying in one world would still be marked as flying after joining another — and UUIDs are
     * stable across worlds, so it would land on the same player.
     */
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientPoseState.clear();
        ClientCastAnimationState.clear();
        ClientGestureState.clear();
        WandReadyPass.clear();
        MOVEMENT.clear();
        at.koopro.wizardsandbeasts.client.broom.BroomRiderPoseHandler.clear();
        at.koopro.wizardsandbeasts.client.heritage.state.ClientHeritageIdentityState.clear();
    }
}
