package at.koopro.wizardsandbeasts.wand;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import at.koopro.wizardsandbeasts.wand.registry.WandWoodDefinition;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every wandwood the mod grows must be shapeable into a wand of that wood.
 *
 * <p>This is the invariant {@code WandBlankItem.wandWoodFromLogBlock} broke. That method mapped only
 * vanilla log tags, so the nine species the mod actually plants — the entire point of the wandwood
 * worldgen — all fell through to {@code null}: clicking a blackthorn log with a blank did nothing at
 * all. Nothing threw and nothing logged, because "this block is not a wand wood log" is a legitimate
 * answer for the overwhelming majority of blocks a player will ever click.
 *
 * <p>So the two halves are asserted against each other rather than trusted. A species that registers
 * blocks but has no {@code wand_woods} entry would shape a blank to an id no registry can resolve; a
 * {@code wand_woods} entry with no blocks and no vanilla donor is a wood no player can ever obtain.
 * Both are silent in play and neither is visible in a diff that only touches one side.
 *
 * <p>Species are read from the generated blockstates rather than from {@code ModBlocks.ALL_WOOD_SETS}
 * directly: that array is the datagen input, so the files it produced are the evidence registration
 * actually happened, and reading them keeps this test free of a live registry.
 */
class WandBlankWoodMappingTest {

    private static final Path BLOCKSTATES = Path.of("src", "generated", "resources", "assets",
            "wizards_and_beasts", "blockstates");

    private static final Path WAND_WOODS = Path.of("src", "main", "resources", "data",
            "wizards_and_beasts", "wizards_and_beasts", "wand_woods");

    private static final Path BLOCK_TAGS = Path.of("src", "generated", "resources", "data",
            "wizards_and_beasts", "tags", "block");

    /**
     * In NeoForge's own namespace: the map is {@code neoforge:strippables}, and a data map is only read from
     * {@code data/<the map's namespace>/data_maps/}. It lay under {@code data/wizards_and_beasts/neoforge/}
     * until 2026-12-26, where nothing reads it and no axe stripped anything.
     */
    private static final Path STRIPPABLES = Path.of("src", "main", "resources", "data",
            "neoforge", "data_maps", "block", "strippables.json");

    private static final Path LANG = Path.of("src", "main", "resources", "assets",
            "wizards_and_beasts", "lang", "en_us.json");

    /**
     * Wand woods with no block family of their own, obtainable only through the vanilla donor table in
     * {@code wandWoodFromLogBlock}. Listed by hand because that is the whole point — an unobtainable
     * wood must be a deliberate entry here, not an oversight nobody noticed.
     */
    private static final Set<String> VANILLA_DONOR_ONLY = Set.of("vine");

    /** The four pillar variants vanilla's {@code *_LOGS} tags cover, and so must the mod's mapping. */
    private static final List<String> PILLAR_VARIANTS =
            List.of("%s_log", "stripped_%s_log", "%s_wood", "stripped_%s_wood");

