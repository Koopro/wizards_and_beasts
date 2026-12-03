package at.koopro.wizardsandbeasts.heritage.body;

import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The everyday body of each people (heritage remake P6/P7): box and drawn scale, by heritage and lineage. One table
 * instead of a size profile reached through a form id through a bridge. Heights follow CANON_PEOPLES.md (half-giant
 * at Hagrid's film height, owner ruling 2026-12-03).
 *
 * @param width      box width, blocks
 * @param height     box height, blocks
 * @param modelScale how much bigger than a standard player the body is drawn
 */
@NullMarked
public record PeopleBody(float width, float height, float modelScale) {

    public static final PeopleBody HUMAN = new PeopleBody(0.60f, 1.80f, 1.0f);

    public static PeopleBody of(@Nullable Heritage heritage, @Nullable HeritageVariant variant) {
        if (heritage == null) {
            return HUMAN;
        }
        return switch (heritage) {
            case GOBLIN -> new PeopleBody(0.39f, 1.17f, 0.78f);
            case HOUSE_ELF -> new PeopleBody(0.33f, 0.99f, 0.99f);
            case GIANT -> variant == HeritageVariant.GIANT_HALF
                    ? new PeopleBody(0.86f, 2.60f, 1.44f)
                    : new PeopleBody(2.10f, 6.30f, 3.5f);
            case CENTAUR -> new PeopleBody(0.78f, 2.34f, 1.040f);
            default -> HUMAN;
        };
    }

    public boolean human() {
        return this.equals(HUMAN);
    }
}
