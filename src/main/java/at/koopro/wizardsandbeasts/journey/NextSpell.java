package at.koopro.wizardsandbeasts.journey;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Function;

/**
 * The next spell worth naming to a player, and the book on the bookseller's shelf that teaches it.
 *
 * @param ready whether it can be learned now; if not, something is still asked first
 */
@NullMarked
public record NextSpell(String book, String spell, boolean ready) {

    /** How a player stands with one chapter. */
    public enum Standing {
        KNOWN,
        /** Could be learned from the page today. */
        READY,
        /** Asks for something first: another spell, practice, a skill. */
        LOCKED,
        /** Not for this player at all, or not in this world. */
        NEVER
    }

    /** One book for sale and its chapters, in reading order. */
    public record Shelved(String id, List<String> chapters) {}

    /**
     * The first spell on the shelf that can be learned now, or else the first that asks for something; null when the
     * shelf has nothing more to teach. The shelf runs from the first year up, so the easiest comes first.
     */
    public static @Nullable NextSpell pick(List<Shelved> shelf, Function<String, Standing> standing) {
        NextSpell locked = null;
        for (Shelved book : shelf) {
            for (String spell : book.chapters()) {
                switch (standing.apply(spell)) {
                    case READY -> {
                        return new NextSpell(book.id(), spell, true);
                    }
                    case LOCKED -> {
                        if (locked == null) {
                            locked = new NextSpell(book.id(), spell, false);
                        }
                    }
                    case KNOWN, NEVER -> { }
                }
            }
        }
        return locked;
    }
}
