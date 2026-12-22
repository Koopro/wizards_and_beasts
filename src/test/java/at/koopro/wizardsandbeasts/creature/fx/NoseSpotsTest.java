package at.koopro.wizardsandbeasts.creature.fx;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What a creature breathes out rises from its drawn nose: the reach rule, and that every such rig has the bone. */
class NoseSpotsTest {

    private static final Path DEFS = Path.of("src/main/resources/data/wizards_and_beasts/creatures");
    private static final Path RIGS = Path.of("src/main/resources/assets/wizards_and_beasts/geckolib/models/entity");

    @Test
    void aLongNeckIsWithinReachAndAScreenIsNot() {
        assertTrue(NoseSpots.withinReach(new Vec3(0, 4, 8.7), 2.7f, 2.9f), "a dragon's outstretched neck");
        assertFalse(NoseSpots.withinReach(new Vec3(120, 80, 0), 2.7f, 2.9f), "a creature drawn in a screen");
    }

    @Test
    void aSpotOutlastsALongFrameButNotACreatureOutOfSight() {
        assertTrue(NoseSpots.fresh(100, 101));
        assertTrue(NoseSpots.fresh(100, 110), "the last tick the client catches up in one frame");
        assertFalse(NoseSpots.fresh(100, 111), "not drawn since");
    }

    @Test
    void everyCreatureThatBreathesFromTheHeadHasNostrils() throws IOException {
        List<String> problems = new ArrayList<>();
        int breathers = 0;
        try (Stream<Path> files = Files.list(DEFS)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                JsonObject def = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                if (!def.has("fx")) {
                    continue;
                }
                CreatureFx fx = CreatureFx.CODEC.parse(JsonOps.INSTANCE, def.get("fx")).getOrThrow();
                if (fx.emitters().stream().noneMatch(e -> e.where().equals("head"))) {
                    continue;
                }
                breathers++;
                String id = file.getFileName().toString().replace(".json", "");
                Path rig = RIGS.resolve(id + ".geo.json");
                if (!Files.exists(rig)) {
                    problems.add(id + ": no rig " + rig);
                } else if (!hasNostrils(rig)) {
                    problems.add(id + ": no bone '" + NoseSpots.BONE + "' under 'head'");
                }
            }
        }
        assertTrue(breathers >= 10, "only " + breathers + " creatures breathe from the head");
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    private static boolean hasNostrils(Path rig) throws IOException {
        JsonObject geometry = JsonParser.parseString(Files.readString(rig)).getAsJsonObject()
                .getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        for (JsonElement element : geometry.getAsJsonArray("bones")) {
            JsonObject bone = element.getAsJsonObject();
            if (bone.get("name").getAsString().equals(NoseSpots.BONE)) {
                return bone.has("parent") && bone.get("parent").getAsString().equals("head");
            }
        }
        return false;
    }
}
