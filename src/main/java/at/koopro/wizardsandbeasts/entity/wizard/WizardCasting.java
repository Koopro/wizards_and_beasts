package at.koopro.wizardsandbeasts.entity.wizard;

import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.entity.spell.ProtegoShieldEntity;
import at.koopro.wizardsandbeasts.entity.spell.SpellProjectileEntity;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.network.spell.SpellCueS2CPayload;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import at.koopro.wizardsandbeasts.spell.control.ControlFatigue;
import at.koopro.wizardsandbeasts.spell.lib.SpellHelper;
import at.koopro.wizardsandbeasts.network.spell.SpellImpactBurstS2CPayload;
import at.koopro.wizardsandbeasts.spell.core.SpellFamily;
import at.koopro.wizardsandbeasts.util.WandHelper;
import at.koopro.wizardsandbeasts.spell.cast.CastAnimationSync;
import at.koopro.wizardsandbeasts.spell.core.JsonSpell;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.SpellCategory;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import at.koopro.wizardsandbeasts.spell.core.CastType;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectComponent;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectContext;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectEntry;
import at.koopro.wizardsandbeasts.spell.effect.SpellEffectRunner;
import at.koopro.wizardsandbeasts.spell.protego.ProtegoTier;
import at.koopro.wizardsandbeasts.spell.protego.ProtegoWardManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The magic of wizards who are not players. They send the mod's own spells: the same bolts, effects, shields and
 * clashes a player's cast makes, without the player's side of it (loadout, proficiency, cooldowns, the Trace).
 */
@NullMarked
public final class WizardCasting {

    /** Farthest a duellist casts from. */
    public static final double RANGE = 22.0;
    private static final float SHIELD_INTEGRITY = 10.0f;
    private static final int SHIELD_TICKS = 50;

    private WizardCasting() {}

    /** Whether a wizard who is not a player can cast this now: it exists, is written, is of a kind they send, and its module is on. */
    public static boolean castable(@Nullable Spell spell) {
        if (!(spell instanceof JsonSpell json) || !spell.isImplemented()
                || !ModuleManager.isEnabled(Module.WANDS_AND_SPELLS)
                || spell.getCategory() == SpellCategory.DARK_ARTS && !ModuleManager.isEnabled(Module.DARK_ARTS)) {
            return false;
        }
        CastType type = json.definition().castType();
        return type == CastType.PROJECTILE || type == CastType.BEAM_CHANNEL;
    }

    /**
     * One of the kind's spells, by weight and by what the moment asks for ({@link DuelTactics}); null when none of them
     * can be cast right now, or when a shield stands there that none of them would break.
     */
    public static @Nullable Spell choose(RandomSource random, WizardNpcType kind, LivingEntity target, LivingEntity caster) {
        DuelTactics.Opponent opponent = sizeUp(target, caster);
        float[] weights = new float[kind.spells().size()];
        float total = 0.0f;
        float bestDamage = 0.0f;
        for (int i = 0; i < weights.length; i++) {
            WizardNpcType.SpellChoice choice = kind.spells().get(i);
            weights[i] = weight(choice, target, opponent);
            total += weights[i];
            if (weights[i] > 0.0f) {
                bestDamage = Math.max(bestDamage, Spells.byId(choice.spell()).getBaseDamage());
            }
        }
        if (total <= 0.0f || DuelTactics.holdsBack(bestDamage, opponent) && random.nextInt(3) != 0) {
            return null;
        }
        float roll = random.nextFloat() * total;
        for (int i = 0; i < weights.length; i++) {
            roll -= weights[i];
            if (weights[i] > 0.0f && roll < 0.0f) {
                return Spells.byId(kind.spells().get(i).spell());
            }
        }
        return null;
    }

