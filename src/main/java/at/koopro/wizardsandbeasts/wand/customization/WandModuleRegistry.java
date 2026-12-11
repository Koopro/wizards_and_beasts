package at.koopro.wizardsandbeasts.wand.customization;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.*;

/**
 * Hybrid two-tier registry for WandModules.
 *
 * Tier 1 — Code-defined built-ins: registered via bootstrap(), called at mod init.
 * Tier 2 — Datapack additions: populated by WandModuleLoader on each resource reload.
 *          Datapack modules with matching ids override built-ins (with a warning).
 *
 * At lookup time both tiers are indistinguishable. Datapack entries take precedence.
 */
public final class WandModuleRegistry {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final Map<Identifier, WandModule> BUILT_INS = new LinkedHashMap<>();
    private static final Map<Identifier, WandModule> DATAPACK = new LinkedHashMap<>();

    /** Per-slot view cache for {@link #getAllForSlot}, invalidated on any registry write. */
    private static volatile @Nullable Map<WandSlot, List<WandModule>> slotViewCache;

    private WandModuleRegistry() {}

    // ── Tier 1: built-in registration ────────────────────────────────────────

    /**
     * Called from WizardsAndBeastsMod constructor (FMLCommonSetupEvent) to seed built-ins.
     *
     * <p>Clears first, so calling it twice re-seeds rather than colliding with itself. The
     * duplicate-id guard in {@link #register} exists to catch two <em>different</em> modules
     * claiming one id, and it cannot tell that apart from a second bootstrap unless the table
     * starts empty.
     */
    public static void bootstrap() {
        BUILT_INS.clear();
        slotViewCache = null;

        // HANDLE variants
        register(WandSlot.HANDLE, "classic");
        register(WandSlot.HANDLE, "gnarled");
        register(WandSlot.HANDLE, "carved");
        register(WandSlot.HANDLE, "twisted");
        register(WandSlot.HANDLE, "braided");
        register(WandSlot.HANDLE, "smooth");
        register(WandSlot.HANDLE, "ribbed");
        register(WandSlot.HANDLE, "bulbous");
        register(WandSlot.HANDLE, "fluted");
        register(WandSlot.HANDLE, "wrapped");
        // Shaped after the wands as they appear on screen.
        register(WandSlot.HANDLE, "vine");
        register(WandSlot.HANDLE, "bone");
        register(WandSlot.HANDLE, "talon");
        register(WandSlot.HANDLE, "flared");
        register(WandSlot.HANDLE, "briar");
        // Module ids are global, so the three Bellatrix parts carry their slot in the id; the bone
        // is still handle_bellatrix / shaft_bellatrix / tip_bellatrix.
        register(WandSlot.HANDLE, "bellatrix_handle", "bellatrix");
        // Added 2026-12-11. After film wands (Grindelwald, Newt, Lupin, Krum, Queenie, McGonagall's glass),
        // then two of the mod's own.
        register(WandSlot.HANDLE, "antler");
        register(WandSlot.HANDLE, "horn");
        register(WandSlot.HANDLE, "root");
        register(WandSlot.HANDLE, "spiked");
        register(WandSlot.HANDLE, "pearl");
        register(WandSlot.HANDLE, "crystal");
        register(WandSlot.HANDLE, "crowned");
        register(WandSlot.HANDLE, "faceted");

        // SHAFT variants
        register(WandSlot.SHAFT, "straight");
        register(WandSlot.SHAFT, "spiral");
        register(WandSlot.SHAFT, "knotted");
        register(WandSlot.SHAFT, "tapered");
        register(WandSlot.SHAFT, "segmented");
        register(WandSlot.SHAFT, "twining");
        register(WandSlot.SHAFT, "bowed");
        register(WandSlot.SHAFT, "reeded");
        register(WandSlot.SHAFT, "nodular");
        register(WandSlot.SHAFT, "barked");
        register(WandSlot.SHAFT, "sinuous");
        register(WandSlot.SHAFT, "bellatrix_shaft", "bellatrix");
        // Added 2026-12-11.
        register(WandSlot.SHAFT, "corkscrew");
        register(WandSlot.SHAFT, "ringed");
        register(WandSlot.SHAFT, "thorned");
        register(WandSlot.SHAFT, "runic");
        register(WandSlot.SHAFT, "branch");

        // No TIP or CORE variants (dropped 2026-11-04): the redone rig (fcfea8bd) ends at the shaft and has no core
        // bones. A wand's core shows as the light at its point, from the core component (WandLookResolver), not here.

        // ORNAMENT variants
        register(WandSlot.ORNAMENT, "runes");
        register(WandSlot.ORNAMENT, "gem_inlay");
        register(WandSlot.ORNAMENT, "metal_band");
        register(WandSlot.ORNAMENT, "engraving");
        register(WandSlot.ORNAMENT, "wire_wrap");
        register(WandSlot.ORNAMENT, "initial_plate");
        register(WandSlot.ORNAMENT, "spiral_inlay");
        register(WandSlot.ORNAMENT, "vine_wrap");
        register(WandSlot.ORNAMENT, "serpent_coil");
        // Added 2026-12-11, the four house bands in the houses' own colours.
        register(WandSlot.ORNAMENT, "crystal_pommel");
        register(WandSlot.ORNAMENT, "filigree");
        register(WandSlot.ORNAMENT, "cord_wrap");
        register(WandSlot.ORNAMENT, "moon_inlay");
        register(WandSlot.ORNAMENT, "gryffindor_band");
        register(WandSlot.ORNAMENT, "slytherin_band");
        register(WandSlot.ORNAMENT, "ravenclaw_band");
        register(WandSlot.ORNAMENT, "hufflepuff_band");
    }

