package at.koopro.wizardsandbeasts.travel.knightbus;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.location.LocationProgression;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animatable.manager.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Knight Bus (PoA ch. 3): there with a bang, down the road to whoever held out their wand hand, a while at the kerb,
 * and gone with a bang. It is seen and ridden; it changes no block and hurts nobody, and whoever is in its way finds
 * themselves beside it. Never saved.
 */
@NullMarked
public class KnightBusEntity extends Entity implements GeoEntity {

    public enum Phase { ARRIVING, STANDING, LEAVING }

    static final int ARRIVE_TICKS = 30;
    private static final int BRAKE_FROM = 14;
    static final int LEAVE_TICKS = 26;
    private static final int START_TICKS = 10;
    /** How far off it is there with a bang. */
    static final double RUN_UP = 24.0;
    /** A minute without anybody, and it is off again. */
    static final int WAIT_TICKS = 1200;
    /** At the end of a ride it does not wait for long. */
    static final int DROP_TICKS = 140;
    /** From the first rider on board until it leaves. */
    static final int BOARDING_TICKS = 40;
    static final int SEATS = 8;
    private static final double FLOOR = 10.0 / 16.0;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(KnightBusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BRAKING =
            SynchedEntityData.defineId(KnightBusEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.knight_bus.idle");
    private static final RawAnimation DRIVE = RawAnimation.begin().thenLoop("animation.knight_bus.drive");
    private static final RawAnimation BRAKE = RawAnimation.begin().thenPlayAndHold("animation.knight_bus.brake");
    private static final RawAnimation START = RawAnimation.begin().thenPlay("animation.knight_bus.start")
            .thenLoop("animation.knight_bus.drive");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final InterpolationHandler interpolation = new InterpolationHandler(this, 3);
    private Vec3 stop = Vec3.ZERO;
    private int phaseTicks;
    private int waits = WAIT_TICKS;
    private int boarded = -1;
    private @Nullable SettlementNpcEntity conductor;

    public KnightBusEntity(EntityType<? extends KnightBusEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        setNoGravity(true);
    }

    /** A bus for {@code stand}: on its way there, or, at the end of a ride, standing. */
    static @Nullable KnightBusEntity come(ServerLevel level, BusGround.Stand stand, boolean arriving) {
        KnightBusEntity bus = ModEntities.KNIGHT_BUS.get().create(level, EntitySpawnReason.TRIGGERED);
        if (bus == null) {
            return null;
        }
        bus.stop = stand.middle();
        Vec3 from = arriving ? bus.onTheWay(stand.middle(), stand.yaw(), -RUN_UP) : stand.middle();
        bus.snapTo(from.x, from.y, from.z, stand.yaw(), 0.0f);
        bus.enter(arriving ? Phase.ARRIVING : Phase.STANDING);
        bus.waits = arriving ? WAIT_TICKS : DROP_TICKS;
        if (!level.addFreshEntity(bus)) {
            return null;
        }
        bus.bang(level);
        bus.conductor = SettlementNpcEntity.visitor(level, WizardsAndBeastsMod.MODID + ":traveller_conductor",
                BlockPos.containing(from), stand.yaw() - 90.0f, null);
        if (bus.conductor != null) {
            bus.conductor.clearHome();
            bus.conductor.setNoGravity(true);
            bus.conductor.noPhysics = true;
            bus.keepConductor();
            level.addFreshEntity(bus.conductor);
        }
        return bus;
    }

    private Vec3 onTheWay(Vec3 end, float yaw, double along) {
        Vec3 at = end.add(BusGround.ahead(yaw).scale(along));
        return new Vec3(at.x, BusGround.under(level(), at), at.z);
    }

    // ---- what it is

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_PHASE, Phase.STANDING.ordinal());
        builder.define(DATA_BRAKING, false);
    }

    public Phase phase() {
        return Phase.values()[Math.floorMod(entityData.get(DATA_PHASE), Phase.values().length)];
    }

    private void enter(Phase phase) {
        entityData.set(DATA_PHASE, phase.ordinal());
        entityData.set(DATA_BRAKING, false);
        phaseTicks = 0;
    }

    public @Nullable SettlementNpcEntity conductor() {
        return conductor;
    }

    /** Whether somebody can still get on. */
    public boolean takesRiders() {
        return isAlive() && phase() == Phase.STANDING && getPassengers().size() < SEATS;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    /**
     * Not even with a lone rider who is being saved, whose vehicle vanilla would write beside them. A type registered
     * without saving would do it too, but vanilla lets nobody ride one.
     */
    @Override
    public boolean saveAsPassenger(ValueOutput output) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public InterpolationHandler getInterpolation() {
        return interpolation;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160.0 * 160.0;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || isPassengerOfSameVehicle(player)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer rider && conductor != null && phase() == Phase.STANDING) {
            LocationProgression.openAtHost(rider, conductor);
        }
        return InteractionResult.SUCCESS;
    }

