package at.koopro.wizardsandbeasts.entity.wizard;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.creature.bond.BondableBeast;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.entity.spell.SpellClashEntity;
import at.koopro.wizardsandbeasts.entity.spell.SpellProjectileEntity;
import at.koopro.wizardsandbeasts.item.wand.WandItem;
import at.koopro.wizardsandbeasts.util.WandHelper;
import at.koopro.wizardsandbeasts.wand.stat.WandCore;
import at.koopro.wizardsandbeasts.wand.stat.WandFlexibility;
import at.koopro.wizardsandbeasts.wand.stat.WandLength;
import at.koopro.wizardsandbeasts.wand.stat.WandWood;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A wizard with a wand who is not a player. One class for every kind on both sides: what differs is
 * {@code wizard_npcs/<id>.json} ({@link WizardNpcType}).
 *
 * <p>Implements {@link Npc}, so the Ministry counts them as a person: an Unforgivable on a Death Eater is still an
 * Unforgivable.
 *
 * <p>What they wear is synced as item stacks and drawn by the same renderers a player's robe is. The stacks are not
 * equipment: they protect nobody and are never dropped, and they are rebuilt from the kind's file on every load.
 */
@NullMarked
public abstract class DuellingWizardEntity extends PathfinderMob implements Npc {

    /** Most wearables one figure is drawn in. */
    public static final int MAX_PIECES = 5;
    /** How long somebody stays without a wand that was struck from their hand. */
    static final int REARM_TICKS = 160;
    /** Within this distance somebody of their own side keeps a weak nerve up. */
    private static final double COMPANY_RADIUS = 24.0;
    /** From the first jinx one shield can be raised every this many ticks. */
    private static final int SHIELD_COOLDOWN = 90;
    /** The shortest and longest a wizard holds their side of a spell clash, in ticks, before the wand gives. */
    private static final int CLASH_HOLD_MIN = 50;
    public static final int CLASH_HOLD_MAX = 160;

    /** What the wand arm is doing. Synced; the client poses the arm by it. */
    public enum Stance { IDLE, READY, CASTING }

