package at.koopro.wizardsandbeasts.spell.beam;

import at.koopro.wizardsandbeasts.util.PlayerScopedState;

import at.koopro.wizardsandbeasts.spell.core.*;

import at.koopro.wizardsandbeasts.spell.cast.SpellCastService;
import at.koopro.wizardsandbeasts.spell.data.PlayerSpellData;
import at.koopro.wizardsandbeasts.item.wand.WandItem;
import at.koopro.wizardsandbeasts.network.spell.BeamChannelS2CPayload;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.spell.cast.BeamRay;
import at.koopro.wizardsandbeasts.spell.cast.BeamRayResolver;
import at.koopro.wizardsandbeasts.spell.effect.EffectCadence;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectContext;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectEntry;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectRunner;
import at.koopro.wizardsandbeasts.spell.proficiency.ProficiencyScaler;
import at.koopro.wizardsandbeasts.spell.proficiency.SpellScalingProfile;
import at.koopro.wizardsandbeasts.wand.cast.WandStatsResolver;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;
import java.util.List;
import java.util.Objects;

/**
 * Server-side held-beam spells while {@link WandItem} is in use.
 * Reach ramps with tick count to stay aligned with the client beam extension
 * ({@link BeamRayResolver#extensionBlocksPerTick()}).
 */
public final class WandBeamChannelLogic {

    private static final PlayerScopedState<WandBeamSession> SESSIONS =
            PlayerScopedState.create("wand-beam-sessions");

    /**
     * A channel that acted and ended on a vanilla release whose cast has not resolved yet: its spell id, per
     * player. Settled by {@link #settleReleasedChannel} — cleared when the release casts (the cast stamps the
     * cooldown itself), charged when it is refused or never arrives.
     */
    private static final PlayerScopedState<String> PENDING_CHARGE =
            PlayerScopedState.create("wand-beam-pending-charge");

    /** How often a running channel re-announces itself, so late trackers pick the beam up. */
    private static final int BEAM_ANNOUNCE_INTERVAL_TICKS = 20;

    private WandBeamChannelLogic() {}

    /** One running channel, as diagnostics show it. */
    public record ChannelView(java.util.UUID player, @org.jspecify.annotations.Nullable String spellId, int beamTicks,
                              boolean hasTarget) {}

    /** Ticks between target scans in effect now (the setting shifted by the performance profile). */
    public static int scanIntervalTicks() {
        return WandBeamSpellHandlers.getTargetScanIntervalTicks();
    }

    /** Ticks between effect applications in effect now. */
    public static int effectIntervalTicks() {
        return WandBeamSpellHandlers.getChannelEffectIntervalTicks();
    }

    /** How many beams are being channelled right now. */
    public static int channelCount() {
        return SESSIONS.size();
    }

    /** Every running channel, copied out; called on demand by the Debug section, never per tick. */
    public static java.util.List<ChannelView> channels() {
        java.util.List<ChannelView> out = new java.util.ArrayList<>();
        SESSIONS.view().forEach((player, session) -> out.add(new ChannelView(player, session.spellId, session.beamTicks,
                session.cachedTarget != null)));
        return out;
    }

