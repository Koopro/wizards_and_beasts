package at.koopro.wizardsandbeasts.module;

import org.jspecify.annotations.NullMarked;

import java.util.EnumMap;
import java.util.Map;

/**
 * The state each module starts in, and where that answer comes from.
 *
 * <p>{@link #shipped(Module)} is the value baked into the build — these are exactly the states that used to
 * live in {@code ModuleManager}'s static initialiser. {@link #configuredDefault(Module)} is what a fresh
 * world is seeded with: the config's override if the server operator set one, otherwise the shipped value.
 *
 * <p>Consulted only when seeding a world that has no stored state. Editing the config afterwards does not
 * reach back into worlds that already exist — those are edited with {@code /wandb admin module set}.
 */
@NullMarked
public final class ModuleDefaults {

    private static final Map<Module, ModuleState> SHIPPED = new EnumMap<>(Module.class);

    static {
        SHIPPED.put(Module.WANDS, ModuleState.ENABLED);
        SHIPPED.put(Module.WANDS_AND_SPELLS, ModuleState.ENABLED);
        SHIPPED.put(Module.SKILL_TREES, ModuleState.ENABLED);
        SHIPPED.put(Module.PROFICIENCY, ModuleState.PREVIEW);
        SHIPPED.put(Module.DARK_ARTS, ModuleState.DISABLED);
        SHIPPED.put(Module.PLAYER_ABILITIES, ModuleState.PREVIEW);
        // Generic data-driven creatures (placeholder GeckoLib mobs). PREVIEW = registered + summonable
        // for verification; access (summon command / spawn-egg) is gated on this, registration is not.
        SHIPPED.put(Module.CREATURES, ModuleState.PREVIEW);
        SHIPPED.put(Module.BESTIARY, ModuleState.PREVIEW);
        SHIPPED.put(Module.BROOM_FLIGHT, ModuleState.ENABLED);
        // Wave 1 ships the layer, a flight pass driven by a command, and one proving clip.
        // PREVIEW: renders for verification, not presented as finished.
        SHIPPED.put(Module.PLAYER_ANIMATION, ModuleState.PREVIEW);
        SHIPPED.put(Module.POCKET_DIMENSIONS, ModuleState.ENABLED);
        SHIPPED.put(Module.OWLS, ModuleState.PREVIEW);
        // A complete structure (island, tower, old fortress, chests, Dementors), on since 2026-12-23.
        // PREVIEW: sentences are not served there yet.
        SHIPPED.put(Module.AZKABAN, ModuleState.PREVIEW);
        // Floo is complete and now craftable end to end (fireplace, grate, powder), so it ships on.
        // While it was DISABLED those recipes led nowhere and no player could reach the network without
        // an operator flipping the module first.
        SHIPPED.put(Module.FLOO_NETWORK, ModuleState.ENABLED);
        SHIPPED.put(Module.CHARACTER_SHEET, ModuleState.ENABLED);
        SHIPPED.put(Module.PLAYER_STATS, ModuleState.PREVIEW);
        // Location decorative blocks ship craftable by default; set DISABLED to hide their recipes.
        SHIPPED.put(Module.STRUCTURES, ModuleState.ENABLED);
        SHIPPED.put(Module.HANDBOOK, ModuleState.ENABLED);
        // A playable dungeon since 2026-10-29 (seal, basin gate, basilisk encounter, the sword): preview, on.
        SHIPPED.put(Module.CHAMBER_OF_SECRETS, ModuleState.PREVIEW);
        SHIPPED.put(Module.SETTLEMENTS, ModuleState.PREVIEW);
        // Built and tested, but off by choice: an operator switches it on.
        SHIPPED.put(Module.KNIGHT_BUS, ModuleState.DISABLED);
        // On since 2026-12-23, with the building to answer a summons in. It was off until then
        // (documentation/dev/MIGRATION_DELTAS.md).
        SHIPPED.put(Module.MINISTRY, ModuleState.PREVIEW);
        // ── Content-classification modules ───────────────────────────────────────────────────────
        // These exist so that content which previously belonged to no module can be gated at all. Every
        // one of them ships ENABLED on purpose: each covers content that is reachable today, and any
        // other default would silently take it away from existing worlds. They are switches an operator
        // can now reach, not a change to what a fresh world looks like.
        SHIPPED.put(Module.GRINGOTTS, ModuleState.ENABLED);
        SHIPPED.put(Module.WANDWOOD, ModuleState.ENABLED);
        SHIPPED.put(Module.MAGIZOOLOGY, ModuleState.ENABLED);
        SHIPPED.put(Module.WIZARDING_FOOD, ModuleState.ENABLED);
        SHIPPED.put(Module.ARTEFACTS, ModuleState.ENABLED);
        SHIPPED.put(Module.FURNISHINGS, ModuleState.ENABLED);
        SHIPPED.put(Module.SCHOLARSHIP, ModuleState.ENABLED);
        // The dossier includes peoples outside the default starting roster.
        SHIPPED.put(Module.HERITAGE, ModuleState.PREVIEW);
        // PREVIEW, which is exactly the state Apparition already had: it was gated on PLAYER_ABILITIES and
        // inherited that module's PREVIEW. Splitting it into its own switch must not quietly promote or
        // demote it in worlds that already exist.
        SHIPPED.put(Module.APPARITION, ModuleState.PREVIEW);
    }

    private ModuleDefaults() {}

    /** The build's own default. Never null — a module missing from the table is treated as DISABLED. */
    public static ModuleState shipped(Module module) {
        return SHIPPED.getOrDefault(module, ModuleState.DISABLED);
    }

    /** What a fresh world is seeded with: the config override if present, else {@link #shipped}. */
    public static ModuleState configuredDefault(Module module) {
        return ModuleConfig.defaultStateFor(module);
    }
}
