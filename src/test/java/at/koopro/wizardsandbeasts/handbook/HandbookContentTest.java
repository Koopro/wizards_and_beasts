package at.koopro.wizardsandbeasts.handbook;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every shipped handbook part and entry decodes, and the book they make is coherent.
 *
 * <p>Parts and entries are datapack JSON read by {@code SimpleJsonResourceReloadListener}s, so a schema mistake
 * fails nothing a developer sees: the listener logs one line and the entry is simply absent from the book. These
 * tests are the boot the files never get. They read what is committed, straight off disk.
 */
class HandbookContentTest {

    private static final Gson GSON = new Gson();
    private static final String NS = "wizards_and_beasts";
    private static final Path DATA = Path.of("src", "main", "resources", "data", NS);
    private static final Path ASSETS = Path.of("src", "main", "resources", "assets", NS);
    private static final Path CATEGORY_DIR = DATA.resolve("handbook/categories");
    private static final Path ENTRY_DIR = DATA.resolve("handbook/entries");

    private static Map<Identifier, HandbookCategory> categories;
    private static Map<Identifier, HandbookEntry> entries;
    private static JsonObject lang;

    @BeforeAll
    static void load() throws IOException {
        categories = read(CATEGORY_DIR, HandbookCategory.FILE_CODEC, HandbookCategory::withId);
        entries = read(ENTRY_DIR, HandbookEntry.FILE_CODEC, HandbookEntry::withId);
        lang = GSON.fromJson(Files.readString(ASSETS.resolve("lang/en_us.json")), JsonObject.class);
    }