    /** Species that registered a block family, derived from the blockstates datagen wrote. */
    private static Set<String> registeredSpecies() throws IOException {
        try (Stream<Path> files = Files.list(BLOCKSTATES)) {
            return files.map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith("_log.json") && !n.startsWith("stripped_"))
                    .map(n -> n.substring(0, n.length() - "_log.json".length()))
                    .collect(TreeSet::new, Set::add, Set::addAll);
        }
    }

    private static Set<String> declaredWandWoods() throws IOException {
        try (Stream<Path> files = Files.list(WAND_WOODS)) {
            return files.map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - ".json".length()))
                    .collect(TreeSet::new, Set::add, Set::addAll);
        }
    }

    @Test
    void everyGrownSpeciesIsADeclaredWandWood() throws IOException {
        Set<String> declared = declaredWandWoods();
        List<String> orphans = new ArrayList<>();
        for (String species : registeredSpecies()) {
            if (!declared.contains(species)) {
                orphans.add(species);
            }
        }
        assertEquals(List.of(), orphans,
                "these species grow logs but have no wand_woods entry, so shaping a blank on one would "
                        + "stamp an id nothing can resolve");
    }

    @Test
    void everyDeclaredWandWoodIsObtainable() throws IOException {
        Set<String> registered = registeredSpecies();
        List<String> unobtainable = new ArrayList<>();
        for (String wood : declaredWandWoods()) {
            if (!registered.contains(wood) && !VANILLA_DONOR_ONLY.contains(wood)) {
                unobtainable.add(wood);
            }
        }
        assertEquals(List.of(), unobtainable,
                "these wand woods have no block family and are not listed as vanilla-donor-only, so no "
                        + "player can ever shape one");
    }

    /**
     * The mapping tests all four pillar variants per species. If a variant were never registered the
     * corresponding {@code state.is(...)} would compare against a block that cannot exist, which reads
     * as working code and matches nothing.
     */
    @Test
    void everySpeciesRegistersAllFourPillarVariants() throws IOException {
        List<String> missing = new ArrayList<>();
        for (String species : registeredSpecies()) {
            for (String pattern : PILLAR_VARIANTS) {
                String block = String.format(pattern, species);
                if (!Files.exists(BLOCKSTATES.resolve(block + ".json"))) {
                    missing.add(block);
                }
            }
        }
        assertEquals(List.of(), missing,
                "a pillar variant the wand-wood mapping checks is not registered");
    }

    @Test
    void everyModWoodDefinitionPointsAtItsFourPillarTag() throws IOException {
        List<String> problems = new ArrayList<>();
        for (String species : registeredSpecies()) {
            JsonObject definition = JsonParser.parseString(Files.readString(WAND_WOODS.resolve(species + ".json")))
                    .getAsJsonObject();
            String expectedTag = "wizards_and_beasts:wand_wood/" + species;
            if (!definition.has("carving_block_tag")
                    || !expectedTag.equals(definition.get("carving_block_tag").getAsString())) {
                problems.add(species + " definition does not point at " + expectedTag);
                continue;
            }
            Path tagFile = BLOCK_TAGS.resolve(Path.of("wand_wood", species + ".json"));
            JsonObject tag = JsonParser.parseString(Files.readString(tagFile)).getAsJsonObject();
            Set<String> values = new TreeSet<>();
            for (var value : tag.getAsJsonArray("values")) {
                values.add(value.getAsString());
            }
            Set<String> expectedBlocks = Set.of(
                    "wizards_and_beasts:" + species + "_log",
                    "wizards_and_beasts:stripped_" + species + "_log",
                    "wizards_and_beasts:" + species + "_wood",
                    "wizards_and_beasts:stripped_" + species + "_wood");
            if (!expectedBlocks.equals(values)) {
                problems.add(species + " carving tag contains " + values + " instead of " + expectedBlocks);
            }
        }
        assertEquals(List.of(), problems,
                "each mod wand wood's datapack definition and generated carving tag must agree");
    }

    @Test
    void everyModWoodDefinitionDecodesItsCarvingTag() throws IOException {
        for (String species : registeredSpecies()) {
            WandWoodDefinition definition = WandWoodDefinition.CODEC.parse(JsonOps.INSTANCE,
                    JsonParser.parseString(Files.readString(WAND_WOODS.resolve(species + ".json"))))
                    .getOrThrow(message -> new AssertionError(species + ": " + message));
            assertTrue(definition.carvingBlockTag().isPresent(), species);
        }
    }

    @Test
    void everyModLogAndWoodHasAnAxeStrippingMapping() throws IOException {
        JsonObject values = JsonParser.parseString(Files.readString(STRIPPABLES))
                .getAsJsonObject().getAsJsonObject("values");
        List<String> missing = new ArrayList<>();
        for (String species : registeredSpecies()) {
            checkStrippingPair(values, species + "_log", "stripped_" + species + "_log", missing);
            checkStrippingPair(values, species + "_wood", "stripped_" + species + "_wood", missing);
        }
        assertEquals(List.of(), missing,
                "every mod log and wood block must map to its stripped counterpart for axe stripping");
    }

    private static void checkStrippingPair(JsonObject values, String source, String target, List<String> missing) {
        JsonObject mapping = values.getAsJsonObject("wizards_and_beasts:" + source);
        if (mapping == null || !mapping.has("stripped_block")
                || !("wizards_and_beasts:" + target).equals(mapping.get("stripped_block").getAsString())) {
            missing.add(source + " -> " + target);
        }
    }

    @Test
    void carvingFeedbackIsTranslated() throws IOException {
        JsonObject language = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertTrue(language.has("item.wizards_and_beasts.wand_blank.carve.invalid_target"));
        assertTrue(language.has("item.wizards_and_beasts.wand_blank.carve.cancelled"));
        assertTrue(language.has("item.wizards_and_beasts.wand_blank.carve.let_go"));
        assertTrue(language.has("item.wizards_and_beasts.wand_blank.carve.done"));
    }

    /**
     * Keeps the runtime lookup coupled to datapack wood definitions rather than a Java-side block roster.
     *
     * <p>The data-parity test above covers the tag members; this assertion prevents the runtime resolver from
     * quietly regressing to a hand-maintained species list.
     */
    @Test
    void theMappingComesFromWoodDefinitions_notAJavaRoster() throws IOException {
        Path source = Path.of("src", "main", "java", "at", "koopro", "wizardsandbeasts",
                "item", "wand", "WandBlankItem.java");
        assertTrue(Files.exists(source), "missing " + source);
        String text = Files.readString(source);
        assertTrue(text.contains("WAND_WOOD_REGISTRY") && text.contains("carvingBlockTag"),
                "WandBlankItem must resolve the carveable block tag from each wand-wood definition");
        assertTrue(!text.contains("ModBlocks.ALL_WOOD_SETS"),
                "wand-wood carving must not depend on a Java-side wood roster");
    }

    /** Sanity floor: the nine species the wandwood pass shipped must all still be here. */
    @Test
    void theNineShippedSpeciesArePresent() throws IOException {
        Set<String> registered = registeredSpecies();
        for (String species : List.of("elder", "yew", "holly", "rowan", "ash",
                "blackthorn", "hawthorn", "walnut", "willow")) {
            assertTrue(registered.contains(species),
                    species + " no longer registers a log — it was one of the nine shipped wandwoods");
        }
    }
}
