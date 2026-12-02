package at.koopro.wizardsandbeasts.form.control;

import at.koopro.wizardsandbeasts.form.constraint.FormConstraintSet;
import at.koopro.wizardsandbeasts.form.def.FormDefinition;
import at.koopro.wizardsandbeasts.form.state.FormState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * The owner of one or more forms: the condition, discipline or people a form belongs to.
 *
 * <p>{@link FormController} runs every change and keeps the one {@link FormState}; a source only answers what
 * the controller asks. It says whether a change may happen (refusals are translatable sentences shown to the
 * player), which skin the player wears, and what its condition does to the player around the change (equipment
 * shed, attributes, senses, loss of control, messages). Triggers (the moon, a low-health check, a wheel ability)
 * stay where the knowledge is and only ever call the controller.
 */
@NullMarked
public interface FormSource {

    /** A short id for logs and admin views ({@code "werewolf"}). */
    String id();

    /** Whether this source owns {@code form}. Exactly one source owns each form that can be entered. */
    boolean owns(Identifier form, FormDefinition definition);

    /** Why {@code player} may not enter the form for {@code cause}, or empty when they may. */
    default Optional<Component> refuseEnter(ServerPlayer player, Identifier form, FormState.Cause cause) {
        return Optional.empty();
    }

    /** Why {@code player} may not leave their form for {@code cause}, or empty when they may. */
    default Optional<Component> refuseLeave(ServerPlayer player, Identifier form, FormState.Cause cause) {
        return Optional.empty();
    }

    /**
     * The skin {@code player} wears in the form. Default: a stable pick from the player's UUID, so a player is the
     * same grey wolf every full moon and never a different one per login.
     */
    default String variantFor(ServerPlayer player, FormDefinition definition) {
        var variants = definition.rig().variants();
        return variants.get(Math.floorMod(player.getUUID().hashCode(), variants.size()));
    }

    /** Constraints the source adds on top of the form's own (a feral werewolf cannot choose to leave). */
    default FormConstraintSet extraConstraints(ServerPlayer player) {
        return FormConstraintSet.NONE;
    }

    /** A shift into the form has begun. Not called for an instant change. */
    default void onShiftIn(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {}

    /** A shift out of the form has begun. Not called for an instant change. */
    default void onShiftOut(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {}

    /** Every tick of a shift in either direction, for throes and particles. */
    default void whileShifting(ServerPlayer player, FormDefinition definition, FormState state) {}

    /** The player now wears the form. */
    default void onEntered(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {}

    /** The player is back in the human body; {@code cause} says why (death and admin included). */
    default void onLeft(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {}
}
