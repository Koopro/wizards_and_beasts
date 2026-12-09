package at.koopro.wizardsandbeasts.entity.broom;

import at.koopro.wizardsandbeasts.Config;
import at.koopro.wizardsandbeasts.broom.SnidgetFeather;
import at.koopro.wizardsandbeasts.skill.PlayerSkillBonusData;
import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

/**
 * The server's check on how fast a ridden broom actually travels.
 *
 * <p>Broom flight is client-authoritative — the vanilla ridden-vehicle contract: the rider's client simulates the
 * flight and the server takes its positions. That makes the rider's client the one place speed is decided, and so
 * the one place it could be forged. This guard is the server's side of it: it compares the distance the broom really
 * covered with the fastest the <em>server's</em> definition allows ({@link BroomMovement#forwardTopSpeed}, the same
 * formula the rider's client flies by: top speed, the rider's broom-skill bonus and a Golden Snidget feather's, and
 * the boost only while the server knows it is firing, capped by the handling profile), with a tolerance, and a broom
 * that goes faster than that is stopped and its rider set down.
 *
 * <h2>Measured over real time, not per server tick</h2>
 * <p>The rider's client sends one position per <em>client</em> tick. A server that falls behind (a slow tick, a
 * garbage collection, a busy machine) handles the packets that piled up in one go, so one server tick can carry two
 * or three ticks' travel. The guard used to judge each server tick on its own, which read a lagging server as a fast
 * rider: under sustained lag a boosted flier was set down for flying honestly (stability pass F8).
 *
 * <p>So travel is summed over a {@link Window} of half a second of real time and held to the ceiling times the number
 * of ticks that real time is worth (at the level's own tick rate). Bunched packets land in the same window as the time
 * they cover; a lag spike adds both the travel and the time.
 *
 * <h2>Distance owed, not strikes</h2>
 * <p>Each window's travel past its allowance is a debt, paid back by the windows that stay under it; a rider whose
 * debt passes {@value #DEBT_LIMIT_TICKS} ticks of ceiling is set down, and a window past {@value #GROSS} times its
 * allowance sets them down at once. A strike count that one honest window cancelled let a forged client alternate
 * one fast window with one honest one and never be caught; a debt only lets a rider average the ceiling, and borrow
 * a short burst against it. Server thread only; off with {@code Config.broomSpeedGuard}.
 */
@NullMarked
public final class BroomSpeedGuard {

    /**
     * How far past the top speed the travel may go. Jitter no longer needs it (the window absorbs bunched packets);
     * it covers what the client can honestly do that the server's formula does not model: momentum carried through a
     * turn, a knock, a speed change the client has not heard about yet.
     */
    static final float TOLERANCE = 1.2f;
    static final float SLACK = 0.3f;
    /**
     * How long after the server last saw the boost firing it still counts. The rider's client hears the boost has
     * ended a round trip late and then eases down from boosted speed over several ticks.
     */
    static final int BOOST_GRACE_TICKS = 40;
    /** Real time one judgement covers. */
    static final long WINDOW_MILLIS = 500;
    /** Travel owed, in ticks of ceiling, before the rider is set down: half a second at full ceiling. */
    static final double DEBT_LIMIT_TICKS = 10.0;
    /** A window carrying more than this many times its allowance sets the rider down at once. */
    public static final double GROSS = 2.0;
    private static final Logger LOGGER = LogUtils.getLogger();

    private BroomSpeedGuard() {}

    /** The broom's honest top speed for this rider right now, blocks per tick horizontally. */
    public static float topSpeed(BroomEntity broom, ServerPlayer rider, boolean boosting) {
        // personal multiplier 1: the rider's own setting may only lower the speed, never raise it
        return BroomMovement.forwardTopSpeed(broom, broom.resolveDefinition(), 1.0f,
                PlayerSkillBonusData.forPlayer(rider).broomSpeedBonus(), SnidgetFeather.isHeld(rider), boosting);
    }

    /** The most a broom may cover in one tick horizontally, from the server's own numbers. */
    public static float ceiling(BroomEntity broom, ServerPlayer rider, boolean boosting) {
        return Math.max(topSpeed(broom, rider, false), topSpeed(broom, rider, boosting)) * TOLERANCE + SLACK;
    }

