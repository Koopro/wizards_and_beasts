package at.koopro.wizardsandbeasts.form.flight;

import at.koopro.wizardsandbeasts.animagus.AnimagusFlight;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Glide-and-flap: takeoff, wingbeats that weaken toward the ceiling, glide, stall. */
class FormFlightRulesTest {

    private static final AnimagusFlight BAT = new AnimagusFlight(0.45, 0.38, 5, 0.32, 0.06, 0.93, 48);

    @Test
    void jumpFromTheGroundTakesOff() {
        var step = FormFlightRules.step(BAT, Vec3.ZERO, true, true, true, 0f, 0f, 64, 64);
        assertEquals(0.45, step.velocity().y, 1e-9);
        assertTrue(step.flapped());
    }

    @Test
    void aWingbeatLiftsAndWeakensToNothingAtTheCeiling() {
        var low = FormFlightRules.step(BAT, new Vec3(0, -0.2, 0), false, true, true, 0f, 0f, 64, 64);
        assertEquals(0.38, low.velocity().y, 1e-9);
        var high = FormFlightRules.step(BAT, new Vec3(0, -0.2, 0), false, true, true, 0f, 0f, 64 + 48, 64);
        assertFalse(high.flapped(), "no lift left at the ceiling");
    }

    @Test
    void noBeatWhileTheCooldownRuns() {
        var step = FormFlightRules.step(BAT, new Vec3(0, -0.2, 0), false, true, false, 0f, 0f, 64, 64);
        assertFalse(step.flapped());
    }

    @Test
    void forwardFliesAlongTheLookAndSpeedIsBounded() {
        Vec3 v = Vec3.ZERO;
        for (int i = 0; i < 40; i++) {
            v = FormFlightRules.step(BAT, v, false, false, false, 1f, 0f, 64, 64).velocity();
        }
        assertEquals(0.32, Math.hypot(v.x, v.z), 1e-6, "capped at max speed");
        assertTrue(v.z > 0, "yaw 0 looks south (+z)");
        assertTrue(v.y >= FormFlightRules.GLIDE_SINK, "a fast body never sinks faster than a glide");
        var falling = FormFlightRules.step(BAT, new Vec3(0, -0.6, 0.3), false, false, false, 1f, 0f, 64, 64);
        assertEquals(FormFlightRules.GLIDE_SINK, falling.velocity().y, 1e-9, "the glide catches a fall");
    }

    @Test
    void aStalledBodySinks() {
        var step = FormFlightRules.step(BAT, new Vec3(0, -0.9, 0), false, false, false, 0f, 0f, 64, 64);
        assertEquals(FormFlightRules.STALL_SINK, step.velocity().y, 1e-9);
    }
}