    // ---- riders

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Player && getPassengers().size() < SEATS;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        int seat = Math.max(0, getPassengers().indexOf(passenger));
        Vec3 at = position().add(BusGround.ahead(getYRot()).scale(1.4 - seat / 2 * 1.0))
                .add(BusGround.left(getYRot()).scale(seat % 2 == 0 ? 0.55 : -0.55));
        move.accept(passenger, at.x, at.y + FLOOR, at.z);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 kerb = position().subtract(BusGround.ahead(getYRot()).scale(BusGround.PLATFORM_BACK))
                .add(BusGround.left(getYRot()).scale(BusGround.KERB));
        return new Vec3(kerb.x, BusGround.under(level(), kerb), kerb.z);
    }

    /** Somebody has taken a seat: it leaves in a moment, and waits no longer for the next one. */
    void boarded() {
        if (boarded < 0) {
            boarded = phaseTicks;
        }
    }

    // ---- what it does

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            interpolation.interpolate();
            return;
        }
        phaseTicks++;
        switch (phase()) {
            case ARRIVING -> {
                double left = 1.0 - Math.min(1.0, phaseTicks / (double) ARRIVE_TICKS);
                Vec3 at = onTheWay(stop, getYRot(), -RUN_UP * left * left);
                roll(level, phaseTicks >= ARRIVE_TICKS ? stop : at);
                if (phaseTicks == BRAKE_FROM) {
                    entityData.set(DATA_BRAKING, true);
                    level.playSound(null, blockPosition(), SoundEvents.MINECART_INSIDE, SoundSource.NEUTRAL, 1.0f, 1.7f);
                }
                if (phaseTicks >= ARRIVE_TICKS) {
                    enter(Phase.STANDING);
                }
            }
            case STANDING -> {
                if (getPassengers().isEmpty()) {
                    boarded = -1;
                }
                // Switched off meanwhile, it waits for nobody; whoever has a seat already still gets there.
                if (boarded < 0 && !KnightBus.runs() || boarded >= 0 ? phaseTicks - boarded >= BOARDING_TICKS : phaseTicks >= waits) {
                    KnightBus.departs(this);
                    enter(Phase.LEAVING);
                }
            }
            case LEAVING -> {
                double gone = Math.max(0.0, phaseTicks - START_TICKS) / (LEAVE_TICKS - START_TICKS);
                roll(level, onTheWay(stop, getYRot(), RUN_UP * gone * gone));
                if (phaseTicks >= LEAVE_TICKS) {
                    bang(level);
                    KnightBus.vanishes(this);
                    ejectPassengers();
                    discard();
                }
            }
        }
        keepConductor();
    }

    private void roll(ServerLevel level, Vec3 to) {
        double y = position().y + Math.clamp(to.y - position().y, -0.6, 0.6);
        setPos(to.x, phase() == Phase.ARRIVING && phaseTicks >= ARRIVE_TICKS ? to.y : y, to.z);
        for (LivingEntity one : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.0, 0.0, 3.0))) {
            aside(one);
        }
    }

    /** Things jump out of its way: whoever is where it drives is beside it a moment later, unhurt. */
    private void aside(LivingEntity one) {
        if (one == conductor || one.isSpectator() || one.isPassenger()) {
            return;
        }
        Vec3 from = one.position().subtract(position());
        double along = from.dot(BusGround.ahead(getYRot()));
        double across = from.dot(BusGround.left(getYRot()));
        double room = BusGround.HALF_WIDTH + one.getBbWidth() / 2.0;
        if (Math.abs(along) > BusGround.HALF_LENGTH + 1.0 || Math.abs(across) >= room) {
            return;
        }
        Vec3 push = BusGround.left(getYRot()).scale(across < 0.0 ? -0.5 : 0.5);
        one.setDeltaMovement(push.x, Math.max(one.getDeltaMovement().y, 0.1), push.z);
        one.hurtMarked = true;
    }

    private void keepConductor() {
        if (conductor == null || conductor.isRemoved()) {
            return;
        }
        Vec3 at = position().subtract(BusGround.ahead(getYRot()).scale(53.0 / 16.0)).add(BusGround.left(getYRot()).scale(10.0 / 16.0));
        conductor.setPos(at.x, at.y + FLOOR, at.z);
        conductor.setDeltaMovement(Vec3.ZERO);
        conductor.fallDistance = 0.0;
    }

    private void bang(ServerLevel level) {
        level.playSound(null, getX(), getY() + 2.0, getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 2.0f, 1.5f);
        level.playSound(null, getX(), getY() + 2.0, getZ(), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.NEUTRAL, 2.0f, 0.7f);
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.5, getZ(), 40, 1.8, 1.4, 1.8, 0.05);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (conductor != null && !level().isClientSide()) {
            conductor.discard();
        }
        super.remove(reason);
    }

    // ---- how it looks

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<KnightBusEntity>("bus", 2, test -> test.setAndContinue(switch (phase()) {
            case ARRIVING -> entityData.get(DATA_BRAKING) ? BRAKE : DRIVE;
            case STANDING -> IDLE;
            case LEAVING -> START;
        })));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
