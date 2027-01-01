package at.koopro.wizardsandbeasts.world.landscape;

import com.mojang.serialization.MapCodec;
import net.minecraft.data.worldgen.SurfaceRuleData;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import org.jspecify.annotations.Nullable;

/** The rock of the landscapes in tilted beds; everywhere else, and wherever soil lies, vanilla's overworld rules. */
public record LandscapeSurface() implements SurfaceRules.RuleSource {

    public static final MapCodec<LandscapeSurface> CODEC = MapCodec.unit(LandscapeSurface::new);
    private static final KeyDispatchDataCodec<LandscapeSurface> KEY_CODEC = KeyDispatchDataCodec.of(CODEC);

    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState TUFF = Blocks.TUFF.defaultBlockState();
    private static final BlockState ANDESITE = Blocks.ANDESITE.defaultBlockState();
    private static final BlockState COBBLE = Blocks.COBBLESTONE.defaultBlockState();
    private static final BlockState MOSSY = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
    private static final BlockState GRAVEL = Blocks.GRAVEL.defaultBlockState();
    private static final BlockState GRASS = Blocks.GRASS_BLOCK.defaultBlockState();
    private static final BlockState COARSE_DIRT = Blocks.COARSE_DIRT.defaultBlockState();
    private static final BlockState[] BEDS = {STONE, STONE, TUFF, ANDESITE, STONE, TUFF, STONE, ANDESITE};
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState[] CRAGS = {STONE, ANDESITE, STONE, TUFF, STONE, ANDESITE};
    private static final BlockState PODZOL = Blocks.PODZOL.defaultBlockState();
    private static final BlockState SNOW = Blocks.SNOW_BLOCK.defaultBlockState();
    private static final BlockState MOSS = Blocks.MOSS_BLOCK.defaultBlockState();
    private static final BlockState[] GORGE = {STONE, TUFF, STONE, ANDESITE, STONE, Blocks.DEEPSLATE.defaultBlockState()};
    private static final BlockState[] MOUNTAIN = {STONE, ANDESITE, STONE, Blocks.DEEPSLATE.defaultBlockState(), ANDESITE, TUFF};
    private static final BlockState DRIPSTONE = Blocks.DRIPSTONE_BLOCK.defaultBlockState();
    private static final BlockState[] CAVERN = {STONE, TUFF, Blocks.DEEPSLATE.defaultBlockState(), STONE};
    private static final BlockState CALCITE = Blocks.CALCITE.defaultBlockState();
    private static final BlockState[] LIMESTONE = {STONE, CALCITE, ANDESITE, CALCITE, STONE, ANDESITE, CALCITE, STONE};
    private static final double BED = 3.2;

    @Override
    public KeyDispatchDataCodec<? extends SurfaceRules.RuleSource> codec() {
        return KEY_CODEC;
    }

