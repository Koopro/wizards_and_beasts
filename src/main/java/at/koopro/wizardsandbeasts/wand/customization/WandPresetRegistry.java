package at.koopro.wizardsandbeasts.wand.customization;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Named whole-wand presets, shaped after the wands as they appear on screen.
 *
 * <p>Each entry is only a combination of modules that already exist — a preset adds no geometry and
 * no new slot behaviour, it just spares the player from assembling a recognisable wand three slots
 * at a time.
 *
 * <p>Registration is validated at bootstrap rather than trusted. A preset naming a module that is
 * not registered would otherwise fail silently at render time, leaving a wand with an empty slot and
 * no clue why; here it is logged loudly and dropped, so a typo shows up on the server console the
 * first time the mod loads rather than in a bug report.
 */
public final class WandPresetRegistry {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<Identifier, WandPreset> PRESETS = new LinkedHashMap<>();

    private WandPresetRegistry() {}

    /** Called from mod init, after {@link WandModuleRegistry#bootstrap()} — presets reference modules. */
    public static void bootstrap() {
        PRESETS.clear();

        // Shapes after the film props (2026-12-11 remake); woods and cores stay the books'.
        // Harry, films 3-8: a "tree-trunk" grip, darker than the shaft.
        register("harry", "Harry's Wand", "gnarled", "straight", null);
        // Hermione, films 3-8: a carved vine climbing the whole wand, no real handle.
        register("hermione", "Hermione's Wand", "vine", "twining", null);
        // Ron's second wand: a run of turned rings up the grip.
        register("ron", "Ron's Wand", "ribbed", "straight", null);
        // The Elder Wand prop: a knobbed grip, a bone inlay of runes, nodules down the length.
        register("elder", "The Elder Wand", "bulbous", "nodular", "runes");
        // Voldemort's: a bone grip with the hooked butt, a curved shaft.
        register("voldemort", "Yew Wand", "bone", "bowed", null);
        // One dark talon: sculpted clawed grip, bowed tapering shaft.
        register("bellatrix", "Talon Wand", "bellatrix_handle", "bellatrix_shaft", null);
        // Lucius's cane: a flared grip and the silver serpent whose head is the pommel.
        register("lucius", "Serpent Cane", "flared", "straight", "serpent_coil");
        // Slim and severe: a fluted column, a quick taper.
        register("snape", "Ebony Wand", "fluted", "tapered", null);
        // Sirius's: a squarish grip etched with symbols, a twist down the length.
        register("sirius", "Ornate Wand", "carved", "spiral", null);
        // Chunky and hand-carved, with a crescent inlay (the mod's own idea, not a film detail).
        register("luna", "Carved Wand", "bulbous", "barked", "moon_inlay");
        // Neat, dark and unadorned.
        register("draco", "Hawthorn Wand", "carved", "straight", null);
        // McGonagall's: the glass piece in an elaborate handle, a banded shaft.
        register("mcgonagall", "Fir Wand", "crystal", "segmented", null);
    }

    private static void register(String presetId, String displayName,
                                 String handle, String shaft, String ornament) {
        Map<WandSlot, Identifier> modules = new LinkedHashMap<>();
        if (!put(modules, presetId, WandSlot.HANDLE, handle)
                || !put(modules, presetId, WandSlot.SHAFT, shaft)) {
            return;
        }
        if (ornament != null && !put(modules, presetId, WandSlot.ORNAMENT, ornament)) {
            return;
        }
        Identifier id = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, presetId);
        PRESETS.put(id, new WandPreset(id, displayName, new WandConfiguration(modules)));
    }

    /** Resolves a module id and checks it is registered for the slot it is being assigned to. */
    private static boolean put(Map<WandSlot, Identifier> modules, String presetId,
                               WandSlot slot, String variant) {
        Identifier moduleId = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, variant);
        WandModule module = WandModuleRegistry.get(moduleId).orElse(null);
        if (module == null) {
            LOGGER.error("[W&B] Wand preset '{}' references unknown module '{}' — preset dropped.",
                    presetId, moduleId);
            return false;
        }
        if (module.slot() != slot) {
            LOGGER.error("[W&B] Wand preset '{}' puts module '{}' in slot '{}', but it belongs to "
                            + "'{}' — preset dropped.",
                    presetId, moduleId, slot.slotId(), module.slot().slotId());
            return false;
        }
        modules.put(slot, moduleId);
        return true;
    }

    public static Optional<WandPreset> get(@NonNull Identifier id) {
        return Optional.ofNullable(PRESETS.get(id));
    }

    /** All presets, in registration order. */
    public static List<WandPreset> all() {
        return List.copyOf(new ArrayList<>(PRESETS.values()));
    }
}
