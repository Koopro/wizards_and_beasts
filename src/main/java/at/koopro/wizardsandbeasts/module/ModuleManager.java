package at.koopro.wizardsandbeasts.module;

import at.koopro.wizardsandbeasts.module.settings.ModuleSettingsValues;
import org.jspecify.annotations.NullMarked;

import java.util.EnumMap;
import java.util.Map;

/**
 * The gate every feature asks before letting a player reach it. Registration is never gated — content
 * always registers; this controls access only.
 *
 * <p><b>Authority lives in the world, not here.</b> On a server the truth is {@code ModuleStateData} on the
 * overworld; on a client it is whatever the last sync said. This class is a fast read cache in front of
 * that, because the gate call sites include per-tick paths that must not do a level lookup. Nothing writes
 * to it except {@code ModuleStateService} (server, after persisting), the sync payload handler (client) and
 * {@link #overrideCached} (tests).
 */
@NullMarked
public final class ModuleManager {

    private record Snapshot(Map<Module, ModuleState> states, Map<Module, ModuleSettingsValues> settings) {
        Snapshot {
            states = Map.copyOf(states);
            settings = Map.copyOf(settings);
        }
    }

    private static Snapshot defaults() {
        var states = new EnumMap<Module, ModuleState>(Module.class);
        for (Module module : Module.values()) states.put(module, ModuleDefaults.shipped(module));
        return new Snapshot(states, Map.of());
    }

    private static volatile Snapshot current = defaults();

    private ModuleManager() {
    }

    // ── reads: signatures unchanged, every existing gate call site depends on these ──

    /** True when the module is reachable — {@code ENABLED} or {@code PREVIEW}. */
    public static boolean isEnabled(Module module) {
        return state(module).grantsAccess();
    }

    /** True only for {@code PREVIEW}, which adds the {@code [Preview]} marker to player-facing copy. */
    public static boolean isPreview(Module module) {
        return state(module) == ModuleState.PREVIEW;
    }

    public static ModuleState state(Module module) {
        return current.states().getOrDefault(module, ModuleState.DISABLED);
    }

    public static Map<Module, ModuleState> snapshot() {
        var result = new EnumMap<Module, ModuleState>(Module.class);
        result.putAll(current.states());
        return result;
    }

    public static ModuleSettingsValues settings(Module module) {
        return current.settings().getOrDefault(module, ModuleSettingsValues.EMPTY);
    }

    // ── cache maintenance: not a public mutation API ──

    /** Publish one complete generation for worldgen and tick readers. */
    public static void acceptAuthoritative(Map<Module, ModuleState> states, Map<Module, ModuleSettingsValues> settings) {
        current = new Snapshot(states, settings);
    }

    public static void reset() {
        current = defaults();
    }

    /** Test seam for swapping only the enabled states. */
    public static void acceptAuthoritative(Map<Module, ModuleState> states) {
        acceptAuthoritative(states, current.settings());
    }

    /**
     * Writes one module's cached state and nothing else: not persisted, not broadcast, and reverted by the next
     * refresh. The real mutation path is {@code ModuleStateService.setState}. This exists for game tests and
     * capture scenes, which share one server and must not trigger the datapack reload that path does.
     */
    public static void overrideCached(Module module, ModuleState state) {
        var states = snapshot();
        states.put(module, state);
        acceptAuthoritative(states);
    }
}
