package at.koopro.wizardsandbeasts.client.map;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.map.ink.CountryPainter;
import at.koopro.wizardsandbeasts.client.map.ink.CountrySource;
import at.koopro.wizardsandbeasts.client.map.ink.DetailPainter;
import at.koopro.wizardsandbeasts.client.map.ink.InkPage;
import at.koopro.wizardsandbeasts.map.chart.MapSheetBook;
import at.koopro.wizardsandbeasts.map.chart.MapStorey;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The drawing, cut into square textures that are painted once and then only moved about.
 *
 * <p>Drawing every line of a wood each frame would be thousands of quads; a page is one. A page is painted again when
 * a sheet under it arrives or changes, a few a frame, so a map that is still loading fills in instead of stopping the
 * game.
 */
final class MapPages {

    /** Pages painted a frame. One takes two to three milliseconds. */
    private static final int PAINT_PER_FRAME = 3;
    /** Pages kept: the largest sheet shows some sixty, and the last distances looked at stay ready. */
    private static final int MAX_PAGES = 240;
    /** Blocks around a page whose sheets still show on it: smoothed heights reach furthest. */
    private static final int REACH = 14;

    private record Key(int zoom, MapStorey storey, int x, int z) {
    }

    private static final class Page {
        private final Identifier id;
        private final DynamicTexture texture;
        private boolean stale = true;
        private boolean painted;
        private int version;

        private Page(Identifier id, DynamicTexture texture) {
            this.id = id;
            this.texture = texture;
        }
    }

    private static final Map<Key, Page> PAGES = new LinkedHashMap<>(64, 0.75F, true);
    private static int counter;
    /** Goes up whenever anything on the country view changes: it arrives in pieces too large to track one by one. */
    private static int countryVersion;

    private MapPages() {
    }

    static void sheetChanged(long key) {
        int x0 = (MapSheetBook.keyX(key) << 4) - REACH;
        int z0 = (MapSheetBook.keyZ(key) << 4) - REACH;
        int span = 16 + 2 * REACH;
        for (Map.Entry<Key, Page> entry : PAGES.entrySet()) {
            Key page = entry.getKey();
            if (page.zoom() >= MapView.COUNTRY) {
                continue;
            }
            int blocks = InkPage.SIZE / (page.zoom() == 0 ? 4 : 2);
            int px = page.x() * blocks;
            int pz = page.z() * blocks;
            if (px < x0 + span && px + blocks > x0 && pz < z0 + span && pz + blocks > z0) {
                entry.getValue().stale = true;
            }
        }
    }

    static void countryChanged() {
        countryVersion++;
    }

    static void clear() {
        for (Page page : PAGES.values()) {
            Minecraft.getInstance().getTextureManager().release(page.id);
        }
        PAGES.clear();
    }

    /** Draws the part of the drawing the reader is looking at. The caller has clipped to the page. */
    static void draw(GuiGraphics g, MapView view, MapStorey storey, List<CountrySource.Place> places) {
        int left = view.originX();
        int top = view.originY();
        int budget = PAINT_PER_FRAME;
        for (int pz = Math.floorDiv(top, InkPage.SIZE); pz * InkPage.SIZE < top + view.h(); pz++) {
            for (int px = Math.floorDiv(left, InkPage.SIZE); px * InkPage.SIZE < left + view.w(); px++) {
                Key key = new Key(view.zoom(), view.isCountry() ? MapStorey.GROUND : storey, px, pz);
                Page page = PAGES.get(key);
                if (page == null) {
                    page = create();
                    PAGES.put(key, page);
                }
                if (view.isCountry() && page.version != countryVersion) {
                    page.stale = true;
                }
                if (page.stale && budget > 0) {
                    budget--;
                    paint(page, view, key, places);
                }
                if (page.painted) {
                    g.blit(RenderPipelines.GUI_TEXTURED, page.id, view.x() + px * InkPage.SIZE - left,
                            view.y() + pz * InkPage.SIZE - top, 0, 0, InkPage.SIZE, InkPage.SIZE, InkPage.SIZE,
                            InkPage.SIZE);
                }
            }
        }
        Iterator<Page> oldest = PAGES.values().iterator();
        while (PAGES.size() > MAX_PAGES) {
            Page page = oldest.next();
            oldest.remove();
            Minecraft.getInstance().getTextureManager().release(page.id);
        }
    }

    private static Page create() {
        Identifier id = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "dynamic/marauders_map/" + counter++);
        DynamicTexture texture = new DynamicTexture(() -> "marauders map page",
                new NativeImage(InkPage.SIZE, InkPage.SIZE, true));
        Minecraft.getInstance().getTextureManager().register(id, texture);
        return new Page(id, texture);
    }

    private static void paint(Page page, MapView view, Key key, List<CountrySource.Place> places) {
        InkPage ink = view.isCountry()
                ? CountryPainter.paint(ClientMapAtlas.country(places), view.chunkScale(), key.x(), key.z())
                : DetailPainter.paint(ClientMapAtlas.DETAIL, key.storey(), (int) view.scale(), key.x(), key.z());
        NativeImage image = page.texture.getPixels();
        page.stale = false;
        page.version = countryVersion;
        if (image == null) {
            return;
        }
        int[] pixels = ink.pixels();
        for (int i = 0; i < pixels.length; i++) {
            image.setPixel(i % InkPage.SIZE, i / InkPage.SIZE, pixels[i]);
        }
        page.texture.upload();
        page.painted = true;
    }
}
