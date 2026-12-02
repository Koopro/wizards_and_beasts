package at.koopro.wizardsandbeasts.brew.tuning;

import at.koopro.wizardsandbeasts.brew.Brew;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedure;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedures;
import at.koopro.wizardsandbeasts.brew.process.BrewStep;
import at.koopro.wizardsandbeasts.brew.Brews;
import at.koopro.wizardsandbeasts.brew.effect.BrewEffect;
import at.koopro.wizardsandbeasts.brew.effect.BrewEffectEntry;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The effective brew and procedure registries: what the datapacks define, with the administrator's overrides on top.
 *
 * <p><b>An overlay, not a second path.</b> The reload listeners still load and register the authored brews and
 * recipes; they then hand them here ({@link #acceptAuthoredBrews}, {@link #acceptAuthoredProcedures}), and this class
 * re-registers each one into {@link Brews} / {@link BrewProcedures} with its override applied. Every consumer — the
 * cauldron's recipe match and heat time, the failure roll, drinking, silver refining, the debug inspector, and the
 * client sync that already sends the live registries — reads those two registries, so all of them see the tuned
 * values and none of them had to change. With no overrides the registries hold exactly what the datapacks define.
 *
 * <p>Server state (the integrated client's own reads go through {@code ClientBrewData}, fed by the sync).
 */
@NullMarked
public final class BrewTuning {

    private static Map<String, Brew> authoredBrews = Map.of();
    private static Map<String, BrewProcedure> authoredProcedures = Map.of();
    private static Map<String, BrewOverride> brewOverrides = Map.of();
    private static Map<String, ProcedureOverride> procedureOverrides = Map.of();

    private BrewTuning() {}

    // ── writers ──

    /** The brew listener finished loading; take its result as the authored set and re-apply overrides. */
    public static synchronized void acceptAuthoredBrews(Collection<Brew> loaded) {
        Map<String, Brew> map = new LinkedHashMap<>();
        loaded.forEach(brew -> map.put(brew.id(), brew));
        authoredBrews = map;
        rebuildBrews();
    }

    public static synchronized void acceptAuthoredProcedures(Collection<BrewProcedure> loaded) {
        Map<String, BrewProcedure> map = new LinkedHashMap<>();
        loaded.forEach(p -> map.put(p.id(), p));
        authoredProcedures = map;
        rebuildProcedures();
    }

    public static synchronized void publishOverrides(Map<String, BrewOverride> brews, Map<String, ProcedureOverride> procedures) {
        brewOverrides = Map.copyOf(brews);
        procedureOverrides = Map.copyOf(procedures);
        rebuildBrews();
        rebuildProcedures();
    }

    private static void rebuildBrews() {
        Brews.clear();
        for (Brew authored : authoredBrews.values()) {
            Brews.register(effective(authored, brewOverride(authored.id())));
        }
    }

    private static void rebuildProcedures() {
        List<BrewProcedure> live = new ArrayList<>();
        for (BrewProcedure authored : authoredProcedures.values()) {
            live.add(effective(authored, procedureOverride(authored.id())));
        }
        BrewProcedures.replaceAll(live);
    }

    // ── readers ──

    public static @Nullable Brew authoredBrew(String id) {
        return authoredBrews.get(id);
    }

    public static @Nullable BrewProcedure authoredProcedure(String id) {
        return authoredProcedures.get(id);
    }

    public static Collection<Brew> authoredBrews() {
        return List.copyOf(authoredBrews.values());
    }

    public static Collection<BrewProcedure> authoredProcedures() {
        return List.copyOf(authoredProcedures.values());
    }

    public static BrewOverride brewOverride(String id) {
        return brewOverrides.getOrDefault(id, BrewOverride.NONE);
    }

    public static ProcedureOverride procedureOverride(String id) {
        return procedureOverrides.getOrDefault(id, ProcedureOverride.NONE);
    }

    /** Whether this brew may be brewed and drunk. On unless an administrator switched it off. */
    public static boolean enabled(@Nullable String brewId) {
        return brewId == null || brewOverride(brewId).enabled().orElse(Boolean.TRUE);
    }

    // ── the overlay itself (pure) ──

    /**
     * The one {@code apply_effects} component this brew's drink-time mob effects live in, or null when there is none
     * or more than one — the effect list is then not a single thing an editor can safely replace.
     */
    public static BrewEffect.@Nullable ApplyEffects editableEffects(Brew brew) {
        BrewEffect.ApplyEffects found = null;
        for (BrewEffectEntry entry : brew.components()) {
            if (entry.component() instanceof BrewEffect.ApplyEffects apply) {
                if (found != null) {
                    return null;
                }
                found = apply;
            }
        }
        return found;
    }

    /**
     * {@code authored} with the effect-list override applied: the {@code apply_effects} component's list is replaced
     * by the enabled lines, and the brew's legacy effect list is rebuilt to match, so the definition the client sync
     * derives from it carries the same effects. Other components are untouched.
     */
    public static Brew effective(Brew authored, BrewOverride override) {
        if (override.effects().isEmpty() || editableEffects(authored) == null) {
            return authored;
        }
        List<BrewEffectText.Line> lines = BrewEffectText.parse(override.effects().get(),
                id -> BuiltInRegistries.MOB_EFFECT.containsKey(id));
        if (lines == null) {
            return authored;
        }
        List<BrewEffect.ApplyEffects.EffectSpec> specs = lines.stream()
                .filter(BrewEffectText.Line::enabled).map(BrewEffectText.Line::spec).toList();
        List<BrewEffectEntry> components = new ArrayList<>();
        for (BrewEffectEntry entry : authored.components()) {
            components.add(entry.component() instanceof BrewEffect.ApplyEffects
                    ? new BrewEffectEntry(new BrewEffect.ApplyEffects(specs), entry.phase()) : entry);
        }
        List<Brew.EffectSpec> legacy = new ArrayList<>();
        for (BrewEffect.ApplyEffects.EffectSpec spec : specs) {
            MobEffect effect = BuiltInRegistries.MOB_EFFECT.getValue(spec.id());
            if (effect != null) {
                Holder<MobEffect> holder = BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect);
                legacy.add(new Brew.EffectSpec(holder, spec.duration(), spec.amplifier(), spec.ambient()));
            }
        }
        return new Brew(authored.id(), authored.displayName(), authored.color(), legacy, authored.flavorText(),
                authored.silverVariant(), components);
    }

    /** {@code authored} with its grade and its simmer and maturing times overridden. Steps, items and output stay. */
    public static BrewProcedure effective(BrewProcedure authored, ProcedureOverride override) {
        if (override.isEmpty()) {
            return authored;
        }
        BrewProcedure timed = override.timeScale().map(k -> scaled(authored, k)).orElse(authored);
        return new BrewProcedure(timed.id(), timed.brew(), override.grade().orElse(timed.grade()), timed.family(),
                timed.steps(), timed.failure(), timed.forbidden(), timed.requires(), timed.doses());
    }

    /** {@code p} with every simmer and maturing step {@code factor} times as long (at least one tick). */
    public static BrewProcedure scaled(BrewProcedure p, double factor) {
        if (factor == 1.0) {
            return p;
        }
        List<BrewStep> steps = new ArrayList<>();
        for (BrewStep s : p.steps()) {
            boolean timed = s.kind() == BrewStep.Kind.SIMMER || s.kind() == BrewStep.Kind.MATURE;
            steps.add(!timed ? s : new BrewStep(s.kind(), s.heat(), s.item(), s.prep(), s.count(), s.stir(),
                    Math.max(1L, Math.round(s.ticks() * factor)), s.critical(), s.cue(), s.prince()));
        }
        return new BrewProcedure(p.id(), p.brew(), p.grade(), p.family(), steps, p.failure(), p.forbidden(),
                p.requires(), p.doses());
    }

    public static String itemId(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }
}
