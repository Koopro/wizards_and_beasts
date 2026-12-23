package at.koopro.wizardsandbeasts.client.beam;

import at.koopro.wizardsandbeasts.visual.beam.BeamVisual;
import at.koopro.wizardsandbeasts.visual.beam.BeamVisualDefaults;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The authored beams as the renderer receives them. Redrawn 2026-12-22 after the owner asked for beams like the
 * Palladium mod's: thick rods in up to six whole-pixel shells, a pulse, a flare at the wand, sparks at the end. The
 * colours that must stay themselves by day (Avada green, Crucio red, Aguamenti water) stay alpha-blended.
 */
class BeamAppearanceDefaultsTest {

    private static final int RED = 0xFFFF0044;
    private static final int GREEN = 0xFF00FF00;
    private static final int BLUE = 0xFF33AAFF;
    private static final int PALE_BLUE = 0xFF88CCFF;

    private static BeamAppearance.Appearance of(String spell, int color) {
        BeamVisual visual = BeamVisualDefaults.forSpell(spell, color);
        assertNotNull(visual, spell);
        assertTrue(visual.enabled(), spell + " ships switched off");
        return BeamAppearance.of(visual);
    }

    /** Film: a crackling red stream. A bolt with a three-pixel rod in five shells of the spell's own red. */
    @Test
    void crucioIsAThickRedBolt() {
        BeamStyle style = of(BeamVisualDefaults.CRUCIO, RED).style();
        assertEquals(new Lightning(7, 5f, 2), of(BeamVisualDefaults.CRUCIO, RED).shape());
        assertEquals(3, Math.round(style.width()));
        assertEquals(5, style.bloomLayers());
        int glow = style.glowColor() & 0xFFFFFF;
        assertTrue((glow & 0xFF) < 0x40 && ((glow >> 16) & 0xFF) > 0xB0, "a blood red with little blue, not pink: "
                + Integer.toHexString(glow));
        assertFalse(style.additive(), "an additive red reads pink against the sky");
        assertTrue(style.flareSize() > 0 && style.endSparks() > 0f);
    }

    /** "A jet of green light" (GoF 1): a white-hot rod four pixels thick in six green shells, alpha-blended. */
    @Test
    void avadaIsAThickWhiteCoreInGreen() {
        BeamAppearance.Appearance look = of(BeamVisualDefaults.AVADA, GREEN);
        BeamStyle style = look.style();
        assertInstanceOf(Laser.class, look.shape());
        assertEquals(4, Math.round(style.width()));
        assertEquals(BeamStyle.MAX_SHELLS, style.bloomLayers());
        assertEquals(0xEEFFF2, style.coreColor() & 0xFFFFFF);
        assertEquals(0x2EE85C, style.glowColor() & 0xFFFFFF);
        assertFalse(style.additive(), "an additive green reads cyan against the sky");
        assertTrue(style.pulse() > 0f, "the curse breathes");
    }

    /** HBP 26-27: a jet of water, alpha-blended so it reads as water and not as light. */
    @Test
    void aguamentiIsAThickJetOfWater() {
        BeamAppearance.Appearance look = of(BeamVisualDefaults.AGUAMENTI, BLUE);
        assertInstanceOf(Laser.class, look.shape());
        assertEquals(4, look.style().bloomLayers());
        assertFalse(look.style().additive());
    }

    /** Owner's choice 2026-12-22: Leviosa now hangs a faint tether on what it lifts. */
    @Test
    void leviosaHangsAThinTether() {
        BeamAppearance.Appearance look = of(BeamVisualDefaults.LEVIOSA, PALE_BLUE);
        assertInstanceOf(Tether.class, look.shape());
        assertEquals(1, Math.round(look.style().width()));
        assertTrue(look.style().glowOpacity() < 0.5f, "a lift must not read as an attack");
        assertFalse(look.style().additive(), "an additive white line read thick and glaring");
    }

    @Test
    void theFlashesDrawATetherAndAStream() {
        BeamAppearance.Appearance accio = of(BeamVisualDefaults.ACCIO, 0xFF9A6BFF);
        assertInstanceOf(Tether.class, accio.shape());
        assertTrue(accio.fadeOutTicks() > 0, "the line lets go softly");
        assertTrue(accio.fadeInTicks() > 0, "the line comes in after the flick, not at the top of the swing");
        BeamAppearance.Appearance patronus = of(BeamVisualDefaults.PATRONUS, 0xFFCCDDFF);
        assertInstanceOf(Laser.class, patronus.shape());
        assertTrue(Math.round(patronus.style().width()) + 2 * patronus.style().bloomLayers() <= 8,
                "a silver stream, not a slab: at most half a block across");
        assertTrue(BeamVisualDefaults.isFlash("wizards_and_beasts:expecto_patronum"));
        assertFalse(BeamVisualDefaults.isFlash("crucio"));
    }

    @Test
    void namespacedAndBareIdsResolveAlike() {
        assertTrue(BeamVisualDefaults.isBeamSpell("wizards_and_beasts:crucio"));
        assertTrue(BeamVisualDefaults.isBeamSpell("crucio"));
        assertFalse(BeamVisualDefaults.isBeamSpell("stupefy"));
        assertFalse(BeamVisualDefaults.isBeamSpell("other_mod:crucio"));
    }

    @Test
    void opacityScaleDimsWithoutChangingShapeOrLife() {
        BeamStyle full = BeamAppearance.of(BeamVisualDefaults.forSpell(BeamVisualDefaults.AVADA, GREEN)).style();
        BeamStyle half = full.withOpacityScale(0.5f);
        assertEquals(full.coreOpacity() * 0.5f, half.coreOpacity(), 1e-6);
        assertEquals(full.glowOpacity() * 0.5f, half.glowOpacity(), 1e-6);
        assertEquals(full.width(), half.width());
        assertEquals(full.pulse(), half.pulse());
        assertEquals(full.flareSize(), half.flareSize());
        assertEquals(full.endSparks(), half.endSparks());
        assertTrue(full == full.withOpacityScale(1f), "a full-brightness scale allocates nothing");
    }

    /** The old ten-field constructor keeps drawing what it always drew: core blended like the glow, no extras. */
    @Test
    void theOldConstructorKeepsTheOldLook() {
        BeamStyle old = new BeamStyle(2f, 2f, 0xFFFFFF, 0x44CCFF, 1f, 0.55f, 2, 0f, true, 0.375f);
        assertTrue(old.coreAdditive());
        assertFalse(old.splitPasses());
        assertEquals(0f, old.pulse());
        assertEquals(0, old.flareSize());
        assertEquals(0f, old.endSparks());
    }
}
