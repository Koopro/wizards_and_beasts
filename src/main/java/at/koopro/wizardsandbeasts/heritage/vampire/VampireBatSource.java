package at.koopro.wizardsandbeasts.heritage.vampire;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.form.control.FormSource;
import at.koopro.wizardsandbeasts.form.def.FormDefinition;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.heritage.MagicalCondition;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * The vampire's bat (owner 2026-12-04, game tier: no canon vampire is shown taking a bat's shape; the folklore and
 * the wider genre do). By will, from the wheel, for a vampire born or turned and for a wizard with vampirism; a
 * dhampir has the blood but not the bat. It flies (the form's {@code flight} block). Daylight burns the bat as it
 * burns the person.
 */
@NullMarked
public final class VampireBatSource implements FormSource {

    public static final Identifier FORM = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "vampire_bat");
    public static final VampireBatSource INSTANCE = new VampireBatSource();

    private VampireBatSource() {}

    @Override
    public String id() {
        return "vampire";
    }

    @Override
    public boolean owns(Identifier form, FormDefinition definition) {
        return FORM.equals(form);
    }

    public static boolean mayTakeBat(PlayerHeritageData data) {
        return data.hasCondition(MagicalCondition.VAMPIRISM)
                || (data.getSelectedHeritage() == Heritage.VAMPIRE
                && data.getSelectedHeritageVariant() != HeritageVariant.VAMPIRE_DHAMPIR);
    }

    public static boolean mayTakeBat(ServerPlayer player) {
        return mayTakeBat(player.getData(ModAttachments.HERITAGE_DATA.get()));
    }

    @Override
    public Optional<Component> refuseEnter(ServerPlayer player, Identifier form, FormState.Cause cause) {
        return mayTakeBat(player) ? Optional.empty()
                : Optional.of(Component.translatable("message.wizards_and_beasts.vampire.no_bat"));
    }
}
