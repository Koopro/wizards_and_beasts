package at.koopro.wizardsandbeasts.form.flight;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.form.control.FormController;
import at.koopro.wizardsandbeasts.form.def.FormDefinition;
import at.koopro.wizardsandbeasts.form.def.FormDefinitions;
import at.koopro.wizardsandbeasts.form.state.FormState;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The server's half of form flight: while a player is settled in a form with a {@code flight} block, gravity is light,
 * a fall does no harm, and the server lets them stay off the ground (the "may fly" ability, so a dedicated server's
 * flight kick does not fire). The wings themselves are driven on the player's own client ({@code FormFlightClient}),
 * as all player movement is.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID)
public final class FormFlightServer {

    private static final Identifier GRAVITY_ID =
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "form_flight_gravity");
    /** A quarter of normal gravity: wings hold most of the weight. */
    private static final double GRAVITY_CUT = -0.75;
    /** Players this service gave "may fly", so it takes back only what it gave. */
    private static final Set<UUID> GRANTED = ConcurrentHashMap.newKeySet();

    private FormFlightServer() {}

    /** The flight-capable form this player is settled in, or null. */
    public static @Nullable FormDefinition flyingForm(FormState state) {
        if (state.phase() != FormState.Phase.IN_FORM) {
            return null;
        }
        FormDefinition def = state.form().map(FormDefinitions::get).orElse(null);
        return def != null && def.flight().isPresent() ? def : null;
    }

    /** Every server tick over everyone online (not the player tick, which a GameTest's stand-in player never gets). */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            tick(player);
        }
    }

    private static void tick(ServerPlayer player) {
        boolean flying = flyingForm(FormController.state(player)) != null;
        var gravity = player.getAttribute(Attributes.GRAVITY);
        if (flying) {
            if (gravity != null && !gravity.hasModifier(GRAVITY_ID)) {
                gravity.addTransientModifier(new AttributeModifier(GRAVITY_ID, GRAVITY_CUT,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
            player.resetFallDistance();
            if (!player.getAbilities().mayfly) {
                player.getAbilities().mayfly = true;
                player.onUpdateAbilities();
                GRANTED.add(player.getUUID());
            }
        } else {
            if (gravity != null && gravity.hasModifier(GRAVITY_ID)) {
                gravity.removeModifier(GRAVITY_ID);
            }
            if (GRANTED.remove(player.getUUID()) && !player.isCreative() && !player.isSpectator()) {
                player.getAbilities().mayfly = false;
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        }
    }
}
