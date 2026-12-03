package at.koopro.wizardsandbeasts.client.form;

import at.koopro.wizardsandbeasts.network.animagus.AnimagusSummaryS2CPayload;
import org.jspecify.annotations.NullMarked;

/** The local player's Animagus summary, as the server last sent it (heritage remake P6). */
@NullMarked
@net.neoforged.fml.common.EventBusSubscriber(modid = at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID,
        value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class ClientAnimagus {

    private static volatile AnimagusSummaryS2CPayload summary = AnimagusSummaryS2CPayload.EMPTY;
    private static volatile long receivedAt;

    private ClientAnimagus() {}

    public static void set(AnimagusSummaryS2CPayload payload) {
        summary = payload;
        receivedAt = System.currentTimeMillis();
    }

    public static AnimagusSummaryS2CPayload get() {
        return summary;
    }

    /** The hold's seconds left, counted down locally between updates. */
    public static int lockSecondsLeft() {
        long elapsedTicks = (System.currentTimeMillis() - receivedAt) / 50L;
        return (int) Math.max(0L, (summary.lockTicksLeft() - elapsedTicks + 19) / 20);
    }

    public static void clear() {
        summary = AnimagusSummaryS2CPayload.EMPTY;
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onLoggingOut(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }
}
