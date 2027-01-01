package at.koopro.wizardsandbeasts.creature.ecology;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Where a creature that ranges is at each part of the day. It feeds on one ground in the morning and on another in the
 * afternoon and lies down on a third for the night; every other day all three lie a quarter further round the place it was
 * found at, so a herd is never long gone and seldom where it was yesterday.
 *
 * <p>Nothing of this is saved and nobody leads. A ground is a pure function of the world, the stretch of country the
 * creature comes from and the hour. A herd has one home ({@link #home}), so it has one ground and sets off together. A creature that was not loaded walks on from where it was when somebody comes by again.
 *
 * <p>Only ground that is loaded, dry, about as high and in the same biome will do; otherwise the other three quarters are
 * tried, and failing all of them it stays. One such search for each part of the day, at most sixteen reads.
 */
@NullMarked
final class DailyRound {

    /** Six parts to a day. */
    static final int PART = 4000;
    /** Further off its ground than this, it goes there; it is there from {@link #ARRIVED} on, and strolls between. */
    static final double STRAY = 14.0;
    static final double ARRIVED = 6.0;
    /** How far its circle of grounds lies from its home, and how far apart the grounds of one day are, at the most. */
    private static final int CIRCLE = 24;
    private static final int LEAST_STEP = 16;
    private static final int MOST_STEP = 24;
    /** How far off square the way from the night's ground to the day's may lie. */
    private static final double LEAN = Math.PI / 6.0;
    private static final int DAYS_ON_A_GROUND = 2;
    /** Creatures whose homes lie in the same square of this size, as a power of two, go the same ways. */
    private static final int COUNTRY_BITS = 8;
    private static final int CLIMB = 12;
    private static final int STRETCH = 12;
    private static final int ASK_AGAIN = 1200;

    private DailyRound() {}

    /** The home of a creature that has none yet: its herd's, where one of its kind near by has one, else where it is. */
    static Vec3 home(PathfinderMob mob, ServerLevel level, EcologyProfile profile) {
        if (profile.has(EcologyCapability.HERD)) {
            for (PathfinderMob kin : level.getEntitiesOfClass(PathfinderMob.class, mob.getBoundingBox().inflate(profile.herdRadius()),
                    other -> other != mob && other.getType() == mob.getType())) {
                Vec3 home = EcologySensing.state(kin).home;
                if (home != null && home.closerThan(mob.position(), CIRCLE * 2.0)) {
                    return home;
                }
            }
        }
        return mob.position();
    }

    static long part(long dayTime) {
        return Math.floorDiv(dayTime, (long) PART);
    }

    /**
     * The way from home to the ground of {@code part}, in whole blocks.
     *
     * @param turn 0 for the ground itself, 1 to 3 for the one a quarter, half and three quarters round from it
     */
    static Vec3 offset(long seed, Vec3 home, long part, int turn) {
        long country = Mth.getSeed(Mth.floor(home.x) >> COUNTRY_BITS, 0, Mth.floor(home.z) >> COUNTRY_BITS) ^ seed;
        long day = Math.floorDiv(part, 6L);
        long stay = Math.floorDiv(day, (long) DAYS_ON_A_GROUND);
        double circle = angle(country, 0) + stay * Math.PI / 2.0;
        int hour = (int) Math.floorMod(part, 6L);
        // The last light and the night belong to one ground, where it sleeps; the day to two, one to either side of it.
        int side = hour == 0 || hour == 1 ? 1 : hour == 2 ? -1 : 0;
        double step = side * (LEAST_STEP + Math.floorMod(mix(country + stay, side + 8), MOST_STEP - LEAST_STEP + 1));
        double way = circle + Math.PI / 2.0 + (angle(country + stay, side + 1) / Math.PI - 1.0) * LEAN + turn * Math.PI / 2.0;
        double about = circle + turn * Math.PI / 2.0;
        return new Vec3(Math.round(Math.cos(about) * CIRCLE + Math.cos(way) * step), 0.0,
                Math.round(Math.sin(about) * CIRCLE + Math.sin(way) * step));
    }

    private static double angle(long country, int use) {
        return (mix(country, use) >>> 11) * 0x1.0p-53 * Math.PI * 2.0;
    }

    private static long mix(long a, int use) {
        long mixed = a + use * 0x9E3779B97F4A7C15L;
        mixed = (mixed ^ mixed >>> 30) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ mixed >>> 27) * 0x94D049BB133111EBL;
        return mixed ^ mixed >>> 31;
    }

    /** Where {@code mob} should be now, or nothing for one that does not range, is led or held still, or finds no fit ground. */
    static Perception.Sighting ground(PathfinderMob mob, ServerLevel level, EcologyState state, long now) {
        if (!EcologyProfileRegistry.of(mob.getType()).has(EcologyCapability.RANGING) || state.home == null
                || level.dimension() != Level.OVERWORLD || mob.isLeashed() || mob.isNoAi()) {
            return Perception.Sighting.NONE;
        }
        long part = part(level.getDayTime());
        if (part != state.groundPart || state.ground == null && now >= state.groundAskAt && state.groundAskAt != 0) {
            state.groundPart = part;
            state.leg = null;
            state.ground = find(mob, level, state.home, part);
            state.groundAskAt = state.ground == null ? now + ASK_AGAIN : 0;
        }
        Vec3 ground = state.ground;
        if (ground == null) {
            return Perception.Sighting.NONE;
        }
        return new Perception.Sighting(ground.subtract(mob.position()).horizontalDistance(), ground);
    }

    private static @Nullable Vec3 find(PathfinderMob mob, ServerLevel level, Vec3 home, long part) {
        for (int turn = 0; turn < 4; turn++) {
            Vec3 at = home.add(offset(level.getSeed(), home, part, turn));
            BlockPos column = BlockPos.containing(at);
            if (!level.isPositionEntityTicking(column)) {
                continue;
            }
            BlockPos feet = surface(level, column);
            if (Math.abs(feet.getY() - home.y) <= CLIMB && level.getFluidState(feet.below()).isEmpty()
                    && level.getBiome(feet).equals(level.getBiome(mob.blockPosition()))) {
                return Vec3.atBottomCenterOf(feet);
            }
        }
        return null;
    }

    /** The next stretch of the way from {@code from} to {@code ground}, on the surface. */
    static Vec3 leg(ServerLevel level, Vec3 from, Vec3 ground) {
        Vec3 way = ground.subtract(from).multiply(1.0, 0.0, 1.0);
        if (way.length() <= STRETCH) {
            return ground;
        }
        return Vec3.atBottomCenterOf(surface(level, BlockPos.containing(from.add(way.normalize().scale(STRETCH)))));
    }

    private static BlockPos surface(ServerLevel level, BlockPos column) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
    }
}
