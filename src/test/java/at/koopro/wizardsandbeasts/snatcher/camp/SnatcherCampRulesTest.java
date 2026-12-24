package at.koopro.wizardsandbeasts.snatcher.camp;

import at.koopro.wizardsandbeasts.snatcher.camp.blueprint.CampBlueprint;
import at.koopro.wizardsandbeasts.snatcher.camp.blueprint.CampRoster;
import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The camp's rules without a world: who lives there, what it is built of, and how long bars and Snatchers take. */
class SnatcherCampRulesTest {

    private static final Path DATA = Path.of("src", "main", "resources", "data", "wizards_and_beasts");

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void everyBlockOfTheCampExists() {
        Set<String> states = new HashSet<>();
        for (long seed = 0; seed < 25; seed++) {
            states.addAll(CampBlueprint.draw(seed * 7919L - 5).states());
        }
        for (String state : states) {
            if (state.startsWith("minecraft:")) {
                assertDoesNotThrow(() -> BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, state, false), state);
            } else {
                String name = state.replaceAll("\\[.*", "").substring("wizards_and_beasts:".length());
                Path file = Path.of("resources", "assets", "wizards_and_beasts", "blockstates", name + ".json");
                assertTrue(Files.exists(Path.of("src", "main").resolve(file))
                        || Files.exists(Path.of("src", "generated").resolve(file)), "no such block: " + state);
            }
        }
    }

    @Test
    void everyCampHasSomebodyWhoFindsOrHoldsAndEverySecondOneAPackLeader() {
        int leaders = 0;
        for (long seed = 0; seed < 400; seed++) {
            List<String> guards = CampRoster.guards(seed, 5);
            assertEquals(5, guards.size());
            assertTrue(guards.contains("snatcher_tracker") || guards.contains("snatcher_brute"), "seed " + seed);
            long here = guards.stream().filter(CampRoster.PACK_LEADER::equals).count();
            assertTrue(here <= 1, "two pack leaders at one fire: seed " + seed);
            leaders += (int) here;
            List<String> poachers = CampRoster.poachers(seed, 2);
            assertFalse(poachers.get(0).equals(poachers.get(1)));
            Set<String> kinds = new HashSet<>(guards);
            kinds.addAll(poachers);
            kinds.add(CampRoster.CHIEF);
            for (String kind : kinds) {
                assertTrue(Files.exists(DATA.resolve("wizard_npcs/" + kind + ".json")), kind);
            }
        }
        assertTrue(leaders > 150 && leaders < 250, "pack leaders in 400 camps: " + leaders);
    }

    @Test
    void theCageIsWhereThePrisonerWakesAndTheLooseBarsArePartOfIt() {
        CampBlueprint camp = CampBlueprint.draw(3);
        CampBlueprint.Spot prisoner = camp.prisoner();
        assertTrue(CampBlueprint.inCage(prisoner.x(), prisoner.y(), prisoner.z()));
        camp.looseBars().forEach(bar -> assertTrue(CampBlueprint.ofCage(bar.x(), bar.y(), bar.z())));
        for (int x = 0; x < CampBlueprint.SIZE; x++) {
            for (int z = 0; z < CampBlueprint.SIZE; z++) {
                for (int y = 0; y < CampBlueprint.HEIGHT; y++) {
                    if (CampBlueprint.ofCage(x, y, z)) {
                        assertFalse(camp.state(x, y, z).isEmpty() || camp.state(x, y, z).equals(CampBlueprint.AIR),
                                "a hole in the cage at " + x + " " + y + " " + z);
                    }
                }
            }
        }
    }

    /** Ticks a hand needs that is felt every fourth tick, as the game repeats a held button. */
    private static int ticksToLoosen(boolean crouching) {
        float done = 0.0f;
        int ticks = 0;
        while (done < 1.0f && ticks < 1000) {
            ticks += 4;
            done = CaptureRules.worked(done, 4, crouching);
        }
        return ticks;
    }

    @Test
    void crouchingTakesFiveSecondsAndStandingTwo() {
        assertEquals(100, ticksToLoosen(true));
        assertEquals(40, ticksToLoosen(false));
        assertEquals(0.0f, CaptureRules.worked(0.9f, CaptureRules.WORK_PAUSE + 1, true), "a hand that let go starts over");
    }

    @Test
    void threeSecondsOnTheGroundInARow() {
        int held = 0;
        int looks = 0;
        while (held < CaptureRules.HOLD_TICKS) {
            held = CaptureRules.held(held, CaptureRules.INTERVAL_TICKS);
            looks++;
        }
        assertEquals(60, looks * CaptureRules.INTERVAL_TICKS);
        assertEquals(CaptureRules.INTERVAL_TICKS, CaptureRules.held(55, 200), "up again in between starts it over");
    }

    @Test
    void aGuardNoticesWhatIsInFrontOfThem() {
        assertTrue(CaptureRules.notices(12, 0.9, false));
        assertFalse(CaptureRules.notices(12, 0.9, true), "crouching is not seen as far");
        assertTrue(CaptureRules.notices(6, 0.9, true));
        assertFalse(CaptureRules.notices(6, -0.5, false), "behind their back");
        assertTrue(CaptureRules.notices(1.5, -1.0, true), "but not right behind it");
        assertFalse(CaptureRules.notices(20, 1.0, false));
    }

    @Test
    void onlyLevelGroundWillDo() {
        assertTrue(SnatcherCampStructure.level(new int[] {70, 72, 75, 71}));
        assertFalse(SnatcherCampStructure.level(new int[] {70, 72, 76, 71}));
    }
}
