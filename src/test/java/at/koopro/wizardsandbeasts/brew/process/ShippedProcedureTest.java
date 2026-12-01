package at.koopro.wizardsandbeasts.brew.process;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shipped {@code brew_procedures/}: they decode, they can be brewed, and they name things that exist. */
class ShippedProcedureTest {

    private static final Path DATA = Path.of("src", "main", "resources", "data", "wizards_and_beasts");
    private static final Path DIR = DATA.resolve("brew_procedures");
    private static final Path LANG = Path.of("src", "main", "resources", "assets", "wizards_and_beasts", "lang", "en_us.json");

    /**
     * Canon ingredients P2 registers (plan: tasks/todo_brewing_remake_2026_12_01.md). Until then a procedure may name
     * them; P2 empties this set and the test then demands every item exist.
     */
    static final Set<String> PLANNED_P2 = Set.of(
            "asphodel", "wormwood", "aconite", "valerian_root", "sopophorous_bean", "fluxweed", "knotgrass",
            "hellebore_syrup", "shrivelfig", "ginger_root", "dried_nettles", "wiggentree_bark", "pomegranate",
            "lavender", "squill_bulb", "rue", "thyme", "lacewing_flies", "leech", "bicorn_horn", "boomslang_skin",
            "snake_fang", "horned_slug", "porcupine_quill", "rat_spleen", "caterpillar", "scarab_beetle",
            "armadillo_bile", "salamander_blood", "griffin_claw", "ashwinder_egg", "murtlap_tentacle",
            "flobberworm_mucus", "horklump_juice", "moonstone", "pearl_dust", "jobberknoll_feather");

