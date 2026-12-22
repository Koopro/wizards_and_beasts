package at.koopro.wizardsandbeasts.bestiary.journal;

import at.koopro.wizardsandbeasts.bestiary.CreatureProfile.StudyAct;
import at.koopro.wizardsandbeasts.bestiary.DiscoveryTier;
import at.koopro.wizardsandbeasts.bestiary.EncounterRule;
import org.jspecify.annotations.NullMarked;

import java.util.Collection;
import java.util.Optional;

/**
 * What still stands between a creature's page and its next depth: the player's side of {@link EncounterRule}. Pure.
 *
 * @param next         the depth the page reaches
 * @param need         what is still to be done for it
 * @param ticksLeft    calm watching still missing, for {@link Need#WATCH}; 0 otherwise
 * @param act          the hands-on act its profile asks for, for {@link Need#ACT}; {@code WATCH} otherwise
 * @param progress     0..1, how near it is; an act or a signature can happen any moment, so it counts as halfway
 */
@NullMarked
public record NextPage(DiscoveryTier next, Need need, int ticksLeft, StudyAct act, float progress) {

    public enum Need { WATCH, ACT, SIGNATURE }

    private static final float ANY_MOMENT = 0.5f;

    /** Empty for a page nobody opened yet and for one that is complete. */
    public static Optional<NextPage> of(DiscoveryTier tier, int watchedTicks, Collection<StudyAct> study,
                                        boolean hasSignature) {
        return switch (tier) {
            case UNKNOWN, KNOWN -> Optional.empty();
            case ENCOUNTERED -> Optional.of(watch(DiscoveryTier.OBSERVED, watchedTicks, EncounterRule.OBSERVED_TICKS));
            case OBSERVED -> Optional.of(study.stream().filter(a -> a != StudyAct.WATCH).findFirst()
                    .map(a -> new NextPage(DiscoveryTier.STUDIED, Need.ACT, 0, a, ANY_MOMENT))
                    .orElseGet(() -> watch(DiscoveryTier.STUDIED, watchedTicks, EncounterRule.STUDIED_BY_WATCHING_TICKS)));
            case STUDIED -> Optional.of(hasSignature
                    ? new NextPage(DiscoveryTier.KNOWN, Need.SIGNATURE, 0, StudyAct.WATCH, ANY_MOMENT)
                    : watch(DiscoveryTier.KNOWN, watchedTicks, EncounterRule.KNOWN_BY_WATCHING_TICKS));
        };
    }

    private static NextPage watch(DiscoveryTier next, int watched, int needed) {
        // At least a second: the page moves on the server's next look, not on ours.
        int left = Math.max(20, needed - watched);
        return new NextPage(next, Need.WATCH, left, StudyAct.WATCH, Math.min(1.0f, watched / (float) needed));
    }
}