    private static final EntityDataAccessor<String> DATA_TYPE =
            SynchedEntityData.defineId(DuellingWizardEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_FACE =
            SynchedEntityData.defineId(DuellingWizardEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_STANCE =
            SynchedEntityData.defineId(DuellingWizardEntity.class, EntityDataSerializers.INT);
    private static final List<EntityDataAccessor<ItemStack>> DATA_PIECES = List.of(
            SynchedEntityData.defineId(DuellingWizardEntity.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(DuellingWizardEntity.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(DuellingWizardEntity.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(DuellingWizardEntity.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(DuellingWizardEntity.class, EntityDataSerializers.ITEM_STACK));

    private float armRaise;
    private float armRaiseBefore;
    /** Ticks left without the wand; the wand itself waits in {@link #lostWand}. */
    private int unarmedTicks;
    private ItemStack lostWand = ItemStack.EMPTY;
    private int shieldCooldown;
    /** The last bolt this wizard decided about, so one bolt is one decision. */
    private int answeredBolt = -1;
    /** The spell clash this wizard is locked in, and the tick at which they can hold it no longer. */
    private @Nullable SpellClashEntity clash;
    private int clashHeldUntil;

    protected DuellingWizardEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.xpReward = 8;
        if (getNavigation() instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 28.0);
    }

    /** Whose side they are on. */
    public abstract WizardNpcType.Side side();

    // ── who they are ──

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TYPE, "");
        builder.define(DATA_FACE, "face_00");
        builder.define(DATA_STANCE, 0);
        for (EntityDataAccessor<ItemStack> piece : DATA_PIECES) {
            builder.define(piece, ItemStack.EMPTY);
        }
    }

    /** The kind's id ({@code wizard_npcs/<id>.json}). */
    public String kindId() {
        return entityData.get(DATA_TYPE);
    }

    /** The kind, on the server; null when its file has gone from the datapack. */
    public @Nullable WizardNpcType kind() {
        return WizardNpcTypes.get(kindId());
    }

    /** The face sheet's name under {@code textures/entity/wizard/}. */
    public String face() {
        return entityData.get(DATA_FACE);
    }

    public Stance stance() {
        return Stance.values()[Math.clamp(entityData.get(DATA_STANCE), 0, Stance.values().length - 1)];
    }

    public void setStance(Stance stance) {
        entityData.set(DATA_STANCE, stance.ordinal());
    }

    /** How far the wand arm is up, 0 to 1; eased on the client from the synced stance. */
    public float armRaise(float partialTick) {
        return Mth.lerp(partialTick, armRaiseBefore, armRaise);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            armRaiseBefore = armRaise;
            float to = switch (stance()) {
                case IDLE -> 0.0f;
                case READY -> 0.55f;
                case CASTING -> 1.0f;
            };
            armRaise += (to - armRaise) * 0.35f;
            if (to == 0.0f && armRaise < 0.01f) {
                armRaise = 0.0f;
            }
        }
    }

    /** What they are drawn in, in the order it is drawn. */
    public List<ItemStack> worn() {
        List<ItemStack> worn = new ArrayList<>(MAX_PIECES);
        for (EntityDataAccessor<ItemStack> piece : DATA_PIECES) {
            ItemStack stack = entityData.get(piece);
            if (!stack.isEmpty()) {
                worn.add(stack);
            }
        }
        return worn;
    }

    /** Makes this wizard one of {@code id}'s kind: a face, the outfit, a wand of their own, full health. */
    public void become(Identifier id) {
        WizardNpcType type = WizardNpcTypes.get(id.toString());
        entityData.set(DATA_TYPE, id.toString());
        if (type == null) {
            return;
        }
        entityData.set(DATA_FACE, WizardNpcTypes.drawFace(getRandom(), type));
        if (getMainHandItem().isEmpty()) {
            setItemSlot(EquipmentSlot.MAINHAND, wandOf());
        }
        setItemSlot(EquipmentSlot.OFFHAND, type.offhand().flatMap(BuiltInRegistries.ITEM::getOptional)
                .map(ItemStack::new).orElse(ItemStack.EMPTY));
        // Neither is loot: a wand is chosen, bought or won, not farmed.
        setDropChance(EquipmentSlot.MAINHAND, 0.0f);
        setDropChance(EquipmentSlot.OFFHAND, 0.0f);
        dress(type);
        setHealth(getMaxHealth());
    }

    /** Applies what the kind's file says and the entity does not save: the outfit, health and size. */
    private void dress(WizardNpcType type) {
        for (int i = 0; i < DATA_PIECES.size(); i++) {
            entityData.set(DATA_PIECES.get(i), i < type.outfit().size() ? type.outfit().get(i).stack() : ItemStack.EMPTY);
        }
        base(Attributes.MAX_HEALTH, type.health());
        base(Attributes.SCALE, type.scale());
        base(Attributes.MOVEMENT_SPEED, type.manner().speed());
        base(Attributes.FOLLOW_RANGE, type.manner().followRange());
    }

    private void base(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
                      double value) {
        AttributeInstance instance = getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    private ItemStack wandOf() {
        return WandItem.createWand(Util.getRandom(WandWood.values(), getRandom()),
                Util.getRandom(new WandCore[]{WandCore.PHOENIX_FEATHER, WandCore.DRAGON_HEARTSTRING,
                        WandCore.UNICORN_HAIR}, getRandom()),
                Util.getRandom(WandLength.values(), getRandom()),
                Util.getRandom(WandFlexibility.values(), getRandom()));
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                                  EntitySpawnReason reason, @Nullable SpawnGroupData group) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, group);
        setLeftHanded(false);
        if (kindId().isEmpty()) {
            Identifier drawn = WizardNpcTypes.draw(getRandom(), side(), Integer.MAX_VALUE);
            if (drawn != null) {
                become(drawn);
            }
        }
        return result;
    }

    @Override
    protected Component getTypeName() {
        Identifier id = Identifier.tryParse(kindId());
        return kindId().isEmpty() || id == null ? super.getTypeName()
                : Component.translatable("wizard_npc." + id.getNamespace() + "." + id.getPath());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Kind", kindId());
        output.putString("Face", face());
        if (!lostWand.isEmpty()) {
            output.store("LostWand", ItemStack.CODEC, lostWand);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.getString("Face").ifPresent(face -> entityData.set(DATA_FACE, face));
        input.getString("Kind").ifPresent(kind -> {
            entityData.set(DATA_TYPE, kind);
            WizardNpcType type = WizardNpcTypes.get(kind);
            if (type != null) {
                float health = getHealth();
                dress(type);
                setHealth(Math.min(health, getMaxHealth()));
            }
        });
        lostWand = input.read("LostWand", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }

    // ── what they do ──

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new DuelGoal(this));
        goalSelector.addGoal(3, new OpenDoorGoal(this, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    /** Whether they hold the wand they fight with. */
    public boolean armed() {
        return WandHelper.isWand(getMainHandItem());
    }

    /**
     * Their bolt met another and the two wands are locked. How long they hold is drawn once, longer for a stronger
     * kind: without an end, two equals would stand there until one of them died of something else.
     */
    public void enterClash(SpellClashEntity clash) {
        WizardNpcType kind = kind();
        this.clash = clash;
        clashHeldUntil = tickCount + Mth.clamp(Math.round((60 + getRandom().nextInt(70)) * (kind == null ? 1.0f : kind.power())),
                CLASH_HOLD_MIN, CLASH_HOLD_MAX);
    }

    public boolean inClash() {
        return clash != null && !clash.isRemoved();
    }

    /** Whether they still hold their side of the clash they are in. */
    public boolean holdsClash() {
        return inClash() && armed() && !silenced() && tickCount < clashHeldUntil;
    }

    /** Stunned, petrified or tongue-tied: no spell leaves the wand. */
    public boolean silenced() {
        return incapacitated() || hasEffect(ModEffects.LANGLOCK);
    }

    /** Stunned or petrified: nothing moves. */
    public boolean incapacitated() {
        return hasEffect(ModEffects.STUPEFY) || hasEffect(ModEffects.PETRIFICUS_TOTALUS);
    }

    @Override
    public boolean isImmobile() {
        return super.isImmobile() || incapacitated();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (unarmedTicks > 0 && --unarmedTicks == 0) {
            setItemSlot(EquipmentSlot.MAINHAND, lostWand.isEmpty() ? wandOf() : lostWand);
            lostWand = ItemStack.EMPTY;
        } else if (unarmedTicks == 0 && !lostWand.isEmpty()) {
            unarmedTicks = 1; // saved while disarmed
        }
        if (shieldCooldown > 0) {
            shieldCooldown--;
        }
        LivingEntity target = getTarget();
        if (target != null && isAlliedTo(target)) {
            setTarget(null);
        } else if (target != null && tickCount % 2 == 0 && shieldCooldown == 0 && armed() && !silenced()
                && !inClash()) {
            watchForBolts(level);
        }
    }

    /** Answers a bolt flying at them, once per bolt, by the odds their kind has. Only runs while they duel. */
    private void watchForBolts(ServerLevel level) {
        WizardNpcType kind = kind();
        if (kind == null || kind.shield() <= 0.0f) {
            return;
        }
        for (SpellProjectileEntity bolt : level.getEntitiesOfClass(SpellProjectileEntity.class,
                getBoundingBox().inflate(9.0), bolt -> bolt.getOwner() != this && bolt.getId() != answeredBolt)) {
            Vec3 toMe = getBoundingBox().getCenter().subtract(bolt.position());
            Vec3 flight = bolt.getDeltaMovement();
            if (flight.lengthSqr() < 1.0e-4 || toMe.normalize().dot(flight.normalize()) < 0.9
                    || bolt.getOwner() instanceof LivingEntity caster && isAlliedTo(caster)) {
                continue;
            }
            answeredBolt = bolt.getId();
            if (getRandom().nextFloat() < kind.shield() && WizardCasting.raiseShield(level, this)) {
                shieldCooldown = SHIELD_COOLDOWN;
            }
            return;
        }
    }

    /**
     * The wand is struck from their hand. It spins off as something to look at, not to pick up, and they have it (or
     * another) back after {@link #REARM_TICKS}.
     */
    public void disarm(ServerLevel level, Vec3 along) {
        ItemStack wand = getMainHandItem();
        if (wand.isEmpty()) {
            return;
        }
        lostWand = wand.copy();
        unarmedTicks = REARM_TICKS;
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        ItemEntity flying = new ItemEntity(level, getX(), getEyeY() - 0.2, getZ(), wand.copy());
        flying.setDeltaMovement(along.x * 0.5, 0.35, along.z * 0.5);
        flying.setNeverPickUp();
        flying.lifespan = REARM_TICKS;
        level.addFreshEntity(flying);
    }

    /** A spell of {@code attacker}'s reached them, whether or not it hurt. */
    public void struckBy(LivingEntity attacker) {
        if (attacker != this && !isAlliedTo(attacker) && canAttack(attacker)) {
            setLastHurtByMob(attacker);
        }
    }

    /** Whether they walk up to {@code target} instead of duelling them. */
    public boolean closesInOn(LivingEntity target) {
        return false;
    }

    /** Whether their nerve has gone: they run from {@code DuelGoal}'s target instead of standing up to it. */
    public boolean runs() {
        WizardNpcType kind = kind();
        return kind != null && switch (kind.manner().nerve()) {
            case STEADY -> false;
            case NEVER -> true;
            case IN_COMPANY -> level().getEntitiesOfClass(DuellingWizardEntity.class,
                    getBoundingBox().inflate(COMPANY_RADIUS), other -> other != this && other.isAlive()
                            && other.side() == side()).isEmpty();
        };
    }

    /** A blow at arm's length. */
    void strike(ServerLevel level, LivingEntity target, float damage) {
        swing(InteractionHand.MAIN_HAND);
        if (target.hurtServer(level, level.damageSources().mobAttack(this), damage)) {
            wound(target);
        }
    }

    /** What a blow of theirs leaves behind besides the hurt. */
    protected void wound(LivingEntity target) {}

    /** Somebody's pet or bonded creature. */
    static boolean belongsToSomebody(LivingEntity creature) {
        return creature instanceof BondableBeast beast && beast.bondOwner() != null
                || creature instanceof TamableAnimal pet && pet.isTame();
    }

    /** Whether a bolt of theirs flies past {@code other} instead of striking them. */
    public boolean sparesFromBolts(Entity other) {
        return other != getTarget() && isAlliedTo(other);
    }

    /** What is left of a spell's damage on {@code victim}. */
    public float temper(LivingEntity victim, float damage) {
        return damage;
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return super.considersEntityAsAlly(other)
                || other instanceof DuellingWizardEntity wizard && wizard.side().atPeaceWith(side());
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && source.getEntity() instanceof LivingEntity attacker
                && attacker != this && isAlliedTo(attacker)) {
            return false;
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PLAYER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PLAYER_DEATH;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
    }
}
