package at.koopro.wizardsandbeasts.client.handbook;

import at.koopro.wizardsandbeasts.handbook.HandbookEntry;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Finds entries by what the reader typed: every word must appear, in the title or the text. Titles rank first.
 * Entries the reader may not read are never found by their text, which would tell them what the black bars hide.
 */
@NullMarked
final class HandbookSearch {

    private HandbookSearch() {}

    /**
     * @param title    an entry's title, as the reader sees it
     * @param text     everything else on the entry's pages, as the reader would see it
     * @param readable whether the reader may read the entry
     */
    static List<HandbookEntry> find(List<HandbookEntry> entries, String query, Function<HandbookEntry, String> title,
                                    Function<HandbookEntry, String> text, Predicate<HandbookEntry> readable) {
        String[] words = query.toLowerCase(Locale.ROOT).trim().split("\\s+");
        if (words.length == 0 || words[0].isEmpty()) {
            return List.of();
        }
        List<HandbookEntry> byTitle = new ArrayList<>();
        List<HandbookEntry> byText = new ArrayList<>();
        for (HandbookEntry entry : entries) {
            if (!readable.test(entry)) {
                continue;
            }
            String t = title.apply(entry).toLowerCase(Locale.ROOT);
            if (all(t, words)) {
                byTitle.add(entry);
            } else if (all(t + " " + text.apply(entry).toLowerCase(Locale.ROOT), words)) {
                byText.add(entry);
            }
        }
        byTitle.addAll(byText);
        return byTitle;
    }

    private static boolean all(String haystack, String[] words) {
        for (String word : words) {
            if (!haystack.contains(word)) {
                return false;
            }
        }
        return true;
    }
}
