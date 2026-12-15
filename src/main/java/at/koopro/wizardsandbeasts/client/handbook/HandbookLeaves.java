package at.koopro.wizardsandbeasts.client.handbook;

import at.koopro.wizardsandbeasts.handbook.HandbookEntry;
import at.koopro.wizardsandbeasts.handbook.HandbookPage;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Lays an entry's pages out onto the book's leaves: one leaf is one side of a spread.
 *
 * <p>Pages are written without knowing how much fits on a side, so text runs on to the next leaf at a line break
 * rather than being cut or scrolled, and a margin note goes where its words fit. A build guide takes a whole spread
 * (its layer list on the left, the build on the right), so it always opens on a left-hand leaf.
 */
@NullMarked
final class HandbookLeaves {

    /** Lines of text a side holds. */
    static final int LINE_H = 10;

    /** One side of a spread. */
    sealed interface Leaf permits Words, Spotlight, Picture, Recipe, Link, Bestiary, BuildSteps, BuildModel, Blank {}

    /** Running text, with a sub-heading over it and a margin note after it, either of which may be absent. */
    record Words(@Nullable Component heading, List<FormattedCharSequence> lines, List<FormattedCharSequence> margin)
            implements Leaf {}

    /** An item in a frame, named beneath, with the start of the page's text under it. */
    record Spotlight(Identifier item, @Nullable Component caption, List<FormattedCharSequence> lines,
                     List<FormattedCharSequence> margin) implements Leaf {}

    record Picture(Identifier texture, @Nullable Component caption) implements Leaf {}

    record Recipe(Identifier recipe) implements Leaf {}

    record Link(List<FormattedCharSequence> lines, Identifier entry) implements Leaf {}

    record Bestiary(Identifier creature) implements Leaf {}

    /** The left of a build spread: what each layer takes. {@code page} indexes the entry's pages. */
    record BuildSteps(HandbookPage.Construction build, int page) implements Leaf {}

    /** The right of a build spread: the build itself. */
    record BuildModel(HandbookPage.Construction build, int page) implements Leaf {}

    record Blank() implements Leaf {}

    /** Height in pixels the title block takes at the head of an entry's first leaf. */
    static int titleHeight(Font font, HandbookEntry entry, int width) {
        return font.split(Component.translatable(entry.title()), width).size() * LINE_H + 8;
    }

    /** Height left for leaf content once the title (first leaf only) is placed. */
    private final int fullHeight;
    private final int firstHeight;
    private final int width;
    private final Font font;
    private final List<Leaf> leaves = new ArrayList<>();
    /** Where each of the entry's pages begins, as a leaf index. */
    private final List<Integer> pageStarts = new ArrayList<>();

    private HandbookLeaves(Font font, int width, int fullHeight, int firstHeight) {
        this.font = font;
        this.width = width;
        this.fullHeight = fullHeight;
        this.firstHeight = firstHeight;
    }

    /** The leaves of {@code entry} on sides {@code width} wide and {@code height} tall. */
    static Laid lay(Font font, HandbookEntry entry, int width, int height) {
        HandbookLeaves out = new HandbookLeaves(font, width, height, height - titleHeight(font, entry, width));
        for (int i = 0; i < entry.pages().size(); i++) {
            out.pageStarts.add(out.leaves.size());
            out.add(entry.pages().get(i), i);
        }
        if (out.leaves.isEmpty()) {
            out.leaves.add(new Blank());
        }
        return new Laid(List.copyOf(out.leaves), List.copyOf(out.pageStarts));
    }

    /** The laid-out entry: its leaves, and the leaf each of its pages starts on. */
    record Laid(List<Leaf> leaves, List<Integer> pageStarts) {
        int spreads() {
            return (leaves.size() + 1) / 2;
        }

        Leaf leaf(int index) {
            return index < leaves.size() ? leaves.get(index) : new Blank();
        }

        int spreadOfPage(int page) {
            return page < 0 || page >= pageStarts.size() ? 0 : pageStarts.get(page) / 2;
        }
    }

    private int capacity() {
        return leaves.isEmpty() ? firstHeight : fullHeight;
    }

    record SpotlightLayout(List<FormattedCharSequence> lines, List<FormattedCharSequence> continuation,
                           boolean marginFits) {}

    static SpotlightLayout spotlightLayout(List<FormattedCharSequence> lines, List<FormattedCharSequence> margin,
                                            int height) {
        int room = (height - SPOTLIGHT_H) / LINE_H;
        int count = Math.max(0, Math.min(room, lines.size()));
        List<FormattedCharSequence> shown = List.copyOf(lines.subList(0, count));
        List<FormattedCharSequence> rest = List.copyOf(lines.subList(count, lines.size()));
        boolean marginFits = rest.isEmpty() && room - shown.size() - 1 >= margin.size();
        return new SpotlightLayout(shown, rest, marginFits);
    }

    private List<FormattedCharSequence> wrap(@Nullable String key, int w) {
        return key == null ? List.of() : font.split(Component.translatable(key), w);
    }

