package at.koopro.wizardsandbeasts.entity.inferius;

import at.koopro.wizardsandbeasts.entity.creature.AmphibiousMoveControl;
import at.koopro.wizardsandbeasts.entity.inferius.goal.DragUnderGoal;
import at.koopro.wizardsandbeasts.entity.inferius.goal.ShrinkFromFireGoal;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.animation.object.PlayState;
import software.bernie.geckolib.animation.state.AnimationTest;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/**
 * An Inferius: a dead body moved by a Dark wizard's spell.
 *
 * <p>Canon (Half-Blood Prince chs. 4, 21, 26; Deathly Hallows ch. 10): it is a corpse, not a ghost and not a person
 * who came back. It has cloudy eyes, no blood to spill and no mind of its own; it does what the wizard who made it
 * wants. Cutting it achieves next to nothing. It drags the living under water. It fears light and warmth, and fire
 * drives it back.
 *
 * <ul>
 *   <li><b>Whose body.</b> {@link #ofPlayer} makes it the corpse of one player ({@link InferiusRising} does so when
 *       somebody is killed by an Inferius or a Dark wizard). Only that player's id and name are kept and synced; every
 *       client looks the skin up itself and turns it into a corpse ({@link CorpseSkin}). One that was never anybody's
 *       wears a default skin.</li>
 *   <li><b>Whose will.</b> {@link #master()}: it never touches the wizard who made it and turns on whatever that
 *       wizard strikes.</li>
 *   <li><b>Fire.</b> Double damage from it, and {@link ShrinkFromFireGoal} keeps it away from open flames. Everything
 *       else is blunted by {@link #DEAD_FLESH}.</li>
 *   <li><b>Water.</b> It needs no air, walks and swims, and {@link DragUnderGoal} pulls its victim down.</li>
 * </ul>
 */
public class InferiusEntity extends Monster implements GeoEntity {

    /** What it is doing beyond walking and striking, synced as one byte. */
    public enum State {
        NONE, RISING, DRAGGING, SHRINKING;

        private static final State[] VALUES = values();

        public static State byId(int id) {
            return id >= 0 && id < VALUES.length ? VALUES[id] : NONE;
        }
    }

    /** Length of the {@code rise} clip. */
    public static final int RISE_TICKS = 60;
    public static final float FIRE_DAMAGE = 2.0f;
    /** What a blow is still worth against something that is already dead. */
    public static final float DEAD_FLESH = 0.6f;
    /** How long ago the master's own blow may be for it still to be an order. */
    private static final int ORDER_TICKS = 100;
    private static final double CHASE_SPEED = 1.25;

    private static final EntityDataAccessor<Byte> DATA_STATE =
            SynchedEntityData.defineId(InferiusEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<String> DATA_OWNER_ID =
            SynchedEntityData.defineId(InferiusEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_OWNER_NAME =
            SynchedEntityData.defineId(InferiusEntity.class, EntityDataSerializers.STRING);

    private static final String KEY_OWNER = "CorpseOf";
    private static final String KEY_OWNER_NAME = "CorpseName";
    private static final String KEY_MASTER = "Master";

    private static final String MOVEMENT = "movement";
    private static final String STATE = "state";
    private static final String ACTION = "action";

    private static final RawAnimation IDLE = loop("idle");
    private static final RawAnimation WALK = loop("walk");
    private static final RawAnimation CHASE = loop("chase");
    private static final RawAnimation SWIM = loop("swim");
    private static final RawAnimation DRAG = loop("drag");
    private static final RawAnimation SHRINK = loop("recoil");
    private static final RawAnimation RISE = hold("rise");
    private static final RawAnimation DEATH = hold("death");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private int riseTicks;
    private @Nullable UUID master;

    public InferiusEntity(EntityType<? extends InferiusEntity> type, Level level) {
        super(type, level);
        this.moveControl = new AmphibiousMoveControl(this);
    }

    private static RawAnimation loop(String clip) {
        return RawAnimation.begin().thenLoop("animation.inferius." + clip);
    }

    private static RawAnimation once(String clip) {
        return RawAnimation.begin().thenPlay("animation.inferius." + clip);
    }

    private static RawAnimation hold(String clip) {
        return RawAnimation.begin().thenPlayAndHold("animation.inferius." + clip);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.4)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.@NonNull Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STATE, (byte) State.NONE.ordinal());
        builder.define(DATA_OWNER_ID, "");
        builder.define(DATA_OWNER_NAME, "");
    }

