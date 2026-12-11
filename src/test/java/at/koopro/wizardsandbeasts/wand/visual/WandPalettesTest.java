package at.koopro.wizardsandbeasts.wand.visual;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The armour-trim-style wand colouring: key greys to palette entries, and a wood's palette from its one colour. */
class WandPalettesTest {

    @Test
    void eachKeyGreyPicksItsOwnEntry() {
        for (int i = 0; i < WandPalettes.KEYS.length; i++) {
            assertEquals(i, WandPalettes.index(WandPalettes.KEYS[i]));
        }
        assertEquals(0, WandPalettes.index(0x00), "below the darkest key clamps");
        assertEquals(WandPalettes.KEYS.length - 1, WandPalettes.index(0xFF), "above the lightest key clamps");
    }

    @Test
    void mappingKeepsAlphaAndLeavesClearTexelsAlone() {
        int[] palette = {0x010101, 0x020202, 0x030303, 0x040404, 0x050505, 0x060606, 0x070707, 0x080808};
        assertEquals(0x80040404, WandPalettes.map(0x80707070, palette));
        assertEquals(0x00123456, WandPalettes.map(0x00123456, palette));
    }

    @Test
    void woodPaletteRunsDarkToLightAroundTheWoodsColour() {
        for (int wood : new int[] {0xA9784B, 0xD9D2C2, 0x2A2220, 0x7A2E2A, 0x5F7048, 0xEDE6D8}) {
            int[] palette = WandPalettes.wood(wood);
            assertEquals(WandPalettes.KEYS.length, palette.length);
            for (int i = 1; i < palette.length; i++) {
                assertTrue(luma(palette[i]) >= luma(palette[i - 1]),
                        Integer.toHexString(wood) + " entry " + i + " is darker than entry " + (i - 1));
            }
            int base = palette[WandPalettes.WOOD_BASE_INDEX];
            assertTrue(Math.abs(luma(base) - luma(wood)) < 12,
                    Integer.toHexString(wood) + ": base entry " + Integer.toHexString(base) + " strays from the wood");
            assertTrue(luma(palette[0]) < luma(wood) * 0.45f, Integer.toHexString(wood) + " has no real shadow");
        }
    }

    @Test
    void shadowsTurnRedderAndLightsYellower() {
        float[] base = WandPalettes.hsv(0xA9784B);
        int[] palette = WandPalettes.wood(0xA9784B);
        assertTrue(WandPalettes.hsv(palette[1])[0] < base[0], "shadow hue should move toward red");
        assertTrue(WandPalettes.hsv(palette[7])[0] > base[0], "light hue should move toward yellow");
    }

    @Test
    void snappingSharesSheetsBetweenNearColours() {
        assertEquals(WandPalettes.snap(0xA9784B), WandPalettes.snap(0xA67A44));
        assertEquals(0xA87848, WandPalettes.snap(0xA9784B));
    }

    @Test
    void hsvRoundTrips() {
        for (int rgb : new int[] {0x000000, 0xFFFFFF, 0xA9784B, 0x4A70C2, 0x45A877, 0xBD3D52}) {
            float[] hsv = WandPalettes.hsv(rgb);
            assertEquals(rgb, WandPalettes.rgb(hsv[0], hsv[1], hsv[2]));
        }
    }

    private static float luma(int rgb) {
        return 0.299f * ((rgb >> 16) & 0xFF) + 0.587f * ((rgb >> 8) & 0xFF) + 0.114f * (rgb & 0xFF);
    }
}