    private void add(HandbookPage page, int index) {
        switch (page) {
            case HandbookPage.Text text -> words(text.heading().map(Component::translatable).orElse(null),
                    wrap(text.body(), width), wrap(text.margin().orElse(null), width - 6));
            case HandbookPage.Spotlight spot -> spotlight(spot);
            case HandbookPage.Image image -> leaves.add(new Picture(image.texture(),
                    image.caption().map(Component::translatable).orElse(null)));
            case HandbookPage.Recipe recipe -> leaves.add(new Recipe(recipe.recipeId()));
            case HandbookPage.Link link -> leaves.add(new Link(wrap(link.body().orElse(null), width), link.entry()));
            case HandbookPage.CrossRef ref -> leaves.add(new Bestiary(ref.entryId()));
            case HandbookPage.Construction build -> {
                if (leaves.size() % 2 == 1) {
                    leaves.add(new Blank());
                }
                leaves.add(new BuildSteps(build, index));
                leaves.add(new BuildModel(build, index));
            }
        }
    }

    /** Text runs over as many leaves as it needs; the margin note follows the last of it, or starts a leaf. */
    private void words(@Nullable Component heading, List<FormattedCharSequence> lines, List<FormattedCharSequence> margin) {
        List<FormattedCharSequence> rest = continueUnderSpotlight(leaves, pageStarts, fullHeight, firstHeight,
                heading, trimBlankStart(lines));
        if (rest.isEmpty()) {
            if (!margin.isEmpty()) {
                leaves.add(new Words(null, List.of(), margin));
            }
            return;
        }
        boolean first = true;
        do {
            int room = Math.max(1, capacity() / LINE_H - (first && heading != null ? 1 : 0));
            List<FormattedCharSequence> here = new ArrayList<>(rest.subList(0, Math.min(room, rest.size())));
            rest = trimBlankStart(rest.subList(here.size(), rest.size()));
            boolean last = rest.isEmpty();
            int left = room - here.size() - 1;
            List<FormattedCharSequence> note = last && !margin.isEmpty() && left >= margin.size() ? margin : List.of();
            leaves.add(new Words(first ? heading : null, here, note));
            if (last && !margin.isEmpty() && note.isEmpty()) {
                leaves.add(new Words(null, List.of(), margin));
            }
            first = false;
        } while (!rest.isEmpty());
    }

    private void spotlight(HandbookPage.Spotlight spot) {
        Component caption = spot.caption().map(Component::translatable).orElse(null);
        List<FormattedCharSequence> lines = wrap(spot.body().orElse(null), width);
        List<FormattedCharSequence> margin = wrap(spot.margin().orElse(null), width - 6);
        SpotlightLayout layout = spotlightLayout(lines, margin, capacity());
        leaves.add(new Spotlight(spot.item(), caption, layout.lines(), layout.marginFits() ? margin : List.of()));
        if (!layout.continuation().isEmpty() || (!margin.isEmpty() && !layout.marginFits())) {
            words(null, layout.continuation(), layout.marginFits() ? List.of() : margin);
        }
    }

    /**
     * A page of plain text that follows a short spotlight goes on under it, after a blank line, rather than leaving the
     * rest of that side empty. Returns the lines that did not fit there.
     */
    static List<FormattedCharSequence> continueUnderSpotlight(List<Leaf> leaves, List<Integer> pageStarts,
                                                               int fullHeight, int firstHeight,
                                                               @Nullable Component heading,
                                                               List<FormattedCharSequence> lines) {
        if (heading != null || lines.isEmpty() || leaves.isEmpty()
                || !(leaves.getLast() instanceof Spotlight spot) || !spot.margin().isEmpty()) {
            return lines;
        }
        int at = leaves.size() - 1;
        int height = at == 0 ? firstHeight : fullHeight;
        int room = (height - SPOTLIGHT_H) / LINE_H - spot.lines().size() - (spot.lines().isEmpty() ? 0 : 1);
        if (room < 3) {
            return lines;
        }
        List<FormattedCharSequence> joined = new ArrayList<>(spot.lines());
        if (!joined.isEmpty()) {
            joined.add(FormattedCharSequence.EMPTY);
        }
        int take = Math.min(room, lines.size());
        joined.addAll(lines.subList(0, take));
        leaves.set(at, new Spotlight(spot.item(), spot.caption(), List.copyOf(joined), List.of()));
        if (!pageStarts.isEmpty() && pageStarts.getLast() == leaves.size()) {
            pageStarts.set(pageStarts.size() - 1, at);
        }
        return trimBlankStart(lines.subList(take, lines.size()));
    }

    /** The frame, its caption and the gap beneath them. */
    static final int SPOTLIGHT_H = 56;

    private static List<FormattedCharSequence> trimBlankStart(List<FormattedCharSequence> lines) {
        int i = 0;
        while (i < lines.size() && isBlank(lines.get(i))) {
            i++;
        }
        return lines.subList(i, lines.size());
    }

    private static boolean isBlank(FormattedCharSequence line) {
        boolean[] any = {false};
        line.accept((index, style, cp) -> {
            if (!Character.isWhitespace(cp)) {
                any[0] = true;
                return false;
            }
            return true;
        });
        return !any[0];
    }
}
