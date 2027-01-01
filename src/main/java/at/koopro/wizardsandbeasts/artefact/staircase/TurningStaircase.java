package at.koopro.wizardsandbeasts.artefact.staircase;

import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.IEntityWithComplexSpawn;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A flight of stairs on its way round. For as long as it turns its blocks are out of the world and held here; it puts
 * them back, turned, when it comes to rest, and carries whoever stands on it.
 *
 * <p>Everyone works out the angle from the game time, so nothing is sent on the way. The server moves creatures and
 * dropped things; a player's own client moves the player ({@code client.artefact.staircase.StaircaseRide}), as it does
 * all walking, and the server only keeps them from counting as falling.
 */
@NullMarked
public final class TurningStaircase extends Entity implements IEntityWithComplexSpawn {

    /** The stone stirs for this long before it parts from the wall. */
    public static final int STIRS = 14;
    private static final int QUARTER = 84;
    /** It is drawn for a moment after the blocks are back: a client needs that long to build the chunk again. */
    private static final int LINGERS = 12;

    private @Nullable Flight flight;
    private BlockPos pivot = BlockPos.ZERO;
    private int turns;
    private long starts;
    private long ends;
    /** The blocks are out of the world. */
    private boolean away;
    private boolean settled;

    public TurningStaircase(EntityType<? extends TurningStaircase> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Sets {@code flight} off about {@code pivot}; it lets go of the world {@link #STIRS} ticks later. */
    public static TurningStaircase setOff(ServerLevel level, BlockPos pivot, Flight flight, int turns) {
        TurningStaircase staircase = new TurningStaircase(ModEntities.TURNING_STAIRCASE.get(), level);
        staircase.flight = flight;
        staircase.pivot = pivot;
        staircase.turns = turns;
        staircase.starts = level.getGameTime() + STIRS;
        staircase.ends = staircase.starts + QUARTER + (Math.abs(turns) - 1) * (QUARTER * 2L / 3);
        staircase.setPos(pivot.getX() + 0.5, pivot.getY() + 1.0, pivot.getZ() + 0.5);
        level.addFreshEntity(staircase);
        level.playSound(null, pivot, ModSounds.STAIRCASE_SETTLE.get(), SoundSource.BLOCKS, 0.7f, 1.2f);
        return staircase;
    }

    public @Nullable Flight flight() {
        return flight;
    }

    public BlockPos pivot() {
        return pivot;
    }

    public long ends() {
        return ends;
    }

    /**
     * True from the moment it has left its place until the blocks are back in the world. A client goes by the blocks
     * and not by its clock, which runs a little before or behind the server's: nobody drops through in between.
     */
    public boolean isTurning() {
        if (flight != null && level().isClientSide()) {
            Flight.Cell first = flight.cells().getFirst();
            if (!away) {
                away = !level().getBlockState(pivot.offset(first.offset())).is(first.state().getBlock());
            } else if (!settled && level().getGameTime() > ends - 20) {
                settled = level().getBlockState(pivot.offset(first.offset().rotate(Flight.quarter(turns)))).is(first.state().getBlock());
            }
        }
        return away && !settled;
    }

    /** From when it leaves until it is gone, on a client. */
    public boolean isDrawn() {
        return isTurning() || away;
    }

    /** Radians turned at {@code time}, clockwise from above; slow to start and slow to stop. */
    public double angle(double time) {
        double part = Math.clamp((time - starts) / (ends - starts), 0.0, 1.0);
        double eased = part * part * part * (part * (part * 6 - 15) + 10);
        return eased * turns * Math.PI / 2;
    }

    @Override
    public void tick() {
        if (flight == null) {
            if (!level().isClientSide()) {
                discard();
            }
            return;
        }
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        if (!away && !settled) {
            dust(level, flight.cells().get(random.nextInt(flight.cells().size())), 2, 0.3);
            if (now >= starts) {
                leave(level);
            }
        } else if (!settled) {
            if ((now - starts) % 78 == 0) {
                level.playSound(null, pivot, ModSounds.STAIRCASE_GRIND.get(), SoundSource.BLOCKS, 1.1f, 1.0f);
            }
            carry(level, now);
            if (now >= ends) {
                settle(level);
            }
        } else if (now > ends + LINGERS) {
            discard();
        }
    }

    // -- out of the world and back ------------------------------------------------------------------------------------

    private void leave(ServerLevel level) {
        Flight held = flight;
        if (held == null) {
            return;
        }
        List<Flight.Cell> now = new ArrayList<>();
        List<BlockPos> places = new ArrayList<>();
        for (Flight.Cell cell : held.cells()) {
            BlockPos pos = pivot.offset(cell.offset());
            BlockState state = level.getBlockState(pos);
            // somebody has built on it or dug at it since it stirred: then it stays as it is
            if (!state.is(cell.state().getBlock())) {
                discard();
                return;
            }
            now.add(new Flight.Cell(cell.offset(), state));
            places.add(pos);
        }
        flight = new Flight(held.toward(), held.length(), held.rises(), held.left(), held.right(), List.copyOf(now));
        away = true;
        places.sort((a, b) -> b.getY() - a.getY());
        for (BlockPos pos : places) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }
        joinUp(level, places);
    }

    private void settle(ServerLevel level) {
        Flight held = flight;
        if (held == null || settled) {
            return;
        }
        settled = true;
        Flight landed = held.turned(turns);
        List<Flight.Cell> cells = new ArrayList<>(landed.cells());
        cells.sort((a, b) -> a.offset().getY() - b.offset().getY());
        List<BlockPos> places = new ArrayList<>();
        for (Flight.Cell cell : cells) {
            BlockPos pos = pivot.offset(cell.offset());
            if (level.getBlockState(pos).canBeReplaced()) {
                level.setBlock(pos, cell.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                places.add(pos);
            } else {
                // something has been built there meanwhile: the stone is not lost
                Block.dropResources(cell.state(), level, pos);
            }
        }
        joinUp(level, places);
        for (LivingEntity somebody : level.getEntitiesOfClass(LivingEntity.class, reach(landed))) {
            liftOut(landed, somebody);
        }
        level.playSound(null, pivot, ModSounds.STAIRCASE_SETTLE.get(), SoundSource.BLOCKS, 1.2f, 1.0f);
        dust(level, landed.cells().getLast(), 24, 1.2);
    }

    /** Rails let go of a landing they leave, and take hold of the one they come to. */
    private static void joinUp(ServerLevel level, List<BlockPos> places) {
        for (BlockPos pos : places) {
            BlockState state = level.getBlockState(pos);
            BlockState joined = Block.updateFromNeighbourShapes(state, level, pos);
            if (joined != state && !joined.isAir()) {
                level.setBlock(pos, joined, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            joined.updateNeighbourShapes(level, pos, Block.UPDATE_CLIENTS);
        }
    }

    /** Killed by a command or lost in the void, it still gives the blocks back. */
    @Override
    public void remove(RemovalReason reason) {
        if (reason == RemovalReason.KILLED && away && !settled && level() instanceof ServerLevel level) {
            settle(level);
        }
        super.remove(reason);
    }

    /** Dust from under a stone of the flight: a little while it stirs, a cloud at the far end when it comes to rest. */
    private void dust(ServerLevel level, Flight.Cell from, int many, double wide) {
        BlockPos pos = pivot.offset(from.offset());
        level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, from.state()),
                pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, many, wide, 0.1, wide, 0);
    }

    // -- whoever stands on it -----------------------------------------------------------------------------------------

    private AABB reach(Flight of) {
        double far = of.end() + 1;
        return new AABB(pivot).inflate(far, 0, far).expandTowards(0, of.rises() ? of.length() + 3 : 3, 0)
                .expandTowards(0, of.rises() ? 0 : -of.length() - 1, 0);
    }

    private void carry(ServerLevel level, long now) {
        Flight held = flight;
        if (held == null) {
            return;
        }
        for (Entity rider : level.getEntities(this, reach(held), e -> !e.isPassenger() && !e.isSpectator() && !e.noPhysics)) {
            if (rider instanceof Player) {
                if (rider instanceof ServerPlayer player && isOn(rider.position(), now, 1.6)) {
                    player.connection.resetFlyingTicks();
                    player.resetFallDistance();
                }
                continue;
            }
            if (isOn(rider.position(), now - 1, 0.8)) {
                Vec3 to = carried(rider.position(), now - 1, now);
                rider.setPos(to);
                rider.setYRot(rider.getYRot() + (float) Math.toDegrees(angle(now) - angle(now - 1)));
                Vec3 stands = standing(rider.position(), now, true);
                if (stands != null && rider.getDeltaMovement().y <= 0.01) {
                    rider.setPos(stands);
                    rider.setDeltaMovement(rider.getDeltaMovement().multiply(1, 0, 1));
                    rider.setOnGround(true);
                    rider.resetFallDistance();
                }
            }
        }
    }

    private Vec3 middle() {
        return new Vec3(pivot.getX() + 0.5, pivot.getY() + 1.0, pivot.getZ() + 0.5);
    }

    /** Whether {@code feet} are above the flight, at most {@code above} over the step. */
    public boolean isOn(Vec3 feet, double time, double above) {
        Flight held = flight;
        if (held == null) {
            return false;
        }
        Vec3 local = Flight.turn(feet.subtract(middle()), -angle(time));
        double along = held.along(local);
        double over = local.y - held.surface(along);
        return held.covers(along, held.across(local)) && over > -1.1 && over < above;
    }

    /** Where a point that turns with the flight is at {@code to}, if it was at {@code point} at {@code from}. */
    public Vec3 carried(Vec3 point, double from, double to) {
        return middle().add(Flight.turn(point.subtract(middle()), angle(to) - angle(from)));
    }

    /**
     * Where feet at {@code feet} come to stand: on the step under them and between the rails. Null when they are not
     * down on it yet; {@code holds} keeps somebody on it who steps down from one tread to the next.
     */
    public @Nullable Vec3 standing(Vec3 feet, double time, boolean holds) {
        Flight held = flight;
        if (held == null) {
            return null;
        }
        Vec3 local = Flight.turn(feet.subtract(middle()), -angle(time));
        double along = held.along(local);
        double across = held.across(local);
        if (!held.covers(along, across)) {
            return null;
        }
        double over = local.y - held.surface(along);
        if (over > (holds ? 0.6 : 0.02) || over < -1.1) {
            return null;
        }
        along = Math.min(along, held.end() - 0.3);
        across = held.between(across);
        Direction toward = held.toward();
        Direction side = toward.getClockWise();
        Vec3 stands = new Vec3(toward.getStepX() * along + side.getStepX() * across, held.surface(along),
                toward.getStepZ() * along + side.getStepZ() * across);
        return middle().add(Flight.turn(stands, angle(time)));
    }

    /** Nobody is left standing in the stone it has come to rest in. */
    private void liftOut(Flight landed, LivingEntity somebody) {
        Vec3 local = somebody.position().subtract(middle());
        double along = landed.along(local);
        double over = local.y - landed.surface(along);
        if (landed.covers(along, landed.across(local)) && over < 0 && over > -2.2 && !(somebody instanceof ServerPlayer && over > -0.3)) {
            somebody.teleportTo(somebody.getX(), somebody.getY() - over + 0.01, somebody.getZ());
        }
    }

    // -- entity -------------------------------------------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        if (flight != null) {
            output.store("flight", Flight.CODEC, flight);
        }
        output.store("pivot", BlockPos.CODEC, pivot);
        output.putInt("turns", turns);
        output.putLong("starts", starts);
        output.putLong("ends", ends);
        output.putBoolean("away", away);
        output.putBoolean("settled", settled);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        flight = input.read("flight", Flight.CODEC).orElse(null);
        pivot = input.read("pivot", BlockPos.CODEC).orElse(blockPosition());
        turns = input.getIntOr("turns", 0);
        starts = input.getLongOr("starts", 0L);
        ends = input.getLongOr("ends", 1L);
        away = input.getBooleanOr("away", false);
        settled = input.getBooleanOr("settled", false);
    }

    private static final StreamCodec<RegistryFriendlyByteBuf, Flight> FLIGHT = ByteBufCodecs.fromCodecWithRegistries(Flight.CODEC);

    @Override
    public void writeSpawnData(RegistryFriendlyByteBuf buffer) {
        buffer.writeBoolean(flight != null);
        if (flight != null) {
            FLIGHT.encode(buffer, flight);
        }
        buffer.writeBlockPos(pivot);
        buffer.writeVarInt(turns + 4);
        buffer.writeLong(starts);
        buffer.writeLong(ends);
    }

    @Override
    public void readSpawnData(RegistryFriendlyByteBuf buffer) {
        flight = buffer.readBoolean() ? FLIGHT.decode(buffer) : null;
        pivot = buffer.readBlockPos();
        turns = buffer.readVarInt() - 4;
        starts = buffer.readLong();
        ends = buffer.readLong();
    }
}
