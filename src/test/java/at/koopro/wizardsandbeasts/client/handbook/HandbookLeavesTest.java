package at.koopro.wizardsandbeasts.client.handbook;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandbookLeavesTest {

    private static final Identifier ITEM = Identifier.fromNamespaceAndPath("minecraft", "stone");

    private static List<FormattedCharSequence> lines(int count) {
        return Collections.nCopies(count, FormattedCharSequence.EMPTY);
    }

    @Test
    void spotlightTextKeepsOverflowForTheFollowingLeaf() {
        HandbookLeaves.SpotlightLayout layout = HandbookLeaves.spotlightLayout(lines(6), List.of(), 96);

        assertEquals(4, layout.lines().size());
        assertEquals(2, layout.continuation().size());
        assertFalse(layout.marginFits());
    }

    @Test
    void marginStaysWithSpotlightOnlyWhenItFits() {
        assertTrue(HandbookLeaves.spotlightLayout(lines(2), lines(1), 96).marginFits());
        assertFalse(HandbookLeaves.spotlightLayout(lines(3), lines(1), 96).marginFits());
    }

    @Test
    void followingTextUsesTheSpaceUnderASpotlightAndMovesItsPageStart() {
        List<HandbookLeaves.Leaf> leaves = new ArrayList<>(List.of(new HandbookLeaves.Blank(),
                new HandbookLeaves.Spotlight(ITEM, null, lines(1), List.of())));
        List<Integer> pageStarts = new ArrayList<>(List.of(0, 2));

        List<FormattedCharSequence> rest = HandbookLeaves.continueUnderSpotlight(leaves, pageStarts,
                120, 100, null, lines(2));

        assertTrue(rest.isEmpty());
        assertEquals(List.of(0, 1), pageStarts);
        assertEquals(4, ((HandbookLeaves.Spotlight) leaves.get(1)).lines().size());
    }

    @Test
    void followingTextMovesToANewLeafWhenTooLittleSpaceRemains() {
        List<HandbookLeaves.Leaf> leaves = new ArrayList<>(List.of(new HandbookLeaves.Spotlight(ITEM, null,
                lines(1), List.of())));
        List<Integer> pageStarts = new ArrayList<>(List.of(0, 1));

        List<FormattedCharSequence> rest = HandbookLeaves.continueUnderSpotlight(leaves, pageStarts,
                100, 100, null, lines(2));

        assertEquals(lines(2), rest);
        assertEquals(List.of(0, 1), pageStarts);
    }

    @Test
    void headingsAndMarginNotesDoNotContinueUnderTheSpotlight() {
        HandbookLeaves.Spotlight spotlight = new HandbookLeaves.Spotlight(ITEM, null, lines(1), lines(1));
        List<FormattedCharSequence> body = lines(2);

        assertEquals(body, HandbookLeaves.continueUnderSpotlight(new ArrayList<>(List.of(spotlight)),
                new ArrayList<>(List.of(0, 1)), 120, 100, Component.literal("Heading"), body));
        assertEquals(body, HandbookLeaves.continueUnderSpotlight(new ArrayList<>(List.of(spotlight)),
                new ArrayList<>(List.of(0, 1)), 120, 100, null, body));
    }
}