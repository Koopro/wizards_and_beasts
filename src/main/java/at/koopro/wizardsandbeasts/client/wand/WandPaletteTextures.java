package at.koopro.wizardsandbeasts.client.wand;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.wand.visual.WandPalettes;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The wand's armour-trim-style textures: a sheet of key greys coloured through a palette ({@link WandPalettes}).
 *
 * <p>Vanilla does this for armour trims with a {@code paletted_permutations} atlas source, which only feeds atlases.
 * The wand is drawn by GeckoLib straight from its own texture files, so the coloured sheet is built here instead:
 * once per (sheet, palette), on first use, as a {@link DynamicTexture} under a generated id, and kept until it falls
 * out of the cache or the resource packs change. Building one is a 128 &times; 128 pixel walk.
 *
 * <p>Render thread only (it creates GPU textures). Anything that goes wrong -- a missing sheet or palette from a
 * resource pack -- falls back to the grey sheet itself, logged once, never the missing-texture checkerboard.
 */
@NullMarked
public final class WandPaletteTextures {

    private static final Logger LOGGER = LogUtils.getLogger();
    /** Enough for every wand on a busy screen in every metal; the least recently drawn sheet is let go first. */
    private static final int CAPACITY = 96;

    private record Key(Identifier sheet, String palette) {}

    private static final Map<Key, Identifier> BUILT = new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Identifier> eldest) {
            if (size() > CAPACITY) {
                if (eldest.getValue().getPath().startsWith("dynamic/")) {
                    Minecraft.getInstance().getTextureManager().release(eldest.getValue());
                }
                return true;
            }
            return false;
        }
    };
    private static final Map<Identifier, int[]> STRIPS = new HashMap<>();
    private static final Set<String> WARNED = new HashSet<>();
    private static int counter;

    private WandPaletteTextures() {}

    /** {@code sheet} coloured with the palette built from one wood colour. */
    public static Identifier wood(Identifier sheet, int rgb) {
        int snapped = WandPalettes.snap(rgb & 0xFFFFFF);
        return get(sheet, "wood_" + Integer.toHexString(snapped), () -> WandPalettes.wood(snapped));
    }

    /** {@code sheet} coloured with a palette strip ({@code 8 x 1}, dark to light). */
    public static Identifier strip(Identifier sheet, Identifier palette) {
        return get(sheet, palette.toString(), () -> strip(palette));
    }

    private interface PaletteSource {
        int[] colours() throws IOException;
    }

    private static Identifier get(Identifier sheet, String palette, PaletteSource source) {
        Key key = new Key(sheet, palette);
        Identifier built = BUILT.get(key);
        if (built != null) {
            return built;
        }
        try {
            int[] colours = source.colours();
            NativeImage coloured;
            try (NativeImage grey = read(sheet)) {
                coloured = grey.mappedCopy(argb -> WandPalettes.map(argb, colours));
            }
            Identifier id = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
                    "dynamic/wand_palette/" + (counter++));
            Minecraft.getInstance().getTextureManager().register(id,
                    new DynamicTexture(() -> "wand palette " + sheet + " x " + palette, coloured));
            BUILT.put(key, id);
            return id;
        } catch (IOException | RuntimeException e) {
            if (WARNED.add(sheet + "|" + palette)) {
                LOGGER.warn("Wand palette {} on {} could not be built; drawing the grey sheet", palette, sheet, e);
            }
            BUILT.put(key, sheet);
            return sheet;
        }
    }

    private static int[] strip(Identifier palette) throws IOException {
        int[] cached = STRIPS.get(palette);
        if (cached != null) {
            return cached;
        }
        int[] out = new int[WandPalettes.KEYS.length];
        try (NativeImage image = read(palette)) {
            for (int i = 0; i < out.length; i++) {
                out[i] = image.getPixel(Math.min(i, image.getWidth() - 1), 0) & 0xFFFFFF;
            }
        }
        STRIPS.put(palette, out);
        return out;
    }

    private static NativeImage read(Identifier id) throws IOException {
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(id);
        if (resource.isEmpty()) {
            throw new IOException("missing " + id);
        }
        try (InputStream in = resource.get().open()) {
            return NativeImage.read(in);
        }
    }

    /** Resource packs changed: every sheet and palette may have, so everything built is let go. */
    public static final class Reload implements ResourceManagerReloadListener {
        @Override
        public void onResourceManagerReload(ResourceManager resourceManager) {
            for (Identifier id : BUILT.values()) {
                if (id.getPath().startsWith("dynamic/")) {
                    Minecraft.getInstance().getTextureManager().release(id);
                }
            }
            BUILT.clear();
            STRIPS.clear();
            WARNED.clear();
        }
    }
}
