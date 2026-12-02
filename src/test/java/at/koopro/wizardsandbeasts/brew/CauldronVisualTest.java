package at.koopro.wizardsandbeasts.brew;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a cauldron shows, and that it shows something different for every condition worth seeing.
 *
 * <p>The projection is pure, which is the only reason it can be tested at all — the block entity that
 * feeds it needs a level. Keeping the rule as one expression is also what stops it drifting: a phase
 * added without a visual would fail to compile here rather than silently render as EMPTY.
 */
class CauldronVisualTest {

    private static at.koopro.wizardsandbeasts.block.brew.CauldronBlockEntity pot() {
        return new at.koopro.wizardsandbeasts.block.brew.CauldronBlockEntity(net.minecraft.core.BlockPos.ZERO,
                at.koopro.wizardsandbeasts.registry.ModBlocks.PEWTER_CAULDRON.get().defaultBlockState());
    }

    @Test
    void anUnfilledPotIsEmpty() {
        assertEquals(CauldronVisual.EMPTY, pot().visual());
    }

    @Test
    void aFilledPotWithNothingInItIsWater() {
        var pot = pot();
        pot.fill();
        assertEquals(CauldronVisual.WATER, pot.visual());
    }

    @Test
    void somethingInACoolPotThatNoRecipeKnowsShowsAsIngredients() {
        var pot = pot();
        pot.fill();
        pot.add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SUGAR), null);
        assertEquals(CauldronVisual.INGREDIENTS, pot.visual(), "a cold muddle: something is in it, nothing is brewing");
    }

    @Test
    void onlyAnEmptyPotHasNoLiquid() {
        for (CauldronVisual visual : CauldronVisual.values()) {
            assertEquals(visual != CauldronVisual.EMPTY, visual.hasLiquid(), visual.toString());
        }
    }

    @Test
    void serialisedNamesAreUniqueAndLowercase() {
        // They become blockstate values, so a collision would make two conditions indistinguishable
        // in the blockstate JSON and to any resource pack keying off it.
        java.util.Set<String> names = new java.util.HashSet<>();
        for (CauldronVisual visual : CauldronVisual.values()) {
            String name = visual.getSerializedName();
            assertEquals(name.toLowerCase(java.util.Locale.ROOT), name, "must be lowercase");
            assertTrue(names.add(name), "duplicate blockstate value: " + name);
        }
        assertEquals(CauldronVisual.values().length, names.size());
    }

    @Test
    void thePropertyIsNamedForWhatItIsNotForItsType() {
        assertEquals("visual", CauldronVisual.PROPERTY.getName());
    }

    // Two tests lived here that asserted `tintindex: 0` on the generated block models, one for pewter
    // and one across all three metals. They are gone rather than adapted, because what they pinned is
    // gone: the placed cauldron is RenderShape.INVISIBLE and drawn by a GeckoLib rig, and the tinted
    // face they guarded was the pot's *lid* — invisible to anyone not standing directly over the
    // block, which is why it never solved the problem it was added for. CauldronRigTest is the
    // replacement, and it checks the thing that actually renders now.
}
