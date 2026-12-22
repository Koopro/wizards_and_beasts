package at.koopro.wizardsandbeasts.map;

import at.koopro.wizardsandbeasts.map.chart.MapGlyph;
import at.koopro.wizardsandbeasts.map.chart.MapSheet;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapSurfaceSurveyorTest {

    @Test
    void aThickTrunkIsOneTree() {
        byte[] glyphs = new byte[MapSheet.CELLS];
        Arrays.fill(glyphs, MapGlyph.GROUND);
        for (int i : new int[]{4 * 16 + 4, 4 * 16 + 5, 5 * 16 + 4, 5 * 16 + 5}) {
            glyphs[i] = MapGlyph.PINE;
        }
        glyphs[4 * 16 + 9] = MapGlyph.TREE;
        MapSurfaceSurveyor.thinTrees(glyphs);
        int trees = 0;
        for (byte glyph : glyphs) {
            assertTrue(glyph == MapGlyph.GROUND || glyph == MapGlyph.PINE || glyph == MapGlyph.TREE);
            trees += glyph == MapGlyph.GROUND ? 0 : 1;
        }
        assertEquals(2, trees);
        assertEquals(MapGlyph.PINE, glyphs[4 * 16 + 4]);
        assertEquals(MapGlyph.TREE, glyphs[4 * 16 + 9], "the next tree keeps its own trunk");
    }
}
