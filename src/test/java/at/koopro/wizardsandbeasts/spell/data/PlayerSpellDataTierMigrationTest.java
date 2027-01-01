package at.koopro.wizardsandbeasts.spell.data;

import at.koopro.wizardsandbeasts.util.NbtHelper;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Proficient fell from 50 to 25 practices: who stood between the two is owed the skill point, once. */
class PlayerSpellDataTierMigrationTest {

    private static CompoundTag saveOf(int version, Map<String, Integer> hits) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(PlayerSpellData.VERSION_KEY, version);
        NbtHelper.saveStringIntMap(tag, "SuccessfulHits", hits);
        return tag;
    }

    private static final Map<String, Integer> HITS = Map.of("wizards_and_beasts:a", 24, "wizards_and_beasts:b", 25,
            "wizards_and_beasts:c", 49, "wizards_and_beasts:d", 50, "wizards_and_beasts:e", 200);

    @Test
    void anOldSaveIsOwedAPointForEachSpellBetweenTheThresholds() {
        PlayerSpellData data = new PlayerSpellData();
        data.load(saveOf(2, HITS));
        assertEquals(49, data.getSuccessfulHits("wizards_and_beasts:c"));
        assertEquals(2, data.takeOwedTierPoints());
        assertEquals(0, data.takeOwedTierPoints(), "paid twice");
    }

    @Test
    void theDebtSurvivesASaveUntilItIsPaidAndNotAfter() {
        PlayerSpellData old = new PlayerSpellData();
        old.load(saveOf(2, HITS));
        PlayerSpellData unpaid = old.copy();
        assertEquals(2, unpaid.takeOwedTierPoints());
        assertEquals(0, unpaid.copy().takeOwedTierPoints(), "the debt came back after a save");
    }

    @Test
    void aCurrentSaveIsOwedNothing() {
        PlayerSpellData data = new PlayerSpellData();
        data.load(saveOf(PlayerSpellData.CURRENT_VERSION, HITS));
        assertEquals(0, data.takeOwedTierPoints());
    }
}