    public static void tick(ServerPlayer player, ItemStack wandStack) {
        if (!(player.level() instanceof ServerLevel level)) return;
        if (!(wandStack.getItem() instanceof WandItem)) {
            endChannel(player);
            return;
        }
        if (!at.koopro.wizardsandbeasts.wand.allegiance.WandAllegianceService.answersToSomeone(wandStack)) {
            endChannel(player);
            return;
        }

        PlayerSpellData data = player.getData(ModAttachments.SPELL_DATA.get());
        String spellId = data.getActiveSpellId();
        if (spellId == null) {
            endChannel(player);
            return;
        }

        Spell spell = Spells.byId(spellId);
        if (spell == null) {
            endChannel(player);
            return;
        }

        SpellProperties props = spell.getProperties();
        if (props == null) {
            endChannel(player);
            return;
        }

        CastType ct = props.getCastType();
        if (ct != CastType.BEAM_LETHAL && ct != CastType.BEAM_CHANNEL) {
            endChannel(player);
            return;
        }
        if (!WandBeamSpellIds.isHeldChannelSpell(spell.getId())) {
            endChannel(player);
            return;
        }

        // Everything the release at the end of this hold would refuse without rolling a die — silenced, barred
        // from wands, unknown, on cooldown, requirements, drunk, Obscurial form rules. It used to check only
        // three of those, so a caster the release refuses channelled for free: the refusal also skips the
        // cooldown, and an interrupt's langlock was undone the next tick.
        if (SpellCastService.releaseWouldBeRefused(player, data, spellId, spell, level.getGameTime())) {
            endChannel(player);
            return;
        }

        float range = props.getRange()
                * WandStatsResolver.resolve(wandStack, player.registryAccess()).rangeFor(spell);
        if (range <= 0) range = 32f;

        WandBeamSession s = SESSIONS.computeIfAbsent(player.getUUID(), u -> new WandBeamSession());
        if (!Objects.equals(s.spellId, spellId)) {
            if (s.acted && s.spellId != null) {
                chargeCooldown(player, s.spellId);
            }
            runChannelEndEffects(player, s);
            WandBeamSpellHandlers.clearSessionEffects(player, s);
        }
        s.syncSpell(spellId);
        s.beamTicks++;

        // Tell everyone who can see the caster that a beam is running. Re-announced on an interval
        // rather than only on the first tick so a player who starts tracking the caster mid-channel
        // still gets one; the client ignores a repeat for a beam it already draws. A spell switch
        // re-fires this for free — syncSpell resets beamTicks to 0.
        if (s.beamTicks == 1 || s.beamTicks % BEAM_ANNOUNCE_INTERVAL_TICKS == 0) {
            BeamChannelS2CPayload.sendStart(player, spellId, range);
        }

        int targetScanInterval = WandBeamSpellHandlers.getTargetScanIntervalTicks();
        int channelEffectInterval = WandBeamSpellHandlers.getChannelEffectIntervalTicks();

        float maxReach = Math.min(range, s.beamTicks * BeamRayResolver.extensionBlocksPerTick());
        boolean leviosa = WandBeamSpellIds.isLeviosa(spell.getId());
        if (leviosa && s.leviosaThrown) {
            // This hold already threw what it lifted. Lifting resumes on the next hold, not the next tick.
            return;
        }
        boolean aguamenti = WandBeamSpellIds.isAguamenti(spell.getId());
        LivingEntity target = null;
        Entity leviosaTarget = null;
        if (leviosa) {
            if (s.cachedTarget != null) {
                leviosaTarget = WandBeamSpellHandlers.findEntityInLevel(player, s.cachedTarget);
                if (!WandBeamSpellHandlers.isValidLeviosaTarget(player, leviosaTarget)) {
                    leviosaTarget = null;
                }
            }
            if (leviosaTarget == null || s.beamTicks % targetScanInterval == 0) {
                Entity scanned = WandBeamSpellHandlers.findLeviosaTargetAlongCrosshair(
                        player, maxReach, leviosaTarget == null);
                if (scanned != null) {
                    leviosaTarget = scanned;
                }
            }
            s.cachedTarget = leviosaTarget == null ? null : leviosaTarget.getUUID();
        } else if (!aguamenti) {
            if (s.beamTicks % targetScanInterval == 0 || s.cachedTarget == null) {
                BeamRay ray = BeamRayResolver.resolve(player, 1.0f, maxReach, BeamRayResolver.LIVING_FILTER);
                if (ray.hitsEntity()
                        && ray.hit() instanceof net.minecraft.world.phys.EntityHitResult ehr
                        && ehr.getEntity() instanceof LivingEntity living) {
                    target = living;
                }
                s.cachedTarget = target == null ? null : target.getUUID();
            } else {
                target = WandBeamSpellHandlers.findLivingInLevel(player, s.cachedTarget);
            }
        }

        if (ct == CastType.BEAM_CHANNEL) {
            runChannelEffects(level, player, spell, s, target, channelEffectInterval);
        }

        if (leviosa) {
            WandBeamSpellHandlers.handleLeviosaChannel(player, spell.getId(), leviosaTarget, s, maxReach);
        } else if (aguamenti) {
            WandBeamSpellHandlers.handleAguamentiChannel(level, player, spell, s, maxReach);
        } else if (ct == CastType.BEAM_LETHAL) {
            WandBeamSpellHandlers.handleAvada(level, player, spell.getId(), target, s);
        } else {
            WandBeamSpellHandlers.handleCrucioChannel(player, spell, target, s, channelEffectInterval);
        }
    }

    /**
     * The spell this player is channelling right now, or null.
     *
     * <p>A channel only exists while a wand hold drives it, so this is also how the hold lifecycle — and
     * the game tests that watch it — tell a torn-down beam from one left running with nothing holding it.
     *
     * <p>Beam damage arrives at a victim as plain magic with an attacker and nothing else — there is
     * no projectile to read a spell off. This is how {@code ProtegoDarkThreats} tells a Cruciatus
     * beam from an ordinary one, so Horribilis' Dark discount reaches beams too.
     */
    public static @org.jspecify.annotations.Nullable String activeChannelSpellId(ServerPlayer player) {
        WandBeamSession session = SESSIONS.get(player.getUUID());
        return session == null ? null : session.spellId;
    }

