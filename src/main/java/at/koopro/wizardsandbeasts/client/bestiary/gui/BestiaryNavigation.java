package at.koopro.wizardsandbeasts.client.bestiary.gui;

import at.koopro.wizardsandbeasts.bestiary.DiscoveryTier;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

final class BestiaryNavigation {

    private BestiaryNavigation() {}

    static boolean isVisible(DiscoveryTier tier) {
        return tier != DiscoveryTier.UNKNOWN;
    }

    static <T> List<T> visible(List<T> entries, Function<T, DiscoveryTier> tierOf) {
        return entries.stream().filter(entry -> isVisible(tierOf.apply(entry))).toList();
    }

    static <T> Optional<T> adjacent(List<T> entries, T current, int direction,
                                    Function<T, DiscoveryTier> tierOf) {
        if (direction != -1 && direction != 1) {
            return Optional.empty();
        }
        int index = entries.indexOf(current);
        for (int next = index + direction; index >= 0 && next >= 0 && next < entries.size(); next += direction) {
            T entry = entries.get(next);
            if (isVisible(tierOf.apply(entry))) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }
}