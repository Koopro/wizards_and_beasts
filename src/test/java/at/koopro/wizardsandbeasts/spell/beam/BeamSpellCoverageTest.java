package at.koopro.wizardsandbeasts.spell.beam;

import at.koopro.wizardsandbeasts.visual.beam.BeamVisualDefaults;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The beam look table names exactly the held-channel spells plus the flashes: a new held-channel spell without a look
 * would draw nothing and never show in the Visuals browser; a held look for a spell the channel refuses would be an
 * editor for nothing. A flash is drawn at the cast instead, so the channel must refuse it.
 */
class BeamSpellCoverageTest {

    @Test
    void everyChannelSpellHasALookAndEveryHeldLookAChannel() {
        for (String spell : BeamVisualDefaults.CHANNELS) {
            assertTrue(WandBeamSpellIds.isHeldChannelSpell(spell), spell + " has a look but the channel refuses it");
            assertTrue(WandBeamSpellIds.isHeldChannelSpell("wizards_and_beasts:" + spell), spell + " namespaced");
            assertNotNull(BeamVisualDefaults.forSpell(spell, 0xFFFFFF), spell);
            assertFalse(BeamVisualDefaults.isFlash(spell), spell + " is both held and a flash");
        }
    }

    @Test
    void flashesAreLooksTheChannelRefuses() {
        for (String spell : BeamVisualDefaults.FLASHES) {
            assertFalse(WandBeamSpellIds.isHeldChannelSpell(spell), spell + " is a flash but the channel holds it");
            assertNotNull(BeamVisualDefaults.forSpell(spell, 0xFFFFFF), spell);
            assertTrue(BeamVisualDefaults.isFlash("wizards_and_beasts:" + spell), spell + " namespaced");
        }
    }

    @Test
    void theTableIsChannelsAndFlashesAndNothingElse() {
        Set<String> expected = new HashSet<>(BeamVisualDefaults.CHANNELS);
        expected.addAll(BeamVisualDefaults.FLASHES);
        assertEquals(expected, Set.copyOf(BeamVisualDefaults.SPELLS));
        assertEquals(expected.size(), BeamVisualDefaults.SPELLS.size(), "a spell listed twice");
    }
}
