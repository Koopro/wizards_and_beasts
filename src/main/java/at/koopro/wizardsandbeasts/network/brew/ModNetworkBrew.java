package at.koopro.wizardsandbeasts.network.brew;

import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jspecify.annotations.NullMarked;

/**
 * Payload registration for brewing content: the S2C snapshot of brews and brewing recipes. Registered
 * from {@code ModNetwork#register}, matching every other domain registrar.
 */
@NullMarked
public final class ModNetworkBrew {

    private ModNetworkBrew() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(
                BrewDataSyncPayload.TYPE,
                BrewDataSyncPayload.STREAM_CODEC,
                BrewDataSyncPayload::handle);
        registrar.playToClient(
                at.koopro.wizardsandbeasts.brew.knowledge.BrewKnowledgeS2CPayload.TYPE,
                at.koopro.wizardsandbeasts.brew.knowledge.BrewKnowledgeS2CPayload.STREAM_CODEC,
                at.koopro.wizardsandbeasts.brew.knowledge.BrewKnowledgeS2CPayload::handle);
        // The brewing page (remake P5): opened from a pot with a textbook, and the recipe picked on it.
        registrar.playToClient(BrewPageOpenS2CPayload.TYPE, BrewPageOpenS2CPayload.STREAM_CODEC,
                BrewPageOpenS2CPayload::handle);
        registrar.playToServer(BrewPageChooseC2SPayload.TYPE, BrewPageChooseC2SPayload.STREAM_CODEC,
                BrewPageChooseC2SPayload::handle);
    }
}
