package at.koopro.wizardsandbeasts.handbook;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The Ministry Handbook as one book: its Parts ({@link HandbookCategory}) in order, and each Part's entries in order.
 *
 * <p>The two folders are read by two reload listeners ({@link CategoryLoader}, {@link EntryLoader}) that may finish in
 * either order, so the book is assembled when it is asked for, not when a folder lands. Assembly is where a broken
 * reference is dropped: an entry filed under a Part that does not exist is left out, with one line in the log, rather
 * than shown in a Part nobody can open.
 *
 * <p>The server's book is pushed whole to clients ({@code SyncHandbookPayload}) and held there in
 * {@link #client()}. Screens read only that.
 */
@NullMarked
public record HandbookBook(List<HandbookCategory> categories, List<HandbookEntry> entries) {

    /** The id a definition carries between decoding and being given its file's id. Never seen outside a loader. */
    static final Identifier UNBOUND = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "unbound");

    public static final HandbookBook EMPTY = new HandbookBook(List.of(), List.of());

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final Map<Identifier, HandbookCategory> SERVER_CATEGORIES = new LinkedHashMap<>();
    private static final Map<Identifier, HandbookEntry> SERVER_ENTRIES = new LinkedHashMap<>();
    private static volatile @Nullable HandbookBook serverBook;
    private static volatile HandbookBook clientBook = EMPTY;

    private static final Comparator<HandbookCategory> CATEGORY_ORDER =
            Comparator.comparingInt(HandbookCategory::sortIndex).thenComparing(c -> c.id().toString());
    private static final Comparator<HandbookEntry> ENTRY_ORDER =
            Comparator.comparingInt(HandbookEntry::sortIndex).thenComparing(e -> e.id().toString());

    /** Builds a book from loose definitions: sorted, with entries of a missing Part left out. */
    public static HandbookBook assemble(Iterable<HandbookCategory> categories, Iterable<HandbookEntry> entries) {
        Map<Identifier, HandbookCategory> parts = new LinkedHashMap<>();
        for (HandbookCategory category : categories) {
            parts.put(category.id(), category);
        }
        List<HandbookCategory> sortedParts = new ArrayList<>(parts.values());
        sortedParts.sort(CATEGORY_ORDER);
        List<HandbookEntry> kept = new ArrayList<>();
        for (HandbookEntry entry : entries) {
            if (parts.containsKey(entry.category())) {
                kept.add(entry);
            } else {
                LOGGER.warn("Handbook entry {} is filed under {}, which is not a Part of the handbook; left out.",
                        entry.id(), entry.category());
            }
        }
        // Grouped by Part in the Parts' order, then by the entry's own order within its Part.
        Map<Identifier, Integer> partRank = new LinkedHashMap<>();
        for (int i = 0; i < sortedParts.size(); i++) {
            partRank.put(sortedParts.get(i).id(), i);
        }
        kept.sort(Comparator.<HandbookEntry>comparingInt(e -> partRank.get(e.category())).thenComparing(ENTRY_ORDER));
        return new HandbookBook(List.copyOf(sortedParts), List.copyOf(kept));
    }

    // ── reading ───────────────────────────────────────────────────────────────

    public Optional<HandbookCategory> category(Identifier id) {
        for (HandbookCategory category : categories) {
            if (category.id().equals(id)) {
                return Optional.of(category);
            }
        }
        return Optional.empty();
    }

    public Optional<HandbookEntry> entry(Identifier id) {
        for (HandbookEntry entry : entries) {
            if (entry.id().equals(id)) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }

    /** The entries of one Part, in reading order. */
    public List<HandbookEntry> entriesIn(Identifier category) {
        List<HandbookEntry> out = new ArrayList<>();
        for (HandbookEntry entry : entries) {
            if (entry.category().equals(category)) {
                out.add(entry);
            }
        }
        return out;
    }

    /** The advancements that open some entry: what {@link HandbookProgress} listens for. */
    public List<Identifier> unlockAdvancements() {
        List<Identifier> out = new ArrayList<>();
        for (HandbookEntry entry : entries) {
            entry.unlockedBy().filter(id -> !out.contains(id)).ifPresent(out::add);
        }
        return out;
    }

    // ── the two copies ────────────────────────────────────────────────────────

    /** The server's book, assembled from the last reload. */
    public static HandbookBook server() {
        HandbookBook book = serverBook;
        if (book == null) {
            synchronized (SERVER_ENTRIES) {
                book = assemble(SERVER_CATEGORIES.values(), SERVER_ENTRIES.values());
                serverBook = book;
            }
        }
        return book;
    }

    /** The book this client was sent. Read only on the client. */
    public static HandbookBook client() {
        return clientBook;
    }

    /** Replaces the client's book with the one the server sent, re-sorted defensively. */
    public static void setClient(HandbookBook book) {
        clientBook = assemble(book.categories(), book.entries());
    }

    private static void replaceServer(Map<Identifier, ?> loaded, Map<Identifier, ?> target, boolean categories) {
        synchronized (SERVER_ENTRIES) {
            target.clear();
            loaded.forEach((id, def) -> {
                if (categories) {
                    SERVER_CATEGORIES.put(id, ((HandbookCategory) def).withId(id));
                } else {
                    SERVER_ENTRIES.put(id, ((HandbookEntry) def).withId(id));
                }
            });
            serverBook = null;
        }
    }

    /** Reads {@code data/<ns>/handbook/categories/*.json}. */
    public static final class CategoryLoader extends SimpleJsonResourceReloadListener<HandbookCategory> {
        public static final String DIRECTORY = "handbook/categories";

        public CategoryLoader() {
            super(HandbookCategory.FILE_CODEC, FileToIdConverter.json(DIRECTORY));
        }

        @Override
        protected void apply(Map<Identifier, HandbookCategory> loaded, ResourceManager resources, ProfilerFiller profiler) {
            replaceServer(loaded, SERVER_CATEGORIES, true);
            LOGGER.info("Loaded {} handbook part(s).", loaded.size());
        }
    }

    /** Reads {@code data/<ns>/handbook/entries/*.json}. */
    public static final class EntryLoader extends SimpleJsonResourceReloadListener<HandbookEntry> {
        public static final String DIRECTORY = "handbook/entries";

        public EntryLoader() {
            super(HandbookEntry.FILE_CODEC, FileToIdConverter.json(DIRECTORY));
        }

        @Override
        protected void apply(Map<Identifier, HandbookEntry> loaded, ResourceManager resources, ProfilerFiller profiler) {
            replaceServer(loaded, SERVER_ENTRIES, false);
            LOGGER.info("Loaded {} handbook entrie(s).", loaded.size());
        }
    }
}