    @Override
    public SurfaceRules.SurfaceRule apply(SurfaceRules.Context context) {
        SurfaceRules.SurfaceRule vanilla = SurfaceRuleData.overworld().apply(context);
        Landscape landscape = Landscape.of(context.randomState.router().finalDensity());
        if (landscape == null) {
            return vanilla;
        }
        return (x, y, z) -> {
            if (y > 0) {
                CavernColumn cavern = landscape.cavern(x, z);
                if (cavern != CavernColumn.NONE && y > CliffColumn.SEA - 30) {
                    BlockState stone = cavern(landscape, cavern, y, context.stoneDepthAbove);
                    if (stone != null) {
                        return stone;
                    }
                }
                CauldronColumn cauldron = landscape.cauldron(x, z);
                if (cauldron.share() > 0.3 && y > cauldron.top() - 14) {
                    BlockState ground = mountain(landscape, cauldron, y, context.stoneDepthAbove);
                    if (ground != null) {
                        return ground;
                    }
                }
                if (cauldron.share() >= 1) {
                    return vanilla.tryApply(x, y, z);
                }
                CliffColumn column = landscape.column(x, z);
                if (column != CliffColumn.NONE) {
                    BlockState rock = rock(landscape, column, y, context.stoneDepthAbove);
                    if (rock != null) {
                        return rock;
                    }
                }
                GlenColumn glen = landscape.glen(x, z);
                if (glen.share() > 0.3 && y > glen.top() - 12) {
                    BlockState ground = highland(landscape, glen, y, context.stoneDepthAbove);
                    if (ground != null) {
                        return ground;
                    }
                }
                GorgeColumn gorge = landscape.gorge(x, z);
                if (gorge.share() > 0.3 && gorge.bare(y, context.stoneDepthAbove)) {
                    return wall(gorge, y, context.stoneDepthAbove);
                }
                ForestColumn forest = landscape.forest(x, z);
                if (forest.share() > 0.3 && context.stoneDepthAbove <= 6 && y > forest.top() - 12) {
                    BlockState ground = woodland(landscape, forest, y, context.stoneDepthAbove);
                    if (ground != null) {
                        return ground;
                    }
                }
                IsleColumn isle = landscape.isle(x, z);
                if (isle != IsleColumn.NONE && y > CliffColumn.SEA - 24 && isle.bare(y)) {
                    return limestone(isle, y, context.stoneDepthAbove);
                }
            }
            return vanilla.tryApply(x, y, z);
        };
    }

    private static @Nullable BlockState rock(Landscape landscape, CliffColumn column, int y, int depth) {
        if (!column.bare(y) && !(depth > 2 && depth < 8 && column.inland() < 12) && !(depth < 6 && column.inland() > 0 && steep(landscape, column))) {
            return null;
        }
        double x = column.noiseX();
        double z = column.noiseZ();
        double speck = LandNoise.at(x / 3.1, y / 3.1, z / 3.1);
        if (depth <= 1 && y > column.top() - 4 && speck > (column.inland() < 6 ? -0.1 : 0.25)) {
            return COARSE_DIRT;
        }
        if (depth <= 1 && y > CliffColumn.SEA + 5 && LandNoise.at(x / 13, y / 9.0, z / 13) + 0.4 * speck > 0.14) {
            return GRASS;
        }
        if (y <= CliffColumn.SEA + 2) {
            if (column.inland() < 0 && y < column.rubble() + 1) {
                return speck > 0.12 ? MOSSY : speck > -0.2 ? COBBLE : speck > -0.35 ? GRAVEL : STONE;
            }
            if (speck > 0.18) {
                return MOSSY;
            }
        }
        double tilt = x * 0.05 + z * 0.03 + 2 * LandNoise.at(x / 40, z / 40);
        int bed = (int) Math.floor((y + tilt + 1.5 * speck) / BED);
        // Neighbouring thin beds often hold the same rock, so the bands come out in all thicknesses and break off.
        double kind = LandNoise.random(Math.floorDiv(bed, 1 + (LandNoise.hash(bed >> 2, 3, 0) & 1)), 5, 0)
                + 0.45 * LandNoise.at(x / 34, bed * 0.7, z / 34);
        return BEDS[(int) LandNoise.clamp(kind * BEDS.length, 0, BEDS.length - 1)];
    }

