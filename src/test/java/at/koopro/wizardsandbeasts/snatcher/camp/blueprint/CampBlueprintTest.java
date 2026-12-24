package at.koopro.wizardsandbeasts.snatcher.camp.blueprint;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The camp as a drawing: everybody has room to stand, the cage holds, and there is one way out of it. */
class CampBlueprintTest {

    private static final int SEEDS = 40;

    private static boolean open(CampBlueprint camp, int x, int y, int z) {
        String state = camp.state(x, y, z);
        return state.isEmpty() || state.equals(CampBlueprint.AIR) || state.endsWith("_carpet") || state.endsWith("fern")
                || state.contains("leaf_litter") || state.contains("banner");
    }

    /** Every column a walker on the ground reaches from here, not going through {@code broken}'s bars unless given. */
    private static Set<Integer> walk(CampBlueprint camp, CampBlueprint.Spot from, List<CampBlueprint.Spot> broken) {
        Set<Integer> seen = new HashSet<>();
        ArrayDeque<int[]> next = new ArrayDeque<>();
        next.add(new int[] {from.x(), from.z()});
        while (!next.isEmpty()) {
            int[] at = next.poll();
            int x = at[0];
            int z = at[1];
            if (x < 0 || z < 0 || x >= CampBlueprint.SIZE || z >= CampBlueprint.SIZE) {
                continue;
            }
            boolean gap = broken.stream().anyMatch(bar -> bar.x() == x && bar.z() == z);
            if (!gap && !(open(camp, x, 1, z) && open(camp, x, 2, z)) || !seen.add(x * 100 + z)) {
                continue;
            }
            next.add(new int[] {x + 1, z});
            next.add(new int[] {x - 1, z});
            next.add(new int[] {x, z + 1});
            next.add(new int[] {x, z - 1});
        }
        return seen;
    }

    @Test
    void everybodyHasRoomToStand() {
        for (long seed = 0; seed < SEEDS; seed++) {
            CampBlueprint camp = CampBlueprint.draw(seed);
            List<CampBlueprint.Spot> spots = new ArrayList<>(camp.guards());
            spots.addAll(camp.poachers());
            spots.addAll(List.of(camp.chief(), camp.prisoner(), camp.smuggler(), camp.patron()));
            camp.pens().forEach(pen -> spots.add(pen.beast()));
            for (CampBlueprint.Spot spot : spots) {
                assertTrue(open(camp, spot.x(), spot.y(), spot.z()) && open(camp, spot.x(), spot.y() + 1, spot.z()),
                        "seed " + seed + ": somebody stands in a block at " + spot);
            }
        }
    }

    @Test
    void theCageHoldsUntilTheLooseBarsGive() {
        CampBlueprint camp = CampBlueprint.draw(1);
        assertEquals(9 , walk(camp, camp.prisoner(), List.of()).size() + 2, "hay and bone fill two of the nine places");
        assertEquals(2, camp.looseBars().size());
        for (CampBlueprint.Spot bar : camp.looseBars()) {
            assertTrue(camp.state(bar.x(), bar.y(), bar.z()).startsWith("minecraft:dark_oak_fence["));
        }
        assertTrue(walk(camp, camp.prisoner(), camp.looseBars()).size() > 200, "the gap leads into the forest");
    }

    @Test
    void theChestAndThePensCanBeReached() {
        CampBlueprint camp = CampBlueprint.draw(1);
        Set<Integer> ground = walk(camp, camp.guards().getFirst(), List.of());
        CampBlueprint.Spot box = camp.strongbox();
        assertTrue(camp.state(box.x(), box.y(), box.z()).startsWith("minecraft:chest["));
        assertTrue(ground.contains(box.x() * 100 + box.z() + 1), "nobody gets to the chest");
        assertTrue(ground.contains(camp.chief().x() * 100 + camp.chief().z()));
        assertTrue(ground.contains(camp.patron().x() * 100 + camp.patron().z()));
        for (CampBlueprint.Pen pen : camp.pens()) {
            assertTrue(camp.state(pen.gate().x(), pen.gate().y(), pen.gate().z()).contains("fence_gate"));
            assertFalse(ground.contains(pen.beast().x() * 100 + pen.beast().z()), "a pen stands open");
            int dx = pen.gate().x() - pen.beast().x();
            int dz = pen.gate().z() - pen.beast().z();
            assertTrue(ground.contains((pen.gate().x() + dx) * 100 + pen.gate().z() + dz), "nobody gets to the gate");
        }
    }

    @Test
    void theSameSeedDrawsTheSameCamp() {
        CampBlueprint one = CampBlueprint.draw(5);
        CampBlueprint two = CampBlueprint.draw(5);
        for (int x = 0; x < CampBlueprint.SIZE; x++) {
            for (int y = 0; y < CampBlueprint.HEIGHT; y++) {
                for (int z = 0; z < CampBlueprint.SIZE; z++) {
                    assertEquals(one.state(x, y, z), two.state(x, y, z));
                }
            }
        }
    }
}
