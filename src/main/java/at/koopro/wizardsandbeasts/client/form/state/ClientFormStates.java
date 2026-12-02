package at.koopro.wizardsandbeasts.client.form.state;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.form.state.FormState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.jspecify.annotations.NullMarked;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Every known player's {@link FormState} on this client, by UUID: the local player and every remote one.
 *
 * <p>Per UUID on purpose. The old self-only heritage state made remote players' forms invisible; render code must
 * read this and never the local player's heritage data.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class ClientFormStates {

    private static final Map<UUID, FormState> STATES = new ConcurrentHashMap<>();

    private ClientFormStates() {}

    public static FormState get(UUID player) {
        return STATES.getOrDefault(player, FormState.HUMAN);
    }

    public static void put(UUID player, FormState state) {
        if (state.transformed()) {
            STATES.put(player, state);
        } else {
            STATES.remove(player);
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        STATES.clear();
    }
}
