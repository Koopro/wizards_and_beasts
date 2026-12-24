package at.koopro.wizardsandbeasts.spell.cast;

import at.koopro.wizardsandbeasts.spell.core.*;
import at.koopro.wizardsandbeasts.spell.lib.*;
import at.koopro.wizardsandbeasts.spell.proficiency.*;

import at.koopro.wizardsandbeasts.spell.effect.SpellEffectContext;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectRunner;
import at.koopro.wizardsandbeasts.spell.proficiency.SpellScalingProfile;
import at.koopro.wizardsandbeasts.wand.cast.WandStats;
import at.koopro.wizardsandbeasts.feedback.PlayerFeedback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

final class SpellCastConeHandler {

    private SpellCastConeHandler() {
    }

    static boolean handle(ServerLevel level, ServerPlayer caster,
                          Spell spell, SpellProperties props,
                          float damageMultiplier, WandStats wand, SpellScalingProfile scalingProfile) {
        if (SpellCastSupport.isAccio(spell)) {
            return handleAccio(level, caster, spell, props, wand);
        }
        Vec3 look = caster.getLookAngle();
        boolean pullsItems = props.getPullStrength() != 0;
        float effectiveRange = props.getRange() * wand.rangeFor(spell);
        boolean incendio = SpellCastSupport.isIncendio(spell) && props.ignites();
        boolean glacius = SpellCastSupport.isGlacius(spell);
        if (incendio && caster.isShiftKeyDown()) {
            return FocusedCasting.kindle(level, caster, spell, effectiveRange);
        }
        boolean reacted = false;
        List<Entity> entities = SpellTargetHelper.findEntitiesInCone(level, caster, effectiveRange, pullsItems);

        Vec3 casterEye = caster.getEyePosition();
        boolean successful = false;
        boolean expectoPatronum = SpellCastSupport.isExpectoPatronum(spell);
        // One hit voice per cast, at the first body the cone caught: a cone through a crowd is one spell.
        LivingEntity firstStruck = null;
        for (Entity entity : entities) {
            if (props.getPullStrength() != 0) {
                Vec3 diff = caster.position().subtract(entity.position()).normalize()
                        .scale(props.getPullStrength());
                entity.push(diff.x, 0.2, diff.z);
                entity.hurtMarked = true;
                successful = true;
            }

            if (entity instanceof LivingEntity living) {
                // Patronus should only affect dark-aligned targets.
                if (expectoPatronum && !SpellCastSupport.isPatronusDarkAligned(living)) {
                    continue;
                }
                if (at.koopro.wizardsandbeasts.knockturn.InkWard.fizzles(living, caster, spell)) {
                    successful = true;
                    continue;
                }
                if (firstStruck == null) {
                    firstStruck = living;
                }
                float damage = spell.getBaseDamage() * damageMultiplier;
                if (expectoPatronum && !living.isInvertedHealAndHarm()) {
                    damage = 0.0f;
                } else if (expectoPatronum) {
                    damage *= 0.55f;
                }

                if (props.getUndeadBonusDamage() > 0 && living.isInvertedHealAndHarm()) {
                    damage += props.getUndeadBonusDamage();
                }

                if (damage > 0) {
                    at.koopro.wizardsandbeasts.chamber.ChamberEvents.spellStruck(living, caster);
                    living.hurt(level.damageSources().magic(), damage);
                    successful = true;
                }

                successful = true;
                // A magic-resistant hide takes the force but refuses the enchantment until enough land at once.
                boolean steam = false;
                if (at.koopro.wizardsandbeasts.spell.resistance.MagicResistance.takesHold(spell, living, caster)) {
                    boolean wet = (glacius || incendio) && ElementalReactions.consumeWater(living);
                    steam = wet && incendio;
                    if (wet) {
                        reacted = true;
                        if (steam) ElementalReactions.steam(level, living, scalingProfile.durationMult());
                        else ElementalReactions.frost(level, living);
                    }
                    float duration = scalingProfile.durationMult() * (wet && glacius ? 1.5f : 1f);
                    spell.applyTargetEffects(living, duration);

                    // Data-driven effect components (Step 3): per-target run of the authored effect list.
                    // No-op for spells without an effects list (all Java spells today).
                    SpellEffectRunner.run(spell, SpellEffectContext.ofTarget(caster, living, level)
                            .withScaling(damageMultiplier, duration, scalingProfile.controlMult()));
                }

                if (props.ignites() && !steam) {
                    SpellHelper.ignite(entity, props.getIgniteDurationSeconds());
                    successful = true;
                }

                if (props.getKnockbackStrength() != 0) {
                    float baseKnockback = spell.getBaseKnockback() != 0.0f
                            ? spell.getBaseKnockback()
                            : props.getKnockbackStrength();
                    SpellHelper.applyKnockback(entity, look, baseKnockback * scalingProfile.controlMult());
                    successful = true;
                }
            }
        }

        if (reacted) {
            PlayerFeedback.actionBar(caster, Component.translatable(glacius
                    ? "spell.wizards_and_beasts.reaction.frost" : "spell.wizards_and_beasts.reaction.steam"));
        }
        // A steam burst consumes the ground flames for this cast. Other dry targets still burn.
        if (props.ignites() && !reacted) {
            // Counted as a hit: igniting the world is the whole point of a fire spell aimed at scenery, and
            // discarding this result meant such casts never scored a success or advanced proficiency.
            successful |= SpellHelper.tryIgniteBlockAlongLook(level, caster, effectiveRange, spell.getColor());
        }
        if (incendio && !reacted) {
            // Lingering flames: lay down a patch of ground fire where the cone lands so it keeps burning
            // anything that crosses it, not just whatever was in the cone at cast time.
            Vec3 end = casterEye.add(look.scale(effectiveRange));
            BlockHitResult hit = SpellHelper.raycastFromCaster(level, caster, casterEye, end,
                    ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE);
            Vec3 firePoint = hit.getType() == HitResult.Type.BLOCK ? hit.getLocation() : end;
            if (SpellHelper.scatterGroundFire(level, firePoint, 5, 1.8) > 0) {
                successful = true;
            }
        }
        if (glacius) {
            Vec3 end = casterEye.add(look.scale(effectiveRange));
            BlockHitResult hit = SpellHelper.raycastFromCaster(level, caster, casterEye, end,
                    ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY);
            if (hit.getType() == HitResult.Type.BLOCK) {
                if (SpellHelper.tryGlaciusBlockInteraction(level, hit, spell)) {
                    successful = true;
                }
            }
        }
        if (expectoPatronum) {
            AABB box = caster.getBoundingBox().inflate(4.5);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box,
                    living -> living != caster && living.isAlive() && SpellCastSupport.isPatronusDarkAligned(living))) {
                Vec3 away = target.position().subtract(caster.position());
                if (away.lengthSqr() < 1.0e-4) {
                    continue;
                }
                SpellHelper.applyKnockback(target, away, 1.2f);
                if (target instanceof Mob mob) {
                    mob.setTarget(null);
                }
                successful = true;
            }
        }

        if (firstStruck != null) {
            SpellHitAudio.impact(level, spell, firstStruck.getBoundingBox().getCenter(), 1.0f);
            SpellHitAudio.confirm(caster, firstStruck);
        }
        Vec3 beamEnd = casterEye.add(look.scale(effectiveRange * 0.65));
        SpellHelper.spawnBeam(level, spell, casterEye, beamEnd);
        return successful;
    }

    private static boolean handleAccio(ServerLevel level, ServerPlayer caster,
                                       Spell spell, SpellProperties props,
                                       WandStats wand) {
        float effectiveRange = props.getRange() * wand.rangeFor(spell);
        List<Entity> entities = SpellTargetHelper.findEntitiesInCone(level, caster, effectiveRange, true);
        entities.addAll(SpellTargetHelper.findAccioExtraTargets(level, caster, effectiveRange));
        Vec3 casterEye = caster.getEyePosition();

        entities.sort(Comparator
                .comparing((Entity e) -> !(e instanceof net.minecraft.world.entity.item.ItemEntity))
                .thenComparingDouble(e -> e.distanceToSqr(caster)));

        boolean successful = false;
        Entity firstPulled = null;
        for (Entity entity : entities) {
            Vec3 targetCenter = entity.getBoundingBox().getCenter();
            BlockHitResult los = level.clip(new ClipContext(
                    casterEye,
                    targetCenter,
                    ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE,
                    caster));
            if (los.getType() != HitResult.Type.MISS) {
                continue;
            }

            Vec3 toCaster = casterEye.subtract(targetCenter);
            double distance = toCaster.length();
            if (distance < 0.6) {
                // Arrived — kill momentum so items settle at the caster instead of overshooting.
                entity.setDeltaMovement(Vec3.ZERO);
            } else {
                // Straight-line pull along the full 3D vector to the caster: this lifts items up off
                // blocks (not just skimming the floor) and flies them directly in. The cast-time LoS
                // clip above already refuses to pull anything through a wall.
                double speed = Math.min(1.4, props.getPullStrength() * 0.5 + distance * 0.06);
                entity.setDeltaMovement(toCaster.scale(speed / distance));
            }
            entity.hurtMarked = true;
            entity.fallDistance = 0.0f;
            successful = true;
            if (firstPulled == null) {
                firstPulled = entity;
            }
        }

        // The cue names the first thing pulled (items come first), so each client can hang the tether on it.
        SpellHelper.spawnBeam(level, spell, casterEye, casterEye.add(caster.getLookAngle().scale(effectiveRange * 0.65)),
                firstPulled == null ? -1 : firstPulled.getId());
        return successful;
    }
}
