package at.koopro.wizardsandbeasts.heritage.veela;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.form.control.FormSource;
import at.koopro.wizardsandbeasts.form.def.FormDefinition;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.heritage.HeritageTransformService;
import at.koopro.wizardsandbeasts.heritage.TransformationState;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * A full Veela's fury, on {@code FormController}.
 *
 * <p>Goblet of Fire ch. 8: angry Veela grow cruel beaked bird heads and long scaly wings and throw fire. Only full
 * Veela; no part-Veela in canon ever changes (Fleur never does), so Half- and Quarter-Veela lineages carry no
 * {@code transformation} tag and are refused here (owner ruling 2026-12-02). The shape comes by will
 * ({@code WILL}, the wheel) or takes them when gravely hurt ({@code RAGE}).
 */
@NullMarked
public final class VeelaFormSource implements FormSource {

    public static final Identifier FORM = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "veela_harpy");

    public static final VeelaFormSource INSTANCE = new VeelaFormSource();

    private VeelaFormSource() {}

    @Override
    public String id() {
        return "veela";
    }

    @Override
    public boolean owns(Identifier form, FormDefinition definition) {
        return FORM.equals(form);
    }

    @Override
    public Optional<Component> refuseEnter(ServerPlayer player, Identifier form, FormState.Cause cause) {
        PlayerHeritageData data = HeritageTransformService.data(player);
        if (!HeritageTransformService.canTransform(data)) {
            return Optional.of(Component.translatable("message.wizards_and_beasts.veela.not_full"));
        }
        if (!HeritageTransformService.entryAllowed(data)) {
            return Optional.of(Component.translatable("message.wizards_and_beasts.veela.rule_closed"));
        }
        return Optional.empty();
    }

    @Override
    public void onShiftIn(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
        mark(player, TransformationState.TRANSITIONING);
    }

    @Override
    public void onShiftOut(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
        mark(player, TransformationState.TRANSITIONING);
    }

    @Override
    public void onEntered(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
        mark(player, TransformationState.TRANSFORMED);
    }

    @Override
    public void onLeft(ServerPlayer player, FormDefinition definition, FormState.Cause cause) {
        mark(player, TransformationState.NORMAL);
    }

    private static void mark(ServerPlayer player, TransformationState state) {
        HeritageTransformService.data(player).setTransformationState(state);
        HeritageAPI.applyStats(player);
        HeritageAPI.syncTransformation(player);
    }
}
