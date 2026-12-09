package at.koopro.wizardsandbeasts.animagus.ritual;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The coat follows the person (CANON_ANIMAGUS.md §7). */
class AnimagusCoatTest {

    private static final List<String> CAT = List.of("silver_tabby", "brown_tabby", "ginger", "black",
            "silver_tabby_spectacles", "brown_tabby_spectacles", "ginger_spectacles", "black_spectacles");
    private static final List<String> DOG = List.of("black", "grey", "brown", "pale");

    @Test
    void hairPicksTheNearestPlainCoat() {
        assertEquals("black", AnimagusCoat.choose(DOG, 0x141210, null, "grey"), "Sirius: jet-black");
        assertEquals("grey", AnimagusCoat.choose(DOG, 0x8A8680, null, "black"), "Pettigrew: grey");
        assertEquals("brown_tabby", AnimagusCoat.choose(CAT, 0x5A3C24, null, "black"));
        assertEquals("ginger", AnimagusCoat.choose(CAT, 0xC0602A, null, "black"), "a Weasley");
        assertEquals("silver_tabby", AnimagusCoat.choose(CAT, 0xA0A0A0, null, "black"), "McGonagall, grey-haired");
    }

    @Test
    void spectaclesBecomeRingsWhereTheFormDrawsThem() {
        assertEquals("silver_tabby_spectacles", AnimagusCoat.choose(CAT, 0xA0A0A0, "spectacles", "black"));
        assertEquals("black", AnimagusCoat.choose(DOG, 0x141210, "spectacles", "grey"), "no rings on this form yet");
    }

    @Test
    void unknownHairKeepsTheFallbackAndNeverEarnsAMarking() {
        assertEquals("ginger", AnimagusCoat.choose(CAT, -1, null, "ginger"));
        assertEquals("silver_tabby", AnimagusCoat.choose(CAT, -1, null, "black_spectacles"),
                "a marked fallback is not a plain coat");
        assertNull(AnimagusCoat.nearest(List.of("default"), 0x123456));
    }

    @Test
    void hairIsReadFromTheTopOfTheHeadAndTheHatLayerWins() {
        int[] skin = new int[64 * 64];
        for (int y = 0; y < 8; y++) {
            for (int x = 8; x < 16; x++) {
                skin[y * 64 + x] = 0xFF3A2A1A;              // dark brown hair
            }
        }
        assertEquals(0x3A2A1A, AnimagusCoat.hairOf((x, y) -> skin[y * 64 + x], 64));
        for (int y = 0; y < 8; y++) {
            for (int x = 40; x < 48; x++) {
                skin[y * 64 + x] = 0xFFC08040;              // a ginger hat-layer fringe over it
            }
        }
        assertEquals(0xC08040, AnimagusCoat.hairOf((x, y) -> skin[y * 64 + x], 64));
        assertEquals(-1, AnimagusCoat.hairOf((x, y) -> 0, 64), "a bald, transparent head");
        assertEquals(-1, AnimagusCoat.hairOf((x, y) -> 0xFF000000, 32), "not a player skin");
    }
}
