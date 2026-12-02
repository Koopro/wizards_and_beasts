package at.koopro.wizardsandbeasts.brew.process;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reading a pot from its log: water, an experiment narrowing, a chosen recipe, a muddle (brewing remake P3). */
class PotReadingTest {

    private static Collection<BrewProcedure> all() throws IOException {
        return ShippedProcedureTest.load().values();
    }

    private static PotEvent.Add add(long t, String item, PrepForm prep) {
        return new PotEvent.Add(t, item, Set.of(), prep, -1);
    }

    @Test
    void heatAloneIsWater() throws IOException {
        List<PotEvent> e = List.of(new PotEvent.Heat(0, HeatLevel.OFF), new PotEvent.Heat(5, HeatLevel.HIGH));
        PotReading r = PotReading.read(all(), CauldronMetal.BRASS, e, 10, 1L, null);
        assertEquals(PotReading.WATER, r);
    }

    @Test
    void anExperimentNarrowsAsThingsGoIn() throws IOException {
        List<PotEvent> e = new ArrayList<>(List.of(new PotEvent.Heat(0, HeatLevel.HIGH)));
        e.add(add(5, "wizards_and_beasts:ginger_root", PrepForm.SLICED));
        PotReading r = PotReading.read(all(), CauldronMetal.BRASS, e, 6, 1L, null);
        assertFalse(r.muddled());
        assertEquals("wizards_and_beasts:pepperup_potion", r.procedure().id(), "only Pepperup starts hot with ginger");
        assertEquals(1, r.candidates());
        assertFalse(r.chosen());
    }

    @Test
    void somethingNoRecipeStartsWithIsAMuddle() throws IOException {
        List<PotEvent> e = List.of(new PotEvent.Heat(0, HeatLevel.HIGH), add(5, "minecraft:dirt", PrepForm.RAW));
        PotReading r = PotReading.read(all(), CauldronMetal.BRASS, e, 6, 1L, null);
        assertTrue(r.muddled());
        assertNull(r.procedure());
    }

    @Test
    void aChosenRecipeCountsMistakesInsteadOfMuddling() throws IOException {
        List<PotEvent> e = List.of(new PotEvent.Heat(0, HeatLevel.HIGH), add(5, "minecraft:dirt", PrepForm.RAW));
        PotReading r = PotReading.read(all(), CauldronMetal.BRASS, e, 6, 1L, "wizards_and_beasts:pepperup_potion");
        assertFalse(r.muddled());
        assertTrue(r.chosen());
        assertEquals(Slip.Kind.WRONG_INGREDIENT, r.state().slips().get(0).kind());
    }

    @Test
    void aSilverOnlyRecipeIsNeverReadInAnotherPot() throws IOException {
        List<PotEvent> e = List.of(new PotEvent.Heat(0, HeatLevel.HIGH),
                add(5, "wizards_and_beasts:moonstone", PrepForm.POWDERED));
        assertTrue(PotReading.read(all(), CauldronMetal.BRASS, e, 6, 1L, null).muddled());
        PotReading silver = PotReading.read(all(), CauldronMetal.SILVER, e, 6, 1L, null);
        assertEquals("wizards_and_beasts:silver_solution", silver.procedure().id());
    }
}
