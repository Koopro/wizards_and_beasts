package at.koopro.wizardsandbeasts.entity.wizard;

import at.koopro.wizardsandbeasts.entity.inferius.InferiusEntity;
import at.koopro.wizardsandbeasts.ministry.law.MagicalOffence;
import at.koopro.wizardsandbeasts.ministry.law.TraceService;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryCasework;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace;
import at.koopro.wizardsandbeasts.ministry.trace.Plea;
import at.koopro.wizardsandbeasts.spell.control.ControlFatigue;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * An Auror: "a highly trained, specialised officer" who hunts Dark wizards (<i>Goblet of Fire</i> ch. 11, 14).
 *
 * <p>They leave ordinary people alone. They go for Dark wizards, Snatchers, poachers and the Inferi Dark wizards raise, for whoever strikes one
 * of them, and for the one wizard they were sent to bring in ({@link #sendAfter}). They take people alive: their
 * spells never finish anybody. Beaten, they Disapparate instead of dying, and attacking one is a charge of its own.
 */
@NullMarked
public class AurorEntity extends DuellingWizardEntity {

    /** A quarry is left this much health, whatever hits them. */
    private static final float SPARED_HEALTH = 3.0f;
    /** Hard difficulty multiplies a mob's magic by this much after the spell has been tempered. */
    private static final float HARD_DIFFICULTY = 1.5f;
    /** One charge of assaulting an Auror covers a whole squad for this long. */
    private static final int ASSAULT_TICKS = 1200;

    /**
     * How near a stunned outlaw they must stand, and for how long, to take them in. One lucky Stunner is not an arrest:
     * the outlaw gets up from the first, and only who goes down again soon after is led away.
     */
    private static final double TAKE_REACH = 3.0;
    private static final int TAKE_TICKS = 20;
    private static final int TAKE_FALLS = 2;
    private static final double OTHERS_RADIUS = 16.0;

    private int taking;
    private @Nullable UUID quarry;
    private long assaultFiledUntil;

    public AurorEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    public WizardNpcType.Side side() {
        return WizardNpcType.Side.AUROR;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, DuellingWizardEntity.class, true,
                (wizard, level) -> !(wizard instanceof AurorEntity)));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, InferiusEntity.class, true));
    }

    // ── a mission ──

    /** Sent to bring in one wizard; see {@code AurorSquads}. Never saved: they go back when the world stops. */
    public void sendAfter(UUID wizard) {
        this.quarry = wizard;
        setPersistenceRequired();
    }

    public @Nullable UUID quarry() {
        return quarry;
    }

    @Override
    public boolean shouldBeSaved() {
        return quarry == null && super.shouldBeSaved();
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    /** Goes in for the arrest once the quarry is down. */
    @Override
    public boolean closesInOn(LivingEntity target) {
        return target.getUUID().equals(quarry) && MinistryCasework.downed(target) || takesIn(target);
    }

    /**
     * Whether a stunned outlaw is theirs to take. Somebody a player holds a case against is left to that player, and
     * nobody is led off while another of their side still stands there with a wand.
     */
    private boolean takesIn(LivingEntity target) {
        return target instanceof DuellingWizardEntity outlaw && outlaw.incapacitated() && outlaw.side() != side()
                && !MinistryCasework.isCulprit(outlaw.getUUID())
                && level().getEntitiesOfClass(DuellingWizardEntity.class, outlaw.getBoundingBox().inflate(OTHERS_RADIUS),
                        other -> other != outlaw && other.isAlive() && other.side().atPeaceWith(outlaw.side())
                                && !other.incapacitated()).isEmpty();
    }

    /** Beside a stunned outlaw long enough, the arrest is made: they are gone with a crack, and alive. */
    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        LivingEntity target = getTarget();
        if (incapacitated() || target == null || distanceToSqr(target) > TAKE_REACH * TAKE_REACH || !takesIn(target)
                || ControlFatigue.recentFalls(target) < TAKE_FALLS) {
            taking = 0;
        } else if (++taking >= TAKE_TICKS) {
            taking = 0;
            WizardCasting.crack(level, target.position());
            target.discard();
            setTarget(null);
        }
    }

    /** With an empty hand, the wizard they came for may give themselves up. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.getUUID().equals(quarry)
                || !player.getItemInHand(hand).isEmpty()) {
            return super.mobInteract(player, hand);
        }
        if (player instanceof ServerPlayer wizard) {
            wizard.sendSystemMessage(Component.translatable("ministry.wizards_and_beasts.aurors.surrender",
                    getDisplayName()));
            // The squad sees the case closed and leaves (AurorSquads.tick).
            MinistryTrace.answer(wizard, Plea.CONTEST);
        }
        return InteractionResult.SUCCESS;
    }

    /** Disapparates. */
    public void leave(ServerLevel level) {
        if (!isRemoved()) {
            WizardCasting.crack(level, position());
            discard();
        }
    }

    // ── taken alive, and hard to kill ──

    @Override
    public float temper(LivingEntity victim, float damage) {
        return Math.max(0.0f, Math.min(damage,
                (victim.getHealth() + victim.getAbsorptionAmount() - SPARED_HEALTH) / HARD_DIFFICULTY));
    }

    @Override
    public void struckBy(LivingEntity attacker) {
        super.struckBy(attacker);
        fileAssault(attacker);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && source.getEntity() instanceof LivingEntity attacker) {
            fileAssault(attacker);
        }
        return hurt;
    }

    private void fileAssault(LivingEntity attacker) {
        if (!(attacker instanceof ServerPlayer player) || !(level() instanceof ServerLevel level)
                || level.getGameTime() < assaultFiledUntil) {
            return;
        }
        for (AurorEntity colleague : level.getEntitiesOfClass(AurorEntity.class, getBoundingBox().inflate(48.0))) {
            colleague.assaultFiledUntil = level.getGameTime() + ASSAULT_TICKS;
        }
        assaultFiledUntil = level.getGameTime() + ASSAULT_TICKS;
        TraceService.report(player, MagicalOffence.AUROR_ASSAULT);
    }

    /** A beaten Auror gets out rather than dying. */
    @Override
    public void die(DamageSource source) {
        if (level() instanceof ServerLevel level && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            setHealth(1.0f);
            leave(level);
            return;
        }
        super.die(source);
    }
}
