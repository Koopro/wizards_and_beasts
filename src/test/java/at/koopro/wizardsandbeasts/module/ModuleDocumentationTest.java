package at.koopro.wizardsandbeasts.module;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ModuleDocumentationTest {
    @Test
    void knownIssuesListsEveryPreviewAndDisabledModuleOnce() throws IOException {
        String issues = Files.readString(Path.of("documentation/KNOWN_ISSUES.md"));
        for (ModuleState state : new ModuleState[]{ModuleState.PREVIEW, ModuleState.DISABLED}) {
            String heading = state == ModuleState.PREVIEW ? "## 2." : "## 3.";
            String section = issues.substring(issues.indexOf(heading)).split("\n## ", 2)[0];
            var documented = section.lines().filter(line -> line.startsWith("| `"))
                    .map(line -> line.split("`")[1]).sorted().toList();
            var expected = Arrays.stream(Module.values()).filter(m -> ModuleDefaults.shipped(m) == state)
                    .map(Module::name).sorted().toList();
            assertEquals(expected, documented, state.name());
        }
    }
}
