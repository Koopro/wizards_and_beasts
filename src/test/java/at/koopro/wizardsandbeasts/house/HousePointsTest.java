package at.koopro.wizardsandbeasts.house;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HousePointsTest {
    @Test
    void allowanceFollowsTheWorldAndDayAcrossReloads() {
        var player = UUID.randomUUID();
        var house = House.GRYFFINDOR;
        var world = HousePoints.CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();
        assertEquals(29, world.awardDaily(player, house, 3, 29));
        var json = HousePoints.CODEC.encodeStart(JsonOps.INSTANCE, world).getOrThrow();
        var restored = HousePoints.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(1, restored.awardDaily(player, house, 3, 10));
        assertEquals(0, restored.awardDaily(player, House.RAVENCLAW, 3, 5));
        assertEquals(30, restored.of(house));
        assertEquals(30, new HousePoints().awardDaily(player, house, 3, 35));
        assertEquals(30, restored.awardDaily(player, house, 4, 30));
        assertEquals(60, restored.of(house));
    }
}
