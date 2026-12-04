package at.koopro.wizardsandbeasts.form.flight;

import at.koopro.wizardsandbeasts.animagus.AnimagusFlight;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;

/**
 * Glide-and-flap flight for a form with a {@code flight} block (heritage remake: the bat Animagus and the vampire
 * bat). Pure: velocity in, velocity out, so it is tested without a world.
 *
 * <p>Not creative flight. Jump from the ground takes off; jump in the air beats the wings, at most once per
 * {@code flapCooldownTicks}, weaker the higher above the takeoff point, to nothing at the ceiling. Forward flies
 * along the look; without it the body slows by {@code glideDrag}. Below {@code stallSpeed} it sinks; above it, it
 * glides down gently.
 */
@NullMarked
public final class FormFlightRules {

    /** How fast a glide may descend, blocks per tick. */
    public static final double GLIDE_SINK = -0.12;
    /** How fast a stalled body falls at most, blocks per tick. */
    public static final double STALL_SINK = -0.35;
    /** Forward acceleration per tick toward {@code maxSpeed}. */
    public static final double ACCELERATION = 0.06;

    private FormFlightRules() {}

    /** The flap's strength at this height: full at takeoff, nothing at the ceiling. */
    public static double flapScale(AnimagusFlight f, double y, double takeoffY) {
        double ceiling = Math.max(1, f.flightCeilingOffset());
        return Math.max(0.0, Math.min(1.0, (takeoffY + ceiling - y) / ceiling));
    }

    /**
     * @param v         current velocity
     * @param onGround  standing
     * @param jump      jump held this tick
     * @param flapReady the cooldown since the last beat has run out
     * @param forward   forward input (-1..1)
     * @param yawRad    look yaw in radians (Minecraft convention)
     * @return the new velocity, and whether a wingbeat happened
     */
    public static Step step(AnimagusFlight f, Vec3 v, boolean onGround, boolean jump, boolean flapReady,
                            float forward, float yawRad, double y, double takeoffY) {
        double vx = v.x, vy = v.y, vz = v.z;
        boolean flapped = false;
        if (onGround) {
            if (jump) {
                vy = Math.max(vy, f.takeoffImpulse());
                flapped = true;
            }
            return new Step(new Vec3(vx, vy, vz), flapped);
        }
        if (jump && flapReady) {
            double impulse = f.flapImpulse() * flapScale(f, y, takeoffY);
            if (impulse > 0) {
                vy = Math.max(vy, impulse);
                flapped = true;
            }
        }
        if (forward > 0.01f) {
            double dx = -Math.sin(yawRad);
            double dz = Math.cos(yawRad);
            vx += dx * ACCELERATION * forward;
            vz += dz * ACCELERATION * forward;
        } else {
            vx *= f.glideDrag();
            vz *= f.glideDrag();
        }
        double speed = Math.sqrt(vx * vx + vz * vz);
        if (speed > f.maxSpeed()) {
            vx = vx / speed * f.maxSpeed();
            vz = vz / speed * f.maxSpeed();
            speed = f.maxSpeed();
        }
        if (!flapped) {
            vy = speed < f.stallSpeed() ? Math.max(vy, STALL_SINK) : Math.max(vy, GLIDE_SINK);
        }
        return new Step(new Vec3(vx, vy, vz), flapped);
    }

    public record Step(Vec3 velocity, boolean flapped) {}
}
