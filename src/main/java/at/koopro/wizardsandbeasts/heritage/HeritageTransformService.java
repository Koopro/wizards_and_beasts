package at.koopro.wizardsandbeasts.heritage;

import at.koopro.wizardsandbeasts.form.control.FormController;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import at.koopro.wizardsandbeasts.heritage.rules.HeritageRules;
import at.koopro.wizardsandbeasts.heritage.veela.VeelaFormSource;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.Set;

/**
 * A people's own change of shape: since the heritage remake, only a full Veela's fury.
 *
 * <p>The Selkie's land/water toggle is gone (no canon source; owner ruling 2026-12-02). The vampire's bat came
 * back as game tier (owner 2026-12-04) on its own source, {@code VampireBatSource}. The
 * change itself runs on {@code FormController} through {@link VeelaFormSource}; this class keeps the questions
 * the wheel, the admin rules and the identity pages ask.
 */
@NullMarked
public final class HeritageTransformService {

    /** Peoples with a shape of their own. */
    public static final Set<Heritage> SERVED = EnumSet.of(Heritage.VEELA);

    /** Lineage tag that marks a lineage able to change: only {@code VEELA_FULL} carries it. */
    public static final String TAG_TRANSFORMATION = "transformation";

    private HeritageTransformService() {}

    public static PlayerHeritageData data(ServerPlayer player) {
        return player.getData(ModAttachments.HERITAGE_DATA.get());
    }

    /** The people whose shape the player would take: their own. A condition no longer lends one. */
    public static @Nullable Heritage formHeritage(PlayerHeritageData data) {
        return data.getSelectedHeritage();
    }

    public static boolean canTransform(@Nullable PlayerHeritageData data) {
        if (data == null) {
            return false;
        }
        Heritage heritage = data.getSelectedHeritage();
        HeritageVariant variant = data.getSelectedHeritageVariant();
        return heritage != null && variant != null && SERVED.contains(heritage) && variant.hasTag(TAG_TRANSFORMATION);
    }

    public static boolean entryAllowed(PlayerHeritageData data) {
        Heritage heritage = formHeritage(data);
        return heritage != null && HeritageRules.transformationAllowed(heritage);
    }

    public static boolean isTransformed(PlayerHeritageData data) {
        return data.getTransformationState() == TransformationState.TRANSFORMED;
    }

    /** By will (the wheel). */
    public static boolean enter(ServerPlayer player, PlayerHeritageData data) {
        return FormController.enter(player, VeelaFormSource.FORM, FormState.Cause.WILL).done();
    }

    /** Fury: gravely hurt. */
    public static boolean enterInFury(ServerPlayer player) {
        return FormController.enter(player, VeelaFormSource.FORM, FormState.Cause.RAGE).done();
    }

    public static boolean exit(ServerPlayer player, PlayerHeritageData data) {
        return FormController.wears(player, VeelaFormSource.FORM)
                && FormController.leave(player, FormState.Cause.WILL).done();
    }

    /** An operator closed the rule: out at once, no shift. */
    public static void forceExit(ServerPlayer player) {
        if (FormController.wears(player, VeelaFormSource.FORM)) {
            FormController.force(player, null, FormState.Cause.ADMIN);
        }
    }

    public static boolean toggle(ServerPlayer player) {
        PlayerHeritageData data = data(player);
        return FormController.wears(player, VeelaFormSource.FORM) ? exit(player, data) : enter(player, data);
    }

    public static void grantsFor(ServerPlayer player, java.util.List<String> out) {
        PlayerHeritageData data = data(player);
        if (at.koopro.wizardsandbeasts.heritage.vampire.VampireBatSource.mayTakeBat(data)) {
            out.add(at.koopro.wizardsandbeasts.ability.AbilityIds.VAMPIRE_FORM.toString());
        }
        if (!canTransform(data) || (!entryAllowed(data) && !isTransformed(data))) {
            return;
        }
        if (formHeritage(data) == Heritage.VEELA) {
            out.add(at.koopro.wizardsandbeasts.ability.AbilityIds.VEELA_FORM.toString());
        }
    }

    /** Senses a people lends without a change of shape: Merpeople breathe water. */
    public static Set<at.koopro.wizardsandbeasts.form.sense.FormSense> sensesFor(ServerPlayer player) {
        return data(player).hasTrait("water_dwelling")
                ? EnumSet.of(at.koopro.wizardsandbeasts.form.sense.FormSense.WATER_BREATHING)
                : Set.of();
    }
}
