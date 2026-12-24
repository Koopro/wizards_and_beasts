package at.koopro.wizardsandbeasts.travel.knightbus;

import at.koopro.wizardsandbeasts.location.LocationDefinition;
import at.koopro.wizardsandbeasts.location.LocationServices;
import at.koopro.wizardsandbeasts.settlement.npc.NpcRole;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Knight Bus's fares, its pass and its files. */
class KnightBusDataTest {

    private static final Path RESOURCES = Path.of("src", "main", "resources");
    private static final String KEY = "knight_bus.wizards_and_beasts.";
    private static JsonObject lang;

    @BeforeAll
    static void load() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        lang = read("assets/wizards_and_beasts/lang/en_us.json");
    }

    private static JsonObject read(String file) throws IOException {
        return JsonParser.parseString(Files.readString(RESOURCES.resolve(file))).getAsJsonObject();
    }

    @Test
    void theFaresAreStanShunpikes() {
        assertEquals(List.of(319L, 377L, 435L), List.of(BusFare.values()).stream().map(BusFare::knuts).toList(),
                "eleven, thirteen and fifteen Sickles");
        assertEquals(BusFare.CHOCOLATE, BusFare.SEAT.next());
        assertEquals(BusFare.SEAT, BusFare.BED.next(), "the ticket does not turn round");
    }

    @Test
    void fiveMinutesBetweenTwoRides() {
        assertEquals(0, BusPass.EMPTY.restLeft(0));
        BusPass rode = BusPass.EMPTY.rode(1000);
        assertEquals(6000, rode.restLeft(1000));
        assertEquals(1, rode.restLeft(6999));
        assertEquals(0, rode.restLeft(7000));
        assertEquals(0, rode.restLeft(10), "a clock set back keeps somebody off the bus");
    }

    @Test
    void thePassKeepsItsStops() {
        BusPass pass = BusPass.EMPTY.been(BusStop.HOGSMEADE, new BlockPos(1, 64, 2)).been(BusStop.HOGSMEADE, new BlockPos(5, 64, 6)).rode(77);
        var json = BusPass.CODEC.encodeStart(JsonOps.INSTANCE, pass).getOrThrow();
        assertEquals(pass, BusPass.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
        assertEquals(new BlockPos(5, 64, 6), pass.stops().get("hogsmeade"), "the last one seen counts");
    }

    @Test
    void theBoardHasTheTicketAndEveryStopAndTheConductorKeepsIt() throws IOException {
        LocationDefinition bus = LocationDefinition.CODEC.parse(JsonOps.INSTANCE,
                read("data/wizards_and_beasts/locations/knight_bus.json")).getOrThrow();
        List<Identifier> offered = bus.services().stream().map(offer -> offer.service()).toList();
        assertEquals(1 + BusStop.values().length, offered.size());
        for (BusStop stop : BusStop.values()) {
            assertTrue(offered.contains(Identifier.parse("wizards_and_beasts:bus_" + stop.id())), stop + " is not on the board");
        }
        for (Identifier service : offered) {
            assertNotNull(LocationServices.get(service), service + " does nothing");
            assertTrue(lang.has("location.wizards_and_beasts.service." + service.getPath()), service + " has no name");
        }
        NpcRole conductor = NpcRole.CODEC.parse(JsonOps.INSTANCE,
                read("data/wizards_and_beasts/npc_roles/traveller_conductor.json")).getOrThrow();
        assertEquals(KnightBus.LOCATION, conductor.location());
        for (BusFare fare : BusFare.values()) {
            assertTrue(lang.has(KEY + "fare." + fare.id()), fare + " is not explained");
        }
    }

    @Test
    void everyStopThatIsAPlaceIsInTheWorld() {
        for (BusStop stop : BusStop.values()) {
            if (stop.structure() != null) {
                assertTrue(Files.exists(RESOURCES.resolve("data/wizards_and_beasts/worldgen/structure/"
                        + stop.structure().identifier().getPath() + ".json")), stop + " is no structure");
            }
        }
    }

    @Test
    void everyReasonItGivesIsWritten() throws IOException {
        String code = Files.readString(Path.of("src/main/java/at/koopro/wizardsandbeasts/travel/knightbus/KnightBus.java"));
        var reasons = java.util.regex.Pattern.compile("why\\(\"([a-z]+)\"").matcher(code);
        int found = 0;
        while (reasons.find()) {
            found++;
            assertTrue(lang.has(KEY + "refuse." + reasons.group(1)), "no words for " + reasons.group(1));
        }
        assertTrue(found > 10, "found only " + found);
    }
}