    public static void endChannel(ServerPlayer player) {
        WandBeamSession s = SESSIONS.remove(player.getUUID());
        if (s == null) return;
        // A channel does its work while it is held (the kill, the held victim, the lift), and the cooldown is
        // stamped only by an accepted release. A channel that acted and then ended any other way — slot swap,
        // dropped wand, death, dimension change, logout — or whose release a random roll refused used to cost
        // nothing: Avada Kedavra killed, misfired on release, and was ready again at once (KNOWN_ISSUES §8c.2).
        if (s.acted && s.spellId != null) {
            if (at.koopro.wizardsandbeasts.spell.cast.WandCastSessions.hasVanillaReleaseObserved(player)) {
                PENDING_CHARGE.put(player.getUUID(), s.spellId);
            } else {
                chargeCooldown(player, s.spellId);
            }
        }
        // Every abort path funnels through here — guard failure, release, death, respawn, logout,
        // dimension change — so this is the one place the beam has to be called off.
        BeamChannelS2CPayload.sendEnd(player);
        runChannelEndEffects(player, s);
        WandBeamSpellHandlers.clearSessionEffects(player, s);
    }

    /**
     * Resolves a channel that acted and ended on a release. {@code cast} is whether that release cast — the
     * cast stamped the cooldown itself; anything else (a refusal, a misfire, no release at all) charges it here.
     * Also settles a still-acting live channel for a server-driven release (Avada Kedavra resolves inside the
     * channel tick). Cheap and a no-op for a player with nothing pending.
     */
    public static void settleReleasedChannel(ServerPlayer player, boolean cast) {
        String pending = PENDING_CHARGE.remove(player.getUUID());
        WandBeamSession live = SESSIONS.get(player.getUUID());
        if (cast) {
            return;
        }
        if (pending != null) {
            chargeCooldown(player, pending);
        }
        if (live != null && live.acted && live.spellId != null && !live.spellId.equals(pending)) {
            chargeCooldown(player, live.spellId);
        }
    }

    /**
     * Stamps the spell's own cooldown (unscaled: there is no cast context to compose modifiers from) unless one
     * is already running. Never shortens a cooldown, so it cannot interfere with a cast that stamped first.
     */
    static void chargeCooldown(ServerPlayer player, String spellId) {
        if (!(player.level() instanceof ServerLevel level)) return;
        Spell spell = Spells.byId(spellId);
        if (spell == null) return;
        PlayerSpellData data = player.getData(ModAttachments.SPELL_DATA.get());
        long now = level.getGameTime();
        if (data.isOnCooldown(spell.getId(), now)) return;
        long expiry = now + at.koopro.wizardsandbeasts.spell.cast.SpellCastGate.resolveCooldownTicks(
                spell.getBaseCooldownTicks(), 1.0f);
        data.setCooldown(spell.getId(), expiry);
        at.koopro.wizardsandbeasts.network.spell.SpellDataDeltaS2CPayload.sendTo(player, spell.getId(), expiry,
                data.getCastCount(spell.getId()), data.getSuccessfulHits(spell.getId()), data.getGlobalCooldownEndTick());
    }

    /**
     * F2: runs a channel spell's authored effect entries on the beam cadence — {@code start} once on
     * the first channel tick, {@code tick} on the existing channel-effect interval (entity-targeted:
     * tick entries fire only while the beam holds a living target, matching the legacy per-tick
     * handlers). Scaling multipliers are re-resolved from the live proficiency profile each
     * invocation. No-op for spells without an {@code effects} list, so legacy/Java channel behavior
     * is untouched. BEAM_LETHAL never reaches this.
     */
    private static void runChannelEffects(ServerLevel level, ServerPlayer player, Spell spell,
                                          WandBeamSession s, @Nullable LivingEntity target,
                                          int channelEffectInterval) {
        List<SpellEffectEntry> effects = SpellEffectRunner.effectsOf(spell);
        if (effects.isEmpty()) return;
        if (s.beamTicks == 1) {
            SpellEffectRunner.run(effects, channelContext(level, player, spell, target), EffectCadence.START);
        }
        if (target != null && s.beamTicks % channelEffectInterval == 0) {
            SpellEffectRunner.run(effects, channelContext(level, player, spell, target), EffectCadence.TICK);
        }
    }

    /**
     * F2: fires a channel spell's {@code end} entries once, on release/interruption or when the
     * held spell switches mid-channel. Uses the session's cached target when it still resolves to a
     * living entity, else the caster.
     */
    private static void runChannelEndEffects(ServerPlayer player, WandBeamSession s) {
        if (s.spellId == null || s.beamTicks <= 0) return;
        if (!(player.level() instanceof ServerLevel level)) return;
        Spell spell = Spells.byId(s.spellId);
        if (spell == null) return;
        SpellProperties props = spell.getProperties();
        if (props == null || props.getCastType() != CastType.BEAM_CHANNEL) return;
        List<SpellEffectEntry> effects = SpellEffectRunner.effectsOf(spell);
        if (effects.isEmpty()) return;
        LivingEntity target = s.cachedTarget == null ? null
                : WandBeamSpellHandlers.findLivingInLevel(player, s.cachedTarget);
        SpellEffectRunner.run(effects, channelContext(level, player, spell, target), EffectCadence.END);
    }

