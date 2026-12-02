package at.koopro.wizardsandbeasts.block.brew;

import at.koopro.wizardsandbeasts.brew.process.PotEvent;
import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import at.koopro.wizardsandbeasts.brew.process.StirDirection;
import at.koopro.wizardsandbeasts.brew.prep.PrepStacks;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A pot's log survives a restart, an old pot is reset rather than half-read, and two pots are two pots (brewing
 * remake P3). Save and load need no level, so they are driven directly.
 */
class CauldronPersistenceTest {

    private static final RegistryAccess REGISTRIES = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

    private static CauldronBlockEntity newCauldron() {
        BlockState state = ModBlocks.PEWTER_CAULDRON.get().defaultBlockState();
        return new CauldronBlockEntity(BlockPos.ZERO, state);
    }

    private static CauldronBlockEntity load(CompoundTag tag) {
        CauldronBlockEntity loaded = newCauldron();
        try (ProblemReporter.ScopedCollector reporter =
                     new ProblemReporter.ScopedCollector(LoggerFactory.getLogger("cauldron-test"))) {
            ValueInput in = TagValueInput.create(reporter, REGISTRIES, tag);
            loaded.loadCustomOnly(in);
        }
        return loaded;
    }

    private static CauldronBlockEntity roundTrip(CauldronBlockEntity original) {
        return load(original.saveWithoutMetadata(REGISTRIES));
    }

    private static CauldronBlockEntity brewingPot() {
        CauldronBlockEntity pot = newCauldron();
        assertTrue(pot.fill());
        assertEquals(CauldronBlockEntity.AddResult.ADDED, pot.add(new ItemStack(Items.SUGAR), null));
        assertEquals(CauldronBlockEntity.AddResult.ADDED,
                pot.add(PrepStacks.prepared(new ItemStack(Items.AMETHYST_SHARD), PrepForm.CRUSHED, 90), null));
        assertEquals(CauldronBlockEntity.AddResult.ADDED, pot.stir(StirDirection.ANTICLOCKWISE, null));
        return pot;
    }

    @Test
    void theLogSurvivesASaveAndLoad() {
        CauldronBlockEntity pot = brewingPot();
        CauldronBlockEntity loaded = roundTrip(pot);
        assertTrue(loaded.isFilled());
        assertEquals(pot.events(), loaded.events());
        assertEquals(4, loaded.events().size(), "water's heat, two adds, a stir");
        PotEvent.Add crushed = (PotEvent.Add) loaded.events().get(2);
        assertEquals(PrepForm.CRUSHED, crushed.prep());
        assertEquals(90, crushed.prepQuality());
    }

    @Test
    void anEmptyPotStaysEmpty() {
        CauldronBlockEntity loaded = roundTrip(newCauldron());
        assertFalse(loaded.isFilled());
        assertEquals(List.of(), loaded.events());
    }

    @Test
    void aPotFromBeforeTheRemakeIsResetAndHandsItsIngredientsBack() {
        CompoundTag old = new CompoundTag();
        old.putString("phase", "brewing");
        old.putBoolean("filled", true);
        old.putString("brewId", "wizards_and_beasts:pepperup_potion");
        old.put("item0", ItemStack.CODEC.encodeStart(REGISTRIES.createSerializationContext(NbtOps.INSTANCE),
                new ItemStack(Items.BLAZE_POWDER, 2)).getOrThrow());
        CauldronBlockEntity loaded = load(old);
        assertFalse(loaded.isFilled(), "an old pot is reset (owner 2026-12-01)");
        assertEquals(List.of(), loaded.events());
        assertEquals(1, loaded.legacyReturns().size());
        assertTrue(loaded.legacyReturns().get(0).is(Items.BLAZE_POWDER));
        assertEquals(2, loaded.legacyReturns().get(0).getCount());
    }

    @Test
    void twoPotsAreTwoPots() {
        CauldronBlockEntity a = brewingPot();
        CauldronBlockEntity b = newCauldron();
        b.fill();
        assertEquals(4, a.events().size());
        assertEquals(1, b.events().size());
    }

    @Test
    void aPotThatIsNotFilledTakesNothing() {
        CauldronBlockEntity pot = newCauldron();
        assertEquals(CauldronBlockEntity.AddResult.NOT_FILLED, pot.add(new ItemStack(Items.SUGAR), null));
        assertEquals(CauldronBlockEntity.AddResult.NOT_FILLED, pot.stir(StirDirection.CLOCKWISE, null));
    }
}
