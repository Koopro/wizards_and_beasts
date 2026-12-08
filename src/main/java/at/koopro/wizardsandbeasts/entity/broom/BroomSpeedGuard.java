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
 * covered with the fastest the <em>server's</em> definition allows — top speed × boost, plus the rider's broom-skill
 * bonus and a Golden Snidget feather's, with a generous tolerance — and a broom that keeps going faster than that is
 * stopped and its rider set down.
 *
 * <h2>Measured over real time, not per server tick</h2>
 * <p>The rider's client sends one position per <em>client</em> tick. A server that falls behind (a slow tick, a
 * garbage collection, a busy machine) handles the packets that piled up in one go, so one server tick can carry two
 * or three ticks' travel. The guard used to judge each server tick on its own, which read a lagging server as a fast
 * rider: under sustained lag a boosted flier was set down for flying honestly (stability pass F8: vanilla's
 * "moved too quickly" in the same log, a machine running two clients and a server).
 *
 * <p>So travel is now summed over a {@link Window} of half a second of real time and held to the ceiling times the
 * number of ticks that real time is worth (at the level's own tick rate). Bunched packets land in the same window as
 * the time they cover; a lag spike adds both the travel and the time. A forged speed still shows: it is more distance
 * per second whichever way the packets arrive. Strikes are per window and decay, so one bad half-second never sets
 * anyone down; {@value #STRIKE_LIMIT} of them do, and a window past {@value #GROSS} times its allowance does at once
 * (four blocks a tick on a Cleansweep is still stopped inside half a second). Server thread only; off with
 * {@code Config.broomSpeedGuard}.
 */
@NullMarked
public final class BroomSpeedGuard {

    /** How far past the ceiling the travel may go, for packet jitter. */
    static final float TOLERANCE = 1.5f;
    static final float SLACK = 0.3f;
    /** Real time one judgement covers. */
    static final long WINDOW_MILLIS = 500;
    /** Windows over the limit (net of the honest ones since) before the rider is set down. */
    static final int STRIKE_LIMIT = 2;
    /** A window carrying more than this many times its allowance sets the rider down at once. */
    static final double GROSS = 2.0;
    private static final Logger LOGGER = LogUtils.getLogger();

    private BroomSpeedGuard() {}

    /** The most a broom may cover in one tick horizontally, from the server's own numbers. */
    public static float ceiling(BroomEntity broom, ServerPlayer rider) {
        float cruise = broom.getCruiseSpeed() + PlayerSkillBonusData.forPlayer(rider).broomSpeedBonus();
        if (SnidgetFeather.isHeld(rider)) {
            cruise = SnidgetFeather.applySpeedBonus(cruise);
        }
        return cruise * Math.max(1.0f, broom.resolveDefinition().boostMultiplier()) * TOLERANCE + SLACK;
    }

    /** One observed tick of a ridden broom on the server. */
    static void observe(BroomEntity broom, double horizontalTravel) {
        if (!Config.broomSpeedGuard || !(broom.getControllingPassenger() instanceof ServerPlayer rider)) {
            broom.speedWindow.reset();
            return;
        }
        float ceiling = ceiling(broom, rider);
        double millisPerTick = broom.level().tickRateManager().millisecondsPerTick();
        if (!broom.speedWindow.observe(horizontalTravel, ceiling, Util.getMillis(), millisPerTick)) {
            return;
        }
        LOGGER.warn("[Broom] {} flew {} faster than the server allows ({} blocks in {} ticks' time, ceiling {}/tick); "
                        + "set down", rider.getName().getString(), broom.resolveDefinition().id(),
                String.format("%.1f", broom.speedWindow.lastTravel),
                String.format("%.1f", broom.speedWindow.lastAllowedTicks), String.format("%.2f", ceiling));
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
        private int ticks;
        private int strikes;
        /** The last closed window, for the log line. */
        double lastTravel;
        double lastAllowedTicks;

        void reset() {
            start = Long.MIN_VALUE;
            travel = 0;
            ticks = 0;
            strikes = 0;
        }

        int strikes() {
            return strikes;
        }

        /**
         * Adds one server tick's travel at {@code nowMillis}; true when the rider is to be set down (the window then
         * starts over clean). The first tick only starts the clock: the travel it reports belongs to time before it.
         */
        boolean observe(double travelled, float ceilingPerTick, long nowMillis, double millisPerTick) {
            if (start == Long.MIN_VALUE) {
                start = nowMillis;
                return false;
            }
            travel += travelled;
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
            lastTravel = travel;
            lastAllowedTicks = allowedTicks;
            double allowed = ceilingPerTick * allowedTicks;
            if (travel > allowed * GROSS) {
                strikes = STRIKE_LIMIT;
            } else if (travel > allowed) {
                strikes++;
            } else if (strikes > 0) {
                strikes--;
            }
            start = nowMillis;
            travel = 0;
            ticks = 0;
            if (strikes >= STRIKE_LIMIT) {
                strikes = 0;
                return true;
            }
            return false;
        }
    }
}
