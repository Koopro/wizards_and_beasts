package at.koopro.wizardsandbeasts.heritage.obscurial;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.event.heritage.ObscurialHeritageHandler;
import at.koopro.wizardsandbeasts.form.control.FormSource;
import at.koopro.wizardsandbeasts.form.def.FormDefinition;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.heritage.TransformationState;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * The Obscurus, on {@code FormController}.
 *
 * <p>Canon (Fantastic Beasts, 2016): suppressed magic breaking loose under emotion. A host may let it out by will
 * once they have some control ({@code WILL}); grave hurt or volatile stress tears it out of them ({@code EMOTION});
 * its strength running out, a collapse, or the end of a forced break pulls it back in ({@code EMOTION}). The
 * resources, mastery and lockout stay in {@code ObscurialResourceManager}; this class only answers for the body.
 */
@NullMarked
public final class ObscurusFormSource implements FormSource {

    public static final Identifier FORM = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "obscurus");

    /** Control below this and the host cannot call the Obscurus out on purpose. */
    static final float MIN_CONTROL_FOR_WILL = 5.0f;

    public static final ObscurusFormSource INSTANCE = new ObscurusFormSource();

    private ObscurusFormSource() {}

    @Override
    public String id() {
        return "obscurus";
    }

    @Override
    public boolean owns(Identifier form, FormDefinition definition) {
        return FORM.equals(form);
    }

    @Override
    public Optional<Component> refuseEnter(ServerPlayer player, Identifier form, FormState.Cause cause) {
        if (!ObscurialRules.isObscurial(data(player))) {
            return Optional.of(Component.translatable("obscurial.wizards_and_beasts.not_obscurial"));
        }
        long now = player.level().getGameTime();
        if (ObscurialResourceManager.isTransformLockedOut(player, now)) {
            long remainSec = Math.max(1L, (ObscurialResourceManager.getLockoutUntilTick(player) - now) / 20L);
            return Optional.of(Component.translatable("obscurial.wizards_and_beasts.exhausted", remainSec));
        }
        if (cause == FormState.Cause.WILL && ObscurialResourceManager.getDrain(player) <= MIN_CONTROL_FOR_WILL) {
            return Optional.of(Component.translatable("obscurial.wizards_and_beasts.too_little_control"));
        }
        return Optional.empty();
    }

    /**
     * The coat follows the path: a suppressed host's Obscurus is the tight violet-black mass of Credence's first
     * breaks; an unleashed one burns red at the core (Fantastic Beasts 2016 / 2018).
     */
    @Override
    public String variantFor(ServerPlayer player, FormDefinition definition) {
        var origin = data(player).getCondition();
        String wanted = origin == at.koopro.wizardsandbeasts.heritage.ConditionOrigin.UNLEASHED
                ? "unleashed" : "suppressed";
        return definition.rig().variantOrDefault(wanted);
    }

    @Override
    public void onShiftIn(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
        markChanging(player);
    }

    @Override
    public void onShiftOut(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
        markChanging(player);
    }

    @Override
    public void onEntered(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
        ObscurialHeritageHandler.settleState(player);
    }

    @Override
    public void onLeft(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
        ObscurialHeritageHandler.settleState(player);
    }

    private static void markChanging(ServerPlayer player) {
        PlayerHeritageData data = data(player);
        data.setTransformationState(TransformationState.TRANSITIONING);
        HeritageAPI.syncTransformation(player);
    }

    private static PlayerHeritageData data(ServerPlayer player) {
        return player.getData(ModAttachments.HERITAGE_DATA.get());
    }
}