    /**
     * Per-tick application envelope: subject = current beam target (else caster), scaling
     * multipliers re-read from the live {@link ProficiencyScaler} profile so per-tick damage and
     * durations track proficiency exactly like cast-time invocations do.
     */
    private static SpellEffectContext channelContext(ServerLevel level, ServerPlayer player, Spell spell,
                                                     @Nullable LivingEntity target) {
        SpellScalingProfile profile = ProficiencyScaler.getProfileForPlayer(player, ProficiencyScaler.spellKey(spell.getId()));
        SpellEffectContext ctx = target != null
                ? SpellEffectContext.ofTarget(player, target, level)
                : SpellEffectContext.ofSelf(player, level);
        float study = at.koopro.wizardsandbeasts.spell.learning.DarkStudy.power(player, spell);
        return ctx.withScaling(profile.damageMult() * wandDamage(player, spell, level) * study, profile.durationMult() * study,
                profile.controlMult());
    }

    /**
     * What the wand in hand does to a held spell's damage: its wood, core, length and flexibility, the bond with
     * this caster, and its integrity and corruption -- the factors a released cast takes from {@code SpellExecutor}.
     * Beams took only proficiency, so the strongest wand and a cracked stranger's wand cursed alike (2026-10-22).
     */
    public static float wandDamage(ServerPlayer player, Spell spell, ServerLevel level) {
        net.minecraft.world.item.ItemStack wand = at.koopro.wizardsandbeasts.util.WandHelper.getWandStack(player);
        if (!(wand.getItem() instanceof at.koopro.wizardsandbeasts.item.wand.WandItem)) {
            return 1.0f;
        }
        var registries = level.registryAccess();
        return at.koopro.wizardsandbeasts.wand.cast.WandStatsResolver.resolve(wand, registries).damageFor(spell)
                * at.koopro.wizardsandbeasts.wand.allegiance.WandAllegianceService.powerMultiplier(player, wand, registries)
                * at.koopro.wizardsandbeasts.wand.corruption.WandCorruptionSystem
                        .getEffectivePowerMultiplier(wand, spell.getCategory(), registries);
    }


    public static void adjustLeviosaDistance(ServerPlayer player, float delta) {
        if (Math.abs(delta) < 1.0e-4f) return;
        WandBeamSession s = SESSIONS.get(player.getUUID());
        if (s == null) return;
        String spellId = s.spellId;
        if (spellId == null) {
            PlayerSpellData data = player.getData(ModAttachments.SPELL_DATA.get());
            spellId = data.getActiveSpellId();
        }
        Spell spell = spellId == null ? null : Spells.byId(spellId);
        if (spell == null || !WandBeamSpellIds.isLeviosa(spell.getId())) {
            return;
        }

        ItemStack wand = player.getUseItem();
        if (!(wand.getItem() instanceof WandItem)) {
            if (player.getMainHandItem().getItem() instanceof WandItem) {
                wand = player.getMainHandItem();
            } else if (player.getOffhandItem().getItem() instanceof WandItem) {
                wand = player.getOffhandItem();
            } else {
                return;
            }
        }
        float range = spell.getProperties().getRange()
                * WandStatsResolver.resolve(wand, player.registryAccess()).rangeFor(spell);
        if (range <= 0f) range = 32f;
        float maxReach = Math.min(range, s.beamTicks * BeamRayResolver.extensionBlocksPerTick());
        float cap = Math.max(WandBeamSpellHandlers.LEVIOSA_MIN_DISTANCE,
                Math.min(maxReach, WandBeamSpellHandlers.LEVIOSA_MAX_DISTANCE));
        s.leviosaHoldDistance = Mth.clamp(s.leviosaHoldDistance + delta,
                WandBeamSpellHandlers.LEVIOSA_MIN_DISTANCE, cap);
    }

    /**
     * Throws what the caster's Wingardium Leviosa is holding, along their aim.
     *
     * <p>Nothing happens without a live Leviosa hold on a wand, or with nothing lifted in it — a click at
     * empty air is not an error, and it does not spend the hold's throw.
     *
     * @return whether something was thrown
     */
    public static boolean throwLeviosaTarget(ServerPlayer player) {
        WandBeamSession s = SESSIONS.get(player.getUUID());
        if (s == null || s.spellId == null || !WandBeamSpellIds.isLeviosa(s.spellId)) return false;
        if (!(player.getUseItem().getItem() instanceof WandItem)) return false;
        return WandBeamSpellHandlers.throwLeviosaTarget(player, s);
    }
}
