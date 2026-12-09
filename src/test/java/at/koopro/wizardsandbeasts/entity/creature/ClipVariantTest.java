package at.koopro.wizardsandbeasts.entity.creature;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A fight shows varied blows: the declared base clip and its suffixed variants, never the same one twice running. */
class ClipVariantTest {

    private static final List<String> ATTACK = List.of("attack", "strike", "bite", "lunge");

    @Test
    void theFirstDeclaredBaseAndItsSuffixedClipsAreTheVariants() {
        List<String> declared = List.of("lunge", "hiss", "lunge_swipe", "hit", "lunge_pounce", "hit_side");
        assertEquals(List.of("lunge", "lunge_swipe", "lunge_pounce"), GenericBeastEntity.variantsOf(declared, ATTACK));
        assertEquals(List.of("hit", "hit_side"), GenericBeastEntity.variantsOf(declared, List.of("hit", "flinch")));
    }

    @Test
    void aRigWithoutTheBeatHasNoVariantsAndAPlainRigKeepsItsOneClip() {
        assertTrue(GenericBeastEntity.variantsOf(List.of("hiss", "death"), ATTACK).isEmpty());
        assertEquals(List.of("bite"), GenericBeastEntity.variantsOf(List.of("bite", "death"), ATTACK));
    }

    @Test
    void anotherBaseThatOnlySharesAPrefixIsNotAVariant() {
        // "biteback" is not "bite_..." and "defender" is not "defend_..."
        assertEquals(List.of("bite"), GenericBeastEntity.variantsOf(List.of("bite", "biteback"), ATTACK));
        assertEquals(List.of("defend"), GenericBeastEntity.variantsOf(List.of("defend", "defender"), List.of("defend")));
    }

    @Test
    void theSameVariantIsNotPickedTwiceRunning() {
        List<String> v = List.of("lunge", "lunge_swipe", "lunge_pounce");
        for (int roll = 0; roll < 9; roll++) {
            String last = v.get(roll % 3);
            assertNotEquals(last, GenericBeastEntity.pickVariant(v, last, roll));
        }
        assertEquals("bite", GenericBeastEntity.pickVariant(List.of("bite"), "bite", 5), "a single clip still plays");
    }
}
