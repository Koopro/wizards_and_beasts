package at.koopro.wizardsandbeasts.entity.spell;

import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.creature.LethalGazeBossResistance;
import at.koopro.wizardsandbeasts.spell.clash.SpellClashRules;
import at.koopro.wizardsandbeasts.spell.core.SpellIds;
import at.koopro.wizardsandbeasts.spell.expelliarmus.ExpelliarmusDisarmHandler;
import at.koopro.wizardsandbeasts.event.spell.SpellCombatControlHandler;
import at.koopro.wizardsandbeasts.network.spell.SpellImpactBurstS2CPayload;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.registry.ModParticles;
import at.koopro.wizardsandbeasts.spell.def.SpellVfx;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.proficiency.SpellProficiencyTracker;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import at.koopro.wizardsandbeasts.spell.lib.SpellHelper;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectContext;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectRunner;
import at.koopro.wizardsandbeasts.spell.core.SpellProperties;
import at.koopro.wizardsandbeasts.spell.proficiency.SpellScalingProfile;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import at.koopro.wizardsandbeasts.entity.wizard.DuellingWizardEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;
import java.util.List;
import java.util.UUID;

public class SpellProjectileEntity extends ThrowableProjectile {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final int BASE_PARTICLE_RATE = 1;
    /**
     * The farthest any bolt moves in one tick, in blocks, which is how far past a meeting point the
     * other bolt of a clash can already be. The fastest authored bolt is 1.8; mastery scales speed by
     * up to 1.3 and a full Flipendo charge doubles it.
     */
    private static final double MAX_BOLT_STEP = 5.0;

    private static final EntityDataAccessor<String> DATA_SPELL_ID =
            SynchedEntityData.defineId(SpellProjectileEntity.class, EntityDataSerializers.STRING);

    private String spellId = "";
    private Spell cachedSpell;
    private UUID casterUuid;
    private SpellScalingProfile scalingProfile = SpellScalingProfile.DEFAULT;
    /** Composed damage multiplier from the cast that fired this. 1.0 = untouched base damage. */
    private float damageMultiplier = 1.0f;
    /** The server tick this bolt last moved in; see {@link #trySpellClash}. Never saved. */
    private long movedAtGameTime = Long.MIN_VALUE;
    /** A winner's spell leaving a won clash. It has fought already, so it locks with nothing. Never saved. */
    private boolean fromClash;
    /** Sent back by a shield: whoever's shield it was has not practised this spell. Never saved. */
    private boolean turnedBack;

    public SpellProjectileEntity(EntityType<? extends ThrowableProjectile> type, Level level) {
        super(type, level);
    }

    public SpellProjectileEntity(Level level, LivingEntity shooter, String spellId) {
        super(ModEntities.SPELL_PROJECTILE.get(), level);
        this.spellId = spellId;
        this.entityData.set(DATA_SPELL_ID, spellId);
        this.cachedSpell = Spells.byId(spellId);
        this.casterUuid = shooter.getUUID();
        setPos(shooter.getX(), shooter.getEyeY() - 0.1, shooter.getZ());
        setOwner(shooter);
    }

    /**
     * Where a client first drew this bolt, for the look of its first blocks only.
     *
     * @param seen whether that was the launch itself; a bolt that flies into view has no launch to show
     */
    public record Launch(Vec3 from, boolean seen) {

        /** Blocks from the launch to {@code at}; far, for a bolt whose launch was not seen. */
        public double way(Vec3 at) {
            return seen ? from.distanceTo(at) : Double.MAX_VALUE;
        }
    }

    private @Nullable Launch launch;

    /** Client only. The launch, noted by the first call; a bolt turned round by a shield is not launched again. */
    public Launch launch(Vec3 drawnAt) {
        if (launch == null) {
            Entity shooter = getOwner();
            launch = new Launch(drawnAt, tickCount <= 2 && shooter != null
                    && shooter.getEyePosition().distanceToSqr(drawnAt) < 4.0);
        } else if (launch.seen() && launch.from().distanceToSqr(drawnAt) > 64.0) {
            launch = new Launch(launch.from(), false);
        }
        return launch;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SPELL_ID, "");
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (level().isClientSide()) return;

        Entity hit = result.getEntity();
        if (cachedSpell == null) { discard(); return; }
        if (casterUuid != null && hit.getUUID().equals(casterUuid)) {
            discard();
            return;
        }

