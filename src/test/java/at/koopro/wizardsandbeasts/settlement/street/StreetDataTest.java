package at.koopro.wizardsandbeasts.settlement.street;

import at.koopro.wizardsandbeasts.settlement.npc.NpcRole;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The people in the streets as their files have them, and who of them comes when. */
class StreetDataTest {

    private static final long SEED = 8126471L;
    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path DATA = RESOURCES.resolve("data/wizards_and_beasts");
    private static final Path LANG = RESOURCES.resolve("assets/wizards_and_beasts/lang/en_us.json");
    private static final Set<String> CHILDREN = Set.of("street_first_year", "street_little_brother");
    private static final Map<Identifier, NpcRole> ROLES = new HashMap<>();
    private static List<StreetShifts.Somebody> everybody;

    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    @BeforeAll
    static void load() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        try (Stream<Path> files = Files.list(DATA.resolve("npc_roles"))) {
            for (Path file : files.toList()) {
                ROLES.put(Identifier.fromNamespaceAndPath("wizards_and_beasts", file.getFileName().toString().replace(".json", "")),
                        NpcRole.CODEC.parse(JsonOps.INSTANCE, read(file)).getOrThrow());
            }
        }
        everybody = StreetPlan.everybody(ROLES);
    }

    private static Set<String> ids() {
        return everybody.stream().map(StreetShifts.Somebody::role).collect(Collectors.toSet());
    }

    private static List<String> roles(List<StreetShifts.Visitor> visitors) {
        return visitors.stream().map(StreetShifts.Visitor::role).toList();
    }

    private static boolean common(String role) {
        return role.startsWith("street_passer_");
    }

    @Test
    void fourteenPeopleAndEightPassersByAreInTheStreets() throws IOException {
        assertEquals(22, everybody.size());
        assertTrue(ids().stream().allMatch(id -> id.startsWith("street_")), ids().toString());
        assertEquals(8, everybody.stream().filter(StreetShifts.Somebody::common).count());
        everybody.forEach(one -> assertEquals(common(one.role()), one.common(), one.role()));
        Set<String> admitted = new HashSet<>();
        read(DATA.resolve("locations/street.json")).getAsJsonObject("presence").getAsJsonObject("host_roles").keySet()
                .forEach(role -> admitted.add(role.replace("wizards_and_beasts:", "")));
        assertEquals(ids(), admitted);
    }

    @Test
    void passersByKeepNothingAndHaveFacesThatExist() {
        ROLES.forEach((id, role) -> {
            if (common(id.getPath())) {
                assertTrue(role.bystander() && !role.faces().isEmpty(), id.toString());
                role.faces().forEach(face -> assertTrue(Files.exists(RESOURCES.resolve(
                        "assets/wizards_and_beasts/textures/entity/wizard/" + face + ".png")), id + " has no face " + face));
            }
        });
    }

    @Test
    void childrenAreSmallAndNobodyElseIsMuchSmallerThanAGrownWizard() {
        ROLES.forEach((id, role) -> {
            if (CHILDREN.contains(id.getPath())) {
                assertTrue(role.scale() < 0.75f, id + " is as tall as " + role.scale());
            } else {
                assertTrue(role.scale() >= 0.85f && role.scale() <= 1.0f, id + " is as tall as " + role.scale());
            }
        });
    }

    @Test
    void everythingTheyDoBelongsToOneOfThemAndIsWrittenOut() throws IOException {
        JsonObject place = read(DATA.resolve("locations/street.json"));
        JsonObject lang = read(LANG);
        for (JsonElement offer : place.getAsJsonArray("services")) {
            assertEquals(1, offer.getAsJsonObject().getAsJsonArray("desks").size(), offer.toString());
        }
        Set<String> knitted = new HashSet<>();
        for (JsonElement good : place.getAsJsonObject("market").getAsJsonArray("sells")) {
            if (good.getAsJsonObject().getAsJsonArray("desks").get(0).getAsString().endsWith("street_grandmother")) {
                knitted.add(good.getAsJsonObject().get("id").getAsString());
            }
        }
        assertEquals(knitted, ROLES.get(Identifier.parse("wizards_and_beasts:street_grandmother")).shop().orElseThrow()
                .goods().keySet(), "the grandmother's basket and her counter differ");
        for (int question = 0; question < Interviews.QUESTIONS; question++) {
            for (String part : List.of("question", "modest", "boast", "printed.modest", "printed.kind", "printed.cruel")) {
                assertTrue(lang.has("street.wizards_and_beasts.interview." + question + "." + part), question + "." + part);
            }
        }
    }

    /** What the first-year gives is less than anybody can buy it for, and what the Ministry gives is less than an amulet. */
    @Test
    void noErrandPaysMoreThanItCosts() throws IOException {
        for (StreetServices.Errand.Wish wish : StreetServices.Errand.WISHES) {
            int cheapest = Integer.MAX_VALUE;
            try (Stream<Path> files = Files.list(DATA.resolve("locations"))) {
                for (Path file : files.toList()) {
                    cheapest = Math.min(cheapest, price(file, "wizards_and_beasts:" + wish.item()));
                }
            }
            assertTrue(cheapest < Integer.MAX_VALUE, "nobody sells " + wish.item());
            // The friendliest shop takes a tenth off.
            assertTrue(wish.knuts() < 0.9 * cheapest, wish + " can be bought for " + cheapest);
        }
        assertTrue(StreetServices.Counterfeit.REWARD < 0.9 * price(DATA.resolve("locations/street.json"),
                "wizards_and_beasts:street_amulet"));
    }

    private static int price(Path location, String item) throws IOException {
        JsonObject market = read(location).getAsJsonObject("market");
        int cheapest = Integer.MAX_VALUE;
        if (market != null && market.has("sells")) {
            for (JsonElement good : market.getAsJsonArray("sells")) {
                JsonObject one = good.getAsJsonObject();
                if (one.has("item") && one.get("item").getAsString().equals(item) && !one.has("brew")) {
                    cheapest = Math.min(cheapest, one.get("price_knuts").getAsInt());
                }
            }
        }
        return cheapest;
    }

    @Test
    void aShiftIsHalfPeopleHalfPassersByAndNobodyTwice() {
        for (Street street : Street.values()) {
            for (long index = -20; index < 1500; index++) {
                List<StreetShifts.Visitor> shift = StreetShifts.draw(SEED, index, street, everybody, Set.of());
                List<String> roles = roles(shift);
                boolean night = Shifts.night(index);
                assertEquals(street.crowd(night), shift.size(), street + " " + index);
                assertEquals(shift.size(), new HashSet<>(roles).size(), "somebody is there twice in " + shift);
                assertEquals(shift, StreetShifts.draw(SEED, index, street, everybody, Set.of()), "drawn twice, it differs");
                long known = roles.stream().filter(role -> !common(role)).count();
                assertTrue(Math.abs(2 * known - shift.size()) <= 1, "not half and half: " + shift);
                if (night) {
                    assertTrue(CHILDREN.stream().noneMatch(roles::contains) && !roles.contains("street_muggle"), shift.toString());
                }
                if (street == Street.HOGSMEADE) {
                    assertFalse(roles.contains("street_muggle"), "a Muggle in Hogsmeade in " + index);
                }
                List<Integer> places = shift.stream().map(StreetShifts.Visitor::place).filter(place -> place >= 0).toList();
                assertEquals(places.size(), new HashSet<>(places).size(), "two people on one place in " + shift);
                shift.stream().filter(one -> one.role().equals(StreetShifts.LITTLE_BROTHER))
                        .forEach(one -> assertEquals(StreetShifts.AT_THE_WINDOW, one.place()));
            }
        }
    }

    @Test
    void everybodyTurnsUpWhereTheyBelongAndNoWorldIsLikeAnother() {
        Set<String> seen = new HashSet<>();
        int same = 0;
        for (long index = 0; index < 200; index++) {
            List<StreetShifts.Visitor> shift = StreetShifts.draw(SEED, index, Street.DIAGON_ALLEY, everybody, Set.of());
            seen.addAll(roles(shift));
            same += shift.equals(StreetShifts.draw(SEED + 1, index, Street.DIAGON_ALLEY, everybody, Set.of())) ? 1 : 0;
        }
        assertEquals(ids(), seen);
        assertTrue(same <= 2, same + " of 200 shifts are the same in two worlds");
    }

    @Test
    void nobodyIsInTwoStreetsAtOnce() {
        for (long index = 0; index < 500; index++) {
            Set<String> diagon = roles(StreetShifts.draw(SEED, index, Street.DIAGON_ALLEY, everybody, Set.of())).stream()
                    .filter(role -> !common(role)).collect(Collectors.toSet());
            List<String> village = roles(StreetShifts.draw(SEED ^ 99L, index, Street.HOGSMEADE, everybody, diagon));
            assertTrue(village.stream().noneMatch(diagon::contains), index + ": " + village);
            assertFalse(village.isEmpty(), "nobody in Hogsmeade in " + index);
        }
    }

    @Test
    void halfOfThemStayInWhenItRains() {
        assertEquals(6, StreetShifts.outside(6, false));
        assertEquals(3, StreetShifts.outside(6, true));
        assertEquals(2, StreetShifts.outside(3, true));
        assertEquals(1, StreetShifts.outside(2, true));
    }

    @Test
    void theStreetsFameIsCappedForTheDay() {
        StreetRecord record = StreetRecord.EMPTY;
        float total = 0.0f;
        for (int i = 0; i < 20; i++) {
            float given = record.fameLeft(7L, 1.0f);
            record = record.famed(7L, given);
            total += given;
        }
        assertEquals(StreetRecord.FAME_A_DAY, total);
        assertEquals(1.0f, record.fameLeft(8L, 1.0f), "the next day starts anew");
        assertEquals(record, StreetRecord.CODEC.parse(JsonOps.INSTANCE,
                StreetRecord.CODEC.encodeStart(JsonOps.INSTANCE, record).getOrThrow()).getOrThrow());
    }

    @Test
    void theBuskersTunesAreEightToTwelveSecondsLongAndOnTheNoteBlock() {
        assertEquals(3, BuskerTunes.TUNES.size());
        for (BuskerTunes.Tune tune : BuskerTunes.TUNES) {
            assertEquals(tune.guitar().length(), tune.bass().length(), tune.toString());
            assertTrue(tune.ticks() >= 160 && tune.ticks() <= 240, tune + " takes " + tune.ticks() + " ticks");
            assertTrue((tune.guitar() + tune.bass()).matches("[a-y.]+"), tune.toString());
            assertNotEquals('.', tune.bass().charAt(0), "nothing is heard at first");
        }
    }
}
