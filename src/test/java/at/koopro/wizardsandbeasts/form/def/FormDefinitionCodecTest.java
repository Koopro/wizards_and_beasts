package at.koopro.wizardsandbeasts.form.def;

import at.koopro.wizardsandbeasts.form.constraint.FormConstraint;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormDefinitionCodecTest {

    private static final String RIG = """
            "rig": { "asset": "wolf", "variants": ["grey"], "clips": { "idle": "idle", "walk": "walk" } }""";
    private static final String BODY = """
            "body": { "width": 0.8, "height": 2.0, "eye": 1.8 }""";
    private static final String PROV = """
            "provenance": { "look": "film", "rules": "book" }""";

    private static DataResult<FormDefinition> parse(String json) {
        JsonElement element = JsonParser.parseString(json);
        return FormDefinition.CODEC.parse(JsonOps.INSTANCE, element);
    }

    private static String form(String... parts) {
        return "{ " + String.join(", ", parts) + " }";
    }

    @Test
    void minimalFormLoadsWithDefaults() {
        FormDefinition def = parse(form("\"kind\": \"condition\"", RIG, BODY, PROV)).getOrThrow();
        assertEquals(1.0f, def.body().scale());
        assertTrue(def.hideNametag());
        assertTrue(def.constraints().isEmpty());
        assertEquals(FormRig.FirstPerson.ARMS, def.rig().firstPerson());
        assertEquals("canon", def.provenance().tier());
        assertEquals("animation.wolf.walk", def.rig().clip("walk").orElseThrow());
    }

    @Test
    void constraintsParseCaseInsensitively() {
        FormDefinition def = parse(form("\"kind\": \"animagus\"", RIG, BODY, PROV,
                "\"constraints\": [\"no_item_use\", \"NO_SPELLCASTING\"]")).getOrThrow();
        assertTrue(def.constraintSet().denies(FormConstraint.NO_SPELLCASTING));
        assertTrue(def.constraintSet().denies(FormConstraint.NO_ITEM_USE));
    }

    @Test
    void unknownConstraintIsRefused() {
        assertTrue(parse(form("\"kind\": \"condition\"", RIG, BODY, PROV, "\"constraints\": [\"no_flying\"]"))
                .isError());
    }

    @Test
    void missingWalkClipIsRefused() {
        String rig = """
                "rig": { "asset": "wolf", "variants": ["grey"], "clips": { "idle": "idle" } }""";
        assertTrue(parse(form("\"kind\": \"condition\"", rig, BODY, PROV)).isError());
    }

    @Test
    void unknownRoleIsRefused() {
        String rig = """
                "rig": { "asset": "wolf", "variants": ["grey"],
                         "clips": { "idle": "idle", "walk": "walk", "dance": "dance" } }""";
        assertTrue(parse(form("\"kind\": \"condition\"", rig, BODY, PROV)).isError());
    }

    @Test
    void noVariantsIsRefused() {
        String rig = """
                "rig": { "asset": "wolf", "variants": [], "clips": { "idle": "idle", "walk": "walk" } }""";
        assertTrue(parse(form("\"kind\": \"condition\"", rig, BODY, PROV)).isError());
    }

    @Test
    void eyeAboveBoxIsRefused() {
        String body = """
                "body": { "width": 0.8, "height": 2.0, "eye": 2.5 }""";
        assertTrue(parse(form("\"kind\": \"condition\"", RIG, body, PROV)).isError());
    }

    @Test
    void shiftLegLongerThanThirtySecondsIsRefused() {
        String shift = """
                "shift": { "in": { "seconds": 40 }, "out": { "seconds": 2 } }""";
        assertTrue(parse(form("\"kind\": \"condition\"", RIG, BODY, PROV, shift)).isError());
    }

    @Test
    void shiftTicksRound() {
        String shift = """
                "shift": { "in": { "form_clip": "emerge", "seconds": 4.0, "freeze": true },
                           "out": { "seconds": 0.01 } }""";
        FormShift parsed = parse(form("\"kind\": \"condition\"", RIG, BODY, PROV, shift)).getOrThrow()
                .shift().orElseThrow();
        assertEquals(80, parsed.in().ticks());
        assertEquals(1, parsed.out().ticks());
        assertTrue(parsed.in().freeze());
    }

    @Test
    void variantFallsBackToDefault() {
        FormDefinition def = parse(form("\"kind\": \"condition\"", RIG, BODY, PROV)).getOrThrow();
        assertEquals("grey", def.rig().variantOrDefault("black"));
    }
}
