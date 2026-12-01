package at.koopro.wizardsandbeasts.brew.process;

import java.util.Set;

/** Matching an item against what a step asks for, without a registry: ids and tag ids as strings. */
public final class Ingredients {

    private Ingredients() {
    }

    /**
     * Whether {@code item} (with its tags, each written {@code namespace:path}) is what {@code wanted} names.
     * {@code wanted} is an item id or {@code #namespace:path} for a tag.
     */
    public static boolean matches(String wanted, String item, Set<String> tags) {
        if (wanted.startsWith("#")) return tags.contains(wanted.substring(1));
        return wanted.equals(item);
    }
}
