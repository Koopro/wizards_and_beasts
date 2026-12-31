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
                CliffColumn column = landscape.column(x, z);
                if (column != CliffColumn.NONE) {
                    BlockState rock = rock(landscape, column, y, context.stoneDepthAbove);
                    if (rock != null) {
                        return rock;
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