    /** The highlands: tarns, gravel at the water, bare crags where it is steep with scree under them, snow in the lee. */
    private static @Nullable BlockState highland(Landscape landscape, GlenColumn glen, int y, int depth) {
        if (glen.tarn() > 0) {
            // The tarn is cut out of the rock here, because only the sea fills a hollow on its own.
            return depth <= glen.tarn() ? WATER : depth <= glen.tarn() + 2 ? GRAVEL : null;
        }
        double x = glen.noiseX();
        double z = glen.noiseZ();
        double speck = LandNoise.at(x / 3.1, y / 3.1, z / 3.1);
        double patch = 0.75 * LandNoise.at(x / 21, z / 12) + 0.6 * LandNoise.at(x / 7, z / 9);
        if (y <= CliffColumn.SEA || y == CliffColumn.SEA + 1 && glen.glen() < 3 + 4 * patch) {
            return depth > 3 ? null : speck + patch > 0.35 ? MOSSY : speck > -0.45 ? GRAVEL : STONE;
        }
        double fall = 0;
        for (int i = 0; i < 4; i++) {
            GlenColumn beside = landscape.glen(glen.x() + (i == 0 ? 2 : i == 1 ? -2 : 0), glen.z() + (i == 2 ? 2 : i == 3 ? -2 : 0));
            if (beside != GlenColumn.NONE) {
                fall = Math.max(fall, Math.abs(beside.top() - glen.top()) / 2);
            }
        }
        double high = y + 14 * LandNoise.at(x / 30, z / 30);
        double crag = fall + 0.9 * patch + 0.35 * speck + LandNoise.smooth(150, 200, high) * 0.45;
        if (crag > 1.95) {
            double tilt = x * 0.04 + z * 0.05 + 2 * LandNoise.at(x / 40, z / 40);
            int bed = (int) Math.floor((y + tilt + speck) / 5.5);
            return CRAGS[(int) (LandNoise.random(bed, 13, 0) * 0.999 * CRAGS.length)];
        }
        if (depth > 2) {
            return null;
        }
        if (crag > 1.7) {
            return speck > 0.25 ? COBBLE : GRAVEL;
        }
        if (high > 184 && speck + patch > 0.1) {
            return speck > 0 ? GRAVEL : STONE;
        }
        return depth <= 1 && LandNoise.at(x / 21 + 5, z / 21) + 0.3 * speck > 0.38 ? COARSE_DIRT : null;
    }

    /** A cauldron: thick beds of rock where it is steep, scree and snow up high, moss on the fallen blocks, meadow below. */
    private static @Nullable BlockState mountain(Landscape landscape, CauldronColumn column, int y, int depth) {
        if (column.water() > 0) {
            return depth <= column.water() ? WATER : depth <= column.water() + 2 ? GRAVEL : null;
        }
        double x = column.noiseX();
        double z = column.noiseZ();
        double speck = LandNoise.at(x / 3.1, y / 3.1, z / 3.1);
        double fall = 0;
        for (int i = 0; i < 4; i++) {
            CauldronColumn beside = landscape.cauldron(column.x() + (i == 0 ? 2 : i == 1 ? -2 : 0), column.z() + (i == 2 ? 2 : i == 3 ? -2 : 0));
            if (beside != CauldronColumn.NONE) {
                fall = Math.max(fall, Math.abs(beside.top() - column.top()) / 2);
            }
        }
        double high = y + 14 * LandNoise.at(x / 25, z / 25);
        boolean blocks = column.cleft() < 16 && column.ring() < 110 && column.top() < Cauldrons.LEVEL + 30 && !column.valley();
        if (high > 184 && depth <= 3 && fall + 0.4 * speck < 2.1) {
            return SNOW;
        }
        if (fall + 0.5 * speck > (blocks ? 1.05 : 1.45)) {
            if (blocks && depth <= 2 && speck > 0) {
                return MOSSY;
            }
            double tilt = x * 0.05 + z * 0.03 + 2 * LandNoise.at(x / 40, z / 40);
            int bed = (int) Math.floor((y + tilt + speck) / 8);
            return MOUNTAIN[Math.floorMod(bed, MOUNTAIN.length)];
        }
        if (depth > 2) {
            return null;
        }
        if (high > 158) {
            return speck > -0.1 ? GRAVEL : STONE;
        }
        return blocks && depth <= 1 && speck > 0.1 ? MOSS : null;
    }

