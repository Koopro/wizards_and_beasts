package at.koopro.wizardsandbeasts.artefact.staircase;

import at.koopro.wizardsandbeasts.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** When a moving staircase moves, and where to. It looks up its stairs afresh each time, so they can be rebuilt freely. */
@NullMarked
public final class StaircasePivotBlockEntity extends BlockEntity {

    private static final int BEAT = 20;
    private static final double NEAR = 24;
    /** Somebody is on the stairs: one beat in so many it sets off with them. */
    private static final int WITH_SOMEBODY = 3;
    /** Somebody is only near: every two minutes or so. */
    private static final int BY_ITSELF = 120;
    /** Time enough to get off before it goes again. */
    private static final int RESTS = 240;

    /** What became of asking it to turn. */
    public enum Answer {
        TURNS, ALREADY, NO_STAIRS, NOWHERE;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private long restsUntil;

    public StaircasePivotBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STAIRCASE_PIVOT.get(), pos, state);
    }

    void tick(ServerLevel level) {
        long now = level.getGameTime();
        if ((now + worldPosition.hashCode()) % BEAT != 0 || now < restsUntil) {
            return;
        }
        ServerPlayer nearest = null;
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.distanceToSqr(Vec3.atCenterOf(worldPosition)) < NEAR * NEAR) {
                nearest = player;
                break;
            }
        }
        if (nearest == null) {
            return;
        }
        RandomSource random = level.getRandom();
        boolean byItself = random.nextInt(BY_ITSELF) == 0;
        if (!byItself && random.nextInt(WITH_SOMEBODY) != 0) {
            return;
        }
        Flight flight = Flight.at(level, worldPosition);
        if (flight != null && (byItself || somebodyOn(level, flight))) {
            turn(level);
        }
    }

    /** On it, past the first step and not yet at the last: a staircase waits until one cannot simply step off. */
    private boolean somebodyOn(ServerLevel level, Flight flight) {
        Vec3 middle = new Vec3(worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5);
        for (ServerPlayer player : level.players()) {
            Vec3 local = player.position().subtract(middle);
            double along = flight.along(local);
            double over = local.y - flight.surface(along);
            if (along > Flight.FIRST + 0.5 && along < flight.end() - 1 && flight.covers(along, flight.across(local))
                    && over > -0.6 && over < 1.3 && !player.isSpectator() && !player.getAbilities().flying) {
                return true;
            }
        }
        return false;
    }

    /** Sends the stairs to another landing, if there is one and nothing is in the way. */
    public Answer turn(ServerLevel level) {
        if (!level.getEntitiesOfClass(TurningStaircase.class, new AABB(worldPosition).inflate(1)).isEmpty()) {
            return Answer.ALREADY;
        }
        Flight flight = Flight.at(level, worldPosition);
        if (flight == null) {
            return Answer.NO_STAIRS;
        }
        Integer turns = choose(level, flight);
        if (turns == null) {
            return Answer.NOWHERE;
        }
        TurningStaircase staircase = TurningStaircase.setOff(level, worldPosition, flight, turns);
        restsUntil = staircase.ends() + RESTS;
        setChanged();
        return Answer.TURNS;
    }

    /** A landing a quarter turn off if there is one, either way round; else the one opposite. */
    private @Nullable Integer choose(ServerLevel level, Flight flight) {
        List<Integer> ways = new ArrayList<>();
        for (int turns : new int[] {1, -1}) {
            if (flight.landsSomewhere(level, worldPosition, turns) && flight.hasRoom(level, worldPosition, turns)) {
                ways.add(turns);
            }
        }
        if (ways.isEmpty() || level.getRandom().nextInt(4) == 0) {
            for (int turns : new int[] {2, -2}) {
                if (flight.landsSomewhere(level, worldPosition, turns) && flight.hasRoom(level, worldPosition, turns)) {
                    ways.add(turns);
                }
            }
        }
        return ways.isEmpty() ? null : ways.get(level.getRandom().nextInt(ways.size()));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("rests_until", restsUntil);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        restsUntil = input.getLongOr("rests_until", 0L);
    }
}
