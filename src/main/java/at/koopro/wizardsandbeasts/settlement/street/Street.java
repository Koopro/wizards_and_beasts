package at.koopro.wizardsandbeasts.settlement.street;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.NullMarked;

import java.util.List;
import java.util.Locale;

/**
 * A shopping street with people of its own, in the coordinates of its template. Everybody who stands has a wall or a
 * window behind or before them and two blocks free on either side, and nobody stands in a shop's door; everybody else
 * strolls. {@code StreetPlacesTest} holds both to the templates.
 */
@NullMarked
public enum Street implements StringRepresentable {

    /** Between the wall and the bend, and the square before Gringotts. */
    DIAGON_ALLEY(6, 3, List.of(
            new Place(new BlockPos(27, 7, 15), 0.0f), new Place(new BlockPos(36, 7, 15), 0.0f),
            new Place(new BlockPos(40, 7, 22), 180.0f), new Place(new BlockPos(60, 7, 18), 0.0f),
            new Place(new BlockPos(80, 7, 21), 0.0f), new Place(new BlockPos(69, 7, 27), 180.0f)),
            List.of(new BoundingBox(24, 7, 17, 53, 7, 20), new BoundingBox(66, 7, 22, 82, 7, 26)),
            List.of("apothecary", "daily_prophet_office", "eeylops", "florean_fortescues", "flourish_and_blotts",
                    "gambol_and_japes", "madam_malkins", "magical_menagerie", "obscurus_books", "ollivanders", "potages",
                    "quality_quidditch", "twilfitt_and_tattings", "weasleys_wizard_wheezes")),

    /** The high street of any Hogsmeade, which may lie turned any way. */
    HOGSMEADE(4, 2, List.of(
            new Place(new BlockPos(3, 2, 14), 0.0f), new Place(new BlockPos(16, 2, 21), 180.0f),
            new Place(new BlockPos(28, 2, 14), 0.0f), new Place(new BlockPos(40, 2, 21), 180.0f)),
            List.of(new BoundingBox(2, 2, 16, 50, 2, 19)),
            List.of("hogs_head", "honeydukes", "scrivenshafts", "three_broomsticks", "zonkos"));

    /** Where somebody stands and which way they look. */
    public record Place(BlockPos feet, float yaw) {}

    /** When somebody is about. */
    public enum Hours implements StringRepresentable {
        DAY, NIGHT, ALWAYS;

        public static final Codec<Hours> CODEC = StringRepresentable.fromEnum(Hours::values);

        public boolean at(boolean night) {
            return this == ALWAYS || (this == NIGHT) == night;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Codec<Street> CODEC = StringRepresentable.fromEnum(Street::values);

    /** The little brother's: at the window of Quality Quidditch Supplies, his back to the street. */
    public static final Place WINDOW = new Place(new BlockPos(50, 7, 16), 180.0f);

    private final int byDay;
    private final int byNight;
    private final List<Place> places;
    private final List<BoundingBox> walks;
    private final List<String> shops;

    Street(int byDay, int byNight, List<Place> places, List<BoundingBox> walks, List<String> shops) {
        this.byDay = byDay;
        this.byNight = byNight;
        this.places = places;
        this.walks = walks;
        this.shops = shops;
    }

    /** How many people a shift brings in dry weather. */
    public int crowd(boolean night) {
        return night ? byNight : byDay;
    }

    public List<Place> places() {
        return places;
    }

    /** The ground people stroll over. */
    public List<BoundingBox> walks() {
        return walks;
    }

    /** The locations whose shops stand here. */
    public List<String> shops() {
        return shops;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
