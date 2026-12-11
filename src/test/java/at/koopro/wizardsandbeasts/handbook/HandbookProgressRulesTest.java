package at.koopro.wizardsandbeasts.handbook;

import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The reader's side of the handbook: what they may read, what they have read, where their ribbons lie. */
class HandbookProgressRulesTest {

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("wizards_and_beasts", path);
    }

    private static final Identifier PART = id("wands");
    private static final Identifier ADV = id("progression/wand");

    private static HandbookEntry entry(String path, int sort, Optional<Identifier> lock) {
        return new HandbookEntry(id(path), PART, "handbook.wizards_and_beasts." + path, id("wand"), sort, lock,
                lock.map(l -> "hint"), Optional.empty(), List.of(), List.of(new HandbookPage.Text(Optional.empty(), "b")));
    }

    private static final HandbookEntry OPEN = entry("wands/open", 0, Optional.empty());
    private static final HandbookEntry LOCKED = entry("wands/locked", 10, Optional.of(ADV));

    @Test
    void openEntriesAreReadableAndLockedOnesOnlyOnceUnlocked() {
        assertTrue(PlayerHandbookData.EMPTY.canRead(OPEN));
        assertFalse(PlayerHandbookData.EMPTY.canRead(LOCKED));
        assertTrue(PlayerHandbookData.EMPTY.withUnlocked(Set.of(LOCKED.id())).canRead(LOCKED));
    }

    @Test
    void earnedListsOnlyLockedEntriesWhoseAdvancementIsDoneAndNotYetHeld() {
        HandbookBook book = HandbookBook.assemble(
                List.of(new HandbookCategory(PART, "t", Optional.empty(), id("wand"), 0, "II", 0x7A4A2C)),
                List.of(OPEN, LOCKED));
        assertEquals(Set.of(), HandbookProgress.earned(book, PlayerHandbookData.EMPTY, adv -> false));
        assertEquals(Set.of(LOCKED.id()), HandbookProgress.earned(book, PlayerHandbookData.EMPTY, ADV::equals));
        PlayerHandbookData holds = PlayerHandbookData.EMPTY.withUnlocked(Set.of(LOCKED.id()));
        assertEquals(Set.of(), HandbookProgress.earned(book, holds, ADV::equals), "already held entries are not news");
    }

    @Test
    void assembleDropsEntriesOfMissingPartsAndSortsByPlace() {
        HandbookEntry stray = new HandbookEntry(id("nowhere/x"), id("nowhere"), "k", id("wand"), 0, Optional.empty(),
                Optional.empty(), Optional.empty(), List.of(), List.of());
        HandbookBook book = HandbookBook.assemble(
                List.of(new HandbookCategory(PART, "t", Optional.empty(), id("wand"), 0, "II", 0)),
                List.of(LOCKED, stray, OPEN));
        assertEquals(List.of(OPEN, LOCKED), book.entries());
        assertEquals(List.of(ADV), book.unlockAdvancements());
    }

    @Test
    void readingTwiceChangesNothing() {
        PlayerHandbookData once = PlayerHandbookData.EMPTY.withRead(OPEN.id());
        assertTrue(once.hasRead(OPEN.id()));
        assertSame(once, once.withRead(OPEN.id()));
    }

    @Test
    void ribbonsToggleAndAreCapped() {
        PlayerHandbookData data = PlayerHandbookData.EMPTY.toggleBookmark(OPEN.id());
        assertTrue(data.isBookmarked(OPEN.id()));
        assertFalse(data.toggleBookmark(OPEN.id()).isBookmarked(OPEN.id()));
        for (int i = 0; i < PlayerHandbookData.MAX_BOOKMARKS + 3; i++) {
            data = data.toggleBookmark(id("wands/e" + i));
        }
        assertTrue(data.bookmarks().size() <= PlayerHandbookData.MAX_BOOKMARKS);
    }

    @Test
    void progressSurvivesASaveRoundTrip() {
        PlayerHandbookData data = PlayerHandbookData.EMPTY.withUnlocked(Set.of(LOCKED.id()))
                .withRead(OPEN.id()).toggleBookmark(OPEN.id());
        var json = PlayerHandbookData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        assertEquals(data, PlayerHandbookData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        assertEquals(PlayerHandbookData.EMPTY,
                PlayerHandbookData.CODEC.parse(JsonOps.INSTANCE, new com.google.gson.JsonObject()).getOrThrow(),
                "an old save without handbook fields reads as an empty record");
    }
}
