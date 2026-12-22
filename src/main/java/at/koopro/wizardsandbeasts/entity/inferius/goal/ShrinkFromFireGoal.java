package at.koopro.wizardsandbeasts.entity.inferius.goal;

import at.koopro.wizardsandbeasts.entity.inferius.InferiusEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * Fire drives an Inferius back (Half-Blood Prince ch. 26: Dumbledore's ring of flame sends them into the lake).
 *
 * <p>Open flames only: burning blocks and lit campfires, or being on fire itself. A torch on a wall is a light, not a
 * fire to be afraid of, or no lit house could ever be in danger. Looks round every {@link #LOOK_INTERVAL} ticks.
 */
public final class ShrinkFromFireGoal extends Goal {

    public static final int RADIUS = 5;
    private static final int LOOK_INTERVAL = 10;
    private static final int LONGEST = 80;
    private static final double SPEED = 1.3;

    private final InferiusEntity inferius;
    private @Nullable Vec3 fire;
    private int nextLook;
    private int ticks;

    public ShrinkFromFireGoal(InferiusEntity inferius) {
        this.inferius = inferius;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (inferius.tickCount < nextLook) {
            return false;
        }
        nextLook = inferius.tickCount + LOOK_INTERVAL;
        fire = nearestFire();
        return fire != null;
    }

    private @Nullable Vec3 nearestFire() {
        if (inferius.isOnFire()) {
            return inferius.position();
        }
        return BlockPos.findClosestMatch(inferius.blockPosition(), RADIUS, 2,
                pos -> burns(inferius.level().getBlockState(pos))).map(Vec3::atCenterOf).orElse(null);
    }

    static boolean burns(BlockState state) {
        return state.is(BlockTags.FIRE)
                || state.is(BlockTags.CAMPFIRES) && state.hasProperty(CampfireBlock.LIT) && state.getValue(CampfireBlock.LIT);
    }

    @Override
    public boolean canContinueToUse() {
        return fire != null && ticks < LONGEST;
    }

    @Override
    public void start() {
        ticks = 0;
        inferius.setState(InferiusEntity.State.SHRINKING);
        run();
    }

    @Override
    public void tick() {
        ticks++;
        if (ticks % LOOK_INTERVAL == 0) {
            fire = nearestFire();
        }
        if (fire != null && inferius.getNavigation().isDone()) {
            run();
        }
    }

    private void run() {
        Vec3 away = fire == null ? null : DefaultRandomPos.getPosAway(inferius, 10, 5, fire);
        if (away != null) {
            inferius.getNavigation().moveTo(away.x, away.y, away.z, SPEED);
        }
    }

    @Override
    public void stop() {
        fire = null;
        inferius.getNavigation().stop();
        inferius.clearState(InferiusEntity.State.SHRINKING);
    }
}
