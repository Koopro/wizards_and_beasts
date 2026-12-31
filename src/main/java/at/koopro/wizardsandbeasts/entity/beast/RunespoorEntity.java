package at.koopro.wizardsandbeasts.entity.beast;

import at.koopro.wizardsandbeasts.creature.profile.CreatureActivity;
import at.koopro.wizardsandbeasts.entity.GeoEntityBase;
import at.koopro.wizardsandbeasts.entity.beast.ai.RunespoorDreamGoal;
import at.koopro.wizardsandbeasts.entity.beast.ai.ShownBlowGoal;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import at.koopro.wizardsandbeasts.util.AnimHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.entity.PartEntity;
import org.jspecify.annotations.Nullable;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.object.PlayState;

/**
 * Runespoor — a three-headed serpent. Each head is a separate {@link RunespoorHeadPart} hitbox routed
 * through {@link #hurtFromHead}, but all three share one health pool (this entity's own). Bespoke,
 * not datapack-driven: multi-part health/behaviour has no equivalent in the single-hitbox
 * {@code CreatureDefinition}/{@code GenericBeastEntity} model, matching how {@link ThestralEntity} and
 * its siblings opt out of that system for behaviour vanilla can't express generically.
 *
 * <p>The three heads are pure hit-detection hitboxes, not independently rendered — GeckoLib
 * multi-part entities draw once through the parent's own model (a single rig with three head bones);
 * the parts exist only so a player can land a hit on a specific head, which then decides <em>how</em>
 * the shared health pool reacts (mirrors vanilla {@code EnderDragon}/{@code EnderDragonPart}: different
 * defense per part, single point of health).
 *
 * <p>What the heads do ({@link RunespoorHead}):
 * <ul>
 *   <li><b>Planner:</b> leads. Struck, the snake forgets for a moment where it was going.</li>
 *   <li><b>Dreamer:</b> holds the whole snake still for long spells ({@link RunespoorDreamGoal}).</li>
 *   <li><b>Critic:</b> hisses without end, and its bite is the venomous one. Struck, it bites back.</li>
 * </ul>
 *
 * <p>No source calls it a hunter of people, so it does not attack on sight: it warns whoever comes onto its ground,
 * and strikes whoever stays (ecology: territorial) or hurts it. That warning is this mod's reading, not canon.
 */
public class RunespoorEntity extends GeoEntityBase {

    /** One-shots (bites, hit, death), registered after movement so they override the loop. */
    public static final String ACTION = "runespoor_action";

    /** Ticks from the start of a bite to its fangs. */
    private static final int BITE_WINDUP = 7;
    /** The critic's venom, on a bite and when it bites back. */
    private static final int VENOM_TICKS = 160;
    private static final int RETORT_VENOM_TICKS = 80;
    private static final double RETORT_REACH = 3.5;
    /** How long the snake is at a loss once its planner is struck. */
    static final int AT_A_LOSS_TICKS = 40;
    /** It drives people off, it does not hunt them: past this it lets them go. */
    private static final double PURSUIT = 18.0;

    private final RunespoorHeadPart[] parts;
    /** Bites so far: whose turn it is. */
    private int bites;
    /** The head already drawn back to bite, or {@code null}. */
    private @Nullable RunespoorHead striking;
    private int atALoss;

