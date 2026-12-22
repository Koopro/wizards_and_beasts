package at.koopro.wizardsandbeasts.career.track;

import at.koopro.wizardsandbeasts.career.CareerProfile;
import at.koopro.wizardsandbeasts.career.Profession;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every shipped career track, joined against the data it names. A contract asking for a spell with no behaviour, a brew
 * with no recipe or a wood that does not exist loads without a word and can never be fulfilled.
 */
class EveryCareerTrackTest {

    private static final Path DATA = Path.of("src/main/resources/data/wizards_and_beasts");
    private static final Path LANG = Path.of("src/main/resources/assets/wizards_and_beasts/lang/en_us.json");
    private static final String NS = "wizards_and_beasts";
    /** Spells written in Java have no file under {@code spells/}. */
    private static final Set<String> JAVA_SPELLS = Set.of("protego", "expecto_patronum");

    private static final Map<Profession, CareerTrack> TRACKS = new EnumMap<>(Profession.class);
    private static JsonObject lang;

    @BeforeAll
    static void load() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        for (Profession profession : Profession.values()) {
            if (profession.offered()) {
                Path file = DATA.resolve("career_tracks/" + id(profession) + ".json");
                assertTrue(Files.exists(file), profession + " leads nowhere: no " + file);
                TRACKS.put(profession, CareerTrack.CODEC.parse(JsonOps.INSTANCE, read(file)).getOrThrow());
            }
        }
        lang = read(LANG);
    }

    private static String id(Profession profession) {
        return profession.name().toLowerCase(Locale.ROOT);
    }

    private static JsonObject read(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static List<ActivityFilter> filters(CareerTrack track) {
        List<ActivityFilter> out = new ArrayList<>();
        track.xpRules().forEach(rule -> out.add(rule.when()));
        for (ContractDefinition contract : track.contracts()) {
            if (contract.objective() instanceof ContractDefinition.Activity activity) {
                out.add(activity.filter());
            }
        }
        for (CareerTrack.Rank rank : track.ranks()) {
            for (CareerGoal goal : rank.requires()) {
                if (goal instanceof CareerGoal.ActivityTotal total) {
                    out.add(total.filter());
                }
            }
        }
        return out;
    }

    @Test
    void everyTrackIsSoundAndEveryRankOpensWork() {
        TRACKS.forEach((profession, track) -> {
            assertEquals(List.of(), track.validate(), profession.name());
            for (CareerTrack.Rank rank : track.ranks()) {
                assertTrue(track.contracts().stream().anyMatch(c -> c.minRank().equals(rank.id())),
                        profession + ": rank " + rank.id() + " opens no contract");
            }
            long first = track.contracts().stream().filter(c -> c.minRank().equals(track.ranks().getFirst().id())).count();
            assertTrue(first >= 2, profession + " offers a beginner no choice: " + first);
        });
    }

    @Test
    void theWageNeverFallsOnTheWayUp() {
        TRACKS.forEach((profession, track) -> {
            CareerLadder ladder = CareerLadder.of(profession, track);
            assertEquals(CareerProfile.of(profession).dailyWage(), ladder.steps().getFirst().wageKnuts(), profession.name());
            for (int i = 1; i < ladder.steps().size(); i++) {
                assertTrue(ladder.steps().get(i).wageKnuts() >= ladder.steps().get(i - 1).wageKnuts(),
                        profession + " pays " + ladder.steps().get(i).rankId() + " less than the rank below");
            }
        });
    }

    @Test
    void whatACraftNamesExists() throws IOException {
        for (Map.Entry<Profession, CareerTrack> entry : TRACKS.entrySet()) {
            for (ActivityFilter filter : filters(entry.getValue())) {
                for (Identifier subject : filter.species()) {
                    String where = entry.getKey() + " names " + subject;
                    switch (filter.activity()) {
                        case SPELL_PRACTISED, SPELL_COPIED -> assertCastable(subject, where);
                        case BREW_FINISHED -> assertTrue(Files.exists(
                                DATA.resolve("brew_procedures/" + subject.getPath() + ".json")), where + ", which has no recipe");
                        case WAND_MADE -> assertTrue(lang.has("wand_wood." + NS + "." + subject.getPath()), where);
                        case CROP_HARVESTED -> assertTrue(BuiltInRegistries.BLOCK.containsKey(subject), where);
                        default -> { }
                    }
                }
            }
        }
    }

    private static void assertCastable(Identifier spell, String where) throws IOException {
        if (JAVA_SPELLS.contains(spell.getPath())) {
            return;
        }
        Path file = DATA.resolve("spells/" + spell.getPath() + ".json");
        assertTrue(Files.exists(file), where + ", which is no spell");
        JsonObject json = read(file);
        assertTrue(!json.has("implementationState") || json.get("implementationState").getAsString().equals("implemented"),
                where + ", which does nothing yet");
    }

    @Test
    void rewardsAndDeliveriesAreRealItems() {
        TRACKS.forEach((profession, track) -> {
            for (CareerTrack.Rank rank : track.ranks()) {
                for (ItemStack reward : rank.rewards()) {
                    assertTrue(!reward.isEmpty(), profession + " " + rank.id() + " rewards nothing");
                }
            }
            for (ContractDefinition contract : track.contracts()) {
                if (contract.objective() instanceof ContractDefinition.Delivery delivery) {
                    assertTrue(BuiltInRegistries.ITEM.containsKey(delivery.item()), profession + " asks for " + delivery.item());
                }
            }
        });
    }

    @Test
    void everythingHasItsWords() {
        TRACKS.forEach((profession, track) -> {
            String base = "career." + NS + "." + id(profession) + ".";
            for (CareerTrack.Rank rank : track.ranks()) {
                assertTrue(lang.has(base + "rank." + rank.id()), base + "rank." + rank.id());
            }
            for (ContractDefinition contract : track.contracts()) {
                String key = base + "contract." + contract.id();
                assertTrue(lang.has(key) && lang.has(key + ".brief"), key);
            }
            assertTrue(lang.has("profession." + id(profession) + ".task"), profession + " does not say what the work is");
            assertTrue(lang.has("profession." + id(profession) + ".leaflet"), profession + " has no headline");
        });
    }
}
