package at.koopro.wizardsandbeasts.world.landscape;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class LandscapeDataTest {

    private static final Path VANILLA = Path.of("src/main/resources/data/minecraft");

    /** Older worlds name vanilla's settings, so nothing of ours may stand in for them. */
    @Test
    void vanillasOwnWorldgenFiles_areNotReplaced() {
        assertFalse(Files.exists(VANILLA.resolve("worldgen")));
        assertFalse(Files.exists(VANILLA.resolve("dimension")));
    }

    @Test
    void columnWithoutShare_leavesVanillasDensityAlone() {
        for (int y = -64; y < 320; y++) {
            assertEquals(0.123, CliffColumn.NONE.shape(y, 0.123));
            assertEquals(-0.123, CliffColumn.NONE.shape(y, -0.123));
        }
    }
}