    @Override
    protected @NonNull PathNavigation createNavigation(@NonNull Level level) {
        return new AmphibiousPathNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new ShrinkFromFireGoal(this));
        goalSelector.addGoal(2, new DragUnderGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, CHASE_SPEED, true));
        goalSelector.addGoal(6, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, true));
    }

    // ── whose body, whose will ───────────────────────────────────────────────

    /** Makes this the corpse of one player: their skin, their name, and it stays until somebody ends it. */
    public void ofPlayer(UUID id, String name) {
        entityData.set(DATA_OWNER_ID, id.toString());
        entityData.set(DATA_OWNER_NAME, name);
        setPersistenceRequired();
    }

    /** The player whose body this is, or {@code null} for a nameless one. Synced. */
    public @Nullable UUID corpseOf() {
        String id = entityData.get(DATA_OWNER_ID);
        if (id.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException notAnId) {
            return null;
        }
    }

    public String corpseName() {
        return entityData.get(DATA_OWNER_NAME);
    }

    public @Nullable UUID master() {
        return master;
    }

    public void setMaster(@Nullable UUID master) {
        this.master = master;
    }

    @Override
    protected @NonNull Component getTypeName() {
        String name = corpseName();
        return name.isEmpty() ? super.getTypeName()
                : Component.translatable("entity.wizards_and_beasts.inferius.of", name);
    }

    /** Never the wizard who made it, and never another of the dead. */
    @Override
    public boolean canAttack(@NonNull LivingEntity target) {
        return !(target instanceof InferiusEntity) && !target.getUUID().equals(master) && super.canAttack(target);
    }

    /** What the master strikes is an order. */
    private void obey(ServerLevel level) {
        if (master == null || !(level.getEntity(master) instanceof LivingEntity wizard)) {
            return;
        }
        LivingEntity struck = wizard.getLastHurtMob();
        if (struck != null && struck != this && struck.isAlive() && struck != getTarget()
                && wizard.tickCount - wizard.getLastHurtMobTimestamp() < ORDER_TICKS
                && distanceToSqr(struck) < 24 * 24 && canAttack(struck)) {
            setTarget(struck);
        }
    }

    // ── state ────────────────────────────────────────────────────────────────

    public State state() {
        return State.byId(entityData.get(DATA_STATE));
    }

    public void setState(State state) {
        entityData.set(DATA_STATE, (byte) state.ordinal());
    }

    /** Back to nothing in particular if it is still in {@code state}; a goal never ends another's. */
    public void clearState(State state) {
        if (state() == state) {
            setState(State.NONE);
        }
    }

    /** Lies where it fell and gets up: {@link #RISE_TICKS} in which it can be struck but does nothing. */
    public void startRising() {
        riseTicks = RISE_TICKS;
        setState(State.RISING);
    }

    public boolean isRising() {
        return state() == State.RISING;
    }

    @Override
    public boolean isImmobile() {
        return super.isImmobile() || isRising();
    }

    @Override
    protected void customServerAiStep(@NonNull ServerLevel level) {
        super.customServerAiStep(level);
        if (tickCount % 10 == 0) {
            obey(level);
        }
        setAggressive(getTarget() != null);
    }

    /** Outside the AI step: a body that is getting up is immobile, and vanilla runs no AI for one of those. */
    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel level && riseTicks > 0) {
            if (--riseTicks == 0) {
                clearState(State.RISING);
            } else if (riseTicks % 8 == 0) {
                BlockState ground = getBlockStateOn();
                if (!ground.isAir()) {
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground),
                            getX(), getY() + 0.1, getZ(), 6, 0.4, 0.05, 0.4, 0.02);
                }
            }
        }
    }

    // ── harm ─────────────────────────────────────────────────────────────────

    /** What one blow is worth: fire doubles, everything else meets dead flesh. */
    public static float felt(float amount, boolean fire, boolean absolute) {
        return absolute ? amount : amount * (fire ? FIRE_DAMAGE : DEAD_FLESH);
    }

    @Override
    public boolean hurtServer(@NonNull ServerLevel level, @NonNull DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, felt(amount, source.is(DamageTypeTags.IS_FIRE),
                source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)));
        if (hurt && !isRising()) {
            triggerAnim(ACTION, "hit");
        }
        return hurt;
    }

    @Override
    public boolean doHurtTarget(@NonNull ServerLevel level, @NonNull Entity target) {
        triggerAnim(ACTION, random.nextBoolean() ? "attack" : "attack_swipe");
        return super.doHurtTarget(level, target);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    /** It lies under water, where the default check would turn every one of them away. */
    @Override
    public boolean checkSpawnObstruction(net.minecraft.world.level.LevelReader level) {
        return level.isUnobstructed(this);
    }

    // ── sound ────────────────────────────────────────────────────────────────

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return isInWater() ? SoundEvents.DROWNED_AMBIENT_WATER : SoundEvents.DROWNED_AMBIENT;
    }

    @Override
    protected @NonNull SoundEvent getHurtSound(@NonNull DamageSource source) {
        return isInWater() ? SoundEvents.DROWNED_HURT_WATER : SoundEvents.DROWNED_HURT;
    }

    @Override
    protected @NonNull SoundEvent getDeathSound() {
        return isInWater() ? SoundEvents.DROWNED_DEATH_WATER : SoundEvents.DROWNED_DEATH;
    }

    /** Lower than a drowned's: a grown body with no breath behind it. */
    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.75f;
    }

    // ── saving ───────────────────────────────────────────────────────────────

    @Override
    protected void addAdditionalSaveData(@NonNull ValueOutput output) {
        super.addAdditionalSaveData(output);
        UUID owner = corpseOf();
        if (owner != null) {
            output.store(KEY_OWNER, UUIDUtil.CODEC, owner);
            output.putString(KEY_OWNER_NAME, corpseName());
        }
        if (master != null) {
            output.store(KEY_MASTER, UUIDUtil.CODEC, master);
        }
    }

    @Override
    protected void readAdditionalSaveData(@NonNull ValueInput input) {
        super.readAdditionalSaveData(input);
        entityData.set(DATA_OWNER_ID, input.read(KEY_OWNER, UUIDUtil.CODEC).map(UUID::toString).orElse(""));
        entityData.set(DATA_OWNER_NAME, input.getStringOr(KEY_OWNER_NAME, ""));
        master = input.read(KEY_MASTER, UUIDUtil.CODEC).orElse(null);
    }

    // ── GeckoLib ─────────────────────────────────────────────────────────────

    /** Movement first, state over it, blows on top: the last controller to touch a bone wins. */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<InferiusEntity>(MOVEMENT, 5, this::movementClip));
        controllers.add(new AnimationController<InferiusEntity>(STATE, 5, this::stateClip));
        controllers.add(new AnimationController<InferiusEntity>(ACTION, 2, test -> PlayState.STOP)
                .triggerableAnim("attack", once("attack"))
                .triggerableAnim("attack_swipe", once("attack_swipe"))
                .triggerableAnim("hit", once("hit")));
    }

    private PlayState movementClip(AnimationTest<InferiusEntity> test) {
        if (isInWater() && !onGround()) {
            return test.setAndContinue(SWIM);
        }
        return test.setAndContinue(!test.isMoving() ? IDLE : isAggressive() ? CHASE : WALK);
    }

    private PlayState stateClip(AnimationTest<InferiusEntity> test) {
        if (isDeadOrDying()) {
            return test.setAndContinue(DEATH);
        }
        return switch (state()) {
            case RISING -> test.setAndContinue(RISE);
            case DRAGGING -> test.setAndContinue(DRAG);
            case SHRINKING -> test.setAndContinue(SHRINK);
            case NONE -> PlayState.STOP;
        };
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