    static Map<String, BrewProcedure> load() throws IOException {
        Map<String, BrewProcedure> out = new TreeMap<>();
        try (Stream<Path> files = Files.list(DIR)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String id = "wizards_and_beasts:" + f.getFileName().toString().replace(".json", "");
                JsonElement json = JsonParser.parseString(Files.readString(f));
                BrewProcedure p = BrewProcedure.CODEC.parse(JsonOps.INSTANCE, json)
                        .getOrThrow(msg -> new AssertionError(id + ": " + msg));
                out.put(id, p.withId(id));
            }
        }
        return out;
    }

    @Test
    void everyProcedureDecodes_andThereIsOneForEveryCanonBrew() throws IOException {
        Map<String, BrewProcedure> all = load();
        assertEquals(21, all.size(), "21 brews: the old 22 less Shadow Form (not canon, cut 2026-12-01)");
        assertFalse(all.containsKey("wizards_and_beasts:shadow_form"));
    }

    @Test
    void everyProcedureMakesABrewThatExists() throws IOException {
        List<String> missing = new ArrayList<>();
        for (BrewProcedure p : load().values()) {
            String path = p.brew().substring(p.brew().indexOf(':') + 1);
            if (!Files.exists(DATA.resolve("brews").resolve(path + ".json"))) missing.add(p.id() + " -> " + p.brew());
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void everyItemNamedExistsOrIsPlannedForP2() throws IOException {
        String lang = Files.readString(LANG);
        List<String> unknown = new ArrayList<>();
        for (BrewProcedure p : load().values()) {
            List<String> items = new ArrayList<>(p.forbidden());
            for (BrewStep s : p.steps()) s.item().ifPresent(items::add);
            for (String item : items) {
                if (item.startsWith("#") || item.startsWith("minecraft:")) continue;
                String path = item.substring(item.indexOf(':') + 1);
                boolean registered = lang.contains("\"item.wizards_and_beasts." + path + "\"");
                if (!registered && !PLANNED_P2.contains(path)) unknown.add(p.id() + " -> " + item);
            }
        }
        assertEquals(List.of(), unknown, "named items nothing registers and P2 does not plan");
    }

    @Test
    void aPerfectBrewerBottlesEveryRecipeInEveryPotItMayUse() throws IOException {
        List<String> failed = new ArrayList<>();
        for (BrewProcedure p : load().values()) {
            for (CauldronMetal m : CauldronMetal.values()) {
                if (p.requires().isPresent() && p.requires().get() != m) continue;
                List<PotEvent> e = PerfectBrewer.run(p, m, false, 1000);
                PotState s = PotEvaluator.evaluate(p, m, e, e.get(e.size() - 1).time(), 7L);
                if (s.status() != PotState.Status.BOTTLED || !s.slips().isEmpty()) {
                    failed.add(p.id() + " in " + m + ": " + s.status() + " " + s.slips());
                }
            }
        }
        assertEquals(List.of(), failed);
    }

    @Test
    void thePrincesWayIsWorthMoreWhereverHeWroteSomething() throws IOException {
        int annotated = 0;
        for (BrewProcedure p : load().values()) {
            if (p.steps().stream().noneMatch(s -> s.prince().isPresent())) continue;
            annotated++;
            List<PotEvent> book = PerfectBrewer.run(p, CauldronMetal.BRASS, false, 0);
            List<PotEvent> prince = PerfectBrewer.run(p, CauldronMetal.BRASS, true, 0);
            PotState a = PotEvaluator.evaluate(p, CauldronMetal.BRASS, book, book.get(book.size() - 1).time(), 1L);
            PotState b = PotEvaluator.evaluate(p, CauldronMetal.BRASS, prince, prince.get(prince.size() - 1).time(), 1L);
            assertEquals(PotState.Status.BOTTLED, b.status(), p.id());
            assertTrue(b.accuracy() > a.accuracy(), p.id() + ": prince " + b.accuracy() + " vs book " + a.accuracy());
        }
        assertTrue(annotated >= 1, "the Prince annotated at least the Draught of Living Death (HBP9)");
    }

    @Test
    void gradesGiveTheOwnersStrictness() throws IOException {
        Map<String, BrewProcedure> all = load();
        assertEquals(Strictness.FORGIVING, all.get("wizards_and_beasts:cure_for_boils").strictness());
        assertEquals(Strictness.OWL, all.get("wizards_and_beasts:draught_of_peace").strictness());
        assertEquals(Strictness.NEWT, all.get("wizards_and_beasts:draught_of_living_death").strictness());
    }

    @Test
    void eachRecipeIsTellableFromEveryOtherByItsFirstSteps() throws IOException {
        // an experiment must end up as exactly one recipe: no procedure's steps may be a prefix of another's
        List<BrewProcedure> all = new ArrayList<>(load().values());
        for (BrewProcedure a : all) {
            for (BrewProcedure b : all) {
                if (a == b || a.steps().size() > b.steps().size()) continue;
                assertFalse(b.steps().subList(0, a.steps().size()).equals(a.steps()),
                        a.id() + " is a prefix of " + b.id());
            }
        }
    }

    @Test
    void anExperimentNarrowsToTheOneRecipeItWas() throws IOException {
        Map<String, BrewProcedure> all = load();
        BrewProcedure peace = all.get("wizards_and_beasts:draught_of_peace");
        List<PotEvent> e = PerfectBrewer.run(peace, CauldronMetal.BRASS, false, 0);
        long end = e.get(e.size() - 2).time();
        List<PotEvent> beforeBottle = e.subList(0, e.size() - 1);
        List<ProcedureMatcher.Candidate> c = ProcedureMatcher.candidates(all.values(), CauldronMetal.BRASS, beforeBottle,
                end, 3L);
        assertEquals("wizards_and_beasts:draught_of_peace", c.get(0).procedure().id());
        assertEquals(PotState.Status.READY, c.get(0).state().status());
        assertEquals(1, c.size(), "nothing else fits a whole Draught of Peace: " + c);
    }

    @Test
    void stepsAndEventsSurviveACodecRoundTrip() throws IOException {
        for (BrewProcedure p : load().values()) {
            JsonElement json = BrewProcedure.CODEC.encodeStart(JsonOps.INSTANCE, p).getOrThrow();
            BrewProcedure back = BrewProcedure.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().withId(p.id());
            assertEquals(p, back, p.id());
            List<PotEvent> e = PerfectBrewer.run(p, CauldronMetal.PEWTER, true, 0);
            JsonElement ej = PotEvent.CODEC.listOf().encodeStart(JsonOps.INSTANCE, e).getOrThrow();
            assertEquals(e, PotEvent.CODEC.listOf().parse(JsonOps.INSTANCE, ej).getOrThrow());
        }
    }
}
