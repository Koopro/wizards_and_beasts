package at.koopro.wizardsandbeasts.spell.beam;

import at.koopro.wizardsandbeasts.spell.core.*;

import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.network.spell.AvadaBlastS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.CrucioIntentFeedbackS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.SpellCastC2SPayload;
import at.koopro.wizardsandbeasts.network.spell.SpellImpactBurstS2CPayload;
import at.koopro.wizardsandbeasts.spell.lib.*;
import at.koopro.wizardsandbeasts.spell.learning.DarkStudy;
import at.koopro.wizardsandbeasts.spell.proficiency.*;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import at.koopro.wizardsandbeasts.skill.SkillSystemAPI;
import at.koopro.wizardsandbeasts.skill.SkillTreeId;
import at.koopro.wizardsandbeasts.spell.cast.BeamRay;
import at.koopro.wizardsandbeasts.spell.cast.BeamRayResolver;
import at.koopro.wizardsandbeasts.visual.beam.BeamVisualDefaults;
import at.koopro.wizardsandbeasts.visual.beam.BeamVisualService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import org.jspecify.annotations.Nullable;
import java.util.UUID;

/** Static spell-specific handlers for held wand-beam channels. */
final class WandBeamSpellHandlers {

    static final int LEVIOSA_EFFECT_INTERVAL_TICKS = 1;
    static final int LEVIOSA_TARGET_GRACE_MISS_TICKS = 7;
    static final int LEVIOSA_PARTICLE_COLOR = 0xFFB266FF;
    static final float LEVIOSA_MIN_DISTANCE = 2.0f;
    static final float LEVIOSA_MAX_DISTANCE = 24.0f;
    static final int AVADA_MIN_CHARGE_TICKS = 24;
    private static final double LEVIOSA_SPRING_STRENGTH = 0.45;
    private static final double LEVIOSA_MAX_SPEED = 0.9;
    private static final double LEVIOSA_MAX_SPEED_CHARGED = 1.15;
    private static final double LEVIOSA_SPRING_STRENGTH_CHARGED = 0.62;
    private static final double LEVIOSA_SLAM_MIN_SPEED = 0.55;
    private static final float LEVIOSA_SLAM_MAX_DAMAGE = 8.0f;
    private static final int LEVIOSA_SLAM_COOLDOWN_TICKS = 20;

    private WandBeamSpellHandlers() {}

    /**
     * A beam's impact burst, scaled by the beam's {@code impact_intensity} visual setting (Control Center → Visuals).
     * The burst is presentation only — particles and the camera kick riding on it — so the scale never touches what
     * the beam does; at 0 nothing is sent.
     */
    private static void beamImpact(ServerPlayer anchor, String spellId, Vec3 pos, SpellFamily family, int argb,
                                   int count, float spread) {
        beamImpact(anchor, spellId, pos, family, argb, count, spread, true);
    }

    /** @param shake false for the steady sparks of a held channel: a camera kick belongs to a hit, not to a hold */
    private static void beamImpact(ServerPlayer anchor, String spellId, Vec3 pos, SpellFamily family, int argb,
                                   int count, float spread, boolean shake) {
        net.minecraft.server.MinecraftServer server = anchor.level().getServer();
        int scaled = server == null ? count : BeamVisualService.impactCount(server, spellId, count);
        if (scaled > 0) {
            SpellImpactBurstS2CPayload.sendToTracking(anchor, pos, family, argb, scaled, spread, shake);
        }
    }

    /**
     * Held Leviosa sparks go out every fourth tick, four times the motes each: the same sparks a second on screen,
     * a quarter of the packets. They went every tick (audit 2026-11-15).
     */
    static final int LEVIOSA_SPARK_INTERVAL_TICKS = 4;