    private static float weight(WizardNpcType.SpellChoice choice, LivingEntity target, DuelTactics.Opponent opponent) {
        Spell spell = Spells.byId(choice.spell());
        if (!castable(spell) || wasted(spell, target)) {
            return 0.0f;
        }
        DuelTactics.Traits traits = traits(spell);
        // Nobody disarms an empty hand.
        return traits.disarms() && target.getMainHandItem().isEmpty() ? 0.0f
                : choice.weight() * DuelTactics.worth(traits, opponent);
    }

    /** The opponent as {@code caster} sees them now. */
    static DuelTactics.Opponent sizeUp(LivingEntity target, LivingEntity caster) {
        return new DuelTactics.Opponent(
                ProtegoWardManager.findProtector(target, caster, caster.getEyePosition()) != null,
                draws(target),
                target.hasEffect(ModEffects.STUPEFY) || target.hasEffect(ModEffects.PETRIFICUS_TOTALUS),
                ControlFatigue.recentFalls(target), target.getHealth() / Math.max(1.0f, target.getMaxHealth()),
                caster.distanceTo(target));
    }

    /** Whether somebody's wand is up for a spell. */
    static boolean draws(LivingEntity who) {
        return who instanceof DuellingWizardEntity wizard ? wizard.stance() == DuellingWizardEntity.Stance.CASTING
                : who.isUsingItem() && WandHelper.isWand(who.getUseItem());
    }

    static DuelTactics.Traits traits(Spell spell) {
        boolean fells = false;
        boolean hinders = false;
        boolean shoves = spell.getProperties() != null && spell.getProperties().getKnockbackStrength() > 1.0f;
        if (spell instanceof JsonSpell json) {
            for (SpellEffectEntry part : json.definition().effectComponents()) {
                if (part.component() instanceof SpellEffectComponent.ApplyEffect effect && effect.target()) {
                    boolean down = ModEffects.STUPEFY.getId().equals(effect.effect())
                            || ModEffects.PETRIFICUS_TOTALUS.getId().equals(effect.effect());
                    fells |= down;
                    hinders |= !down && spell.getBaseDamage() <= 0.0f;
                }
            }
        }
        return new DuelTactics.Traits(spell.getBaseDamage(), spell.getCategory() == SpellCategory.DARK_ARTS, fells,
                spell.getProperties() != null && spell.getProperties().disarms(), hinders, shoves);
    }

