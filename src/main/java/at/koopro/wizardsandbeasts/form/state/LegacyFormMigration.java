package at.koopro.wizardsandbeasts.form.state;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Optional;

/**
 * Save v2 → v3: the form id a pre-remake save stored in {@code PlayerHeritageData.ActiveForm} → the new form
 * definition id.
 *
 * <p>Only forms that survive the remake map. Every other stored id (the Animagus beasts that drew on vanilla
 * models, the merfolk toggle, the vampire bat, the people "forms" that become bodies) maps to nothing, and the
 * player wakes up human: their source puts them back into the new form at its next trigger (the moon is still up,
 * the Animagus changes again by will). Never a crash, never a form with no definition.
 */
@NullMarked
public final class LegacyFormMigration {

    private static final Map<String, String> RENAMED = Map.of(
            "werewolf_wolf", "werewolf",
            "obscurial_dark", "obscurus",
            "veela_harpy", "veela_harpy",
            "animagus_stag", "animagus_stag",
            "animagus_cat", "animagus_cat",
            "animagus_dog", "animagus_dog",
            "animagus_beetle", "animagus_beetle",
            "animagus_rat", "animagus_rat",
            "animagus_hare", "animagus_hare");

    private LegacyFormMigration() {}

    /** The new definition id for a legacy stored form id, or empty when the player should wake up human. */
    public static Optional<Identifier> map(@Nullable String legacyFormId) {
        if (legacyFormId == null || legacyFormId.isBlank()) {
            return Optional.empty();
        }
        String renamed = RENAMED.get(legacyFormId);
        return renamed == null
                ? Optional.empty()
                : Optional.of(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, renamed));
    }

    /**
     * The legacy form id the old render, size and hitbox code still reads while it is being switched over
     * (P1.3-P1.5): the controller mirrors every change into {@code PlayerHeritageData.ActiveForm} through it.
     */
    public static Optional<String> legacyIdFor(Identifier form) {
        if (!WizardsAndBeastsMod.MODID.equals(form.getNamespace())) {
            return Optional.empty();
        }
        for (Map.Entry<String, String> entry : RENAMED.entrySet()) {
            if (entry.getValue().equals(form.getPath())) {
                return Optional.of(entry.getKey());
            }
        }
        return Optional.empty();
    }

    /** The v3 state for a legacy save: in the mapped form at {@code now}, or human. */
    public static FormState migrate(@Nullable String legacyFormId, long now) {
        return map(legacyFormId)
                .map(id -> FormState.inForm(id, "", now, FormState.Cause.ADMIN))
                .orElse(FormState.HUMAN);
    }
}
