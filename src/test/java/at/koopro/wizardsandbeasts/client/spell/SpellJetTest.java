package at.koopro.wizardsandbeasts.client.spell;

import at.koopro.wizardsandbeasts.entity.spell.SpellProjectileEntity;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** A bolt leaves the wand's point and is on its own line before it can hit anything much. */
class SpellJetTest {

    @Test
    void aBoltIsDrawnFromTheWandOntoItsLine() {
        assertEquals(1f, SpellProjectileRenderer.tipShare(0), 1e-6f);
        assertEquals(0f, SpellProjectileRenderer.tipShare(SpellProjectileRenderer.TIP_BLOCKS), 1e-6f);
        assertEquals(0f, SpellProjectileRenderer.tipShare(50), 1e-6f);
        float before = 1f;
        for (double way = 0.25; way < SpellProjectileRenderer.TIP_BLOCKS; way += 0.25) {
            float share = SpellProjectileRenderer.tipShare(way);
            assertTrue(share < before, "the jet turns back toward the wand at " + way);
            before = share;
        }
    }

    @Test
    void aBoltThatFliesIntoViewHasNoLaunch() {
        Vec3 from = new Vec3(1, 2, 3);
        assertEquals(2.0, new SpellProjectileEntity.Launch(from, true).way(from.add(0, 0, 2)), 1e-9);
        assertEquals(Double.MAX_VALUE, new SpellProjectileEntity.Launch(from, false).way(from));
    }
}
