package at.koopro.wizardsandbeasts.skill.vocation;

import at.koopro.wizardsandbeasts.skill.build.Archetype;
import at.koopro.wizardsandbeasts.skill.build.BuildPathway;
import at.koopro.wizardsandbeasts.skill.build.BuildProfile;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The vocation follows the leading path: two toy builds, three early, two middle, one advanced node each. */
class VocationPathTest {

    private static final Archetype A = build("a");
    private static final Archetype B = build("b");

    private static Archetype build(String id) {
        return new Archetype(Identifier.fromNamespaceAndPath("wizards_and_beasts", id), id + ".name",
                new BuildPathway(List.of(id + "e1", id + "e2", id + "e3"), List.of(id + "m1", id + "m2"),
                        List.of(id + "d1"), 1, List.of()), id + "cap");
    }

    private static Optional<Identifier> lead(Optional<Identifier> current, Set<Identifier> shut, String... taken) {
        Map<String, Integer> allocated = new HashMap<>();
        for (String node : taken) {
            allocated.put(node, 1);
        }
        BuildProfile profile = BuildProfile.compute(allocated, List.of(A, B), current, id -> Set.of(), id -> false,
                module -> true);
        return VocationPath.leading(profile, current, id -> !shut.contains(id));
    }

    @Test
    void earlyNodesAloneNameNobody() {
        assertEquals(Optional.empty(), lead(Optional.empty(), Set.of(), "ae1", "ae2", "ae3"));
        assertEquals(Optional.of(A.id()), lead(Optional.empty(), Set.of(), "ae1", "am1"));
    }

    @Test
    void thePathWalkedFurthestLeads() {
        assertEquals(Optional.of(B.id()), lead(Optional.of(A.id()), Set.of(), "ae1", "am1", "be1", "bm1", "bm2"));
    }

    @Test
    void earlyNodesDoNotOutweighAPathThatQualifies() {
        assertEquals(Optional.of(B.id()), lead(Optional.empty(), Set.of(), "ae1", "ae2", "ae3", "bm1"),
                "A scores more, but has not gone past its early nodes");
    }

    @Test
    void aTieKeepsTheVocationHeld() {
        assertEquals(Optional.of(B.id()), lead(Optional.of(B.id()), Set.of(), "am1", "bm1"));
        assertEquals(Optional.of(A.id()), lead(Optional.of(A.id()), Set.of(), "am1", "bm1"));
        assertEquals(Optional.of(A.id()), lead(Optional.empty(), Set.of(), "am1", "bm1"));
    }

    @Test
    void aPathWithoutItsOwlIsPassedOver() {
        assertEquals(Optional.of(A.id()), lead(Optional.empty(), Set.of(B.id()), "am1", "bm1", "bm2"));
        assertEquals(Optional.empty(), lead(Optional.empty(), Set.of(B.id()), "bm1"));
    }

    @Test
    void aCapstoneSettlesIt() {
        assertEquals(Optional.of(A.id()),
                lead(Optional.of(B.id()), Set.of(A.id()), "ad1", "acap", "be1", "be2", "be3", "bm1", "bm2", "bd1"),
                "mastery holds against any score, and asks no O.W.L. again");
    }

    @Test
    void givingTheNodesBackEndsIt() {
        assertEquals(Optional.empty(), lead(Optional.of(A.id()), Set.of(), "ae1"));
    }
}
