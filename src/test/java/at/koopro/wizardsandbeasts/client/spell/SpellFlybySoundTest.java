package at.koopro.wizardsandbeasts.client.spell;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** When a passing bolt is heard: close enough along its path this tick, and not arriving at the listener. */
class SpellFlybySoundTest {

    private static final Vec3 EAR = new Vec3(0, 1.6, 0);

    @Test
    void aBoltCrossingCloseInOneStepIsHeardEvenThoughNeitherEndIsNear() {
        // Three blocks a tick: both ends are 3 blocks off, but the path passes a block and a half from the ear.
        Vec3 from = new Vec3(-3, 1.6, 1.5);
        Vec3 to = new Vec3(3, 1.6, 1.5);
        assertEquals(1.5, SpellFlybySound.closestDistance(from, to, EAR), 1.0e-9);
        assertTrue(SpellFlybySound.passesBy(from, to, EAR));
    }

    @Test
    void aWideMissIsSilent() {
        assertFalse(SpellFlybySound.passesBy(new Vec3(-3, 1.6, 4), new Vec3(3, 1.6, 4), EAR));
    }

    @Test
    void aBoltArrivingAtTheEarIsAHitNotAFlyBy() {
        assertFalse(SpellFlybySound.passesBy(new Vec3(-2, 1.6, 0), new Vec3(-0.2, 1.6, 0), EAR));
    }

    @Test
    void aStillBoltMeasuresFromItsPoint() {
        Vec3 p = new Vec3(2, 1.6, 0);
        assertEquals(2.0, SpellFlybySound.closestDistance(p, p, EAR), 1.0e-9);
    }
}
