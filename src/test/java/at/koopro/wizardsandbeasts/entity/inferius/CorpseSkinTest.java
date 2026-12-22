package at.koopro.wizardsandbeasts.entity.inferius;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A player's skin turned into their corpse's, and the two rigs that wear it. */
class CorpseSkinTest {

    private static final Path ASSETS = Path.of("src", "main", "resources", "assets", "wizards_and_beasts");
    private static final Path SKINS = ASSETS.resolve("textures/entity");
    private static final Path RIGS = ASSETS.resolve("geckolib/models/entity");

    private static int[] pixels(Path png) throws IOException {
        BufferedImage image = ImageIO.read(png.toFile());
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static int alpha(int argb) {
        return argb >>> 24;
    }

    /** The shipped texture is what this code makes of the mod's own innkeeper, so the two cannot drift apart. */
    @Test
    void theShippedTextureIsTheCorpseOfTheHogsHeadBarman() throws IOException {
        int[] made = CorpseSkin.corpse(pixels(SKINS.resolve("settlement_npc/hogs_head_0.png")), false);
        int[] shipped = pixels(SKINS.resolve("inferius.png"));
        for (int i = 0; i < made.length; i++) {
            int at = i;
            if (alpha(made[i]) != 0 || alpha(shipped[i]) != 0) {
                assertEquals(shipped[i], made[i], () -> "texel " + at % 64 + "," + at / 64);
            }
        }
    }

    /** The inner layer is a solid body: a hole in it would be a hole through the Inferius. */
    @Test
    void aSolidSkinStaysSolid() {
        int[] skin = new int[CorpseSkin.SIZE * CorpseSkin.SIZE];
        Arrays.fill(skin, 0xFFC08060);
        for (boolean slim : new boolean[] {false, true}) {
            int[] dead = CorpseSkin.corpse(skin, slim);
            int arm = slim ? 3 : 4;
            solid(dead, 0, 8, 32, 8);
            solid(dead, 16, 20, 24, 12);
            solid(dead, 40, 20, 2 * (arm + 4), 12);
            solid(dead, 32, 52, 2 * (arm + 4), 12);
            solid(dead, 0, 20, 16, 12);
            solid(dead, 16, 52, 16, 12);
        }
    }

    private static void solid(int[] sheet, int x0, int y0, int w, int h) {
        for (int y = y0; y < y0 + h; y++) {
            for (int x = x0; x < x0 + w; x++) {
                int px = x;
                int py = y;
                assertEquals(255, alpha(sheet[y * 64 + x]), () -> "a hole in the body at " + px + "," + py);
            }
        }
    }

    @Test
    void lifeGoesOutOfTheColour() {
        int dead = CorpseSkin.drowned(0xFFC08060, 0);
        int spread = (dead >> 16 & 0xFF) - (dead & 0xFF);
        assertTrue(Math.abs(spread) < 30, () -> "still rosy: " + Integer.toHexString(dead));
        int robe = CorpseSkin.drowned(0xFF802020, 0);
        assertTrue((robe >> 16 & 0xFF) - (robe & 0xFF) > 30, "a red robe can no longer be told by its colour");
    }

    @Test
    void anotherSizeIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> CorpseSkin.corpse(new int[64 * 32], false));
    }

    /** One animation file moves both rigs, so they must have the same bones on the same pivots. */
    @Test
    void theSlimRigIsTheSameSkeleton() throws IOException {
        assertEquals(skeleton("inferius"), skeleton("inferius_slim"));
    }

    private static List<String> skeleton(String rig) throws IOException {
        List<String> bones = new ArrayList<>();
        JsonParser.parseString(Files.readString(RIGS.resolve(rig + ".geo.json"))).getAsJsonObject()
                .getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones")
                .forEach(bone -> {
                    JsonObject b = bone.getAsJsonObject();
                    bones.add(b.get("name") + " in " + b.get("parent") + " at " + b.get("pivot"));
                });
        return bones;
    }

    @Test
    void everyClipTheEntityPlaysIsInTheFile() throws IOException {
        JsonObject clips = JsonParser.parseString(Files.readString(
                ASSETS.resolve("geckolib/animations/entity/inferius.animation.json"))).getAsJsonObject()
                .getAsJsonObject("animations");
        for (String clip : List.of("idle", "walk", "chase", "swim", "drag", "recoil", "rise", "death", "attack",
                "attack_swipe", "hit")) {
            assertTrue(clips.has("animation.inferius." + clip), clip);
        }
        assertEquals(60.0, clips.getAsJsonObject("animation.inferius.rise").get("animation_length").getAsDouble() * 20,
                1.0e-6, "InferiusEntity.RISE_TICKS is the length of the rise clip");
    }
}