        // A Shield Charm on the target eats the bolt here, before any of its effects run. The
        // shield's own swept interception catches most bolts at its wall, but not one that reaches
        // a body in the same tick it crosses, and not one fired from inside a dome — and a hit that
        // only had its *damage* cancelled downstream would still have disarmed, stunned or cursed
        // the person the charm is protecting.
        if (hit instanceof LivingEntity warded && level() instanceof ServerLevel wardLevel
                && at.koopro.wizardsandbeasts.spell.protego.ProtegoWardManager
                        .interceptSpellHit(wardLevel, this, warded)) {
            discard();
            return;
        }
        if (hit instanceof LivingEntity inked
                && at.koopro.wizardsandbeasts.knockturn.InkWard.fizzles(inked, getOwner(), cachedSpell)) {
            discard();
            return;
        }

        SpellProperties props = cachedSpell.getProperties();

        // Damage = base * the multiplier the cast composed, handed over at spawn.
        //
        // This used to call getDamageForCaster on impact, which recomputes from the player and so
        // knows only proficiency, the skill web and the wand — every other channel the cast built
        // (wand corruption, allegiance, dark corruption, vocation, Niffler happiness, player stats)
        // was silently dropped for every projectile spell. It then multiplied the proficiency
        // scaling profile on top, counting proficiency a second time.
        Entity owner = getOwner();
        float damage = cachedSpell.getBaseDamage() * damageMultiplier;
        // A lethal-gaze boss (the basilisk) resists the Killing Curse down to fixed damage rather
        // than its default near-instant-kill damage — see LethalGazeBossResistance.
        if (SpellIds.matches(cachedSpell.getId(), "avada_kedavra")) {
            damage = LethalGazeBossResistance.resolveAvadaKedavraDamage(damage, LethalGazeBossResistance.isBossTarget(hit));
        }
        if (damage > 0 && hit instanceof LivingEntity living) {
            at.koopro.wizardsandbeasts.chamber.ChamberEvents.spellStruck(living, owner);
            if (owner instanceof DuellingWizardEntity duellist) {
                damage = duellist.temper(living, damage);
            }
            // Duels name who struck, so whoever is hit knows whom to answer.
            boolean duel = owner instanceof DuellingWizardEntity || hit instanceof DuellingWizardEntity;
            if (damage > 0) {
                living.hurt(duel ? level().damageSources().indirectMagic(this, owner)
                        : level().damageSources().magic(), damage);
            }
        }
        if (hit instanceof DuellingWizardEntity struckWizard && owner instanceof LivingEntity by) {
            struckWizard.struckBy(by);
        }
        // An Unforgivable bolt is judged by whom it struck (MinistryTrace.onUnforgivableUse, CANON_AUDIT C-2).
        if (hit instanceof LivingEntity struck && owner instanceof ServerPlayer castBy
                && at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace.isUnforgivable(
                        cachedSpell.getId(), cachedSpell.getCategory())) {
            at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace.onUnforgivableUse(
                    castBy, cachedSpell.getId(), cachedSpell.getCategory(), struck);
        }

