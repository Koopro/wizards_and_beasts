package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.handbook.HandbookBook;
import at.koopro.wizardsandbeasts.handbook.HandbookProgress;
import at.koopro.wizardsandbeasts.handbook.PlayerHandbookData;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;
import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.retire;

/** The Ministry Handbook on a live server: the book loads, restricted entries open with their advancement. */
final class HandbookTests {

    private static final Identifier OPEN = id("wands/registration");
    private static final Identifier RESTRICTED = id("wands/resonance");
    private static final Identifier FIRST_WAND = id("progression/wand");

    private HandbookTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("handbook_restricted_entry_opens_with_its_advancement",
                "handbook: the book loads its parts and entries; a restricted entry cannot be read or ribboned until "
                        + "its advancement is earned, then it opens at once and can be read and ribboned",
                HandbookTests::restrictedEntryOpens);
    }

    private static void restrictedEntryOpens(GameTestHelper helper) {
        ServerPlayer reader = WizardTestSupport.placeMockPlayer(helper, "HandbookReader", GameType.SURVIVAL);
        WizardTestSupport.parkAtOrigin(helper, reader);
        try {
            HandbookBook book = HandbookBook.server();
            check(helper, book.categories().size() >= 9 && book.entries().size() >= 70,
                    () -> "the book did not load: " + book.categories().size() + " parts, " + book.entries().size() + " entries");
            check(helper, book.entry(OPEN).isPresent() && book.entry(RESTRICTED).isPresent(),
                    () -> "setup: test entries are missing from the book");

            HandbookProgress.markRead(reader, OPEN);
            HandbookProgress.markRead(reader, RESTRICTED);
            HandbookProgress.toggleBookmark(reader, RESTRICTED);
            PlayerHandbookData before = HandbookProgress.get(reader);
            check(helper, before.hasRead(OPEN), () -> "an open entry was not marked read");
            check(helper, !before.hasRead(RESTRICTED) && !before.isBookmarked(RESTRICTED),
                    () -> "a restricted entry was read or ribboned before it was earned");

            AdvancementHolder holder = reader.level().getServer().getAdvancements().get(FIRST_WAND);
            check(helper, holder != null, () -> "setup: " + FIRST_WAND + " is not loaded");
            for (String criterion : reader.getAdvancements().getOrStartProgress(holder).getRemainingCriteria()) {
                reader.getAdvancements().award(holder, criterion);
            }
            PlayerHandbookData after = HandbookProgress.get(reader);
            check(helper, after.unlocked().contains(RESTRICTED), () -> "earning the first wand did not open " + RESTRICTED);

            HandbookProgress.markRead(reader, RESTRICTED);
            HandbookProgress.toggleBookmark(reader, RESTRICTED);
            PlayerHandbookData read = HandbookProgress.get(reader);
            check(helper, read.hasRead(RESTRICTED) && read.isBookmarked(RESTRICTED),
                    () -> "an opened entry could not be read or ribboned");
            helper.succeed();
        } finally {
            retire(helper, reader);
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
    }
}
