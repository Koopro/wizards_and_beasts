package at.koopro.wizardsandbeasts.heritage.werewolf;

import at.koopro.wizardsandbeasts.form.control.FormController;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.NullMarked;

/**
 * The werewolf's verbs. The change itself runs on {@code FormController}; what the condition does around it lives
 * in {@link WerewolfFormSource}. This class keeps the entry points the moon handler, the control handler and the
 * admin commands call.
 *
 * <p>Since the heritage remake (2026-12-02) there is no voluntary change in either direction and Wolfsbane never
 * stops one: canon, strict, by owner ruling.
 */
@NullMarked
public final class WerewolfTransformService {

    private WerewolfTransformService() {}

    /** Sets or clears loss of control; true when it changed. Releasing it stops the feral driver. */
    public static boolean setLossOfControl(ServerPlayer player, PlayerHeritageData data, boolean feral) {
        if (WerewolfState.isLossOfControl(data) == feral) {
            return false;
        }
        WerewolfState.setLossOfControl(data, feral);
        if (!feral) {
            FeralController.release(player);
        }
        return true;
    }

    /** The full moon takes hold: begin the change. False when refused (not a werewolf, already changing, off). */
    public static boolean beginForcedTransform(ServerPlayer player, ServerLevel level, PlayerHeritageData data) {
        return FormController.enter(player, WerewolfFormSource.FORM, FormState.Cause.MOON).done();
    }

    /** The moon has set: give the shape back. */
    public static void revert(ServerPlayer player, ServerLevel level, PlayerHeritageData data) {
        FormController.leave(player, FormState.Cause.MOON);
    }

    /** Wipe every trace of the night at once, no shift (admin, cure). */
    public static void forceReset(ServerPlayer player, PlayerHeritageData data) {
        if (FormController.wears(player, WerewolfFormSource.FORM)) {
            FormController.force(player, null, FormState.Cause.ADMIN);
        }
        WerewolfState.clearAll(data);
        setLossOfControl(player, data, false);
    }

    /** Whether the player is in the wolf's body or changing into or out of it. */
    public static boolean inWolfBody(ServerPlayer player) {
        return FormController.wears(player, WerewolfFormSource.FORM);
    }

    /** Whether the moon has started a change that has not landed yet. */
    public static boolean changing(ServerPlayer player) {
        FormState state = FormController.state(player);
        return state.phase().shifting() && inWolfBody(player);
    }
}
