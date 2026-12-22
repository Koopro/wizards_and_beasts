package at.koopro.wizardsandbeasts.career.track;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.network.PayloadBroadcast;
import at.koopro.wizardsandbeasts.network.career.CareerLaddersS2CPayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import org.jspecify.annotations.NullMarked;

/** Tells clients where each career leads, on joining and after every {@code /reload}. */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
@NullMarked
public final class CareerLadderSyncEvents {

    private CareerLadderSyncEvents() {}

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        PayloadBroadcast.toSyncTarget(event, new CareerLaddersS2CPayload(CareerLadder.all()));
    }
}
