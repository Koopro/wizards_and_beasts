package at.koopro.wizardsandbeasts.entity.beast.ai;

import at.koopro.wizardsandbeasts.creature.ability.AbilitySupport;
import at.koopro.wizardsandbeasts.creature.profile.CreatureActivity;
import at.koopro.wizardsandbeasts.entity.beast.HidebehindEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

/**
 * What it is named for: looked at with a tree at hand, it slips behind the trunk, draws itself up thin, and keeps the
 * trunk between itself and whoever is looking, however they walk round it. The moment they look away it goes back to
 * stalking them ({@link HidebehindStalkGoal}).
 *
 * <p>Trees are looked for at most once a second, and only while somebody is looking its way.
 */
@NullMarked
public class HideBehindTrunkGoal extends Goal {

    /** How far it goes for a trunk. */
    static final int SEARCH = 7;
    private static final int SEARCH_INTERVAL = 20;
    private static final int REPOSITION_INTERVAL = 5;
    /** From the middle of the trunk to the middle of the creature. */
    static final double BEHIND = 1.15;
    /** Closer than this the trunk hides nothing any more: strike or slip away instead. */
    private static final double FOUND_OUT = 2.5;

    private final HidebehindEntity mob;
    private @Nullable Player watcher;
    private @Nullable BlockPos trunk;
    private int nextSearch;
    private int reposition;

    public HideBehindTrunkGoal(HidebehindEntity mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (mob.tickCount < nextSearch) {
            return false;
        }
        List<Player> nearby = AbilitySupport.nearbyPlayers(mob, mob.huntingRange());
        if (nearby.isEmpty() || !watched(nearby.get(0))) {
            return false;
        }
        nextSearch = mob.tickCount + SEARCH_INTERVAL;
        BlockPos found = findTrunk(mob.level(), mob.blockPosition(), nearby.get(0).position());
        if (found == null) {
            return false;
        }
        watcher = nearby.get(0);
        trunk = found;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        double range = mob.huntingRange() + 4.0;
        return watcher != null && trunk != null && watcher.isAlive() && mob.distanceToSqr(watcher) <= range * range
                && watched(watcher) && mob.level().getBlockState(trunk).is(BlockTags.LOGS);
    }

    /** Whether that person's look is on it, and not from so near that hiding is pointless. */
    private boolean watched(Player person) {
        Vec3 toMe = mob.position().subtract(person.position());
        return toMe.lengthSqr() > FOUND_OUT * FOUND_OUT
                && person.getLookAngle().dot(toMe.normalize()) >= HidebehindStalkGoal.FACING_DOT;
    }

    @Override
    public void start() {
        reposition = 0;
    }

    @Override
    public void stop() {
        watcher = null;
        trunk = null;
        mob.getNavigation().stop();
        mob.setActivity(CreatureActivity.IDLE);
    }

    @Override
    public void tick() {
        if (watcher == null || trunk == null) {
            return;
        }
        Vec3 spot = behind(trunk, watcher.position());
        boolean there = mob.position().subtract(spot).horizontalDistanceSqr() < 0.3 * 0.3;
        mob.setActivity(there ? CreatureActivity.REST : CreatureActivity.RUN);
        if (there) {
            mob.getNavigation().stop();
        } else if (reposition-- <= 0) {
            reposition = adjustedTickDelay(REPOSITION_INTERVAL);
            mob.getNavigation().moveTo(mob.getNavigation().createPath(spot.x, spot.y, spot.z, 0), 1.3);
            if (mob.getNavigation().isDone()) {
                mob.getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, 1.0);   // the last half block
            }
        }
        mob.getLookControl().setLookAt(watcher, 30f, 30f);
    }

    /** The spot on the far side of a trunk from someone at {@code watcher}. */
    static Vec3 behind(BlockPos trunk, Vec3 watcher) {
        Vec3 middle = Vec3.atBottomCenterOf(trunk);
        Vec3 away = new Vec3(middle.x - watcher.x, 0, middle.z - watcher.z);
        return away.lengthSqr() < 1.0e-6 ? middle : middle.add(away.normalize().scale(BEHIND));
    }

    /** The nearest standing trunk with room behind it, or {@code null}. */
    static @Nullable BlockPos findTrunk(Level level, BlockPos from, Vec3 watcher) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dx = -SEARCH; dx <= SEARCH; dx++) {
            for (int dz = -SEARCH; dz <= SEARCH; dz++) {
                double distance = dx * dx + dz * dz;
                if (distance >= bestDistance || distance > SEARCH * SEARCH) {
                    continue;
                }
                at.set(from.getX() + dx, from.getY(), from.getZ() + dz);
                if (!level.isLoaded(at) || !level.getBlockState(at).is(BlockTags.LOGS)
                        || !level.getBlockState(at.move(0, 1, 0)).is(BlockTags.LOGS)) {
                    continue;
                }
                BlockPos trunk = at.below().immutable();
                BlockPos behind = BlockPos.containing(behind(trunk, watcher));
                if (level.getBlockState(behind).getCollisionShape(level, behind).isEmpty()
                        && level.getBlockState(behind.above()).getCollisionShape(level, behind.above()).isEmpty()) {
                    best = trunk;
                    bestDistance = distance;
                }
            }
        }
        return best;
    }
}