    static void handleAguamentiChannel(ServerLevel level, ServerPlayer player, Spell spell,
                                       WandBeamSession s, float maxReach) {
        Vec3 start = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        boolean focused = player.isShiftKeyDown();
        Vec3 end = start.add(look.scale(maxReach));
        // Ignore crops and placed water. Clip the pressure jet to the same wall as the visible beam.
        BlockHitResult blockHit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        if (s.beamTicks % 4 == 0) {
            double reach = Math.min(8.0, start.distanceTo(blockHit.getLocation()));
            Vec3 jetEnd = start.add(look.scale(reach));
            AABB jetBox = new AABB(start, jetEnd).inflate(.35);
            int ticks = ElementalReactions.soakTicks(ProficiencyScaler.getProfileForPlayer(player,
                    ProficiencyScaler.spellKey(spell.getId())).durationMult());
            boolean fresh = false;
            for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, jetBox,
                    e -> e != player && e.isAlive() && !e.isSpectator())) {
                // A diagonal bounding box alone also caught bystanders nowhere near the stream.
                var body = le.getBoundingBox().inflate(.3);
                if (!body.contains(start) && body.clip(start, jetEnd).isEmpty()) continue;
                if (!player.hasLineOfSight(le)) continue;
                fresh |= ElementalReactions.soak(level, le, ticks);
                le.clearFire();
                s.acted = true;
                if (!focused) {
                    SpellHelper.applyKnockback(le, look, .55f);
                    le.hurtMarked = true;
                    if (le.fireImmune()) le.hurt(level.damageSources().indirectMagic(player, player), 2.0f);
                }
            }
            if (fresh) {
                recordBeamProficiencyHit(player, spell.getId(), s, 20);
                ElementalReactions.announceSoak(player);
            }
        }
        if (focused) {
            // Candles have an outline but no collider. Do not let the outline of a crop block irrigation.
            var outline = level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE,
                    ClipContext.Fluid.NONE, player));
            s.resetWaterAim();
            if (outline.getType() == HitResult.Type.BLOCK
                    && (FocusedCasting.douse(level, player, outline.getBlockPos())
                    || FocusedCasting.douse(level, player, outline.getBlockPos().relative(outline.getDirection())))) {
                recordBeamProficiencyHit(player, spell.getId(), s, 20);
                return;
            }
        }
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            var hit = blockHit.getBlockPos();
            if (!player.mayBuild() || !level.mayInteract(player, hit)) {
                s.resetWaterAim();
                return;
            }
            var result = AguamentiHelper.water(level, player, hit, spell);
            if (result != AguamentiHelper.Watering.MISSED) {
                if (result == AguamentiHelper.Watering.WATERED) {
                    recordBeamProficiencyHit(player, spell.getId(), s, 20);
                }
                s.resetWaterAim();
                return;
            }
        }
        if (focused) return;
        BlockPos waterAim = AguamentiHelper.aguamentiResolveSourceWaterAim(level, blockHit, player.getBoundingBox());
        if (waterAim == null || !level.mayInteract(player, waterAim)) {
            s.resetWaterAim();
            return;
        }
        if (s.aguamentiWaterAim == null || !s.aguamentiWaterAim.equals(waterAim)) {
            s.aguamentiWaterAim = waterAim;
            s.aguamentiWaterHold = 1;
        } else {
            s.aguamentiWaterHold++;
        }
        if (AguamentiHelper.aguamentiTryPlaceSourceAfterHold(level, spell, waterAim, s.aguamentiWaterHold)) {
            recordBeamProficiencyHit(player, spell.getId(), s, 40);
        }
        if (s.beamTicks % 10 == 1) {
            // Where the jet lands: the client splashes and wets the spot.
            at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.send(level, spell.getId(),
                    at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.Stage.CHANNEL,
                    waterAim.getCenter(), Vec3.ZERO, player.getId());
        }
        if (s.beamTicks % 3 == 0) {
            Vec3 c = waterAim.getCenter();
            beamImpact(player, spell.getId(), c, SpellFamilies.of(spell), spell.getColor(), 5, 0.12f, false);
        }
    }

    static void clearSessionEffects(ServerPlayer player, WandBeamSession s) {
        UUID casterId = player.getUUID();
        releaseCrucioTarget(player, s, casterId);
        // A drop, never a throw. Every end of a hold lands here — letting go of the button, but also a
        // spell switch, death, logout and a dimension change — and this used to fling the target along
        // the caster's aim on all of them, so nothing lifted could ever simply be put down.
        releaseLeviosaTarget(player, s, casterId, false);
    }

    /**
     * Throws this caster's Leviosa target along their aim, and lifts nothing more for the rest of the hold.
     *
     * <p>The throw is its own input — the attack key during the hold, sent as
     * {@code SpellLeviosaThrowC2SPayload} — rather than a side effect of letting go.
     *
     * @return whether anything was held to throw
     */
    static boolean throwLeviosaTarget(ServerPlayer caster, WandBeamSession s) {
        if (s.lastLeviosaTarget == null) {
            return false;
        }
        releaseLeviosaTarget(caster, s, caster.getUUID(), true);
        s.leviosaThrown = true;
        return true;
    }

    /** Strips this caster's Crucio effects from its held target and drops the claim, if any. */
    private static void releaseCrucioTarget(ServerPlayer caster, WandBeamSession s, UUID casterId) {
        if (s.lastCrucioTarget == null) {
            return;
        }
        LivingEntity prev = findLivingInLevel(caster, s.lastCrucioTarget);
        if (prev != null) {
            stripCrucioEffects(prev);
        }
        BeamTargetClaims.release(s.lastCrucioTarget, casterId);
        s.lastCrucioTarget = null;
    }

    /** Restores this caster's Leviosa target's gravity and drops the claim, if any. */
    private static void releaseLeviosaTarget(ServerPlayer caster, WandBeamSession s, UUID casterId, boolean fling) {
        if (s.lastLeviosaTarget == null) {
            return;
        }
        Entity prev = findEntityInLevel(caster, s.lastLeviosaTarget);
        if (prev != null) {
            clearLeviosaEffects(prev, s.lastLeviosaHadNoGravity);
            if (fling) {
                // A throw: the held object/mob leaves along the caster's aim. Only throwLeviosaTarget asks for one.
                Vec3 dir = caster.getLookAngle();
                double force = 1.6;
                prev.setDeltaMovement(dir.x * force, dir.y * force + 0.2, dir.z * force);
                prev.hurtMarked = true;
                prev.fallDistance = 0f;
                beamImpact(caster, BeamVisualDefaults.LEVIOSA, prev.getBoundingBox().getCenter(),
                        SpellFamily.ARCANE, LEVIOSA_PARTICLE_COLOR, 8, 0.2f);
            }
        }
        BeamTargetClaims.release(s.lastLeviosaTarget, casterId);
        s.lastLeviosaTarget = null;
        s.lastLeviosaHadNoGravity = null;
    }

    static void handleAvada(ServerLevel level, ServerPlayer caster, String spellId,
                            @Nullable LivingEntity target, WandBeamSession s) {
        // Same gate as handleCrucioChannel/ImperioServerLogic — the lethal path must not
        // outlive the DARK_ARTS module switch.
        if (!ModuleManager.isEnabled(Module.DARK_ARTS)) {
            return;
        }
        if (s.avadaConsumed || target == null) return;
        if (s.beamTicks < AVADA_MIN_CHARGE_TICKS) {
            // Longer, louder wind-up so the curse is dodgeable: gathering green light on the target
            // every other tick telegraphs the kill, and breaking line of sight (checked below) cancels it.
            if (s.beamTicks % 2 == 0) {
                beamImpact(caster, spellId, target.getBoundingBox().getCenter(),
                        SpellFamily.DARK, 0xFF00FF00, 8, 0.14f);
            }
            return;
        }
        BlockHitResult los = level.clip(new ClipContext(
                caster.getEyePosition(),
                target.getBoundingBox().getCenter(),
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                caster));
        if (los.getType() != HitResult.Type.MISS) {
            return;
        }
        // Unblockable, but not unstoppable: a body that steps into the jet takes it (AvadaInterposition has the
        // ruling). An interposer spends the curse whether or not it dies — a phoenix bursts into flame and is
        // reborn, as Fawkes was.
        LivingEntity struck = AvadaInterposition.struck(caster, target);
        boolean interposed = struck != target;
        if (struck instanceof ServerPlayer victim
                && Boolean.TRUE.equals(victim.getData(ModAttachments.LOVE_PROTECTION.get()))) {
            return;
        }
        struck.invulnerableTime = 0;
        Spell curse = Spells.byId(spellId);
        boolean meant = curse == null || DarkStudy.studied(caster, curse);
        struck.hurt(level.damageSources().playerAttack(caster),
                meant ? 1_000_000f : DarkStudy.UNSTUDIED_KILLING_CURSE_DAMAGE);
        // A curse without the study behind it is spent on whoever it struck, dead or not.
        if (meant && !interposed && struck.isAlive()) {
            return;
        }
        level.playSound(null, struck.blockPosition(), ModSounds.SPELL_IMPACT_AVADA.get(), SoundSource.PLAYERS,
                0.85f, 0.94f + level.random.nextFloat() * 0.08f);
        s.avadaConsumed = true;
        recordBeamProficiencyHit(caster, spellId, s, 1);
        AvadaBlastS2CPayload.sendToTracking(caster, caster.getEyePosition(), struck.getBoundingBox().getCenter());
        // Spends this hold's single release token, so the client's own release for the same hold —
        // whenever the player actually lets go — is refused as a duplicate instead of casting again.
        // This used to be backed up by a fifteen-tick ignore window, which ate a genuine re-press
        // inside it and let a late duplicate through outside it.
        SpellCastC2SPayload.completeServerDrivenWandCastRelease(caster);
        caster.releaseUsingItem();
    }

    static void handleCrucioChannel(ServerPlayer caster, Spell spell,
                                    @Nullable LivingEntity target, WandBeamSession s, int channelEffectInterval) {
        if (!ModuleManager.isEnabled(Module.DARK_ARTS)) {
            return;
        }
        UUID casterId = caster.getUUID();
        if (target == null) {
            releaseCrucioTarget(caster, s, casterId);
            s.crucioHoldTicks = 0;
            return;
        }

        UUID tid = target.getUUID();
        if (s.lastCrucioTarget != null && !s.lastCrucioTarget.equals(tid)) {
            releaseCrucioTarget(caster, s, casterId);
            s.crucioHoldTicks = 0;
        }

        // Another wizard already holds this target under their beam: a second Crucio is contested and
        // applies nothing, so neither caster's cleanup can strip the other's active curse.
        if (!BeamTargetClaims.claim(tid, casterId)) {
            return;
        }

        boolean newVictim = !tid.equals(s.lastCrucioTarget);
        s.lastCrucioTarget = tid;
        s.crucioHoldTicks++;
        if (newVictim) {
            // Once per victim per hold: the curse is used on someone the moment it holds them.
            at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace.onUnforgivableUse(
                    caster, spell.getId(), spell.getCategory(), target);
        }
        // The curse's look on its victim (creep, smoke, wand smoke) is the client's; it is told twice a second.
        if (s.crucioHoldTicks % 10 == 1 && caster.level() instanceof ServerLevel cueLevel) {
            at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.send(cueLevel, spell.getId(),
                    at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.Stage.CHANNEL, target.position(), Vec3.ZERO, caster.getId());
        }
        int effectInterval = Math.max(1, (int) (channelEffectInterval / Math.max(0.5f, crucioIntentMultiplier(caster, spell))));
        if (s.beamTicks % effectInterval == 0) {
            float intent = crucioIntentMultiplier(caster, spell);
            PacketDistributor.sendToPlayer(caster, new CrucioIntentFeedbackS2CPayload(intent));
            // Charged per effect tick and scaled by intent, which is the whole price of the curse:
            // holding it on one victim is what the Cruciatus is, so a flat charge at cast was both a
            // double bill and a contradiction of crucioHoldTicks below. Through the toll so the
            // vocation scaling, the clamp and the sheet's mirrored attribute stay in step.
            at.koopro.wizardsandbeasts.corruption.UnforgivableToll.charge(caster, 5.0f * intent);
            target.removeEffect(MobEffects.WITHER);
            target.removeEffect(MobEffects.SLOWNESS);
            // F2: CRUCIATUS_PAIN now rides crucio.json's tick-cadence apply_effect component
            // (WandBeamChannelLogic.runChannelEffects). This tail keeps the unexpressible bits:
            // intent feedback, corruption accrual, legacy-effect cleanup, ramp damage below.
            recordBeamProficiencyHit(caster, spell.getId(), s, 20);
        }
        // Escalating agony: both the ramp damage and the pain intensity climb the longer the curse
        // holds ONE victim (crucioHoldTicks resets when the beam moves to a new target).
        if (s.crucioHoldTicks >= 30 && s.crucioHoldTicks % 20 == 0) {
            float intent = crucioIntentMultiplier(caster, spell);
            float rampDamage = Math.min(2.5f, 0.4f + (s.crucioHoldTicks / 80f)) * intent
                    * WandBeamChannelLogic.wandDamage(caster, spell, (ServerLevel) caster.level());
            // Same attribution fix as the Aguamenti jet: the curse belongs to whoever is holding it,
            // which is what lets a Shield Charm stand in front of it. The Cruciatus *pain* rides an
            // effect component and is deliberately untouched — a ward never stopped that.
            target.hurt(caster.level().damageSources().indirectMagic(caster, caster), rampDamage);
            int painAmp = Math.min(3, s.crucioHoldTicks / 40);
            if (painAmp > 0) {
                target.addEffect(new MobEffectInstance(ModEffects.CRUCIATUS_PAIN, 40, painAmp, false, false, true));
            }
            recordBeamProficiencyHit(caster, spell.getId(), s, 20);
        }
    }

    private static float crucioIntentMultiplier(ServerPlayer caster, Spell spell) {
        float baseIntent = 0.3f;
        float corruption = caster.getData(ModAttachments.DARK_CORRUPTION.get()) / 100.0f * 0.5f;
        float prof = spell.getProficiencyScalar(caster) * 0.4f;
        float darkArtsNodes = SkillSystemAPI.countUnlockedSkillsInTree(caster, SkillTreeId.DARK_ARTS) / 6.0f * 0.3f;
        return Mth.clamp((baseIntent + corruption + prof + darkArtsNodes) * DarkStudy.power(caster, spell), 0.1f, 1.5f);
    }

    static void handleLeviosaChannel(ServerPlayer caster, String spellId, @Nullable Entity target,
                                     WandBeamSession s, float maxReach) {
        UUID casterId = caster.getUUID();
        if (target == null) {
            s.leviosaMissTicks++;
            if (s.leviosaMissTicks <= LEVIOSA_TARGET_GRACE_MISS_TICKS) {
                return;
            }
            releaseLeviosaTarget(caster, s, casterId, false);
            return;
        }
        s.leviosaMissTicks = 0;

        UUID tid = target.getUUID();
        if (s.lastLeviosaTarget != null && !s.lastLeviosaTarget.equals(tid)) {
            releaseLeviosaTarget(caster, s, casterId, false);
        }

        // Another wizard already holds this target: don't fight over its velocity (last-tick-wins tug).
        if (!BeamTargetClaims.claim(tid, casterId)) {
            return;
        }

        if (!tid.equals(s.lastLeviosaTarget)) {
            s.lastLeviosaHadNoGravity = target.isNoGravity();
            float dist = (float) caster.getEyePosition().distanceTo(target.getBoundingBox().getCenter());
            s.leviosaHoldDistance = Mth.clamp(dist, LEVIOSA_MIN_DISTANCE, Math.min(maxReach, LEVIOSA_MAX_DISTANCE));
        }
        s.lastLeviosaTarget = tid;
        if (s.beamTicks % LEVIOSA_EFFECT_INTERVAL_TICKS == 0) {
            applyLeviosaEffects(caster, target, s, maxReach);
            recordBeamProficiencyHit(caster, spellId, s, 20);
        }
    }

    static void recordBeamProficiencyHit(ServerPlayer player, String spellId, WandBeamSession s, int minIntervalTicks) {
        s.acted = true;
        int interval = Math.max(1, minIntervalTicks);
        if (s.beamTicks - s.lastProficiencyHitTick < interval) {
            return;
        }
        // Spaced on the world clock as well as the hold's own: a new hold starts a fresh session whose
        // first hit used to count at once, so letting go and pressing again practised a beam every click.
        long now = player.level().getGameTime();
        java.util.Map<String, Long> last = LAST_BEAM_PRACTICE.computeIfAbsent(player.getUUID(),
                u -> new java.util.HashMap<>());
        Long previous = last.get(spellId);
        if (previous != null && now - previous < interval && now >= previous) {
            return;
        }
        s.lastProficiencyHitTick = s.beamTicks;
        last.put(spellId, now);
        SpellProficiencyTracker.recordSuccessfulHit(player, spellId);
    }

    /** World time each beam spell last counted as practice, per player, across holds. */
    private static final at.koopro.wizardsandbeasts.util.PlayerScopedState<java.util.Map<String, Long>> LAST_BEAM_PRACTICE =
            at.koopro.wizardsandbeasts.util.PlayerScopedState.create("wand-beam-last-practice");

    @Nullable
    static LivingEntity findLivingInLevel(ServerPlayer player, UUID id) {
        Entity e = findEntityInLevel(player, id);
        return e instanceof LivingEntity le ? le : null;
    }

    @Nullable
    static Entity findEntityInLevel(ServerPlayer player, UUID id) {
        if (!(player.level() instanceof ServerLevel sl)) return null;
        return sl.getEntity(id);
    }

    @Nullable
    static Entity findLeviosaTargetAlongCrosshair(ServerPlayer caster, float maxRange, boolean allowBlockLift) {
        if (maxRange <= 0f) return null;
        BeamRay ray = BeamRayResolver.resolve(caster, 1.0f, maxRange, BeamRayResolver.LEVIOSA_FILTER);
        if (ray.hit() instanceof net.minecraft.world.phys.EntityHitResult ehr) {
            Entity hit = ehr.getEntity();
            return isValidLeviosaTarget(caster, hit) ? hit : null;
        }
        // Only convert a block into a liftable entity on a genuine re-acquire (no target already
        // held) -- otherwise a periodic freshness rescan that briefly clips a wall behind an
        // already-held mob would rip that wall block out and hijack the target away from it.
        if (allowBlockLift && ray.hit() instanceof BlockHitResult bhr && bhr.getType() == HitResult.Type.BLOCK
                && caster.level() instanceof ServerLevel level) {
            BlockPos pos = bhr.getBlockPos();
            BlockState state = level.getBlockState(pos);
            if (isLiftableBlock(level, pos, state)) {
                return FallingBlockEntity.fall(level, pos, state);
            }
        }
        return null;
    }

    static boolean isValidLeviosaTarget(ServerPlayer caster, Entity entity) {
        if (entity == null || entity == caster) return false;
        if (entity instanceof ItemEntity || entity instanceof FallingBlockEntity) return true;
        return entity.isPickable()
                && (entity instanceof LivingEntity
                || entity instanceof ArmorStand);
    }

    private static boolean isLiftableBlock(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.isAir()
                && state.getFluidState().isEmpty()
                && state.getDestroySpeed(level, pos) >= 0
                && !state.hasBlockEntity();
    }

    /** The scan interval in effect: the setting, shifted by the performance profile. */
    public static int getTargetScanIntervalTicks() {
        return switch (Config.perfProfile) {
            case LOW -> Math.max(2, Config.beamTargetScanIntervalTicks + 2);
            case HIGH -> Math.max(1, Config.beamTargetScanIntervalTicks - 1);
            case MEDIUM -> Math.max(1, Config.beamTargetScanIntervalTicks);
        };
    }

    /** The effect interval in effect: the setting, shifted by the performance profile. */
    public static int getChannelEffectIntervalTicks() {
        return switch (Config.perfProfile) {
            case LOW -> Math.max(2, Config.beamChannelEffectIntervalTicks + 2);
            case HIGH -> Math.max(1, Config.beamChannelEffectIntervalTicks - 1);
            case MEDIUM -> Math.max(1, Config.beamChannelEffectIntervalTicks);
        };
    }

    private static void applyLeviosaEffects(ServerPlayer caster, Entity target, WandBeamSession s, float maxReach) {
        if (!(caster.level() instanceof ServerLevel level)) return;

        // Check fallout from the velocity we commanded last tick before we overwrite it below.
        applyLeviosaSlamDamageIfColliding(level, target, s);

        float allowedMax = Mth.clamp(maxReach, LEVIOSA_MIN_DISTANCE, LEVIOSA_MAX_DISTANCE);
        s.leviosaHoldDistance = Mth.clamp(s.leviosaHoldDistance, LEVIOSA_MIN_DISTANCE, allowedMax);
        Vec3 eye = caster.getEyePosition();
        Vec3 look = caster.getLookAngle();
        Vec3 wantedAnchor = eye.add(look.scale(s.leviosaHoldDistance));

        // Don't command the target into solid geometry: clamp the anchor to just short of any
        // block in the way, otherwise the spring re-pushes into the wall every tick (stutter loop).
        BlockHitResult wallHit = level.clip(new ClipContext(eye, wantedAnchor,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        Vec3 anchor = wallHit.getType() == HitResult.Type.BLOCK
                ? eye.add(look.scale(Math.max(LEVIOSA_MIN_DISTANCE, eye.distanceTo(wallHit.getLocation()) - 0.5)))
                : wantedAnchor;

        Vec3 currentCenter = target.getBoundingBox().getCenter();
        Vec3 deltaToAnchor = anchor.subtract(currentCenter);
        double holdFactor = Mth.clamp(s.beamTicks / 80.0, 0.0, 1.0);
        double spring = Mth.lerp(holdFactor, LEVIOSA_SPRING_STRENGTH, LEVIOSA_SPRING_STRENGTH_CHARGED);
        double speedCap = Mth.lerp(holdFactor, LEVIOSA_MAX_SPEED, LEVIOSA_MAX_SPEED_CHARGED);
        Vec3 desiredVelocity = deltaToAnchor.scale(spring);
        if (desiredVelocity.lengthSqr() > (speedCap * speedCap)) {
            desiredVelocity = desiredVelocity.normalize().scale(speedCap);
        }
        // Blend with current motion to reduce jitter near walls while still feeling responsive.
        Vec3 blendedVelocity = target.getDeltaMovement().scale(0.25).add(desiredVelocity.scale(0.75));

        if (target instanceof Mob mob) {
            // Stop the mob's own pathfinding/moveControl from fighting the spring pull.
            mob.getNavigation().stop();
            mob.setJumping(false);
        }
        if (target instanceof FallingBlockEntity fbe) {
            // Vanilla auto-discards (drops as an item) after 600 airborne ticks regardless of
            // position; a long Leviosa hold must not trip that safety timeout.
            fbe.time = 0;
        }

        target.setDeltaMovement(blendedVelocity);
        target.setNoGravity(true);
        target.setOnGround(false);
        target.hurtMarked = true;
        target.fallDistance = 0f;
        s.leviosaLastCommandedSpeed = (float) blendedVelocity.length();

        if (s.beamTicks % 10 == 1 && caster.level() instanceof ServerLevel cueLevel) {
            at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.send(cueLevel, "wingardium_leviosa",
                    at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.Stage.CHANNEL,
                    target.position(), Vec3.ZERO, target.getId());
        }
        if (s.beamTicks % LEVIOSA_SPARK_INTERVAL_TICKS == 0) {
            beamImpact(caster, BeamVisualDefaults.LEVIOSA, target.getBoundingBox().getCenter(),
                    SpellFamily.ARCANE, LEVIOSA_PARTICLE_COLOR, 6 * LEVIOSA_SPARK_INTERVAL_TICKS, 0.18f, false);
        }
    }

    /** Mirrors {@code BroomImpacts.calculateImpactSeverity}: speed ratio against a wall/ground hit becomes damage. */
    private static void applyLeviosaSlamDamageIfColliding(ServerLevel level, Entity target, WandBeamSession s) {
        if (!(target instanceof LivingEntity living)) return;
        if (!(target.horizontalCollision || target.verticalCollision)) return;
        if (s.leviosaLastCommandedSpeed < LEVIOSA_SLAM_MIN_SPEED) return;
        if (s.beamTicks - s.lastLeviosaSlamTick < LEVIOSA_SLAM_COOLDOWN_TICKS) return;

        s.lastLeviosaSlamTick = s.beamTicks;
        float severity = Mth.clamp((float) (s.leviosaLastCommandedSpeed / LEVIOSA_MAX_SPEED_CHARGED), 0f, 1f);
        living.hurtServer(level, level.damageSources().flyIntoWall(), severity * LEVIOSA_SLAM_MAX_DAMAGE);
    }

    static void clearLeviosaEffects(Entity target, @Nullable Boolean hadNoGravityBeforeChannel) {
        target.setNoGravity(Boolean.TRUE.equals(hadNoGravityBeforeChannel));
    }

    static void stripCrucioEffects(LivingEntity entity) {
        entity.removeEffect(MobEffects.WITHER);
        entity.removeEffect(MobEffects.SLOWNESS);
        entity.removeEffect(ModEffects.CRUCIATUS_PAIN);
        entity.removeEffect(ModEffects.CRUCIO_SANITY_DRAIN);
    }
}
