package at.koopro.wizardsandbeasts.entity.beast;

import at.koopro.wizardsandbeasts.creature.profile.CreatureActivity;
import at.koopro.wizardsandbeasts.entity.GeoEntityBase;
import at.koopro.wizardsandbeasts.entity.beast.ai.HideBehindTrunkGoal;
import at.koopro.wizardsandbeasts.entity.beast.ai.HidebehindStalkGoal;
import at.koopro.wizardsandbeasts.entity.beast.ai.ShownBlowGoal;
import at.koopro.wizardsandbeasts.util.AnimHelper;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.object.PlayState;

/**
 * Hidebehind — a forest stalker, invisible to anyone looking straight at it, vulnerable to attacks
 * from its own blind spot.
 *
 * <p>Visibility reuses the exact per-local-viewer hook {@link ThestralEntity} established
 * ({@code isInvisible()} always true, {@code isInvisibleTo(Player)} decides per viewer) but on a purely
 * geometric condition instead of a synced flag: the passed-in {@code player} — confirmed
 * (Phase 1 research) to be the local client viewer when this is consulted client-side — is checked
 * directly against its own eye position/view vector, no network sync needed at all. The gaze-meeting
 * dot-product itself mirrors {@code DeathGazeGoal}'s technique, just inverted (visible when NOT faced).
 */
public class HidebehindEntity extends GeoEntityBase {

    private static final double FACE_DOT_THRESHOLD = 0.75;
    private static final float BEHIND_DAMAGE_MULTIPLIER = 3.0f;

    /** One-shots (strike, hit, death), registered after movement so they override the loop. */
    public static final String ACTION = "hidebehind_action";
    /** Ticks from raising its arms to the blow. */
    private static final int STRIKE_WINDUP = 8;
    /** How long it can be seen plainly after it strikes or is struck: it has given itself away. */
    static final int REVEAL_TICKS = 50;
    /** By day it keeps to its hiding place and takes only who walks right up to it. */
    private static final double DAY_REACH = 6.0;

    private static final EntityDataAccessor<Boolean> DATA_REVEALED =
            SynchedEntityData.defineId(HidebehindEntity.class, EntityDataSerializers.BOOLEAN);

    private int revealedFor;

    public HidebehindEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 35.0)
                .add(Attributes.MOVEMENT_SPEED, 0.22)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_REVEALED, false);
    }

    /** Seen by everyone for a moment, whichever way they look: it has just struck, or been struck. */
    public boolean revealed() {
        return entityData.get(DATA_REVEALED);
    }

    private void giveItselfAway() {
        revealedFor = REVEAL_TICKS;
        entityData.set(DATA_REVEALED, true);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (revealedFor > 0 && --revealedFor == 0) {
            entityData.set(DATA_REVEALED, false);
        }
        if (getTarget() instanceof Player player && !hunts(player)) {
            setTarget(null);
        }
    }

    /** How far from it a person is worth hunting now: a creature of the night (Fantastic Beasts). */
    public double huntingRange() {
        return level().isBrightOutside() ? DAY_REACH : getAttributeValue(Attributes.FOLLOW_RANGE);
    }

    private boolean hunts(LivingEntity person) {
        double range = Math.max(huntingRange(), getLastHurtByMob() == person ? 16.0 : 0.0);
        return distanceToSqr(person) <= range * range;
    }

    @Override
    public boolean fightsForItself() {
        return true;
    }

    @Override
    public boolean isInvisible() {
        return !revealed() && isAlive();
    }

    @Override
    public boolean isInvisibleTo(Player player) {
        if (!isInvisible()) {
            return false;
        }
        if (!level().isClientSide()) {
            return true;
        }
        Vec3 toMe = position().add(0, getBbHeight() * 0.5, 0).subtract(player.getEyePosition()).normalize();
        double dot = player.getViewVector(1.0f).dot(toMe);
        return dot > FACE_DOT_THRESHOLD;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        float finalAmount = amount;
        if (source.getEntity() instanceof LivingEntity attacker) {
            float yawRad = getYRot() * Mth.DEG_TO_RAD;
            Vec3 forward = new Vec3(-Mth.sin(yawRad), 0, Mth.cos(yawRad));
            Vec3 toAttacker = attacker.position().subtract(position()).normalize();
            if (forward.dot(toAttacker) < -0.3) {
                finalAmount *= BEHIND_DAMAGE_MULTIPLIER;
            }
        }
        boolean hurt = super.hurtServer(level, source, finalAmount);
        if (hurt && isAlive()) {
            giveItselfAway();
            triggerAnim(ACTION, "hit");
        }
        return hurt;
    }

    @Override
    public void die(DamageSource cause) {
        if (!level().isClientSide()) {
            triggerAnim(ACTION, "death");
        }
        super.die(cause);
    }

    private void raiseItsArms() {
        giveItselfAway();
        triggerAnim(ACTION, "attack");
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new HideBehindTrunkGoal(this));
        goalSelector.addGoal(2, new HidebehindStalkGoal(this));
        goalSelector.addGoal(3, new ShownBlowGoal(this, 1.2, STRIKE_WINDUP, this::raiseItsArms) {
            @Override
            public void start() {
                super.start();
                setActivity(CreatureActivity.RUN);
            }

            @Override
            public void stop() {
                super.stop();
                setActivity(CreatureActivity.IDLE);
            }
        });
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        // Ecology: rest by day, keep apart, flee fire. Its own stalk and melee goals keep the hunting and the fight.
        goalSelector.addGoal(4, new at.koopro.wizardsandbeasts.creature.ecology.EcologyGoal(this, java.util.Set.of(
                at.koopro.wizardsandbeasts.creature.ecology.EcologyIntent.HUNT,
                at.koopro.wizardsandbeasts.creature.ecology.EcologyIntent.STALK,
                at.koopro.wizardsandbeasts.creature.ecology.EcologyIntent.WARN_INTRUDER,
                at.koopro.wizardsandbeasts.creature.ecology.EcologyIntent.DEFEND_TERRITORY)));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                (person, level) -> hunts(person)));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(AnimHelper.<HidebehindEntity>activityController("hidebehind", 5, "walk", ACTION, beast -> null));
        controllers.add(AnimHelper.withSleepBridges(
                new AnimationController<HidebehindEntity>(ACTION, 0, test -> PlayState.STOP), "hidebehind")
                .triggerableAnim("attack", AnimHelper.playOnce("hidebehind", "attack"))
                .triggerableAnim("hit", AnimHelper.playOnce("hidebehind", "hit"))
                .triggerableAnim("death", AnimHelper.playOnce("hidebehind", "death")));
    }
}