    /** Whether the hill falls away too fast here for turf to hold, in patches. */
    private static boolean steep(Landscape landscape, CavernColumn column) {
        double along = landscape.cavern(column.x() + 1, column.z()).top() - landscape.cavern(column.x() - 1, column.z()).top();
        double across = landscape.cavern(column.x(), column.z() + 1).top() - landscape.cavern(column.x(), column.z() - 1).top();
        return Math.hypot(along, across) > 2.6 + 1.6 * LandNoise.at(column.noiseX() / 8, column.top() / 6, column.noiseZ() / 8);
    }

    /** The hall of an underground lake: beds of stone, tuff and deepslate, dripstone, moss where light falls in. */
    private static @Nullable BlockState cavern(Landscape landscape, CavernColumn column, int y, int depth) {
        boolean hall = column.ring() < 1.2 && y < Math.min(Math.max(column.ceiling() + 9, 76), column.top() - 5);
        boolean arm = y > column.armLow() - 5 && y < Math.min(column.armHigh(), CliffColumn.SEA + 12) + 5 && column.armHigh() < 400;
        boolean passage = y > column.passageLow() - 4 && y < column.passageHigh() + 4 && column.passageHigh() < 400;
        boolean bed = column.armHigh() >= 400 && y < CliffColumn.SEA + 2;
        boolean shaft = column.light(y) < 16 && y > CliffColumn.SEA && y < column.top() - 4 && column.ring() < 1.6;
        if (!hall && !arm && !passage && !bed && !shaft) {
            if (column.share() > 0.05 && depth <= 5 && y > column.top() - 20
                    && (column.crag() > 0.03 && column.crag() < 0.97 || steep(landscape, column))) {
                double rock = LandNoise.at(column.noiseX() / 4, y / 3.0, column.noiseZ() / 4);
                return rock > 0.25 ? MOSSY : rock < -0.25 ? ANDESITE : STONE;
            }
            return null;
        }
        double x = column.noiseX();
        double z = column.noiseZ();
        double speck = LandNoise.at(x / 3.1, y / 3.1, z / 3.1);
        if (column.hall(y)) {
            return DRIPSTONE;
        }
        if (shaft && (depth <= 1 || speck > 0.3) && LandNoise.at(x / 6, y / 5.0, z / 6) > -0.25) {
            return MOSS;
        }
        if (depth <= 2 && y < CliffColumn.SEA + 1) {
            return speck > 0.2 ? TUFF : GRAVEL;
        }
        if (column.island() < 26 && y > CliffColumn.SEA - 10 && y < CliffColumn.SEA + 14) {
            return LandNoise.at(x / 5, y / 3.0, z / 5) > 0.1 ? TUFF : Blocks.DEEPSLATE.defaultBlockState();
        }
        double tilt = x * 0.05 + z * 0.03 + 2 * LandNoise.at(x / 40, z / 40);
        return CAVERN[Math.floorMod((int) Math.floor((y + tilt + speck) / 6), CAVERN.length)];
    }

    /** The walls of a gorge: thick dark and grey beds, green with moss low down and wherever a ledge catches the wet. */
    private static BlockState wall(GorgeColumn gorge, int y, int depth) {
        double x = gorge.noiseX();
        double z = gorge.noiseZ();
        double speck = LandNoise.at(x / 3.1, y / 3.1, z / 3.1);
        double damp = LandNoise.at(x / 13, y / 10.0, z / 13) + 0.35 * speck - LandNoise.smooth(CliffColumn.SEA, CliffColumn.SEA + 60, y) * 0.25;
        if (y <= CliffColumn.SEA + 2) {
            return depth <= 2 && y > gorge.bed() - 3 && Math.abs(gorge.river()) < 16 ? speck > -0.3 ? GRAVEL : STONE
                    : damp > 0.05 ? MOSSY : speck > 0.25 ? COBBLE : STONE;
        }
        if (gorge.path() > 0 && depth <= 1 && Math.abs(y - gorge.path()) < 2) {
            return speck > 0.2 ? GRAVEL : speck > -0.15 ? COARSE_DIRT : GRASS;
        }
        if (damp > 0.2) {
            return depth <= 1 ? MOSS : speck > 0.1 ? MOSS : MOSSY;
        }
        if (depth <= 1 && damp > 0.04) {
            return GRASS;
        }
        double tilt = x * 0.05 + 2 * LandNoise.at(x / 50, z / 50);
        int bed = (int) Math.floor((y + tilt + 0.6 * speck) / 5);
        return GORGE[(int) (LandNoise.random(bed, 17, 0) * 0.999 * GORGE.length)];
    }

