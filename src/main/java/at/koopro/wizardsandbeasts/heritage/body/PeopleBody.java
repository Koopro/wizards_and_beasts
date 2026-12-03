package at.koopro.wizardsandbeasts.heritage.body;

import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.heritage.MagicalCondition;
import at.koopro.wizardsandbeasts.heritage.data.PlayerHeritageData;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The everyday body of each people (heritage remake P6/P7): box, how much farther they reach and how hard they are to
 * push, and, for the peoples drawn by their own rig, which rig and at what scale. One table where there used to be a
 * size profile reached through a form id through a bridge (FormRegistry, SizeProfileRegistry, HeritageFormBridge,
 * all gone). Heights follow CANON_PEOPLES.md (half-giant at Hagrid's film height, owner ruling 2026-12-03); the box is
 * the player's 0.6 x 1.8 scaled uniformly by {@code height / 1.8}.
 *
 * @param height     box height, blocks (the width follows at the same scale)
 * @param reach      extra block and entity reach
 * @param knockback  knockback resistance added
 * @param step       step height added
 * @param bodyId     the body's id as the rest of the mod names it ({@code human_default}, {@code goblin_default},
 *                   {@code obscurial_human} ...): the legacy ActiveForm value and, for a rigged people, its rig key
 * @param rigScale   rig-to-box scale for a rigged people (their rig is authored at its own height); 0 = drawn as
 *                   the player
 */
@NullMarked
public record PeopleBody(float height, float reach, float knockback, float step, String bodyId, float rigScale) {

    public static final float PLAYER_HEIGHT = 1.8f;
    public static final PeopleBody HUMAN = new PeopleBody(1.80f, 0f, 0f, 0f, "human_default", 0f);

    public static PeopleBody of(@Nullable Heritage heritage, @Nullable HeritageVariant variant) {
        return of(heritage, variant, null);
    }

    public static PeopleBody of(PlayerHeritageData data) {
        var origin = data.getCondition();
        return of(data.getSelectedHeritage(), data.getSelectedHeritageVariant(),
                origin == null ? null : origin.condition());
    }

    public static PeopleBody of(@Nullable Heritage heritage, @Nullable HeritageVariant variant,
                                @Nullable MagicalCondition condition) {
        if (condition == MagicalCondition.LYCANTHROPY) {
            // Lupin by day: a shade taller and harder to shift (the old werewolf_human profile).
            return new PeopleBody(1.89f, 0f, 0.1f, 0f, "werewolf_human", 0f);
        }
        if (condition == MagicalCondition.OBSCURUS) {
            return new PeopleBody(1.80f, 0f, 0f, 0f, "obscurial_human", 0f);
        }
        if (heritage == null) {
            return HUMAN;
        }
        return switch (heritage) {
            case WIZARDKIND -> HUMAN;
            case GOBLIN -> new PeopleBody(1.17f, -0.5f, 0f, 0f, "goblin_default", 0.78f);
            case HOUSE_ELF -> new PeopleBody(0.99f, -0.5f, 0f, 0f, "house_elf_default", 0.99f);
            case VEELA -> new PeopleBody(1.80f, 0f, 0f, 0f, "veela_human", 0f);
            case GIANT -> variant == HeritageVariant.GIANT_HALF
                    ? new PeopleBody(2.60f, 1.0f, 0.3f, 0.5f, "half_giant_default", 0f)
                    : new PeopleBody(6.30f, 2.0f, 0.6f, 1.5f, "giant_default", 0f);
            case CENTAUR -> new PeopleBody(2.34f, 0.5f, 0.2f, 1.0f, "centaur_default", 1.040f);
            case VAMPIRE -> new PeopleBody(1.80f, 0f, 0.1f, 0f, "vampire_human", 0f);
            case MERPEOPLE -> new PeopleBody(1.80f, 0f, 0f, 0f, "merfolk_land", 0f);
        };
    }

    public float width() {
        return 0.6f * height / PLAYER_HEIGHT;
    }

    /** The value of the SCALE attribute's multiplied-base modifier: 0 for a standard player. */
    public double scaleModifier() {
        return height / PLAYER_HEIGHT - 1.0;
    }

    public boolean rigged() {
        return rigScale > 0f;
    }

    public boolean human() {
        return height == PLAYER_HEIGHT && reach == 0f && knockback == 0f && step == 0f && !rigged();
    }
}
