package at.koopro.wizardsandbeasts.resources;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ResourceOverlapTest {
    @Test
    void onlyReviewedFilesCanShadowGeneratedResources() throws IOException {
        var main = Path.of("src/main/resources");
        var generated = Path.of("src/generated/resources");
        try (var files = Files.walk(main)) {
            var collisions = files.filter(Files::isRegularFile).map(main::relativize)
                    .filter(path -> Files.isRegularFile(generated.resolve(path)))
                    .map(path -> path.toString().replace('\\', '/')).collect(Collectors.toSet());
            // Gradle merges English translations. The six other paths use hand-authored models
            // and item definitions in preference to the generic generated versions.
            String assets = "assets/wizards_and_beasts/";
            assertEquals(Set.of(
                    assets + "lang/en_us.json",
                    assets + "items/sneakoscope.json",
                    assets + "items/famous_wizard_card.json",
                    assets + "items/wand.json",
                    assets + "items/demiguise_hair.json",
                    assets + "items/brew.json",
                    assets + "models/block/wandmakers_bench.json"), collisions);
        }
    }
}