        // A magic-resistant hide (a troll, a Graphorn, the basilisk, a half-giant) lets the bolt's force through
        // but not its enchantment until enough spells land on it at once — see MagicResistance. Asked once per
        // bolt, before any of the enchantment runs.
        boolean takesHold = !(hit instanceof LivingEntity body)
                || at.koopro.wizardsandbeasts.spell.resistance.MagicResistance.takesHold(
                        cachedSpell, body, owner instanceof LivingEntity livingOwner ? livingOwner : null);
        if (props != null && hit instanceof LivingEntity living && takesHold) {
            cachedSpell.applyTargetEffects(living, scalingProfile.durationMult());

            // Data-driven effect components (Step 3): run the spell's authored effect list against the
            // hit target. No-op for spells without an effects list (all Java spells today).
            if (owner instanceof LivingEntity caster
                    && (caster instanceof ServerPlayer || caster instanceof DuellingWizardEntity)
                    && level() instanceof ServerLevel effectLevel) {
                SpellEffectRunner.run(cachedSpell, SpellEffectContext.ofTarget(caster, living, effectLevel)
                        .withScaling(scalingProfile.damageMult(), scalingProfile.durationMult(),
                                scalingProfile.controlMult()));
            }

            // Disarm (Expelliarmus) — already a no-op against the basilisk today (it's never equipped
            // and expelliarmus.json sets no damage/knockback), but guarded explicitly so a future
            // equipment change to beasts can't silently regress a lethal-gaze boss's canon immunity.
            if (props.disarms() && !LethalGazeBossResistance.isBossTarget(living)) {
                ServerLevel projectileLevel = (ServerLevel) level();
                if (SpellIds.matches(cachedSpell.getId(), "expelliarmus")
                        && owner instanceof ServerPlayer attacker) {
                    ExpelliarmusDisarmHandler.apply(projectileLevel, living, attacker, cachedSpell.getProficiencyScalar(attacker));
                } else {
                    SpellCombatControlHandler.applyExpelliarmusDisarm(
                            projectileLevel, living, owner instanceof ServerPlayer player ? player : null);
                }
                BlockPos pk = BlockPos.containing(living.position());
                projectileLevel.playSound(null, pk, ModSounds.SPELL_IMPACT_EXPELLIARMUS.get(),
                        SoundSource.PLAYERS, 0.48f, 1.0f + projectileLevel.random.nextFloat() * 0.14f);
            }

            if (props.stuns()) {
                ServerLevel projectileLevel = (ServerLevel) level();
                SpellCombatControlHandler.applyStupefyStun(living);
                projectileLevel.playSound(null, BlockPos.containing(living.position()), ModSounds.SPELL_IMPACT_STUPEFY.get(),
                        SoundSource.PLAYERS, 0.42f, 1.03f + projectileLevel.random.nextFloat() * 0.08f);
            }
        }
        // Conjured fire is force, not enchantment: a hide does not keep it off.
        if (props != null && props.ignites() && hit instanceof LivingEntity burning) {
            SpellHelper.ignite(burning, props.getIgniteDurationSeconds());
        }

        if (level() instanceof ServerLevel && cachedSpell != null) {
            // The spell's authored impact (vfx.impact / impactCount), not its family: Confringo bursts in embers,
            // Stupefy in sparks. Until 2026-11-12 every bolt burst in arcane motes whatever it authored.
            var vfx = cachedSpell.vfx();
            SpellImpactBurstS2CPayload.sendToTracking(this, hit.getBoundingBox().getCenter(),
                    vfx.impact().particleFamily(), cachedSpell.getColor(), Math.max(1, vfx.impactCount()), 0.35f);
            Vec3 back = getDeltaMovement().lengthSqr() > 1.0e-6 ? getDeltaMovement().normalize().reverse() : Vec3.ZERO;
            at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.send((ServerLevel) level(), cachedSpell.getId(),
                    at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.Stage.HIT_ENTITY, hit.getBoundingBox().getCenter(), back,
                    getOwner() != null ? getOwner().getId() : -1);
            at.koopro.wizardsandbeasts.spell.lib.SpellHitAudio.impact((ServerLevel) level(), cachedSpell,
                    hit.getBoundingBox().getCenter(), 1.0f);
            at.koopro.wizardsandbeasts.spell.lib.SpellHitAudio.confirm(owner, hit);
        }

        if (owner instanceof ServerPlayer player && !turnedBack) {
            SpellProficiencyTracker.recordSuccessfulHit(player, cachedSpell.getId());
        }

        if (props != null && props.getKnockbackStrength() != 0) {
            float baseKnockback = cachedSpell.getBaseKnockback() != 0.0f ? cachedSpell.getBaseKnockback() : props.getKnockbackStrength();
            SpellHelper.applyKnockback(hit, getDeltaMovement(), baseKnockback * scalingProfile.controlMult());
        }

        // Direct hit already applied spell damage; skip center explosion on living targets to avoid double-dip.
        if (props != null && props.explodes() && !(hit instanceof LivingEntity)) {
            SpellHelper.createExplosion(level(), null, hit.position(),
                    props.getExplosionPower(), props.explosionBreaksBlocks());
        }

        discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!level().isClientSide()) {
            boolean successfulHit = false;
            if (getOwner() instanceof DuellingWizardEntity) {
                duellistHitBlock(result);
            } else if (cachedSpell != null && cachedSpell.getProperties() != null && cachedSpell.getProperties().explodes()) {
                SpellProperties props = cachedSpell.getProperties();
                if (level() instanceof ServerLevel serverLevel && isConfringo(cachedSpell.getId())) {
                    SpellHelper.applyConfringoBlockImpact(serverLevel, result, cachedSpell,
                            props.getExplosionPower(), props.explosionBreaksBlocks());
                } else {
                    SpellHelper.createExplosion(level(), null,
                            net.minecraft.world.phys.Vec3.atCenterOf(result.getBlockPos()),
                            props.getExplosionPower(), props.explosionBreaksBlocks());
                }
                if (level() instanceof ServerLevel cueLevel) {
                    var face = result.getDirection();
                    at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.send(cueLevel, cachedSpell.getId(),
                            at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.Stage.HIT_BLOCK, result.getLocation(),
                            new Vec3(face.getStepX(), face.getStepY(), face.getStepZ()),
                            getOwner() != null ? getOwner().getId() : -1);
                }
                successfulHit = true;
            } else if (level() instanceof ServerLevel serverLevel) {
                if (cachedSpell != null && cachedSpell.getProperties() != null
                        && cachedSpell.getProperties().ignites()) {
                    SpellHelper.tryIgniteAdjacentToBlockHit(serverLevel, result);
                    successfulHit = true;
                }
                if (cachedSpell != null && SpellIds.matches(cachedSpell.getId(), "stupefy")) {
                    SpellHelper.applyStupefyImpactPulse(serverLevel, getOwner(), result.getLocation(), cachedSpell);
                    successfulHit = true;
                }
                if (cachedSpell != null && isDiffindo(cachedSpell.getId())) {
                    if (SpellHelper.tryDiffindoCutBlock(serverLevel, result.getBlockPos(), cachedSpell)) {
                        successfulHit = true;
                    }
                }
                if (cachedSpell != null && cachedSpell.getProperties() != null
                        && isPushSpell(cachedSpell.getId())) {
                    float force = Math.max(1.6f, cachedSpell.getProperties().getKnockbackStrength() * 0.8f);
                    int pushed = SpellHelper.pushNearbyLightweightEntities(
                            serverLevel, getOwner(), result.getLocation(), getDeltaMovement(), force, 2.6);
                    if (pushed > 0) {
                        SpellHelper.playSpellImpact(serverLevel, result.getLocation(), cachedSpell.getColor());
                        successfulHit = true;
                    }
                }
                if (cachedSpell != null) {
                    var vfx = cachedSpell.vfx();
                    SpellImpactBurstS2CPayload.sendToTracking(this, result.getLocation(),
                            vfx.impact().particleFamily(), cachedSpell.getColor(),
                            Math.max(1, vfx.impactCount() * 3 / 4), 0.28f);
                    var face = result.getDirection();
                    at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.send(serverLevel, cachedSpell.getId(),
                            at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.Stage.HIT_BLOCK, result.getLocation(),
                            new Vec3(face.getStepX(), face.getStepY(), face.getStepZ()),
                            getOwner() != null ? getOwner().getId() : -1);
                }
                SpellHelper.surfaceImpact(serverLevel, result);
            }
            if (cachedSpell != null && level() instanceof ServerLevel soundLevel) {
                at.koopro.wizardsandbeasts.spell.lib.SpellHitAudio.impact(soundLevel, cachedSpell, result.getLocation(),
                        at.koopro.wizardsandbeasts.spell.lib.SpellHitAudio.BLOCK_VOLUME);
            }
            Entity owner = getOwner();
            if (successfulHit && !turnedBack && cachedSpell != null && owner instanceof ServerPlayer player) {
                SpellProficiencyTracker.recordSuccessfulHit(player, cachedSpell.getId());
            }
            discard();
        }
    }

    /** A duellist's miss: seen and heard, and a blast still hurts, but nobody else's duel edits the world. */
    private void duellistHitBlock(BlockHitResult result) {
        if (cachedSpell == null || !(level() instanceof ServerLevel serverLevel)) {
            return;
        }
        SpellProperties props = cachedSpell.getProperties();
        if (props != null && props.explodes()) {
            SpellHelper.createExplosion(serverLevel, null, result.getLocation(), props.getExplosionPower(), false);
        }
        var vfx = cachedSpell.vfx();
        SpellImpactBurstS2CPayload.sendToTracking(this, result.getLocation(), vfx.impact().particleFamily(),
                cachedSpell.getColor(), Math.max(1, vfx.impactCount() * 3 / 4), 0.28f);
        var face = result.getDirection();
        at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.send(serverLevel, cachedSpell.getId(),
                at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload.Stage.HIT_BLOCK, result.getLocation(),
                new Vec3(face.getStepX(), face.getStepY(), face.getStepZ()), getOwner() != null ? getOwner().getId() : -1);
        SpellHelper.surfaceImpact(serverLevel, result);
    }

    /** A duellist's bolt flies past their own side and past bystanders. */
    @Override
    protected boolean canHitEntity(Entity target) {
        return super.canHitEntity(target)
                && !(getOwner() instanceof DuellingWizardEntity duellist && duellist.sparesFromBolts(target));
    }

    private static boolean isDiffindo(String spellId) {
        return "diffindo".equals(spellId) || "wizards_and_beasts:diffindo".equals(spellId);
    }

    private static boolean isPushSpell(String spellId) {
        return "depulso".equals(spellId)
                || "flipendo".equals(spellId)
                || "expelliarmus".equals(spellId)
                || "wizards_and_beasts:depulso".equals(spellId)
                || "wizards_and_beasts:flipendo".equals(spellId)
                || "wizards_and_beasts:expelliarmus".equals(spellId);
    }

    private static boolean isConfringo(String spellId) {
        return "confringo".equals(spellId) || "wizards_and_beasts:confringo".equals(spellId);
    }

    /**
     * Movie-style clash. Two live bolts from different casters whose paths come within
     * {@link SpellClashRules#CLASH_RADIUS} of each other lock instead of flying past: both are
     * destroyed and a {@link SpellClashEntity} takes their place where they met, which is what
     * carries the lightning, the sparks and the crackle for the next second or two.
     *
     * <p>This used to fire only for Expelliarmus, and only ever produced a single frame of particles.
     *
     * <p><b>Paths, not positions.</b> A bolt moves its whole step in one go, and two bolts flying at
     * each other close about three blocks a tick — so comparing where they ended up let nearly every
     * head-on pair pass straight through each other. Each bolt's path this tick runs from
     * {@link #oldPosition()} to {@link #position()}, and the clash is decided at the closest moment
     * along both.
     *
     * <p><b>The second bolt to move decides.</b> Both paths are only known once both bolts have
     * ticked, so a bolt skips any other that has not moved yet this tick; that one will find this one
     * when its own turn comes. This also means a pair spawns exactly one clash.
     */
    private void trySpellClash(ServerLevel level) {
        Spell mine = getCachedOrResolveSpell();
        if (mine == null) {
            return;
        }
        long now = level.getGameTime();
        Vec3 myStart = oldPosition();
        Vec3 myEnd = position();
        AABB sweep = new AABB(myStart, myEnd).inflate(SpellClashRules.CLASH_RADIUS + MAX_BOLT_STEP);
        List<SpellProjectileEntity> nearby = level.getEntitiesOfClass(SpellProjectileEntity.class, sweep,
                o -> o != this && o.isAlive() && o.movedAtGameTime == now);
        double radiusSqr = SpellClashRules.CLASH_RADIUS * SpellClashRules.CLASH_RADIUS;
        for (SpellProjectileEntity other : nearby) {
            if (!isOpposedTo(other) || !SpellClashRules.headOn(getDeltaMovement().dot(other.getDeltaMovement()))) {
                continue;
            }
            Vec3 theirStart = other.oldPosition();
            Vec3 theirEnd = other.position();
            Vec3 offset = myStart.subtract(theirStart);
            Vec3 closing = myEnd.subtract(myStart).subtract(theirEnd.subtract(theirStart));
            double t = SpellClashRules.closestApproachTime(
                    offset.x, offset.y, offset.z, closing.x, closing.y, closing.z);
            Vec3 myPoint = myStart.lerp(myEnd, t);
            Vec3 theirPoint = theirStart.lerp(theirEnd, t);
            if (myPoint.distanceToSqr(theirPoint) > radiusSqr) {
                continue;
            }
            Spell theirs = other.getCachedOrResolveSpell();
            if (theirs == null || !SpellClashRules.canClash(mine.getId(), theirs.getId())) {
                continue;
            }
            if (!SpellClashEntity.spawn(level, myPoint.add(theirPoint).scale(0.5), this, other)) {
                continue;
            }
            other.discard();
            discard();
            return;
        }
    }

    /**
     * Two bolts fight only if two different wizards sent them: a single wizard's volley flies side by
     * side, and a bolt with no caster has nobody to duel.
     */
    private boolean isOpposedTo(SpellProjectileEntity other) {
        return casterUuid != null && other.casterUuid != null && !casterUuid.equals(other.casterUuid);
    }

    @Override
    public void tick() {
        super.tick();

        if (!level().isClientSide() && level() instanceof ServerLevel sl && isAlive()) {
            movedAtGameTime = sl.getGameTime();
            if (!fromClash) {
                trySpellClash(sl);
            }
        }

        if (level().isClientSide()) {
            int interval = projectileTrailInterval();
            if (interval > 0 && tickCount % interval == 0) {
                Spell sp = cachedSpell;
                if (sp == null && spellId != null && !spellId.isEmpty()) {
                    sp = Spells.byId(spellId);
                    cachedSpell = sp;
                }
                if (sp != null) {
                    // The spell's own trail particle, not its family's. Two arcane bolts used to be
                    // the same effect twice; a spell can now name ice_shard or dark_wisp regardless
                    // of the family it belongs to for damage purposes.
                    var vfx = sp.vfx();
                    int particleRate = Math.max(1, Math.round(BASE_PARTICLE_RATE * scalingProfile.damageMult()));
                    // Density multiplies the rate, and both are capped: a spell that asks for six
                    // trail particles at a 3x damage multiplier must not become eighteen per tick.
                    particleRate = Math.min(SpellVfx.MAX_TRAIL_DENSITY,
                            particleRate * Math.max(1, vfx.trailDensity()));
                    var opts = ModParticles.tinted(vfx.trail().particleFamily(), sp.getColor());
                    for (int i = 0; i < particleRate; i++) {
                        level().addParticle(opts, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
                    }
                }
            }
        }

        if (tickCount > 100) {
            discard();
        }
    }

    /** Client-side trail spacing, by this client's spell-VFX quality (not the COMMON perfProfile). */
    private int projectileTrailInterval() {
        return switch (Config.vfxQuality) {
            case LOW -> 3;
            case MEDIUM -> 2;
            case HIGH -> 1;
        };
    }

    public SpellScalingProfile getScalingProfile() {
        return scalingProfile;
    }

    /** A Shield Charm sent this back: it is {@code by}'s now, may strike its first caster, and locks with nothing. */
    public void turnedBackBy(LivingEntity by) {
        this.casterUuid = by.getUUID();
        setOwner(by);
        this.turnedBack = true;
        this.fromClash = true;
    }

    /** See {@link #fromClash}. */
    public void markFromClash() {
        this.fromClash = true;
    }

    public void setScalingProfile(SpellScalingProfile scalingProfile) {
        this.scalingProfile = scalingProfile == null ? SpellScalingProfile.DEFAULT : scalingProfile;
    }

    /**
     * The composed damage multiplier the cast produced. Set at spawn; see
     * {@code Spell#spawnProjectile(ServerLevel, ServerPlayer, SpellScalingProfile, float)}.
     *
     * <p>Saved with the entity so a projectile that survives a chunk unload still hits for what the
     * cast said it would — recomputing on load would need a caster who may be long gone.
     */
    public void setDamageMultiplier(float damageMultiplier) {
        this.damageMultiplier = Float.isFinite(damageMultiplier) && damageMultiplier > 0.0f
                ? damageMultiplier
                : 1.0f;
    }

    public float getDamageMultiplier() {
        return damageMultiplier;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        spellId = input.read("SpellId", com.mojang.serialization.Codec.STRING).orElse("");
        this.entityData.set(DATA_SPELL_ID, spellId);
        cachedSpell = Spells.byId(spellId);
        String uuid = input.read("CasterUUID", com.mojang.serialization.Codec.STRING).orElse("");
        if (!uuid.isEmpty()) {
            try {
                casterUuid = UUID.fromString(uuid);
            } catch (IllegalArgumentException e) {
                LOGGER.warn("[WizardsAndBeasts] Discarding malformed CasterUUID '{}' in spell projectile save data", uuid);
            }
        }
        setDamageMultiplier(input.read("DamageMultiplier", com.mojang.serialization.Codec.FLOAT).orElse(1.0f));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("SpellId", com.mojang.serialization.Codec.STRING, spellId);
        if (casterUuid != null) {
            output.store("CasterUUID", com.mojang.serialization.Codec.STRING, casterUuid.toString());
        }
        output.store("DamageMultiplier", com.mojang.serialization.Codec.FLOAT, damageMultiplier);
    }

    public String getSpellId() {
        return this.entityData.get(DATA_SPELL_ID);
    }

    @Nullable
    public Spell getCachedOrResolveSpell() {
        if (cachedSpell == null && spellId != null && !spellId.isEmpty()) {
            cachedSpell = Spells.byId(spellId);
        }
        return cachedSpell;
    }

    @Nullable
    public UUID getCasterUuid() {
        return casterUuid;
    }

    @Override
    protected double getDefaultGravity() {
        return 0.01;
    }
}