    /**
     * Whether the target already shows what the spell would do to them. Nobody stuns the stunned: renewed before it wore
     * off, one Stunner decided the whole duel.
     */
    private static boolean wasted(@Nullable Spell spell, LivingEntity target) {
        if (!(spell instanceof JsonSpell json)) {
            return false;
        }
        boolean down = target.hasEffect(ModEffects.STUPEFY) || target.hasEffect(ModEffects.PETRIFICUS_TOTALUS);
        for (SpellEffectEntry part : json.definition().effectComponents()) {
            if (part.component() instanceof SpellEffectComponent.ApplyEffect effect && effect.target()) {
                boolean fells = ModEffects.STUPEFY.getId().equals(effect.effect())
                        || ModEffects.PETRIFICUS_TOTALUS.getId().equals(effect.effect());
                if (fells) {
                    return down;
                }
                if (spell.getBaseDamage() <= 0.0f && BuiltInRegistries.MOB_EFFECT.get(effect.effect()).filter(target::hasEffect).isPresent()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The spell leaves the wand. */
    public static void cast(ServerLevel level, DuellingWizardEntity caster, LivingEntity target, Spell spell,
                            float power) {
        CastAnimationSync.wizardCasts(caster, spell.getId());
        SoundEvent sound = spell.getProperties() == null ? null : spell.getProperties().getCastSound();
        level.playSound(null, caster.blockPosition(), sound != null ? sound : ModSounds.SPELL_CAST_COMBAT.get(),
                SoundSource.HOSTILE, 0.8f, 0.95f + level.getRandom().nextFloat() * 0.15f);
        if (spell instanceof JsonSpell json && json.definition().castType() != CastType.PROJECTILE) {
            reach(level, caster, target, spell, power);
            return;
        }
        SpellProjectileEntity bolt = new SpellProjectileEntity(level, caster, spell.getId());
        bolt.setDamageMultiplier(power);
        float speed = spell instanceof JsonSpell json ? json.definition().projectileSpeed() : spell.getProjectileSpeed();
        Vec3 aim = target.getBoundingBox().getCenter().subtract(bolt.position());
        // Lead a moving target a little; a duellist who sidesteps late is still missed.
        aim = aim.add(target.getKnownMovement().multiply(1, 0, 1).scale(aim.length() / Math.max(0.5, speed) * 0.6));
        bolt.shoot(aim.x, aim.y + aim.horizontalDistance() * 0.01, aim.z, speed, 3.0f);
        level.addFreshEntity(bolt);
    }

    /** A spell with no bolt (the Cruciatus Curse): a line from wand to target that lands unless a shield stands there. */
    private static void reach(ServerLevel level, DuellingWizardEntity caster, LivingEntity target, Spell spell,
                              float power) {
        Vec3 wand = caster.getEyePosition().add(caster.getLookAngle().scale(0.7)).subtract(0, 0.25, 0);
        Vec3 to = target.getBoundingBox().getCenter();
        SpellCueS2CPayload.send(level, spell.getId(), SpellCueS2CPayload.Stage.LINE, wand, to.subtract(wand),
                caster.getId());
        ProtegoShieldEntity shield = ProtegoWardManager.findProtector(target, caster, wand);
        if (shield != null) {
            shield.absorbDamage(level, Math.max(4.0f, spell.getBaseDamage() * power), wand,
                    spell.getCategory() == SpellCategory.DARK_ARTS);
            return;
        }
        if (at.koopro.wizardsandbeasts.knockturn.InkWard.fizzles(target, caster, spell)) {
            return;
        }
        float damage = caster.temper(target, spell.getBaseDamage() * power);
        if (damage > 0.0f) {
            target.hurtServer(level, level.damageSources().indirectMagic(caster, caster), damage);
        }
        SpellEffectRunner.run(spell, SpellEffectContext.ofTarget(caster, target, level));
        SpellCueS2CPayload.send(level, spell.getId(), SpellCueS2CPayload.Stage.HIT_ENTITY, to,
                wand.subtract(to).normalize(), caster.getId());
    }

    /**
     * A Shield Charm: a plain one in front of the caster, or, {@code wide}, one that covers whoever stands beside them.
     *
     * @param turnsBack whether it was timed so well that the spell it meets goes back to whoever sent it
     */
    static boolean raiseShield(ServerLevel level, DuellingWizardEntity caster, boolean wide, boolean turnsBack) {
        if (!ModuleManager.isEnabled(Module.WANDS_AND_SPELLS) || ProtegoWardManager.shieldOf(caster) != null) {
            return false;
        }
        ProtegoTier tier = wide ? ProtegoTier.TOTALUM : ProtegoTier.PROTEGO;
        ProtegoShieldEntity shield = ProtegoShieldEntity.raise(level, caster, tier, false,
                wide ? tier.baseIntegrity() : SHIELD_INTEGRITY, SHIELD_TICKS);
        shield.setTurnsBack(turnsBack);
        level.addFreshEntity(shield);
        ProtegoWardManager.register(caster.getUUID(), shield.getId());
        CastAnimationSync.wizardCasts(caster, "wizards_and_beasts:protego");
        level.playSound(null, caster.blockPosition(), ModSounds.SPELL_CAST_DEFENSE.get(), SoundSource.HOSTILE, 0.8f, 1.0f);
        return true;
    }

    // ── counter-spells ──

    private static final String FINITE = "wizards_and_beasts:finite_incantatem";
    private static final String RENNERVATE = "wizards_and_beasts:rennervate";

    /** The hexes the General Counter-Spell takes off: Lupin freed Neville's dancing feet with it (OotP ch. 36). */
    private static final List<Holder<MobEffect>> LIFTED = List.of(ModEffects.TARANTALLEGRA, ModEffects.IMPEDIMENTA,
            ModEffects.CONFUNDO, ModEffects.OBSCURO, ModEffects.FURNUNCULUS, ModEffects.DISORIENTED);

    /** Whether {@code wizard} carries a hex Finite Incantatem would take off. */
    static boolean hexed(DuellingWizardEntity wizard) {
        return LIFTED.stream().anyMatch(wizard::hasEffect);
    }

    /** The counter-spell for {@code patient}: Rennervate wakes the stunned, Finite takes hexes off; its id. */
    static String remedy(DuellingWizardEntity patient) {
        return patient.incapacitated() ? RENNERVATE : FINITE;
    }

    /** {@code caster} points the wand at a friend, or at themselves, and lifts what was laid on them. */
    static void help(ServerLevel level, DuellingWizardEntity caster, DuellingWizardEntity patient) {
        String id = remedy(patient);
        Spell spell = Spells.byId(id);
        if (spell == null) {
            return;
        }
        CastAnimationSync.wizardCasts(caster, id);
        if (patient.incapacitated()) {
            patient.removeEffect(ModEffects.STUPEFY);
            patient.removeEffect(ModEffects.PETRIFICUS_TOTALUS);
            patient.removeEffect(MobEffects.BLINDNESS);
        } else {
            LIFTED.forEach(patient::removeEffect);
        }
        Vec3 at = patient.getBoundingBox().getCenter();
        if (patient != caster) {
            SpellHelper.spawnBeam(level, spell, caster.getEyePosition(), at);
        }
        SpellImpactBurstS2CPayload.sendToTracking(patient, at, SpellFamily.LIGHT, spell.getColor(), 14, 0.3f);
        level.playSound(null, caster.blockPosition(), ModSounds.SPELL_CAST_DEFENSE.get(), SoundSource.HOSTILE, 0.7f, 1.35f);
    }

    // ── Apparition ──

    /**
     * Somewhere to stand between {@code min} and {@code max} blocks from {@code around}, on ground near its height;
     * null when a dozen tries find none.
     */
    public static @Nullable Vec3 standingSpot(ServerLevel level, Vec3 around, double min, double max, Entity who) {
        RandomSource random = level.getRandom();
        for (int i = 0; i < 12; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = min + random.nextDouble() * (max - min);
            BlockPos column = BlockPos.containing(around.x + Math.cos(angle) * distance, around.y,
                    around.z + Math.sin(angle) * distance);
            if (!level.isLoaded(column)) {
                continue;
            }
            for (int dy = 3; dy >= -4; dy--) {
                BlockPos feet = column.above(dy);
                if (level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
                        && level.getFluidState(feet).isEmpty()
                        && level.noCollision(who, who.getType().getDimensions()
                                .makeBoundingBox(Vec3.atBottomCenterOf(feet)))) {
                    return Vec3.atBottomCenterOf(feet);
                }
            }
        }
        return null;
    }

    /** The crack and the smoke of Apparating, at either end. */
    public static void crack(ServerLevel level, Vec3 at) {
        level.playSound(null, BlockPos.containing(at), ModSounds.APPARITION_CRACK_WIZARD.get(), SoundSource.NEUTRAL,
                1.0f, 1.0f);
        level.sendParticles(ParticleTypes.POOF, at.x, at.y + 1.0, at.z, 12, 0.3, 0.6, 0.3, 0.02);
    }

    /** Apparates a duellist to between {@code min} and {@code max} blocks from {@code around}. */
    static boolean blink(ServerLevel level, DuellingWizardEntity wizard, Vec3 around, double min, double max) {
        Vec3 to = standingSpot(level, around, min, max, wizard);
        if (to == null) {
            return false;
        }
        crack(level, wizard.position());
        wizard.teleportTo(to.x, to.y, to.z);
        wizard.getNavigation().stop();
        crack(level, to);
        return true;
    }
}