    /** {@link #ceiling(BroomEntity, ServerPlayer, boolean)} with the boost as the server sees it right now. */
    public static float ceiling(BroomEntity broom, ServerPlayer rider) {
        return ceiling(broom, rider, broom.speedWindow.boostCounts(broom.level().getGameTime())
                || broom.isBoostFiring());
    }

    /** One observed tick of a ridden broom on the server. */
    static void observe(BroomEntity broom, double horizontalTravel) {
        if (!Config.broomSpeedGuard || !(broom.getControllingPassenger() instanceof ServerPlayer rider)) {
            broom.speedWindow.reset();
            return;
        }
        long gameTime = broom.level().getGameTime();
        if (broom.isBoostFiring()) {
            broom.speedWindow.boostSeen(gameTime);
        }
        float ceiling = ceiling(broom, rider, broom.speedWindow.boostCounts(gameTime));
        double millisPerTick = broom.level().tickRateManager().millisecondsPerTick();
        if (!broom.speedWindow.observe(horizontalTravel, ceiling, Util.getMillis(), millisPerTick)) {
            return;
        }
        LOGGER.warn("[Broom] {} flew {} faster than the server allows ({} blocks in {} ticks' time, allowed {}); "
                        + "set down", rider.getName().getString(), broom.resolveDefinition().id(),
                String.format("%.1f", broom.speedWindow.lastTravel),
                String.format("%.1f", broom.speedWindow.lastAllowedTicks),
                String.format("%.1f", broom.speedWindow.lastAllowed));
        rider.stopRiding();
        broom.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        rider.displayClientMessage(Component.translatable("broom.wizards_and_beasts.speed_guard"), true);
    }

    /**
     * One ridden broom's running judgement. Pure (the clock is passed in) so the lag, jitter and forgery cases are
     * unit-tested without a server.
     */
    static final class Window {
        private long start = Long.MIN_VALUE;
        private double travel;
        private double ceilingSum;
        private int ticks;
        /** Travel past the allowance not yet paid back, in ticks of ceiling. */
        private double debt;
        private long lastBoostGameTime = Long.MIN_VALUE;
        /** The last closed window, for the log line. */
        double lastTravel;
        double lastAllowedTicks;
        double lastAllowed;

        void reset() {
            start = Long.MIN_VALUE;
            travel = 0;
            ceilingSum = 0;
            ticks = 0;
            debt = 0;
            lastBoostGameTime = Long.MIN_VALUE;
        }

        double debt() {
            return debt;
        }

        void boostSeen(long gameTime) {
            lastBoostGameTime = gameTime;
        }

        boolean boostCounts(long gameTime) {
            return lastBoostGameTime != Long.MIN_VALUE && gameTime - lastBoostGameTime <= BOOST_GRACE_TICKS;
        }

        /**
         * Adds one server tick's travel at {@code nowMillis}, held to that tick's ceiling; true when the rider is to
         * be set down (the judgement then starts over clean). The first tick only starts the clock: the travel it
         * reports belongs to time before it.
         */
        boolean observe(double travelled, float ceilingPerTick, long nowMillis, double millisPerTick) {
            if (start == Long.MIN_VALUE) {
                start = nowMillis;
                return false;
            }
            travel += travelled;
            ceilingSum += ceilingPerTick;
            ticks++;
            long elapsed = nowMillis - start;
            // Closes on half a second of real time, or on half a second's worth of ticks for a server that runs
            // faster than real time (/tick sprint, the GameTest server), where real time alone would keep it open.
            if (elapsed < WINDOW_MILLIS && ticks < WINDOW_MILLIS / Math.max(1.0, millisPerTick)) {
                return false;
            }
            // The time the window covered, in ticks of the level's own rate; never less than the ticks the server
            // ran (a server ticking faster than real time still gets one ceiling per tick).
            double allowedTicks = Math.max(ticks, elapsed / Math.max(1.0, millisPerTick));
            double meanCeiling = ceilingSum / ticks;
            double allowed = meanCeiling * allowedTicks;
            lastTravel = travel;
            lastAllowedTicks = allowedTicks;
            lastAllowed = allowed;
            boolean gross = travel > allowed * GROSS;
            debt = Math.max(0.0, debt + (travel - allowed) / meanCeiling);
            start = nowMillis;
            travel = 0;
            ceilingSum = 0;
            ticks = 0;
            if (gross || debt > DEBT_LIMIT_TICKS) {
                debt = 0;
                return true;
            }
            return false;
        }
    }
}
