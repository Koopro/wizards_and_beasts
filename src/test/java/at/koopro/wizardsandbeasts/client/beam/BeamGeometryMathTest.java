package at.koopro.wizardsandbeasts.client.beam;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The parts of the beam look that are numbers, not pixels: shell steps, the pulse, the tether's curve. */
class BeamGeometryMathTest {

    @Test
    void oneOrTwoShellsKeepTheStepsTheyAlwaysHad() {
        assertEquals(0.65f, BeamGeometry.shellStep(1, 1), 1e-6);
        assertEquals(0.65f, BeamGeometry.shellStep(1, 2), 1e-6);
        assertEquals(0.28f, BeamGeometry.shellStep(2, 2), 1e-6);
    }

    @Test
    void moreShellsRampFromBrightToFaint() {
        for (int shells = 3; shells <= BeamStyle.MAX_SHELLS; shells++) {
            assertEquals(0.9f, BeamGeometry.shellStep(1, shells), 1e-6);
            assertEquals(0.12f, BeamGeometry.shellStep(shells, shells), 1e-5);
            for (int i = 2; i <= shells; i++) {
                assertTrue(BeamGeometry.shellStep(i, shells) < BeamGeometry.shellStep(i - 1, shells),
                        "shell " + i + " of " + shells + " is not fainter than the one inside it");
            }
        }
    }

    @Test
    void aSteadyBeamDoesNotPulseAndAPulsingOneStaysInItsBand() {
        BeamStyle steady = new BeamStyle(2f, 2f, 0xFFFFFF, 0x44CCFF, 1f, 0.55f, 2, 0f, true, 0.375f);
        assertEquals(1f, BeamGeometry.pulseWave(steady, 7, 0.3f));
        BeamStyle breathing = new BeamStyle(2f, 2f, 0xFFFFFF, 0x44CCFF, 1f, 0.55f, 2, 0f, true, 0.375f, true,
                0.4f, 20, 0, 0f);
        float low = 1f;
        float high = 0f;
        for (int tick = 0; tick < 40; tick++) {
            float wave = BeamGeometry.pulseWave(breathing, tick, 0f);
            low = Math.min(low, wave);
            high = Math.max(high, wave);
        }
        assertTrue(low >= 0.6f - 1e-4f && low < 0.62f, "the pulse dips to 1 - pulse, got " + low);
        assertTrue(high > 0.99f && high <= 1f, "the pulse returns to full, got " + high);
    }

    @Test
    void aTetherEndsOnItsPointsAndHangsInTheMiddle() {
        Tether tether = new Tether(10, 8f, 40);
        Vec3 from = new Vec3(0, 2, 0);
        Vec3 to = new Vec3(6, 2, 0);
        Vec3[] path = tether.joints(from, to, 0, 0f);
        assertEquals(11, path.length);
        assertEquals(from, path[0]);
        assertEquals(to, path[10]);
        double lowest = path[5].y;
        for (Vec3 joint : path) {
            assertTrue(joint.y >= lowest - 1e-9, "the middle is the lowest point");
        }
        assertTrue(lowest < 2.0 - 0.3, "an eight-pixel sag hangs at least 0.3 blocks at its sway's low, got " + lowest);
    }
}
