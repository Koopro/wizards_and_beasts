package at.koopro.wizardsandbeasts.handbook;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;

import java.util.Optional;

/**
 * A Part of the Ministry Handbook: one register tab on the book's edge, a list of {@link HandbookEntry entries} and a
 * map of them. Loaded from {@code data/<namespace>/handbook/categories/<id>.json}; the id is the file's.
 *
 * @param title     lang key of the Part's name ("Wands")
 * @param intro     lang key of the paragraph that opens the Part, set with an illuminated initial
 * @param icon      item shown on the tab and in the contents
 * @param numeral   the Part's number as printed ("II")
 * @param tabColour the tab's cloth, {@code 0xRRGGBB}; written in JSON as {@code "#7A4A2C"}
 */
@NullMarked
public record HandbookCategory(Identifier id, String title, Optional<String> intro, Identifier icon,
                               int sortIndex, String numeral, int tabColour) {

    /** The on-disk shape: everything but the id, which is the file's path. */
    public static final Codec<HandbookCategory> FILE_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("title").forGetter(HandbookCategory::title),
            Codec.STRING.optionalFieldOf("intro").forGetter(HandbookCategory::intro),
            Identifier.CODEC.fieldOf("icon").forGetter(HandbookCategory::icon),
            Codec.INT.fieldOf("sort_index").forGetter(HandbookCategory::sortIndex),
            Codec.STRING.fieldOf("numeral").forGetter(HandbookCategory::numeral),
            HandbookColours.CODEC.fieldOf("tab_colour").forGetter(HandbookCategory::tabColour)
    ).apply(instance, (title, intro, icon, sort, numeral, colour) ->
            new HandbookCategory(HandbookBook.UNBOUND, title, intro, icon, sort, numeral, colour)));

    /** The wire shape, which has to carry the id the file gave. */
    public static final Codec<HandbookCategory> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("id").forGetter(HandbookCategory::id),
            FILE_CODEC.fieldOf("def").forGetter(c -> c)
    ).apply(instance, (id, def) -> def.withId(id)));

    public HandbookCategory withId(Identifier newId) {
        return new HandbookCategory(newId, title, intro, icon, sortIndex, numeral, tabColour);
    }
}
