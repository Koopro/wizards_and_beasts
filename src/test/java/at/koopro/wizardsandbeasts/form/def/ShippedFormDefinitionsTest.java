package at.koopro.wizardsandbeasts.form.def;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every shipped {@code heritage_form} file loads, and every file it names exists: the geo model, the animation
 * file, a texture per variant, and each clip inside the animation file. A missing asset used to load silently
 * and draw nothing (twelve textures named by the old {@code FormRegistry} never existed).
 */
class ShippedFormDefinitionsTest {

    private static final Path DATA = Path.of("src", "main", "resources", "data", "wizards_and_beasts",
            FormDefinition.DIRECTORY);
    private static final Path ASSETS = Path.of("src", "main", "resources", "assets", "wizards_and_beasts");

    private static Map<String, FormDefinition> loadAll() throws IOException {
        Map<String, FormDefinition> forms = new LinkedHashMap<>();
        try (Stream<Path> files = Files.list(DATA)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                JsonElement json = JsonParser.parseString(Files.readString(file));
                FormDefinition def = FormDefinition.CODEC.parse(JsonOps.INSTANCE, json)
                        .getOrThrow(msg -> new AssertionError(file.getFileName() + ": " + msg));
                forms.put(file.getFileName().toString().replace(".json", ""), def);
            }
        }
        return forms;
    }

    @Test
    void everyShippedFormLoads() throws IOException {
        assertFalse(loadAll().isEmpty(), "no heritage_form files shipped");
    }

    @Test
    void everyReferencedAssetExists() throws IOException {
        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, FormDefinition> entry : loadAll().entrySet()) {
            FormRig rig = entry.getValue().rig();
            if (rig.vanilla().isPresent()) {
                continue; // Mojang's model, Mojang's textures: nothing of ours on disk.
            }
            Path geo = ASSETS.resolve("geckolib/models/entity/" + rig.asset() + ".geo.json");
            Path anim = ASSETS.resolve("geckolib/animations/entity/" + rig.asset() + ".animation.json");
            if (!Files.exists(geo)) missing.add(entry.getKey() + ": " + geo);
            for (String variant : rig.variants()) {
                Path tex = ASSETS.resolve("textures/entity/form/" + rig.asset() + "/" + variant + ".png");
                if (!Files.exists(tex)) missing.add(entry.getKey() + ": " + tex);
            }
            if (!Files.exists(anim)) {
                missing.add(entry.getKey() + ": " + anim);
                continue;
            }
            JsonObject clips = JsonParser.parseString(Files.readString(anim)).getAsJsonObject()
                    .getAsJsonObject("animations");
            for (Map.Entry<String, String> role : rig.clips().entrySet()) {
                String qualified = rig.qualify(role.getValue());
                if (!clips.has(qualified)) {
                    missing.add(entry.getKey() + ": role '" + role.getKey() + "' clip " + qualified);
                }
            }
            entry.getValue().shift().ifPresent(shift -> {
                shift.in().formClip().map(rig::qualify).filter(c -> !clips.has(c))
                        .ifPresent(c -> missing.add(entry.getKey() + ": shift-in clip " + c));
                shift.out().formClip().map(rig::qualify).filter(c -> !clips.has(c))
                        .ifPresent(c -> missing.add(entry.getKey() + ": shift-out clip " + c));
            });
        }
        assertTrue(missing.isEmpty(), "missing form assets:\n" + String.join("\n", missing));
    }
}