    private static void register(WandSlot slot, String variant) {
        register(slot, variant, variant);
    }

    /** A module whose id differs from its bone variant: {@code <slot prefix><boneVariant>} in the geo. */
    private static void register(WandSlot slot, String idPath, String boneVariant) {
        Identifier id = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, idPath);
        // A module id carries no slot, so two slots using the same variant name collide on one
        // Identifier and the second silently replaces the first — the module simply stops
        // existing, with nothing in the log and an empty slot at render time. Caught once
        // already, by a "vine" handle and a "vine" shaft.
        WandModule clash = BUILT_INS.get(id);
        if (clash != null) {
            throw new IllegalStateException("Duplicate wand module id '" + id + "': slot '"
                    + clash.slot().slotId() + "' already registered it, slot '" + slot.slotId()
                    + "' is trying to reuse it. Module ids must be unique across all slots.");
        }
        BUILT_INS.put(id, WandModule.builtin(id, slot, boneVariant));
        slotViewCache = null;
    }

    // ── Tier 2: datapack operations ──────────────────────────────────────────

    /** Called by WandModuleLoader at the start of each reload cycle. */
    static void clearDatapack() {
        DATAPACK.clear();
        slotViewCache = null;
    }

    /** Called by WandModuleLoader for each successfully parsed datapack module. */
    static void addDatapackModule(@NonNull Identifier id, @NonNull WandModule module) {
        if (BUILT_INS.containsKey(id)) {
            LOGGER.warn("[W&B] Datapack wand module '{}' overrides a built-in module.", id);
        }
        DATAPACK.put(id, module);
        slotViewCache = null;
    }

    // ── Lookup API ────────────────────────────────────────────────────────────

    /** Returns the WandModule for the given id, preferring datapack over built-in. */
    public static Optional<WandModule> get(@NonNull Identifier id) {
        WandModule dp = DATAPACK.get(id);
        if (dp != null) return Optional.of(dp);
        return Optional.ofNullable(BUILT_INS.get(id));
    }

    /**
     * Returns all modules registered for the given slot.
     * Includes built-ins, with any datapack overrides applied.
     * Datapack-only modules for this slot are appended at the end.
     *
     * <p>Result is cached per slot and rebuilt only when the registry changes (bootstrap/reload),
     * since this is called from the per-frame wand render path — never rebuild on every call.
     */
    public static List<WandModule> getAllForSlot(@NonNull WandSlot slot) {
        Map<WandSlot, List<WandModule>> cache = slotViewCache;
        if (cache == null) {
            cache = buildSlotViewCache();
            slotViewCache = cache;
        }
        return cache.getOrDefault(slot, List.of());
    }

    private static Map<WandSlot, List<WandModule>> buildSlotViewCache() {
        Map<WandSlot, Map<Identifier, WandModule>> bySlot = new EnumMap<>(WandSlot.class);
        for (WandModule m : BUILT_INS.values()) {
            bySlot.computeIfAbsent(m.slot(), s -> new LinkedHashMap<>()).put(m.id(), m);
        }
        for (WandModule m : DATAPACK.values()) {
            bySlot.computeIfAbsent(m.slot(), s -> new LinkedHashMap<>()).put(m.id(), m); // overrides same-id built-in
        }
        Map<WandSlot, List<WandModule>> result = new EnumMap<>(WandSlot.class);
        for (Map.Entry<WandSlot, Map<Identifier, WandModule>> entry : bySlot.entrySet()) {
            result.put(entry.getKey(), List.copyOf(entry.getValue().values()));
        }
        return result;
    }
}
