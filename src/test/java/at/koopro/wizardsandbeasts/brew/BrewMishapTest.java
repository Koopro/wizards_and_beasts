package at.koopro.wizardsandbeasts.brew;

import at.koopro.wizardsandbeasts.brew.process.CauldronMetal;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which pots can melt (brewing remake: the metal decides, and the evaluator rolls it on a hot blunder; see
 * PotEvaluatorTest#quillsOnTheFireAreOutOfOrder_andAPewterPotCanMelt for the roll itself).
 */
class BrewMishapTest {

    @Test
    void onlyPewterAndItsCheapRelativesMelt() {
        for (CauldronMetal m : CauldronMetal.values()) {
            boolean pewterish = m == CauldronMetal.PEWTER || m == CauldronMetal.COLLAPSIBLE || m == CauldronMetal.THIN_IMPORT;
            if (pewterish) assertTrue(m.meltChance() > 0, m + " should be able to melt (PS8)");
            else assertEquals(0f, m.meltChance(), m + " melted");
        }
    }
}