    public RunespoorEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        RunespoorHead[] heads = RunespoorHead.values();
        this.parts = new RunespoorHeadPart[heads.length];
        for (int i = 0; i < heads.length; i++) {
            parts[i] = new RunespoorHeadPart(this, heads[i], 0.5f, 0.45f);
        }
        // Reserve the ids right after this one for the heads, as vanilla's EnderDragon does (MC-158205): a part
        // keeps its own counter id otherwise, which differs between client and server, so a click on a head
        // named an entity the server did not know (Beast Renaissance D4).
        setId(ENTITY_COUNTER.getAndAdd(parts.length + 1) + 1);
    }

    /** The heads' ids follow the body's, on both sides, so a hit on a head reaches the server as that head. */
    @Override
    public void setId(int id) {
        super.setId(id);
        if (parts != null) {
            for (int i = 0; i < parts.length; i++) {
                parts[i].setId(id + i + 1);
            }
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return parts;
    }

    @Override
    public boolean fightsForItself() {
        return true;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        // Ecology: sleeps at night, stalks prey, warns and drives off intruders, keeps apart, flees fire.
        goalSelector.addGoal(1, new at.koopro.wizardsandbeasts.creature.ecology.EcologyGoal(this, java.util.Set.of()));
        goalSelector.addGoal(2, new ShownBlowGoal(this, 1.2, BITE_WINDUP, this::drawBack) {
            @Override
            public boolean canUse() {
                return atALoss == 0 && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return atALoss == 0 && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(3, new RunespoorDreamGoal(this));
        goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        // Both sides: the client picks a head by its box, so the box has to be where the head is there too.
        // Positioned only on the server, the client's heads sat at the spawn origin and could never be clicked.
        for (RunespoorHeadPart part : parts) {
            place(part);
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (atALoss > 0) {
            atALoss--;
        }
        LivingEntity target = getTarget();
        if (target != null && distanceToSqr(target) > PURSUIT * PURSUIT) {
            setTarget(null);
        }
    }

    private void place(RunespoorHeadPart part) {
        RunespoorHead head = part.head();
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        double x = getX() + head.left() * Mth.cos(yaw) - head.forward() * Mth.sin(yaw);
        double z = getZ() + head.left() * Mth.sin(yaw) + head.forward() * Mth.cos(yaw);
        part.setPos(x, getY() + head.up() - part.getBbHeight() * 0.5, z);
    }

    // ── the heads ─────────────────────────────────────────────────────────────

    /** The next head draws back to bite. */
    private void drawBack() {
        striking = RunespoorHead.biting(bites++);
        triggerAnim(ACTION, striking.biteClip());
        playSound(getAmbientSound(), 1.0f, 0.8f);
    }

    /** The bite of whichever head drew back; prey is bitten by the critic, the moment it is caught. */
    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        if (striking == null) {
            drawBack();
        }
        RunespoorHead head = striking;
        striking = null;
        boolean hurt = super.doHurtTarget(level, target);
        if (hurt && head == RunespoorHead.CRITIC && target instanceof LivingEntity bitten) {
            bitten.addEffect(new MobEffectInstance(MobEffects.POISON, VENOM_TICKS, 1), this);
        }
        return hurt;
    }

    /**
     * Routes damage landed on a specific head to the shared health pool (this entity's own), and lets that head
     * answer: a struck planner loses the thread, a struck critic bites back.
     */
    boolean hurtFromHead(RunespoorHeadPart part, ServerLevel level, DamageSource source, float amount) {
        boolean hurt = this.hurtServer(level, source, amount);
        if (!hurt || !isAlive()) {
            return hurt;
        }
        if (part.head() == RunespoorHead.PLANNER) {
            atALoss = AT_A_LOSS_TICKS;
            striking = null;
            getNavigation().stop();
        } else if (part.head() == RunespoorHead.CRITIC && source.getEntity() instanceof LivingEntity attacker
                && distanceToSqr(attacker) <= RETORT_REACH * RETORT_REACH) {
            triggerAnim(ACTION, RunespoorHead.CRITIC.biteClip());
            attacker.addEffect(new MobEffectInstance(MobEffects.POISON, RETORT_VENOM_TICKS, 0), this);
        }
        return hurt;
    }

    /** Whether its planner was struck a moment ago and it does not know what it was about to do. */
    public boolean atALoss() {
        return atALoss > 0;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && isAlive()) {
            triggerAnim(ACTION, "hit");
        }
        return hurt;
    }

    @Override
    public void die(DamageSource cause) {
        if (!level().isClientSide()) {
            triggerAnim(ACTION, "death");
            for (RunespoorHeadPart part : parts) {
                part.discard();
            }
        }
        super.die(cause);
    }

    // ── voice ─────────────────────────────────────────────────────────────────

    /** The critic, commenting. */
    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.RUNESPOOR_HISS.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 60;
    }

    /** Asleep, even the critic is quiet. */
    @Override
    public void playAmbientSound() {
        if (activity() != CreatureActivity.SLEEP) {
            super.playAmbientSound();
        }
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.RUNESPOOR_HISS.get();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(AnimHelper.<RunespoorEntity>activityController("runespoor", 5, "walk", ACTION, snake -> null));
        AnimationController<RunespoorEntity> action = new AnimationController<>(ACTION, 0, test -> PlayState.STOP);
        for (RunespoorHead head : RunespoorHead.values()) {
            action.triggerableAnim(head.biteClip(), AnimHelper.playOnce("runespoor", head.biteClip()));
        }
        controllers.add(action.triggerableAnim("hit", AnimHelper.playOnce("runespoor", "hit"))
                .triggerableAnim("death", AnimHelper.playOnce("runespoor", "death")));
    }
}
