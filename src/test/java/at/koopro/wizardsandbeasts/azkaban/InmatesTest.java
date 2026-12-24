package at.koopro.wizardsandbeasts.azkaban;

import at.koopro.wizardsandbeasts.azkaban.data.AzkabanWorldData;
import at.koopro.wizardsandbeasts.azkaban.inmate.InmateRecord;
import at.koopro.wizardsandbeasts.azkaban.inmate.Inmates;
import at.koopro.wizardsandbeasts.azkaban.prison.SentenceRules;
import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.AzkabanBlueprint;
import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.Canvas;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Who sits in Azkaban's cells, and that what they say of the place is so. */
class InmatesTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static List<Integer> levels(long seed) {
        return AzkabanBlueprint.draw(seed).cells().stream().map(AzkabanBlueprint.Cell::level).toList();
    }

    @Test
    void theLowerCellsHoldNewAndOldAndOneDeathEaterSitsHighUp() {
        for (long seed = 0; seed < 12; seed++) {
            List<Integer> levels = levels(seed);
            Map<Integer, String> who = Inmates.draw(seed, levels);
            assertEquals(who, Inmates.draw(seed, levels), "drawn twice, the prison differs");
            long low = levels.stream().filter(level -> SentenceRules.suits(false, level)).count();
            long mad = who.values().stream().filter(Inmates.MAD::equals).count();
            assertEquals(1, mad, "Death Eaters in " + who);
            assertEquals(Math.ceilDiv((int) low, 3), who.size() - 1, "of " + low + " lower cells");
            assertTrue(who.values().containsAll(Inmates.EVERYBODY), who.toString());
            who.forEach((cell, role) -> assertTrue(SentenceRules.suits(role.equals(Inmates.MAD), levels.get(cell)),
                    role + " on level " + levels.get(cell)));
        }
        assertNotEquals(Inmates.draw(1L, levels(1L)), Inmates.draw(2L, levels(1L)));
        assertEquals(Map.of(), Inmates.draw(1L, List.of()));
    }

    @Test
    void aboutOneInThreeIsInnocentAndNoStoryGivesItAway() {
        int innocent = 0;
        int[] stories = new int[Inmates.STORIES];
        int[] innocentOf = new int[Inmates.STORIES];
        for (int cell = 0; cell < 60; cell++) {
            for (long week = 0; week < 200; week++) {
                int story = Inmates.story(7L, cell, week);
                boolean true_ = Inmates.innocent(7L, cell, week);
                assertEquals(true_, Inmates.innocent(7L, cell, week));
                stories[story]++;
                innocentOf[story] += true_ ? 1 : 0;
                innocent += true_ ? 1 : 0;
            }
        }
        assertTrue(innocent > 0.31 * 12000 && innocent < 0.36 * 12000, innocent + " of 12000 are innocent");
        for (int story = 0; story < Inmates.STORIES; story++) {
            double share = innocentOf[story] / (double) stories[story];
            assertTrue(share > 0.28 && share < 0.39, "story " + story + " is true in " + share);
        }
    }

    @Test
    void aWeekIsFourteenShiftsAndAPardonLastsNoLonger() {
        assertEquals(0, Inmates.week(13));
        assertEquals(1, Inmates.week(14));
        AzkabanWorldData data = new AzkabanWorldData();
        data.pardon(3, 0, 6);
        assertFalse(data.pardoned(3, 5) || data.pardoned(4, 6));
        assertTrue(data.pardoned(3, 6) && data.pardoned(3, 13));
        assertFalse(data.pardoned(3, 14));
        data.pardon(5, 0, 14); // handed in in the week's last shift: somebody else sits there tomorrow
        assertFalse(data.pardoned(5, 14));
    }

    @Test
    void theChestsAreWhereTheOldPrisonerSaysTheyAre() {
        for (long seed = 0; seed < 8; seed++) {
            AzkabanBlueprint drawing = AzkabanBlueprint.draw(seed);
            Set<String> rooms = drawing.chestRooms().stream().map(AzkabanBlueprint.ChestRoom::room).collect(Collectors.toSet());
            assertEquals(Set.of("laboratory", "sailors_goods", "ritual"), rooms);
            int below = 0;
            Set<String> found = new HashSet<>();
            for (int x = Canvas.MIN; x <= Canvas.MAX; x++) {
                for (int z = Canvas.MIN; z <= Canvas.MAX; z++) {
                    for (int y = Canvas.MIN_Y; y < 1; y++) {
                        if (drawing.canvas().lootAt(x, y, z) != null) {
                            below++;
                            found.add((x - 4) / 9 - 1 + "," + ((z - 4) / 9 - 1));
                        }
                    }
                }
            }
            assertEquals(drawing.chestRooms().size(), below);
            assertEquals(found, drawing.chestRooms().stream().map(room -> room.east() + "," + room.south())
                    .collect(Collectors.toSet()));
        }
    }

    @Test
    void whatAPlayerDidWithThemIsKept() {
        InmateRecord record = InmateRecord.EMPTY.carrying(new InmateRecord.Petition(4, 9)).told(12).withWhispered(true);
        for (long id = 0; id < 40; id++) {
            record = record.heardOf(id);
        }
        assertEquals(32, record.betrayed().size());
        assertTrue(record.betrayed().contains(39L));
        assertEquals(record, InmateRecord.CODEC.parse(JsonOps.INSTANCE,
                InmateRecord.CODEC.encodeStart(JsonOps.INSTANCE, record).getOrThrow()).getOrThrow());
        assertEquals(Optional.empty(), record.handedIn().petition());
        assertEquals(9, record.handedIn().petitionWeek());
    }

    @Test
    void everyWordIsWritten() throws Exception {
        JsonObject lang = JsonParser.parseString(Files.readString(
                Path.of("src/main/resources/assets/wizards_and_beasts/lang/en_us.json"))).getAsJsonObject();
        String key = "inmate.wizards_and_beasts.";
        for (int story = 0; story < Inmates.STORIES; story++) {
            assertTrue(lang.has(key + "story." + story));
        }
        for (Inmates.Truth truth : Inmates.Truth.values()) {
            assertTrue(lang.has(key + "truth." + truth.name().toLowerCase(java.util.Locale.ROOT)), truth.name());
        }
        for (String role : Inmates.EVERYBODY) {
            assertTrue(lang.has(key + "struck." + role), role);
            assertTrue(Files.exists(Path.of("src/main/resources/assets/wizards_and_beasts/textures/entity/settlement_npc/"
                    + role + "_0.png")), role);
        }
        for (AzkabanBlueprint.ChestRoom room : AzkabanBlueprint.draw(1L).chestRooms()) {
            assertTrue(lang.has(key + "room." + room.room()), room.room());
        }
        assertEquals(Collections.emptySet(), Inmates.EVERYBODY.stream().filter(role -> !Files.exists(Path.of(
                "src/main/resources/data/wizards_and_beasts/npc_roles/" + role + ".json"))).collect(Collectors.toSet()));
    }
}
