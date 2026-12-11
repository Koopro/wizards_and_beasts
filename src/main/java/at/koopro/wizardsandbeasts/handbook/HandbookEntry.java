package at.koopro.wizardsandbeasts.handbook;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.Optional;

/**
 * One entry of the Ministry Handbook: a titled run of pages inside a {@link HandbookCategory Part}. Loaded from
 * {@code data/<namespace>/handbook/entries/<id>.json}; the id is the file's.
 *
 * <p>An entry is open to everyone unless it names {@code unlocked_by}: then it stays redacted in the book until the
 * reader earns that advancement (the server decides and syncs it, {@link HandbookProgress}). Locked entries are never
 * hidden from the contents, only blacked out with their {@code hint} beneath, so a reader can see there is more to the
 * Part and what it will take.
 *
 * @param category   the Part this entry files under
 * @param title      lang key of the entry's name
 * @param icon       item shown beside the title and on the map
 * @param unlockedBy advancement that opens the entry; empty for an entry everyone may read
 * @param hint       lang key telling a reader of a locked entry how to open it; required with {@code unlockedBy}
 * @param map        where the entry sits on its Part's map, in map cells; empty to be placed in reading order
 * @param after      entries this one follows on the map: each draws an ink line to this one
 */
@NullMarked
public record HandbookEntry(Identifier id, Identifier category, String title, Identifier icon, int sortIndex,
                            Optional<Identifier> unlockedBy, Optional<String> hint, Optional<MapCell> map,
                            List<Identifier> after, List<HandbookPage> pages) {

    /** A position on a Part's map. Cells are the map's grid, not pixels, so a layout survives a change of art. */
    public record MapCell(int x, int y) {
        public static final Codec<MapCell> CODEC = Codec.INT.listOf(2, 2)
                .xmap(list -> new MapCell(list.get(0), list.get(1)), cell -> List.of(cell.x(), cell.y()));
    }

    /** The on-disk shape: everything but the id, which is the file's path. */
    public static final Codec<HandbookEntry> FILE_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("category").forGetter(HandbookEntry::category),
            Codec.STRING.fieldOf("title").forGetter(HandbookEntry::title),
            Identifier.CODEC.fieldOf("icon").forGetter(HandbookEntry::icon),
            Codec.INT.fieldOf("sort_index").forGetter(HandbookEntry::sortIndex),
            Identifier.CODEC.optionalFieldOf("unlocked_by").forGetter(HandbookEntry::unlockedBy),
            Codec.STRING.optionalFieldOf("hint").forGetter(HandbookEntry::hint),
            MapCell.CODEC.optionalFieldOf("map").forGetter(HandbookEntry::map),
            Identifier.CODEC.listOf().optionalFieldOf("after", List.of()).forGetter(HandbookEntry::after),
            HandbookPage.CODEC.listOf().fieldOf("pages").forGetter(HandbookEntry::pages)
    ).apply(instance, (category, title, icon, sort, unlockedBy, hint, map, after, pages) ->
            new HandbookEntry(HandbookBook.UNBOUND, category, title, icon, sort, unlockedBy, hint, map,
                    List.copyOf(after), List.copyOf(pages))));

    /** The wire shape, which has to carry the id the file gave. */
    public static final Codec<HandbookEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("id").forGetter(HandbookEntry::id),
            FILE_CODEC.fieldOf("def").forGetter(e -> e)
    ).apply(instance, (id, def) -> def.withId(id)));

    public HandbookEntry withId(Identifier newId) {
        return new HandbookEntry(newId, category, title, icon, sortIndex, unlockedBy, hint, map, after, pages);
    }

    /** Whether everyone may read this entry from the start. */
    public boolean isOpen() {
        return unlockedBy.isEmpty();
    }
}
