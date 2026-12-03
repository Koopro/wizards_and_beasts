package at.koopro.wizardsandbeasts.form;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import net.minecraft.resources.Identifier;

import org.jspecify.annotations.Nullable;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Static registry of all {@link PlayerForm} definitions.
 * <p>
 * Default forms are registered in the static initializer. Additional forms
 * can be registered via {@link #register(PlayerForm)} during mod init.
 */
public final class FormRegistry {

    private static final Map<String, PlayerForm> FORMS = new LinkedHashMap<>();

    static {
        // ── Wizardkind ──
        register(form("human_default", "Human", ModelType.HUMANOID,
                "entity/form/human_default", "wizardkind_default", EnumSet.noneOf(RenderFlag.class)));

        // ── Werewolf ──
        register(form("werewolf_human", "Werewolf (Human)", ModelType.HUMANOID,
                "entity/form/human_default", "werewolf_human", EnumSet.noneOf(RenderFlag.class)));
        register(form("werewolf_wolf", "Werewolf (Wolf)", ModelType.CUSTOM_BIPED,
                "entity/form/werewolf", "werewolf_wolf",
                EnumSet.of(RenderFlag.GLOWING_EYES, RenderFlag.TAIL_LAYER)));

        // ── Obscurial ──
        register(form("obscurial_human", "Obscurial (Human)", ModelType.HUMANOID,
                "entity/form/human_default", "obscurial_human", EnumSet.noneOf(RenderFlag.class)));
        register(form("obscurial_dark", "Obscurial (Dark)", ModelType.SHADOW,
                "entity/form/obscurial_dark", "obscurial_dark",
                EnumSet.of(RenderFlag.TRANSLUCENT, RenderFlag.SHADOW_OVERLAY, RenderFlag.PARTICLE_AURA)));

        // ── Goblin ──
        register(form("goblin_default", "Goblin", ModelType.SMALL_HUMANOID,
                "entity/form/goblin", "goblin_default", EnumSet.noneOf(RenderFlag.class)));

        // ── House-Elf ──
        register(form("house_elf_default", "House-Elf", ModelType.SMALL_HUMANOID,
                "entity/form/house_elf", "house_elf_default", EnumSet.noneOf(RenderFlag.class)));

        // ── Veela ──
        register(form("veela_human", "Veela (Human)", ModelType.HUMANOID,
                "entity/form/human_default", "veela_human", EnumSet.noneOf(RenderFlag.class)));
        register(form("veela_harpy", "Veela (Harpy)", ModelType.CUSTOM_BIPED,
                "entity/form/veela_harpy", "veela_harpy",
                EnumSet.of(RenderFlag.WING_LAYER)));

        // ── Giant ──
        register(form("giant_default", "Giant", ModelType.HUMANOID,
                "entity/form/human_default", "giant_full", EnumSet.noneOf(RenderFlag.class)));
        register(form("half_giant_default", "Half-Giant", ModelType.HUMANOID,
                "entity/form/human_default", "giant_half", EnumSet.noneOf(RenderFlag.class)));

        // ── Centaur ──
        register(form("centaur_default", "Centaur", ModelType.QUADRUPED,
                "entity/form/centaur", "centaur_default", EnumSet.of(RenderFlag.TAIL_LAYER)));

        // ── Vampire ──
        register(form("vampire_human", "Vampire (Human)", ModelType.HUMANOID,
                "entity/form/human_default", "vampire_default",
                EnumSet.of(RenderFlag.GLOWING_EYES)));
        register(form("vampire_bat", "Vampire (Bat)", ModelType.FLYING,
                "entity/form/bat_form", "vampire_bat", EnumSet.of(RenderFlag.WING_LAYER)));

        // ── Merpeople ──
        register(form("merfolk_land", "Merfolk (Land)", ModelType.HUMANOID,
                "entity/form/human_default", "merpeople_land", EnumSet.noneOf(RenderFlag.class)));
        register(form("merfolk_water", "Merfolk (Water)", ModelType.SWIMMING,
                "entity/form/merfolk", "merpeople_water",
                EnumSet.of(RenderFlag.TAIL_LAYER, RenderFlag.PARTICLE_AURA)));

        // ── Animagus beast forms ──
        // These are not tied to any heritage; they are assumed via the Animagus ability.
        // Textures fall back to the form placeholder until dedicated art is produced.
        register(form("animagus_cat", "Animagus (Cat)", ModelType.QUADRUPED,
                "entity/form/animagus_cat", "animagus_cat", EnumSet.of(RenderFlag.TAIL_LAYER)));
        register(form("animagus_dog", "Animagus (Dog)", ModelType.QUADRUPED,
                "entity/form/animagus_dog", "animagus_dog", EnumSet.of(RenderFlag.TAIL_LAYER)));
        // STAG, not QUADRUPED: QUADRUPED renders the centaur body, so a stag Animagus came out
        // horse-bodied. This is also the one Animagus form with no vanilla analogue, so it draws
        // its own GeckoLib rig (`PlayerFormRig`, asset `animagus_stag`) and, like the other rigged
        // forms, takes its skin from the rig rather than from the path declared here.
        register(form("animagus_stag", "Animagus (Stag)", ModelType.STAG,
                "entity/form/animagus_stag", "animagus_stag", EnumSet.of(RenderFlag.TAIL_LAYER)));
        register(form("animagus_hawk", "Animagus (Hawk)", ModelType.FLYING,
                "entity/form/animagus_hawk", "animagus_hawk", EnumSet.of(RenderFlag.WING_LAYER)));
        register(form("animagus_hare", "Animagus (Hare)", ModelType.QUADRUPED,
                "entity/form/animagus_hare", "animagus_hare", EnumSet.of(RenderFlag.TAIL_LAYER)));
        register(form("animagus_beetle", "Animagus (Beetle)", ModelType.SMALL_HUMANOID,
                "entity/form/animagus_beetle", "animagus_beetle", EnumSet.noneOf(RenderFlag.class)));
        // Legacy bridge only (heritage remake P3b): the rat draws from heritage_form/animagus_rat.json; this entry
        // keeps the mirrored ActiveForm resolvable until the old registries go (P7).
        register(form("animagus_rat", "Animagus (Rat)", ModelType.SMALL_HUMANOID,
                "entity/form/animagus_rat/grey", "animagus_rat", EnumSet.noneOf(RenderFlag.class)));
        // Legacy bridge only (P3c): these draw Mojang's own models through heritage_form definitions.
        register(form("animagus_horse", "Animagus (Horse)", ModelType.SMALL_HUMANOID,
                "entity/form/placeholder", "animagus_horse", EnumSet.noneOf(RenderFlag.class)));
        register(form("animagus_wolf", "Animagus (Wolf)", ModelType.SMALL_HUMANOID,
                "entity/form/placeholder", "animagus_wolf", EnumSet.noneOf(RenderFlag.class)));
        register(form("animagus_fox", "Animagus (Fox)", ModelType.SMALL_HUMANOID,
                "entity/form/placeholder", "animagus_fox", EnumSet.noneOf(RenderFlag.class)));
        register(form("animagus_goat", "Animagus (Goat)", ModelType.SMALL_HUMANOID,
                "entity/form/placeholder", "animagus_goat", EnumSet.noneOf(RenderFlag.class)));
        register(form("animagus_bat", "Animagus (Bat)", ModelType.SMALL_HUMANOID,
                "entity/form/placeholder", "animagus_bat", EnumSet.noneOf(RenderFlag.class)));
    }

    /**
     * @param texturePath asset path under {@code textures/}, without the extension —
     *                    e.g. {@code "entity/form/werewolf"}
     */
    private static PlayerForm form(String id, String displayName, ModelType modelType,
                                    String texturePath, String sizeProfileId,
                                    EnumSet<RenderFlag> flags) {
        return new PlayerForm(id, displayName, modelType,
                // The short path has to be expanded to a real texture location here. A render
                // type resolves the identifier verbatim — `FormModelRenderer`'s own
                // PLACEHOLDER_TEXTURE and CAT_TEXTURE constants are both written out in full —
                // so registering `wizards_and_beasts:entity/form/werewolf` handed every custom
                // form an id that resolves to nothing, and they all drew missing-texture magenta.
                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
                        "textures/" + texturePath + ".png"),
                sizeProfileId, flags, 1.0f);
    }

    public static void register(PlayerForm form) {
        FORMS.put(form.formId(), form);
    }

    @Nullable
    public static PlayerForm get(String formId) {
        return FORMS.get(formId);
    }

    public static PlayerForm getOrDefault(String formId) {
        PlayerForm form = FORMS.get(formId);
        return form != null ? form : FORMS.get("human_default");
    }

    public static Map<String, PlayerForm> getAll() {
        return Collections.unmodifiableMap(FORMS);
    }

    public static List<String> getAllFormIds() {
        return List.copyOf(FORMS.keySet());
    }

    private FormRegistry() {}
}
