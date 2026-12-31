package at.koopro.wizardsandbeasts.block.furniture;

import at.koopro.wizardsandbeasts.particle.SpellTintParticleOptions;
import at.koopro.wizardsandbeasts.registry.FurnitureBlocks;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * An enchanted book on the wing. It beats its covers from one spot to the next around the place it was let go, hangs
 * there a while leafing through itself, and moves on. A blow catches it: it drops as the item it came from.
 *
 * <p>The server flies it; a client only smooths the way between the positions it is told, and beats the covers by the
 * speed it sees.
 */
@NullMarked
public class FlyingBookEntity extends Entity {

    /** How far from its home a book strays, sideways and up or down. */
    static final double RANGE = 2.0, RISE = 0.6;
    private static final double SPEED = 0.07, EASE = 0.12;
    private static final int REST_MIN = 50, REST_SPREAD = 90, GIVE_UP = 80;
    /** Motes of gilt light off the pages. */
    private static final int GILT_ARGB = 0xFFEBC874;

    private final InterpolationHandler interpolation = new InterpolationHandler(this, 3);
    private @Nullable BlockPos home;
    private @Nullable Vec3 target;
    private int rest;
    private int onTheWay;

    /** Client only: how far the covers have beaten (radians), and how lively they beat (0 hanging, 1 flying). */
    private float beat, beatBefore, effort, effortBefore;

    public FlyingBookEntity(EntityType<? extends FlyingBookEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        beat = beatBefore = getId() * 0.7f;
    }

    /** Lets a new book go in the middle of a block. */
    public static FlyingBookEntity release(ServerLevel level, BlockPos home, float yaw) {
        FlyingBookEntity book = new FlyingBookEntity(ModEntities.FLYING_BOOK.get(), level);
        book.home = home.immutable();
        book.snapTo(home.getX() + 0.5, home.getY() + 0.4, home.getZ() + 0.5, yaw, 0f);
        book.rest = level.getRandom().nextInt(REST_SPREAD);
        level.addFreshEntity(book);
        return book;
    }

    /** As {@link #release}, but a book that already calls this block its home goes first. */
    static FlyingBookEntity replaceAt(ServerLevel level, BlockPos home, float yaw) {
        level.getEntitiesOfClass(FlyingBookEntity.class, new AABB(home).inflate(RANGE + 2), book -> home.equals(book.home))
                .forEach(Entity::discard);
        return release(level, home, yaw);
    }

    public @Nullable BlockPos home() {
        return home;
    }

    @Override
    public void tick() {
        super.tick();
        interpolation.interpolate();
        if (level() instanceof ServerLevel level) {
            fly(level);
        } else {
            beatCovers();
        }
    }

    private void fly(ServerLevel level) {
        if (home == null) {
            home = blockPosition();
        }
        Vec3 wanted = Vec3.ZERO;
        if (target == null) {
            if (--rest <= 0) {
                target = nextSpot(level);
                onTheWay = 0;
                rest = REST_MIN + random.nextInt(REST_SPREAD);
            } else if (rest == REST_MIN / 2) {
                level.playSound(null, this, SoundEvents.BOOK_PAGE_TURN, SoundSource.AMBIENT, 0.25f, 1.1f + random.nextFloat() * 0.2f);
            }
        } else {
            Vec3 way = target.subtract(position());
            if (way.lengthSqr() < 0.02 || ++onTheWay > GIVE_UP) {
                target = null;
            } else {
                wanted = way.normalize().scale(Math.min(SPEED, way.length() * 0.2));
                float heading = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90f;
                setYRot(Mth.approachDegrees(getYRot(), heading, 7f));
            }
        }
        Vec3 speed = getDeltaMovement().lerp(wanted, EASE);
        if (speed.lengthSqr() < 1.0e-6) {
            speed = Vec3.ZERO;
        }
        setDeltaMovement(speed);
        if (speed != Vec3.ZERO) {
            move(MoverType.SELF, speed);
        }
    }

    /** A free spot near home that the book can see from here; none found, it stays where it is for another rest. */
    private @Nullable Vec3 nextSpot(ServerLevel level) {
        Vec3 middle = Vec3.atCenterOf(java.util.Objects.requireNonNull(home));
        for (int attempt = 0; attempt < 6; attempt++) {
            Vec3 spot = middle.add((random.nextDouble() * 2 - 1) * RANGE, (random.nextDouble() * 2 - 1) * RISE,
                    (random.nextDouble() * 2 - 1) * RANGE);
            AABB room = getDimensions(getPose()).makeBoundingBox(spot).inflate(0.1);
            if (level.noCollision(this, room) && level.clip(new ClipContext(position().add(0, 0.15, 0), spot.add(0, 0.15, 0),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, this)).getType() == HitResult.Type.MISS) {
                return spot;
            }
        }
        return null;
    }

    private void beatCovers() {
        effortBefore = effort;
        beatBefore = beat;
        double moved = Math.sqrt(Mth.square(getX() - xo) + Mth.square(getY() - yo) + Mth.square(getZ() - zo));
        effort = Mth.lerp(0.15f, effort, (float) Mth.clamp(moved / (SPEED * 0.6), 0, 1));
        beat += 0.12f + effort * 0.55f;
        if (random.nextInt(8) == 0) {
            level().addParticle(new SpellTintParticleOptions(ModParticles.ARCANE_MOTE.get(), GILT_ARGB),
                    getRandomX(0.5), getY() + 0.2, getRandomZ(0.5), 0, -0.01, 0);
        }
    }

    public float beat(float partialTick) {
        return Mth.lerp(partialTick, beatBefore, beat);
    }

    public float effort(float partialTick) {
        return Mth.lerp(partialTick, effortBefore, effort);
    }

    @Override
    public InterpolationHandler getInterpolation() {
        return interpolation;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(FurnitureBlocks.FLOATING_BOOK.get());
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (isRemoved() || isInvulnerableToBase(source)) {
            return false;
        }
        boolean creative = source.getEntity() instanceof Player player && player.hasInfiniteMaterials();
        if (!creative) {
            spawnAtLocation(level, getPickResult());
        }
        level.playSound(null, this, SoundEvents.BOOK_PUT, SoundSource.BLOCKS, 1f, 1f);
        gameEvent(GameEvent.ENTITY_DIE, source.getEntity());
        discard();
        return true;
    }

    @Override
    protected MovementEmission getMovementEmission() {
        return MovementEmission.NONE;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        home = input.read("home", BlockPos.CODEC).orElse(null);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.storeNullable("home", BlockPos.CODEC, home);
    }
}