    private static <T> Map<Identifier, T> read(Path dir, Codec<T> codec, BiFunction<T, Identifier, T> withId)
            throws IOException {
        Map<Identifier, T> out = new LinkedHashMap<>();
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path json : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                String path = dir.relativize(json).toString().replace('\\', '/').replace(".json", "");
                Identifier id = Identifier.fromNamespaceAndPath(NS, path);
                JsonElement element = GSON.fromJson(Files.readString(json), JsonElement.class);
                T value = codec.parse(JsonOps.INSTANCE, element).getOrThrow(err -> new AssertionError(path + ": " + err));
                out.put(id, withId.apply(value, id));
            }
        }
        assertFalse(out.isEmpty(), "expected handbook JSON under " + dir);
        return out;
    }

    // ── the shape of the book ──

    @Test
    void everyEntryBelongsToAShippedPartAndLivesInItsFolder() {
        for (HandbookEntry entry : entries.values()) {
            assertTrue(categories.containsKey(entry.category()), entry.id() + ": unknown part " + entry.category());
            assertTrue(entry.id().getPath().startsWith(entry.category().getPath() + "/"),
                    entry.id() + ": must live in the folder of its part " + entry.category().getPath());
            assertFalse(entry.pages().isEmpty(), entry.id() + ": an entry with no pages");
        }
    }

    @Test
    void everyPartHasEntriesAndAUniqueNumeralAndPlace() {
        Set<String> numerals = new HashSet<>();
        Set<Integer> places = new HashSet<>();
        for (HandbookCategory part : categories.values()) {
            assertTrue(entries.values().stream().anyMatch(e -> e.category().equals(part.id())), part.id() + ": empty part");
            assertTrue(numerals.add(part.numeral()), part.id() + ": numeral " + part.numeral() + " used twice");
            assertTrue(places.add(part.sortIndex()), part.id() + ": sort_index " + part.sortIndex() + " used twice");
        }
    }

    @Test
    void entryPlacesAreUniqueWithinAPart() {
        Map<String, String> seen = new HashMap<>();
        for (HandbookEntry entry : entries.values()) {
            String previous = seen.put(entry.category() + "#" + entry.sortIndex(), entry.id().toString());
            assertEquals(null, previous, "sort_index " + entry.sortIndex() + " of " + entry.category()
                    + " is claimed by both " + previous + " and " + entry.id());
        }
    }

    @Test
    void assembledBookKeepsEveryEntry() {
        HandbookBook book = HandbookBook.assemble(categories.values(), entries.values());
        assertEquals(entries.size(), book.entries().size(), "assemble dropped entries");
        assertEquals(categories.size(), book.categories().size());
    }

    // ── links between entries ──

    @Test
    void everyAfterAndLinkPointsAtAnEntryOfTheBook() {
        List<String> broken = new ArrayList<>();
        for (HandbookEntry entry : entries.values()) {
            for (Identifier after : entry.after()) {
                if (!entries.containsKey(after)) {
                    broken.add(entry.id() + " after " + after);
                } else if (!entries.get(after).category().equals(entry.category())) {
                    broken.add(entry.id() + " after " + after + " (another part: the chart only draws lines inside a part)");
                }
            }
            for (HandbookPage page : entry.pages()) {
                if (page instanceof HandbookPage.Link link && !entries.containsKey(link.entry())) {
                    broken.add(entry.id() + " links " + link.entry());
                }
            }
        }
        assertTrue(broken.isEmpty(), "broken handbook references: " + broken);
    }

    @Test
    void mapCellsFitTheChartAndDoNotCollide() {
        Map<String, Identifier> taken = new HashMap<>();
        for (HandbookEntry entry : entries.values()) {
            entry.map().ifPresent(cell -> {
                assertTrue(cell.x() >= 0 && cell.x() < 9 && cell.y() >= 0 && cell.y() < 5,
                        entry.id() + ": map cell " + cell + " is off the 9x5 chart");
                Identifier other = taken.put(entry.category() + "@" + cell.x() + "," + cell.y(), entry.id());
                assertEquals(null, other, entry.id() + " and " + other + " share map cell " + cell);
            });
        }
    }

    // ── locked entries ──

    @Test
    void lockedEntriesNameARealAdvancementAndCarryAHint() {
        for (HandbookEntry entry : entries.values()) {
            if (entry.unlockedBy().isEmpty()) {
                continue;
            }
            Identifier adv = entry.unlockedBy().get();
            assertTrue(Files.exists(Path.of("src", "main", "resources", "data", adv.getNamespace(), "advancement",
                    adv.getPath() + ".json")), entry.id() + ": unlocked_by names a missing advancement " + adv);
            assertTrue(entry.hint().isPresent(), entry.id() + ": a locked entry needs a hint for its redacted row");
        }
    }

    // ── what the pages point at ──

    @Test
    void iconsRecipesAndHearthsExist() {
        List<String> missing = new ArrayList<>();
        for (HandbookCategory part : categories.values()) {
            checkItem(part.icon(), part.id().toString(), missing);
        }
        for (HandbookEntry entry : entries.values()) {
            String id = entry.id().toString();
            checkItem(entry.icon(), id, missing);
            for (HandbookPage page : entry.pages()) {
                if (page instanceof HandbookPage.Spotlight s) {
                    checkItem(s.item(), id, missing);
                }
                if (page instanceof HandbookPage.Recipe r && r.recipeId().getNamespace().equals(NS)
                        && !Files.exists(DATA.resolve("recipe/" + r.recipeId().getPath() + ".json"))
                        && !Files.exists(Path.of("src", "generated", "resources", "data", NS, "recipe",
                        r.recipeId().getPath() + ".json"))) {
                    missing.add(id + " recipe " + r.recipeId());
                }
                if (page instanceof HandbookPage.Construction c
                        && !Files.exists(DATA.resolve("floo_hearth/" + c.structure().getPath() + ".json"))) {
                    missing.add(id + " hearth pattern " + c.structure());
                }
            }
        }
        assertTrue(missing.isEmpty(), "handbook points at things that are not shipped: " + missing);
    }

    private static void checkItem(Identifier item, String owner, List<String> missing) {
        String file = "items/" + item.getPath() + ".json";
        if (item.getNamespace().equals(NS) && !Files.exists(ASSETS.resolve(file))
                && !Files.exists(Path.of("src", "generated", "resources", "assets", NS).resolve(file))) {
            missing.add(owner + " icon " + item);
        }
    }

    // ── the text ──

    @Test
    void everyTextIsALangKeyThatExists() {
        List<String> offenders = new ArrayList<>();
        for (HandbookCategory part : categories.values()) {
            key(part.id() + " title", part.title(), offenders);
            opt(part.id() + " intro", part.intro(), offenders);
        }
        Set<String> titles = new HashSet<>();
        for (HandbookEntry entry : entries.values()) {
            String id = entry.id().toString();
            key(id + " title", entry.title(), offenders);
            assertTrue(titles.add(entry.title()), "two entries share the title key " + entry.title());
            opt(id + " hint", entry.hint(), offenders);
            for (HandbookPage page : entry.pages()) {
                switch (page) {
                    case HandbookPage.Text t -> {
                        key(id + " body", t.body(), offenders);
                        opt(id + " heading", t.heading(), offenders);
                        opt(id + " margin", t.margin(), offenders);
                    }
                    case HandbookPage.Spotlight s -> {
                        opt(id + " caption", s.caption(), offenders);
                        opt(id + " body", s.body(), offenders);
                        opt(id + " margin", s.margin(), offenders);
                    }
                    case HandbookPage.Link l -> opt(id + " link body", l.body(), offenders);
                    case HandbookPage.Construction c -> {
                        opt(id + " heading", c.heading(), offenders);
                        opt(id + " body", c.body(), offenders);
                    }
                    case HandbookPage.Image i -> opt(id + " caption", i.caption(), offenders);
                    default -> { }
                }
            }
        }
        assertTrue(offenders.isEmpty(), "handbook text must be existing lang keys, not prose: " + offenders);
    }

    private static void opt(String where, Optional<String> key, List<String> offenders) {
        key.ifPresent(k -> key(where, k, offenders));
    }

    private static void key(String where, String key, List<String> offenders) {
        if (!key.startsWith("handbook.wizards_and_beasts.") || key.contains(" ")) {
            offenders.add(where + ": not a key: " + (key.length() > 40 ? key.substring(0, 40) + "..." : key));
        } else if (!lang.has(key)) {
            offenders.add(where + ": no en_us text for " + key);
        }
    }
}
