package at.koopro.wizardsandbeasts.brew;

import at.koopro.wizardsandbeasts.brew.process.CauldronMetal;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The cauldron rig (brewing remake P4, {@code tools/brew_cauldron_rig.py}) and the ways it can silently stop working.
 *
 * <p>Everything asserted here fails <em>quietly</em> in game. GeckoLib ignores a bone name it cannot find without a
 * log line, so a renamed {@code liquid} would simply stop being tinted and the renderer's poses would do nothing; a
 * missing sheet is a magenta pot; a lid over the mouth hides the brew, which is the bug the rig exists to fix.
 */
class CauldronRigTest {

    private static final Path GEO = Path.of(
            "src/main/resources/assets/wizards_and_beasts/geckolib/models/block/wizarding_cauldron.geo.json");
    private static final Path ANIM = Path.of(
            "src/main/resources/assets/wizards_and_beasts/geckolib/animations/block/wizarding_cauldron.animation.json");
    /** The bones CauldronRenderer poses by name. */
    private static final List<String> POSED = List.of("pot", "liquid", "stirrer", "ladle", "glints", "patch", "seams");

    private static JsonObject geometry() throws IOException {
        return JsonParser.parseString(Files.readString(GEO)).getAsJsonObject()
                .getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
    }

    private static Set<String> boneNames() throws IOException {
        Set<String> names = new LinkedHashSet<>();
        for (var bone : geometry().getAsJsonArray("bones")) {
            names.add(bone.getAsJsonObject().get("name").getAsString());
        }
        return names;
    }

    /** Highest top of the cubes on bones named {@code bone}, or of every bone but {@code bone} when {@code others}. */
    private static double top(String bone, boolean others) throws IOException {
        double top = Double.NEGATIVE_INFINITY;
        for (var b : geometry().getAsJsonArray("bones")) {
            JsonObject o = b.getAsJsonObject();
            String name = o.get("name").getAsString();
            if (!o.has("cubes") || name.equals(bone) == others || !"pot".equals(name) && !name.equals(bone)) continue;
            for (var cube : o.getAsJsonArray("cubes")) {
                JsonArray origin = cube.getAsJsonObject().getAsJsonArray("origin");
                JsonArray size = cube.getAsJsonObject().getAsJsonArray("size");
                top = Math.max(top, origin.get(1).getAsDouble() + size.get(1).getAsDouble());
            }
        }
        return top;
    }

    @Test
    void everyBoneTheRendererPosesExists() throws IOException {
        List<String> missing = new ArrayList<>(POSED);
        missing.removeAll(boneNames());
        assertEquals(List.of(), missing, "bones CauldronRenderer poses by name but the rig lacks");
    }

    @Test
    void nothingCapsThePot() throws IOException {
        // Shipped twice before: a JSON model stretched its top texture across the opening, then the first rig put a
        // rim slab over it. No cube on the pot may cross the mouth at or above the liquid.
        double liquidTop = top("liquid", false);
        assertTrue(liquidTop > Double.NEGATIVE_INFINITY, "no liquid cube");
        List<String> lids = new ArrayList<>();
        for (var b : geometry().getAsJsonArray("bones")) {
            JsonObject o = b.getAsJsonObject();
            String name = o.get("name").getAsString();
            if (!o.has("cubes") || !name.equals("pot")) continue;
            for (var cube : o.getAsJsonArray("cubes")) {
                JsonArray origin = cube.getAsJsonObject().getAsJsonArray("origin");
                JsonArray size = cube.getAsJsonObject().getAsJsonArray("size");
                double x0 = origin.get(0).getAsDouble();
                double y0 = origin.get(1).getAsDouble();
                double z0 = origin.get(2).getAsDouble();
                boolean overTheMouth = x0 < 0 && x0 + size.get(0).getAsDouble() > 0
                        && z0 < 0 && z0 + size.get(2).getAsDouble() > 0;
                if (overTheMouth && y0 >= liquidTop - 0.001) lids.add("pot cube at y " + y0 + " spans the mouth");
            }
        }
        assertEquals(List.of(), lids, "a cauldron you cannot see into is the bug this rig exists to fix");
    }

    @Test
    void theLiquidSitsHighEnoughToBeSeenOverTheRim() throws IOException {
        // A surface deep in the pot is hidden behind the rim from standing height (the first rig had it at y 9 of 16
        // and every pot read as empty). Within two texels of the lip.
        double liquidTop = top("liquid", false);
        double rimTop = top("liquid", true);
        assertTrue(rimTop - liquidTop <= 2.0, "liquid top " + liquidTop + " sits " + (rimTop - liquidTop)
                + " below the rim at " + rimTop);
    }

    @Test
    void theSheetIsBigEnoughForTheUvsTheGeometryClaims() throws IOException {
        JsonObject geometry = geometry();
        int width = geometry.getAsJsonObject("description").get("texture_width").getAsInt();
        int height = geometry.getAsJsonObject("description").get("texture_height").getAsInt();
        List<String> overflow = new ArrayList<>();
        for (var bone : geometry.getAsJsonArray("bones")) {
            JsonObject o = bone.getAsJsonObject();
            if (!o.has("cubes")) continue;
            for (var cube : o.getAsJsonArray("cubes")) {
                JsonArray uv = cube.getAsJsonObject().getAsJsonArray("uv");
                JsonArray size = cube.getAsJsonObject().getAsJsonArray("size");
                int w = (int) Math.ceil(size.get(0).getAsDouble());
                int h = (int) Math.ceil(size.get(1).getAsDouble());
                int d = (int) Math.ceil(size.get(2).getAsDouble());
                if (uv.get(0).getAsInt() + 2 * d + 2 * w > width || uv.get(1).getAsInt() + d + h > height) {
                    overflow.add(o.get("name").getAsString() + " island runs off the sheet");
                }
            }
        }
        assertEquals(List.of(), overflow, "UV islands outside the texture");
    }

    @Test
    void everyMetalHasASheet() {
        // CauldronGeoModel picks wizarding_cauldron_<metal>.png; copper keeps its old file name.
        List<String> missing = new ArrayList<>();
        for (CauldronMetal metal : CauldronMetal.values()) {
            String name = metal == CauldronMetal.COPPER ? "wizarding_copper" : metal.getSerializedName();
            Path sheet = Path.of("src/main/resources/assets/wizards_and_beasts/textures/block/wizarding_cauldron_"
                    + name + ".png");
            if (!Files.exists(sheet)) missing.add(sheet.toString());
        }
        assertEquals(List.of(), missing, "metal sheets the renderer asks for but nothing ships");
    }

    @Test
    void theRigIsReachableUnderTheNameTheModelAsksFor() throws IOException {
        // DefaultedBlockGeoModel("wizarding_cauldron") resolves exactly these two paths.
        assertTrue(Files.exists(GEO), "geo at the defaulted path");
        assertTrue(Files.exists(ANIM), "animations at the defaulted path");
        assertEquals("geometry.wizarding_cauldron",
                geometry().getAsJsonObject("description").get("identifier").getAsString());
    }
}
