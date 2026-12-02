package at.koopro.wizardsandbeasts.client.form.state;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.form.def.FormDefinition;
import at.koopro.wizardsandbeasts.form.def.FormDefinitions;
import at.koopro.wizardsandbeasts.form.def.FormShift;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.form.state.KnownFormStates;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;
import java.util.UUID;

/**
 * Client view of every known player's form: the synced {@link FormState} joined to its synced definition.
 *
 * <p>Per UUID on purpose. The old self-only heritage state made remote players' forms invisible; render code must
 * read this and never the local player's heritage data. The map itself lives in common {@link KnownFormStates}.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class ClientFormStates {

    private ClientFormStates() {}

    public static FormState get(UUID player) {
        return KnownFormStates.clientGet(player);
    }

    public static void put(UUID player, FormState state) {
        KnownFormStates.clientPut(player, state);
    }

    /**
     * What to draw for {@code player}: their form, if they are in one or far enough through a shift that the form
     * body shows. Empty means draw the human (including the first part of a shift in, while the human model plays
     * its gesture, and the last part of a shift out).
     */
    public static Optional<View> drawn(UUID player) {
        FormState state = get(player);
        if (state.form().isEmpty()) {
            return Optional.empty();
        }
        Identifier form = state.form().get();
        FormDefinition def = FormDefinitions.clientGet(form);
        if (def == null) {
            return Optional.empty();
        }
        var level = Minecraft.getInstance().level;
        long now = level == null ? state.phaseStart() : level.getGameTime();
        float progress = state.progress(now);
        boolean showForm = switch (state.phase()) {
            case HUMAN -> false;
            case IN_FORM -> true;
            case SHIFTING_IN -> progress >= FormShift.CROSSFADE;
            case SHIFTING_OUT -> progress < 1.0f - FormShift.CROSSFADE;
        };
        return showForm ? Optional.of(new View(form, def, state)) : Optional.empty();
    }

    /** A player's form as the client draws it. */
    public record View(Identifier form, FormDefinition definition, FormState state) {}

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        KnownFormStates.clientClear();
    }
}
