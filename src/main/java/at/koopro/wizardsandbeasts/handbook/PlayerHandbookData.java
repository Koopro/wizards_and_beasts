package at.koopro.wizardsandbeasts.handbook;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * One reader's copy of the handbook: which locked entries have been opened to them, which entries they have read, and
 * where their ribbons lie. Server-authoritative, persisted on the player and synced to them
 * ({@code HandbookProgressPayload}).
 *
 * @param unlocked  entries with an {@code unlocked_by} that this reader has earned. Kept once earned: an entry does
 *                  not black itself out again if the advancement is later revoked.
 * @param read      entries this reader has opened
 * @param bookmarks entries marked with a ribbon, oldest first, at most {@link #MAX_BOOKMARKS}
 */
@NullMarked
public record PlayerHandbookData(Set<Identifier> unlocked, Set<Identifier> read, List<Identifier> bookmarks) {

    /** A book has only so many ribbons; one more takes the place of the oldest. */
    public static final int MAX_BOOKMARKS = 6;

    public static final PlayerHandbookData EMPTY = new PlayerHandbookData(Set.of(), Set.of(), List.of());

    public static final Codec<PlayerHandbookData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.listOf().optionalFieldOf("unlocked", List.of()).forGetter(d -> List.copyOf(d.unlocked())),
            Identifier.CODEC.listOf().optionalFieldOf("read", List.of()).forGetter(d -> List.copyOf(d.read())),
            Identifier.CODEC.listOf().optionalFieldOf("bookmarks", List.of()).forGetter(PlayerHandbookData::bookmarks)
    ).apply(instance, (unlocked, read, bookmarks) -> new PlayerHandbookData(
            Set.copyOf(new LinkedHashSet<>(unlocked)), Set.copyOf(new LinkedHashSet<>(read)), List.copyOf(bookmarks))));

    public PlayerHandbookData {
        unlocked = Set.copyOf(unlocked);
        read = Set.copyOf(read);
        bookmarks = List.copyOf(bookmarks);
    }

    /** Whether {@code entry} may be read: open to all, or earned by this reader. */
    public boolean canRead(HandbookEntry entry) {
        return entry.isOpen() || unlocked.contains(entry.id());
    }

    public boolean hasRead(Identifier entry) {
        return read.contains(entry);
    }

    public boolean isBookmarked(Identifier entry) {
        return bookmarks.contains(entry);
    }

    public PlayerHandbookData withUnlocked(Set<Identifier> more) {
        Set<Identifier> all = new LinkedHashSet<>(unlocked);
        all.addAll(more);
        return new PlayerHandbookData(all, read, bookmarks);
    }

    public PlayerHandbookData withRead(Identifier entry) {
        if (read.contains(entry)) {
            return this;
        }
        Set<Identifier> all = new LinkedHashSet<>(read);
        all.add(entry);
        return new PlayerHandbookData(unlocked, all, bookmarks);
    }

    /** Lays a ribbon in {@code entry}, or takes it out if one is there. */
    public PlayerHandbookData toggleBookmark(Identifier entry) {
        List<Identifier> ribbons = new ArrayList<>(bookmarks);
        if (!ribbons.remove(entry)) {
            ribbons.add(entry);
            while (ribbons.size() > MAX_BOOKMARKS) {
                ribbons.removeFirst();
            }
        }
        return new PlayerHandbookData(unlocked, read, ribbons);
    }
}
