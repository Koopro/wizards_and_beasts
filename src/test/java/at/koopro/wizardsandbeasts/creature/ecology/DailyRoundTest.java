package at.koopro.wizardsandbeasts.creature.ecology;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static at.koopro.wizardsandbeasts.creature.ecology.EcologyCapability.HERD;
import static at.koopro.wizardsandbeasts.creature.ecology.EcologyCapability.RANGING;
import static at.koopro.wizardsandbeasts.creature.ecology.EcologyCapability.TERRITORIAL;
import static at.koopro.wizardsandbeasts.creature.ecology.EcologyCapability.WEATHER_SHY;
import static at.koopro.wizardsandbeasts.creature.ecology.EcologyIntent.NONE;
import static at.koopro.wizardsandbeasts.creature.ecology.EcologyIntent.REGROUP;
import static at.koopro.wizardsandbeasts.creature.ecology.EcologyIntent.RETURN_HOME;
import static at.koopro.wizardsandbeasts.creature.ecology.EcologyIntent.SHELTER_FROM_WEATHER;
import static at.koopro.wizardsandbeasts.creature.ecology.EcologyIntent.WANDER;
import static at.koopro.wizardsandbeasts.creature.ecology.EcologyScenario.creature;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DailyRoundTest {

    private static final Vec3 HOME = new Vec3(1000.5, 70, -2000.5);
    private static final long SEED = 4711L;

    @Test
    void aHerdFromOneMeadowGoesTheSameWay() {
        Vec3 beside = HOME.add(7, 1, -5);
        for (long part = 0; part < 60; part++) {
            assertEquals(DailyRound.offset(SEED, HOME, part, 0), DailyRound.offset(SEED, beside, part, 0));
        }
    }

    @Test
    void neverFarAndAlwaysBackForTheNight() {
        for (long part = 0; part < 600; part++) {
            assertTrue(DailyRound.offset(SEED, HOME, part, 0).horizontalDistance() < 50, "part " + part);
        }
        for (long day = 0; day < 20; day += 2) {
            Vec3 bed = DailyRound.offset(SEED, HOME, day * 6 + 4, 0);
            assertEquals(bed, DailyRound.offset(SEED, HOME, day * 6 + 3, 0));
            assertEquals(bed, DailyRound.offset(SEED, HOME, day * 6 + 5, 0));
            assertEquals(bed, DailyRound.offset(SEED, HOME, (day + 1) * 6 + 5, 0), "two nights on one ground");
            assertTrue(bed.distanceTo(DailyRound.offset(SEED, HOME, (day + 2) * 6 + 4, 0)) > 20, "and then on");
        }
    }

    @Test
    void theDayHasGroundsOfItsOwn() {
        int apart = 0;
        for (long day = 0; day < 40; day++) {
            Vec3 bed = DailyRound.offset(SEED, HOME, day * 6 + 4, 0);
            assertTrue(DailyRound.offset(SEED, HOME, day * 6, 0).distanceTo(bed) >= 10);
            if (DailyRound.offset(SEED, HOME, day * 6, 0).distanceTo(DailyRound.offset(SEED, HOME, day * 6 + 2, 0))
                    > DailyRound.STRAY) {
                apart++;
            }
        }
        assertTrue(apart > 15, "morning and afternoon are hardly ever apart: " + apart + " of 40");
    }

    @Test
    void fourTurnsAreFourPlaces() {
        Set<Vec3> places = new HashSet<>();
        for (int turn = 0; turn < 4; turn++) {
            places.add(DailyRound.offset(SEED, HOME, 2, turn));
        }
        assertEquals(4, places.size());
    }

    @Test
    void itGoesWhenItIsFarAndStaysWhenItIsThere() {
        creature(RANGING).groundAt(30).decides(WANDER);
        creature(RANGING).groundAt(DailyRound.STRAY - 1).decides(NONE);
        assertTrue(creature(RANGING).groundAt(DailyRound.STRAY - 1).sustains(WANDER), "on its way it goes all the way");
        assertFalse(creature(RANGING).groundAt(DailyRound.ARRIVED - 1).sustains(WANDER));
        creature(RANGING).bonded().groundAt(30).decides(NONE);
        creature(HERD).groundAt(30).decides(NONE);
    }

    @Test
    void theHerdComesBeforeTheWay() {
        creature(RANGING, HERD).groundAt(30).kinCentredAt(20).decides(REGROUP);
    }

    @Test
    void itsGroundsAreItsTerritory() {
        creature(TERRITORIAL).awayFromHome(40).decides(RETURN_HOME);
        creature(TERRITORIAL, RANGING).awayFromHome(40).groundAt(3).decides(NONE);
    }

    @Test
    void aWeatherShyCreatureGoesInBeforeTheRain() {
        creature(WEATHER_SHY).underOpenSky().rainSoon().decides(SHELTER_FROM_WEATHER);
        creature(WEATHER_SHY).underCover().rainSoon().decides(NONE);
        creature(HERD).underOpenSky().rainSoon().decides(NONE);
    }
}
