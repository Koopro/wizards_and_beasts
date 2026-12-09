package at.koopro.wizardsandbeasts.ability.trigger.behavior;

import at.koopro.wizardsandbeasts.ability.def.AbilityDefinition;
import at.koopro.wizardsandbeasts.ability.trigger.AbilityBehavior;
import at.koopro.wizardsandbeasts.form.control.FormController;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.heritage.vampire.VampireBatSource;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;

/** The wheel's bat toggle for a vampire: into the bat by will, and back out (FormController owns the state). */
@NullMarked
public final class VampireBatAbilityBehavior implements AbilityBehavior {

    public static final VampireBatAbilityBehavior INSTANCE = new VampireBatAbilityBehavior();

    private VampireBatAbilityBehavior() {}

    @Override
    public boolean ownsToggleState() {
        return true;
    }

    @Override
    public boolean isToggledOn(ServerPlayer player, AbilityDefinition def) {
        return FormController.wears(player, VampireBatSource.FORM);
    }

    @Override
    public void onToggle(ServerPlayer player, AbilityDefinition def, boolean nowOn) {
        var outcome = FormController.wears(player, VampireBatSource.FORM)
                ? FormController.leave(player, FormState.Cause.WILL)
                : FormController.enter(player, VampireBatSource.FORM, FormState.Cause.WILL);
        outcome.refusal().ifPresent(why -> player.displayClientMessage(why.copy().withStyle(ChatFormatting.GRAY), true));
    }
}
