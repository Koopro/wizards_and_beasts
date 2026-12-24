package at.koopro.wizardsandbeasts.settlement.road;

import at.koopro.wizardsandbeasts.location.LocationDefinition;
import at.koopro.wizardsandbeasts.market.MarketGood;
import at.koopro.wizardsandbeasts.settlement.npc.NpcRole;
import at.koopro.wizardsandbeasts.settlement.road.Road.Cell;
import at.koopro.wizardsandbeasts.settlement.road.Road.Land;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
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

/** Who is on the road, and what the travellers' files say of them. */
class TravellerDataTest {

    private static final long SEED = 8126471L;
    private static final String NS = "wizards_and_beasts:";
    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final Path DATA = RESOURCES.resolve("data/wizards_and_beasts");
    private static final Map<String, NpcRole> ROLES = new HashMap<>();
    private static final Map<String, LocationDefinition> LOCATIONS = new HashMap<>();
    private static JsonObject lang;

    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    @BeforeAll
    static void load() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        for (String role : Road.EVERYBODY) {
            ROLES.put(role, NpcRole.CODEC.parse(JsonOps.INSTANCE, read(DATA.resolve("npc_roles/" + role + ".json"))).getOrThrow());
        }
        try (Stream<Path> files = Files.list(DATA.resolve("locations"))) {
            for (Path file : files.toList()) {
                LOCATIONS.put(file.getFileName().toString().replace(".json", ""),
                        LocationDefinition.CODEC.parse(JsonOps.INSTANCE, read(file)).getOrThrow());
            }
        }
        lang = read(RESOURCES.resolve("assets/wizards_and_beasts/lang/en_us.json"));
    }

    // ---- who

    @Test
    void aboutEveryOtherSquareHasSomebodyAndTheSameWhenAskedAgain() {
        int out = 0;
        int asked = 0;
        Set<String> seen = new HashSet<>();
        for (int x = -10; x < 10; x++) {
            for (int z = -10; z < 10; z++) {
                for (long shift = 0; shift < 20; shift++) {
                    Cell cell = new Cell(x, z);
                    String role = Road.who(SEED, cell, shift, Land.WILD, true);
                    assertEquals(role, Road.who(SEED, cell, shift, Land.WILD, true), "asked twice, " + cell + " differs");
                    asked++;
                    if (role != null) {
                        out++;
                        seen.add(role);
                    }
                }
            }
        }
        assertTrue(out > 0.46 * asked && out < 0.54 * asked, out + " of " + asked + " squares have somebody");
        assertEquals(Set.copyOf(Road.EVERYBODY), seen);
    }

    @Test
    void aHermitIsMetInWildCountryAloneAndNobodyOnTheWater() {
        for (int x = 0; x < 60; x++) {
            for (long shift = 0; shift < 60; shift++) {
                Cell cell = new Cell(x, -x);
                assertNotEquals(Road.HERMIT, Road.who(SEED, cell, shift, Land.OPEN), cell + " in " + shift);
                assertEquals(null, Road.who(SEED, cell, shift, Land.WATER), cell + " in " + shift);
            }
        }
    }

    @Test
    void anEscapedManIsSeldomMetAndTakesNobodyElsesPlaceButTheOneHeIsIn() {
        int met = 0;
        int escaped = 0;
        for (int x = 0; x < 200; x++) {
            for (long shift = 0; shift < 60; shift++) {
                Cell cell = new Cell(x, 7 - x);
                String usual = Road.who(SEED, cell, shift, Land.WILD, false);
                assertEquals(Road.who(SEED, cell, shift, Land.WILD), usual);
                assertNotEquals(Road.ESCAPEE, usual, "out with Azkaban shut");
                assertNotEquals(Road.ESCAPEE, Road.who(SEED, cell, shift, Land.OPEN, true), "in the open");
                String now = Road.who(SEED, cell, shift, Land.WILD, true);
                assertEquals(usual == null, now == null, cell + " in " + shift);
                met += now == null ? 0 : 1;
                if (Road.ESCAPEE.equals(now)) {
                    escaped++;
                } else {
                    assertEquals(usual, now);
                }
            }
        }
        assertTrue(escaped * 14 > met && escaped * 10 < met, escaped + " of " + met);
    }

    @Test
    void neighboursShiftsAndWorldsHaveNothingInCommon() {
        int same = 0;
        for (int i = 0; i < 400; i++) {
            String here = Road.who(SEED, new Cell(i, 3), 5, Land.WILD);
            same += java.util.Objects.equals(here, Road.who(SEED, new Cell(i + 1, 3), 5, Land.WILD)) ? 1 : 0;
            same += java.util.Objects.equals(here, Road.who(SEED, new Cell(i, 3), 6, Land.WILD)) ? 1 : 0;
            same += java.util.Objects.equals(here, Road.who(SEED + 1, new Cell(i, 3), 5, Land.WILD)) ? 1 : 0;
        }
        // By chance alone: both empty a quarter of the time, the same person one time in twenty.
        assertTrue(same > 0.22 * 1200 && same < 0.38 * 1200, same + " of 1200 are alike");
    }

    @Test
    void squaresTileTheWorldAndNobodyWalksOutOfTheirs() {
        assertEquals(new Cell(0, 0), Cell.of(new BlockPos(0, 64, 511)));
        assertEquals(new Cell(-1, 1), Cell.of(new BlockPos(-1, 64, 512)));
        Cell cell = new Cell(-2, 3);
        assertEquals(cell, Cell.of(cell.middle()));
        BoundingBox walk = cell.within(new BoundingBox(-1032, 60, 1530, -1016, 66, 1546));
        for (int x : List.of(walk.minX(), walk.maxX())) {
            for (int z : List.of(walk.minZ(), walk.maxZ())) {
                assertEquals(cell, Cell.of(new BlockPos(x, 64, z)));
            }
        }
    }

    @Test
    void theWayIsTheOneACompassGives() {
        BlockPos here = new BlockPos(100, 70, -40);
        assertEquals(Road.Way.NEAR, Road.Way.from(here, here.offset(60, 0, 60)));
        assertEquals(Road.Way.NORTH, Road.Way.from(here, here.north(300)));
        assertEquals(Road.Way.EAST, Road.Way.from(here, here.east(300)));
        assertEquals(Road.Way.SOUTH, Road.Way.from(here, here.south(300)));
        assertEquals(Road.Way.WEST, Road.Way.from(here, here.west(300)));
        assertEquals(Road.Way.NORTH_EAST, Road.Way.from(here, here.offset(200, 0, -220)));
        assertEquals(Road.Way.SOUTH_WEST, Road.Way.from(here, here.offset(-200, 0, 220)));
        assertEquals(Road.Way.SOUTH_EAST, Road.Way.from(here, here.offset(200, 0, 220)));
        assertEquals(Road.Way.NORTH_WEST, Road.Way.from(here, here.offset(-200, 0, -220)));
    }

    // ---- what is kept

    @Test
    void theNextShiftRemembersNothingOfTheLast() {
        TravellerData data = new TravellerData();
        Cell cell = new Cell(1, 2);
        data.sell(cell, "quill", 2, 7);
        data.sell(cell, "quill", 1, 7);
        data.leave(cell, 7);
        assertEquals(3, data.sold(cell, "quill", 7));
        assertEquals(0, data.sold(new Cell(2, 1), "quill", 7));
        assertTrue(data.gone(cell, 7) && !data.gone(cell, 8));
        data.sell(cell, "quill", 1, 8);
        assertEquals(1, data.sold(cell, "quill", 8));
        assertFalse(data.gone(cell, 8));
    }

    @Test
    void aHermitWaitsSevenDaysAndAPageIsCopiedOnce() {
        TravellerRecord record = TravellerRecord.EMPTY;
        assertEquals(0, record.hermitWait(0));
        record = record.taught(10).sold(List.of(Identifier.parse(NS + "niffler"))).sold(List.of(Identifier.parse(NS + "kelpie")));
        assertEquals(7, record.hermitWait(10));
        assertEquals(1, record.hermitWait(16));
        assertEquals(0, record.hermitWait(17));
        assertEquals(2, record.copied().size());
        assertEquals(record, TravellerRecord.CODEC.parse(JsonOps.INSTANCE,
                TravellerRecord.CODEC.encodeStart(JsonOps.INSTANCE, record).getOrThrow()).getOrThrow());
    }

    @Test
    void aPlayerMeetsAnotherEscapedManAfterSevenDays() {
        TravellerRecord record = TravellerRecord.EMPTY;
        assertEquals(0, record.escapeeWait(3));
        record = record.taught(4).met(10);
        assertEquals(7, record.escapeeWait(10));
        assertEquals(1, record.escapeeWait(16));
        assertEquals(0, record.escapeeWait(17));
        assertEquals(4, record.sold(List.of()).hermitDay());
        assertEquals(10, record.taught(12).escapeeDay());
        assertEquals(record, TravellerRecord.CODEC.parse(JsonOps.INSTANCE,
                TravellerRecord.CODEC.encodeStart(JsonOps.INSTANCE, record).getOrThrow()).getOrThrow());
    }

    // ---- the files

    @Test
    void everybodyKeepsTheRoadAndEveryWordIsWritten() {
        LocationDefinition road = LOCATIONS.get("travellers");
        assertEquals(Road.EVERYBODY.stream().map(role -> NS + role).collect(Collectors.toSet()),
                road.presence().hostRoles().keySet());
        for (String role : Road.EVERYBODY) {
            assertEquals(NS + "travellers", ROLES.get(role).location().toString());
            assertFalse(ROLES.get(role).outfit().isEmpty(), role + " wears nothing over the skin");
            assertTrue(ROLES.get(role).greetings().size() >= 2 && ROLES.get(role).topics().size() >= 2, role);
            for (String part : List.of("rain.", "night.", "road.who.")) {
                assertTrue(lang.has("traveller.wizards_and_beasts." + part + role), part + role);
            }
        }
        for (String key : List.of("startled", "taken", "wait", "gone", "wants.food", "wants.cloak", "quote", "helped.chart",
                "helped.coins", "seen.title", "seen.body", "reward.title", "reward.paid", "reward.thanks")) {
            assertTrue(lang.has(Escapee.KEY + key), key);
        }
        for (int i = 0; i < TravellerTalk.GUILTS; i++) {
            assertTrue(lang.has(Escapee.KEY + "guilt." + i), "guilt " + i);
        }
        for (Road.Way way : Road.Way.values()) {
            assertTrue(lang.has("traveller.wizards_and_beasts.road.way." + way.id()), way.id());
        }
        for (TravellerServices.HermitNotes.Wish wish : TravellerServices.HermitNotes.WISHES) {
            assertTrue(lang.has("traveller.wizards_and_beasts.hermit.wants." + wish.id()), wish.id());
            assertTrue(lang.has("traveller.wizards_and_beasts.hermit.quote." + wish.id()), wish.id());
        }
        road.services().forEach(offer -> assertEquals(1, offer.desks().size(), offer.toString()));
    }

    @Test
    void thePedlarHasSixThingsAShiftOutOfAWidePool() {
        NpcRole.Shop shop = ROLES.get(Road.PEDLAR).shop().orElseThrow();
        assertEquals(sold(Road.PEDLAR).keySet(), shop.goods().keySet(), "his pack and his counter differ");
        assertTrue(shop.goods().size() >= 4 * TravellerPack.WARES);
        Set<String> seen = new HashSet<>();
        for (long shift = 0; shift < 300; shift++) {
            List<String> wares = TravellerPack.wares(SEED, new Cell(4, 4), shift, shop);
            assertEquals(TravellerPack.WARES, new HashSet<>(wares).size(), wares.toString());
            assertEquals(wares, TravellerPack.wares(SEED, new Cell(4, 4), shift, shop));
            seen.addAll(wares);
        }
        assertEquals(shop.goods().keySet(), seen, "some wares never turn up");
    }

    private static Map<String, MarketGood> sold(String role) {
        return LOCATIONS.get("travellers").market().orElseThrow().sells().stream()
                .filter(good -> good.desks().contains(NS + role)).collect(Collectors.toMap(MarketGood::id, good -> good));
    }

    private static String identity(MarketGood good) {
        return good.item().map(Identifier::toString).orElse("") + "#" + good.brew().orElse("");
    }

    /** What a shop sells costs a tenth more on the road, and what a shop buys brings less there. */
    @Test
    void theRoadIsDearerThanAnyShopAndPaysLess() {
        Map<String, Long> ask = new HashMap<>();
        Map<String, Long> bid = new HashMap<>();
        LOCATIONS.forEach((id, place) -> {
            if (!id.equals("travellers")) {
                place.market().ifPresent(market -> {
                    market.sells().forEach(good -> ask.merge(identity(good), good.priceKnuts(), Math::min));
                    market.buys().stream().filter(good -> good.item().isPresent())
                            .forEach(good -> bid.merge(identity(good), good.priceKnuts(), Math::max));
                });
            }
        });
        var road = LOCATIONS.get("travellers").market().orElseThrow();
        int finds = 0;
        for (MarketGood good : road.sells()) {
            Long shop = ask.get(identity(good));
            if (shop == null) {
                finds++;
            } else {
                assertTrue(good.priceKnuts() * 10 >= shop * 11, good.id() + " costs " + good.priceKnuts() + ", in the shop " + shop);
            }
        }
        assertEquals(3, finds, "odd finds are what no shop has");
        for (MarketGood good : road.buys()) {
            assertTrue(good.priceKnuts() < bid.get(identity(good)), good.id() + " brings more on the road than in any shop");
        }
        var bank = LOCATIONS.get("gringotts").services().stream().filter(o -> o.service().getPath().equals("curse_breaking")).findFirst().orElseThrow();
        var own = LOCATIONS.get("travellers").services().stream().filter(o -> o.service().getPath().equals("curse_breaking")).findFirst().orElseThrow();
        assertTrue(own.feeFor(0) > bank.feeFor(0) && own.rateFor(0) > bank.rateFor(0), "curse-breaking is cheaper than at the bank");
    }

    @Test
    void theSitesOnTheChartsExist() {
        for (String site : TravellerServices.SiteChart.SITES) {
            assertTrue(Files.exists(DATA.resolve("treasure_sites/" + site + ".json")), site);
        }
    }
}
