package at.koopro.wizardsandbeasts.form.state;

import at.koopro.wizardsandbeasts.registry.ModAttachments;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.NullMarked;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The form state of any player, readable from common code on either side.
 *
 * <p>The server reads the attachment. A client only knows what {@code FormStateS2CPayload} told it, kept here per
 * UUID. Lives in common code with no client imports so the hitbox mixin ({@code PlayerBoxOverrides}, which runs on
 * a dedicated server too) can ask without touching a client class.
 */
@NullMarked
public final class KnownFormStates {

    private static final Map<UUID, FormState> CLIENT = new ConcurrentHashMap<>();

    private KnownFormStates() {}

    /** The player's state: the attachment on a server, the last synced state on a client. */
    public static FormState of(Player player) {
        return player.level().isClientSide()
                ? clientGet(player.getUUID())
                : player.getData(ModAttachments.FORM_STATE.get());
    }

    public static FormState clientGet(UUID player) {
        return CLIENT.getOrDefault(player, FormState.HUMAN);
    }

    public static void clientPut(UUID player, FormState state) {
        if (state.transformed()) {
            CLIENT.put(player, state);
        } else {
            CLIENT.remove(player);
        }
    }

    public static void clientClear() {
        CLIENT.clear();
    }
}