    /** The ancient forest: needles, moss and bare earth, mossy rock where it is steep, grass only in the glades. */
    private static @Nullable BlockState woodland(Landscape landscape, ForestColumn forest, int y, int depth) {
        if (forest.water() > 0) {
            return depth <= forest.water() ? WATER : depth <= forest.water() + 2 ? GRAVEL : null;
        }
        double x = forest.noiseX();
        double z = forest.noiseZ();
        double speck = LandNoise.at(x / 3.1, y / 3.1, z / 3.1);
        double fall = 0;
        for (int i = 0; i < 4; i++) {
            ForestColumn beside = landscape.forest(forest.x() + (i == 0 ? 2 : i == 1 ? -2 : 0), forest.z() + (i == 2 ? 2 : i == 3 ? -2 : 0));
            if (beside != ForestColumn.NONE) {
                fall = Math.max(fall, Math.abs(beside.top() - forest.top()) / 2);
            }
        }
        if (fall + 0.5 * speck > 1.35) {
            return speck > 0.05 ? MOSSY : STONE;
        }
        if (forest.brook() < 4.5 && forest.share() > 0.9 && depth <= 2) {
            return speck > 0.1 ? MOSSY : GRAVEL;
        }
        if (depth > 1 || forest.glade() < 1) {
            return null;
        }
        double patch = LandNoise.at(x / 13, z / 13) + 0.25 * speck;
        return patch > 0.16 ? MOSS : patch < -0.34 ? COARSE_DIRT : patch > 0.06 ? GRASS : PODZOL;
    }

    /** The islands: pale beds between grey ones, dark and overgrown where the sea wets them. */
    private static BlockState limestone(IsleColumn isle, int y, int depth) {
        double x = isle.noiseX();
        double z = isle.noiseZ();
        double speck = LandNoise.at(x / 3.1, y / 3.1, z / 3.1);
        if (y <= CliffColumn.SEA + 2 + speck) {
            return speck > 0.2 ? MOSSY : speck > -0.25 ? TUFF : STONE;
        }
        if (depth <= 1 && LandNoise.at(x / 13, y / 9.0, z / 13) + 0.4 * speck > 0.1) {
            return GRASS;
        }
        double tilt = x * 0.07 - z * 0.04 + 3 * LandNoise.at(x / 45, z / 45);
        int bed = (int) Math.floor((y + tilt + 0.7 * speck) / 4.2);
        double kind = LandNoise.random(bed, 9, 0) + 0.1 * LandNoise.at(x / 40, bed * 0.7, z / 40);
        return LIMESTONE[(int) LandNoise.clamp(kind * LIMESTONE.length, 0, LIMESTONE.length - 1)];
    }

    /** Whether the heath falls away so sharply that soil would not hold, as on the flanks of a river's glen. */
    private static boolean steep(Landscape landscape, CliffColumn column) {
        double fall = 0;
        for (int i = 0; i < 4; i++) {
            CliffColumn beside = landscape.column(column.x() + (i == 0 ? 3 : i == 1 ? -3 : 0),
                    column.z() + (i == 2 ? 3 : i == 3 ? -3 : 0));
            if (beside != CliffColumn.NONE) {
                fall = Math.max(fall, Math.abs(beside.top() - column.top()));
            }
        }
        return fall > 3.6 + 1.5 * LandNoise.at(column.noiseX() / 9, column.noiseZ() / 9);
    }
}
