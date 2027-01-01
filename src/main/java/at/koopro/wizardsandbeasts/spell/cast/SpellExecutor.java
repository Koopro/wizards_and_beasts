package at.koopro.wizardsandbeasts.spell.cast;

import at.koopro.wizardsandbeasts.spell.core.*;
import at.koopro.wizardsandbeasts.spell.lib.*;
import at.koopro.wizardsandbeasts.spell.proficiency.*;

import at.koopro.wizardsandbeasts.skill.SkillSystemAPI;
import at.koopro.wizardsandbeasts.item.wand.WandItem;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectEntry;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectContext;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectRunner;
import at.koopro.wizardsandbeasts.spell.proficiency.SpellScalingProfile;
import at.koopro.wizardsandbeasts.wand.cast.WandStats;
import at.koopro.wizardsandbeasts.wand.cast.WandStatsResolver;
import at.koopro.wizardsandbeasts.heritage.obscurial.ObscurialCombatRules;
import at.koopro.wizardsandbeasts.wand.corruption.WandCorruptionSystem;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Default spell execution logic. Individual spells delegate here via {@link Spell#execute}.
 * Spells can override execute() entirely for custom behavior.
 */
public final class SpellExecutor {

    private SpellExecutor() {}

    public static void executeGeneric(Spell spell, ServerLevel level, ServerPlayer caster, ItemStack wandStack) {
        WandStats wandStats = WandStatsResolver.resolve(wandStack, level.registryAccess());
        CastContext ctx = CastContext.create(
                caster,
                wandStack,
                spell,
                spell instanceof JsonSpell jsonSpell ? jsonSpell.definition() : null,
                wandStats,
                spell.getProficiency(caster));
        executeGeneric(ctx, level);
    }

    public static void executeGeneric(CastContext ctx, ServerLevel level) {
        Spell spell = ctx.spell();
        ServerPlayer caster = ctx.caster();
        ItemStack wandStack = ctx.wandStack();
        WandStats wand = ctx.wandStats();
        if (ModuleManager.isEnabled(Module.WANDS) && wandStack.getItem() instanceof WandItem) {
            WandCorruptionSystem.onSpellCast(caster, wandStack, spell.getCategory());
        }
        // The two named channels, each set once by its owner. Everything else on the stack is
        // situational and multiplies in freely. See SpellPower for why the split matters.
        SkillSystemAPI.applySkillModifiers(ctx.modifiers(), caster, spell);
        ctx.modifiers().setProficiency(
                ctx.scalingProfile().damageMult(), ctx.scalingProfile().cooldownMult());
        // Condition (integrity, corruption) and resolved stats in one call, the same one the tooltip reads.
        at.koopro.wizardsandbeasts.wand.cast.WandCastContribution.applyTo(
                ctx.modifiers(), wandStack, wand, spell, level.registryAccess());
        ObscurialCombatRules.applyCastModifiers(ctx.modifiers(), caster);
        at.koopro.wizardsandbeasts.skill.vocation.VocationAbilityHooks.applyCastModifiers(ctx.modifiers(), caster, spell);
        at.koopro.wizardsandbeasts.entity.niffler.HappinessSpellPower.applyCastModifiers(ctx.modifiers(), caster);
        at.koopro.wizardsandbeasts.stats.StatCastModifiers.applyCastModifiers(ctx.modifiers(), caster);

        float corruption = caster.getData(ModAttachments.DARK_CORRUPTION.get());
        if (corruption >= 90.0f
                && spell.getCategory() != SpellCategory.DARK_ARTS
                && (spell.getCategory() == SpellCategory.DEFENSE || spell.getCategory() == SpellCategory.UTILITY)) {
            ctx.modifiers().multiplyDamage(0.7f, "dark_corruption_light_magic");
        }

        if (ctx.modifiers().finalMisfireChance() > 0.0f
                && level.random.nextFloat() < ctx.modifiers().finalMisfireChance()) {
            SpellCastTelemetry.recordCast(caster, true);
            level.playSound(null, caster.blockPosition(),
                    ModSounds.SPELL_FIZZLE.get(), SoundSource.PLAYERS, 0.5f, 1.05f + level.random.nextFloat() * 0.25f);
            // Not a reject: the cast was legal and the wand simply failed, so this never goes through
            // SpellRejectCodes / SpellDeniedS2CPayload \u2014 a misfire has no reason code to report.
            caster.displayClientMessage(
                    Component.translatable("wandcraft.cast.misfire"), true);
            return;
        }
        SpellCastTelemetry.recordCast(caster, false);

        // Dispatch via the spell's overridable cast hook so subclass overrides (entity spawns, etc.)
        // run on a normal wand cast with the fully-enriched context. Default hook -> dispatchGeneric.
        spell.executeCast(ctx, level);
    }

    /**
     * Generic {@code castType} dispatch. Public so {@link Spell#executeCast} (and overrides via
     * {@code super.executeCast}) can invoke the default behavior. Expects {@code ctx} to already
     * carry the finalized modifier pipeline output.
     */
    public static void dispatchGeneric(CastContext ctx, ServerLevel level) {
        Spell spell = ctx.spell();
        ServerPlayer caster = ctx.caster();
        ItemStack wandStack = ctx.wandStack();
        WandStats wand = ctx.wandStats();
        // base * situational * proficiency * skill-tree, composed and soft-capped in one place.
        // This used to multiply the scaling profile in by hand on top of an already-clamped stack,
        // which is how a "hard cap" of 3.0 produced 4.5.
        float damageMultiplier = ctx.modifiers().finalDamage();
        SpellProperties props = spell.getProperties();
        if (props == null) return;

        CastType castType = props.getCastType();
        if (castType != CastType.BEAM_LETHAL && castType != CastType.BEAM_CHANNEL) {
            spell.playSound(level, caster);
        }
        SpellScalingProfile scalingProfile = ctx.scalingProfile();
        spell.applySelfEffects(caster, scalingProfile.durationMult());

        switch (castType) {
            case PROJECTILE -> {
                SpellScalingProfile projectileProfile = scalingProfile;
                if (SpellCastSupport.isFlipendo(spell)) {
                    // Flipendo charges: a longer wand-hold grows the shove (control) and adds a little
                    // damage, up to ~2x at full charge.
                    int held = WandCastTiming.consumeLastHoldTicks(caster);
                    float chargeMult = 1.0f + Math.min(1.0f, held / 20.0f);
                    projectileProfile = new SpellScalingProfile(
                            scalingProfile.damageMult() * chargeMult,
                            scalingProfile.cooldownMult(),
                            scalingProfile.durationMult(),
                            scalingProfile.controlMult() * chargeMult,
                            scalingProfile.accuracyMult());
                }
                // The projectile carries the composed multiplier rather than recomputing damage from
                // the caster on impact. Recomputing is what silently discarded this whole stack —
                // wand corruption, allegiance, dark corruption, vocation, Niffler happiness, player
                // stats — for every projectile spell in the mod, which is most of them.
                float projectileDamageMult = SpellCastSupport.isFlipendo(spell)
                        ? damageMultiplier * (projectileProfile.damageMult() / Math.max(1.0e-4f, scalingProfile.damageMult()))
                        : damageMultiplier;
                spell.spawnProjectile(level, caster, projectileProfile, projectileDamageMult);
            }
            case SELF -> {
                boolean successful = false;
                if (props.repairsItem()) {
                    boolean repaired = SpellCastHandlers.handleRepair(caster, wandStack, props.getRepairAmount());
                    if (!repaired) {
                        Vec3 start = caster.getEyePosition();
                        float range = 5.0f * wand.rangeFor(spell);
                        Vec3 end = start.add(caster.getLookAngle().scale(range));
                        BlockHitResult blockHit = level.clip(new ClipContext(
                                start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, caster));
                        if (blockHit.getType() == HitResult.Type.BLOCK) {
                            repaired = SpellHelper.tryReparoRepairBlock(level, blockHit.getBlockPos(), spell);
                        }
                    }
                    if (repaired) {
                        Vec3 p = caster.getEyePosition();
                        SpellHelper.spawnBurst(level, spell, p, 12, 0.2);
                        successful = true;
                    }
                }
                successful |= handleSelfUtilitySpell(level, caster, spell);
                if (!props.getSelfEffects().isEmpty()) {
                    successful = true;
                }
                // Data-driven effect components (Step 3): run the spell's authored effect list with the
                // caster as subject, at the same SELF cast-time point legacy self-effects run. No-op for
                // spells without an effects list (all Java spells today).
                List<SpellEffectEntry> selfComponents = SpellEffectRunner.effectsOf(spell);
                // The Healer's ward (B5): Episkey lands on the patient the Healer looks at, up to eight blocks off.
                net.minecraft.world.entity.LivingEntity patient = SpellIds.matches(spell.getId(), "episkey")
                        && at.koopro.wizardsandbeasts.skill.vocation.HealersWard.reaches(caster)
                        ? at.koopro.wizardsandbeasts.skill.vocation.HealersWard.patientInView(caster) : null;
                if (!selfComponents.isEmpty()) {
                    SpellEffectRunner.run(selfComponents, (patient != null
                            ? SpellEffectContext.ofTarget(caster, patient, level) : SpellEffectContext.ofSelf(caster, level))
                            .withScaling(damageMultiplier,
                                    scalingProfile.durationMult(), scalingProfile.controlMult()));
                    successful = true;
                }
                if (successful) {
                    SpellProficiencyTracker.recordSuccessfulHit(caster, spell.getId());
                }
            }
            case CONE -> {
                if (SpellCastHandlers.handleCone(level, caster, spell, props, damageMultiplier, wand, scalingProfile)) {
                    SpellProficiencyTracker.recordSuccessfulHit(caster, spell.getId());
                }
            }
            case TARGETED -> {
                if (SpellCastHandlers.handleTargeted(level, caster, spell, props, damageMultiplier, wand, scalingProfile)) {
                    SpellProficiencyTracker.recordSuccessfulHit(caster, spell.getId());
                }
            }
            case BEAM_LETHAL, BEAM_CHANNEL -> {
                /* Damage and targeting run each tick in {@link at.koopro.wizardsandbeasts.spell.WandBeamChannelLogic}. */
            }
        }
    }

    private static final SelfUtilityRule[] SELF_UTILITY_RULES = new SelfUtilityRule[] {
            // Step 3/4 migration notes:
            //  - protego is NOT here: it overrides executeCast (it spawns a shield entity and needs the
            //    hold time), so this table was never reached for it. The raise pulse it used to run from
            //    here now lives with the rest of the shield's feedback in ProtegoFeedback.
            //  - lumos (S3) & nox (S4) are JSON spells; their light/dispel ride effect components, and
            //    the lumos<->nox learn + loadout-swap toggle rides a swap_active_spell component.
            //  - reparo (S4): residual tail. SpellDefinition has no repairsItem field and the `repair`
            //    component can't match full-repair / wand-aware selection / ElderWand guard, so reparo's
            //    behavior stays here (block-repair range no longer wand-scaled — logged delta).
            //  - arresto_momentum (S4): residual tail for the AoE stabilize (velocity dampen has no
            //    component); its self slow-fall rides an apply_effect component in JSON.
            //  - episkey/frigora (S4): handlers trimmed to the residual bit only (regen / block-interaction);
            //    heal+cleanse / clear-fire+resistances ride components in JSON.
            new SelfUtilityRule("reparo", (level, caster, spell) ->
                    SpellCastHandlers.handleReparoSelf(level, caster, spell)),
            new SelfUtilityRule("arresto_momentum", (level, caster, spell) -> {
                SpellHelper.applyArrestoAreaStabilize(level, caster, spell);
                return true;
            }),
            new SelfUtilityRule("episkey", (level, caster, spell) -> SpellCastHandlers.handleEpiskeySelf(caster, spell)),
            new SelfUtilityRule("frigora", (level, caster, spell) -> SpellCastHandlers.handleFrigoraSelf(level, caster, spell)),
            new SelfUtilityRule("capacious_extremis", (level, caster, spell) -> SpellCastHandlers.handlePocketIngress(caster)),
            new SelfUtilityRule("claustra_reverto", (level, caster, spell) -> SpellCastHandlers.handlePocketEgress(caster)),
            // Bespoke: a line-of-sight scan with no component to express it. Returns false when nothing was
            // found, so an empty cast earns no proficiency.
            new SelfUtilityRule("revelio", at.koopro.wizardsandbeasts.spell.revelio.Revelio::cast),
            // Bespoke: a count of the people about, through walls; no component expresses it.
            new SelfUtilityRule("homenum_revelio", at.koopro.wizardsandbeasts.spell.revelio.HomenumRevelio::cast),
            // Bespoke: hidden ink, on a wall or in a book (world.story).
            new SelfUtilityRule("aparecium", at.koopro.wizardsandbeasts.world.story.StoryMarks::aparecium),
            // Bespoke: they read the past back, from a wand or from a place (WandEcho).
            new SelfUtilityRule("prior_incantato", at.koopro.wizardsandbeasts.spell.trace.WandEcho::priorIncantato),
            new SelfUtilityRule("appare_vestigium", at.koopro.wizardsandbeasts.spell.trace.WandEcho::appareVestigium)
    };

    private static boolean handleSelfUtilitySpell(ServerLevel level, ServerPlayer caster, Spell spell) {
        String id = spell.getId();
        for (SelfUtilityRule rule : SELF_UTILITY_RULES) {
            if (SpellIds.matches(id, rule.spellId())) {
                return rule.handler().apply(level, caster, spell);
            }
        }
        return false;
    }

    private record SelfUtilityRule(String spellId, SelfUtilityHandler handler) {}

    @FunctionalInterface
    private interface SelfUtilityHandler {
        boolean apply(ServerLevel level, ServerPlayer caster, Spell spell);
    }
}
