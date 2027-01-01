package at.koopro.wizardsandbeasts.artefact.staircase;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Feet find the same height on a flight that turns as on the blocks it is made of. */
class FlightTest {

    private static Flight flight(boolean rises) {
        return new Flight(Direction.NORTH, 5, rises, -1, 1, List.of());
    }

    @Test
    void risingStepsCarryAsTheBlocksDo() {
        Flight flight = flight(true);
        // the first stair: its lower half, seen from the landing, is half a block up, its back a whole one
        assertEquals(0.5, flight.surface(1.55 - 0.3 + 0.01));
        assertEquals(1.0, flight.surface(2.1));
        // a foot already on the next step lifts one onto it
        assertEquals(1.5, flight.surface(2.3));
        assertEquals(5.0, flight.surface(6.4));
    }

    @Test
    void fallingStepsLeadDown() {
        Flight flight = flight(false);
        assertEquals(0.0, flight.surface(1.6));
        assertEquals(-5.0 + 0.5, flight.surface(6.9) , 1.0E-9);
    }

    @Test
    void neverMoreThanHalfAStepAtATime() {
        for (boolean rises : new boolean[] {true, false}) {
            Flight flight = flight(rises);
            for (double along = 1.3; along < 7; along += 0.05) {
                assertTrue(Math.abs(flight.surface(along) - flight.surface(along + 0.05)) <= 0.5001, rises + " at " + along);
            }
        }
    }

    @Test
    void aTurnIsTheTurnOfTheBlocks() {
        Flight flight = flight(true);
        assertEquals(Direction.EAST, flight.turned(1).toward());
        assertEquals(Direction.WEST, flight.turned(-1).toward());
        assertEquals(Direction.SOUTH, flight.turned(2).toward());
        Vec3 north = new Vec3(0.5, 1, -4);
        Vec3 east = Flight.turn(north, Math.PI / 2);
        assertEquals(4, east.x, 1.0E-9);
        assertEquals(0.5, east.z, 1.0E-9);
        assertEquals(flight.along(north), flight.turned(1).along(east), 1.0E-9);
        assertEquals(flight.across(north), flight.turned(1).across(east), 1.0E-9);
    }

    @Test
    void railsHoldWhoeverIsOnIt() {
        Flight flight = flight(true);
        assertEquals(1.2, flight.between(1.6), 1.0E-9);
        assertTrue(flight.covers(3, 1.7));
        assertFalse(flight.covers(3, 2.0));
        assertFalse(flight.covers(0.5, 0));
    }
}
