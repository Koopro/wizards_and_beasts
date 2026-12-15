package at.koopro.wizardsandbeasts.brew.process;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BrewSyncLimitsTest {
    @Test
    void reloadRejectsMoreAdditionsThanTheTooltipCanEncode() {
        var procedure = new JsonObject();
        procedure.addProperty("grade", 1);
        procedure.addProperty("brew", "example");
        var steps = new JsonArray();
        procedure.add("steps", steps);
        var add = new JsonObject();
        add.addProperty("add", "minecraft:apple");
        for (int i = 0; i < BrewProcedure.MAX_ADDITIONS; i++) steps.add(add);
        assertTrue(BrewProcedure.CODEC.parse(JsonOps.INSTANCE, procedure).isSuccess());
        steps.add(add);
        assertFalse(BrewProcedure.CODEC.parse(JsonOps.INSTANCE, procedure).isSuccess());
    }
}
