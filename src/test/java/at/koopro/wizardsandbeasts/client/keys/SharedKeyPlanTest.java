package at.koopro.wizardsandbeasts.client.keys;

import at.koopro.wizardsandbeasts.client.keys.SharedKeyPlan.Binding;
import at.koopro.wizardsandbeasts.client.keys.SharedKeyPlan.Move;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SharedKeyPlanTest {

    private static final Binding SKILLS = new Binding("skills", "k", true, true);
    private static final Binding SHADERS = new Binding("shaders", "k", false, true);

    @Test
    void aSharedKeyMovesOnce() {
        List<Move> moves = SharedKeyPlan.of(List.of(SKILLS, SHADERS), Set.of(), Set.of());
        assertEquals(List.of(new Move("skills", "shaders", "k")), moves);
        assertEquals(List.of(), SharedKeyPlan.of(List.of(SKILLS, SHADERS), Set.of(moves.getFirst().memory()), Set.of()),
                "a player who put the key back keeps it");
    }

    @Test
    void whatThePlayerChoseStays() {
        assertEquals(List.of(), SharedKeyPlan.of(
                List.of(new Binding("skills", "k", true, false), SHADERS), Set.of(), Set.of()));
        assertEquals(List.of(), SharedKeyPlan.of(
                List.of(SKILLS, new Binding("shaders", "k", false, false)), Set.of(), Set.of()));
    }

    @Test
    void nothingMovesOntoAKeyInUse() {
        assertEquals(List.of(), SharedKeyPlan.of(List.of(SKILLS, SHADERS), Set.of(), Set.of("k")));
    }

    @Test
    void ownKeysAndFreeKeysStay() {
        assertEquals(List.of(), SharedKeyPlan.of(List.of(SKILLS, new Binding("wheel", "v", true, true),
                new Binding("map", "j", false, true)), Set.of(), Set.of()));
    }

    @Test
    void oneMoveIsEnoughForTwoRivals() {
        assertEquals(1, SharedKeyPlan.of(List.of(SKILLS, SHADERS, new Binding("map", "k", false, true)),
                Set.of(), Set.of()).size());
    }
}
