package at.koopro.wizardsandbeasts.world.landscape;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.Fluids;

/** The waterfall in the light shaft of some underground lakes. Runs once a chunk and looks whether the shaft's wall is in it. */
public final class ShaftFallFeature extends Feature<NoneFeatureConfiguration> {

    public ShaftFallFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        Landscape landscape = Landscape.of(level.getLevel().getChunkSource().randomState().router().finalDensity());
        if (landscape == null) {
            return false;
        }
        int minX = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(context.origin().getX()));
        int minZ = SectionPos.sectionToBlockCoord(SectionPos.blockToSectionCoord(context.origin().getZ()));
        boolean placed = false;
        for (BlockPos spring : landscape.shaftSprings(minX + 8, minZ + 8)) {
            if (spring.getX() >= minX && spring.getX() < minX + 16 && spring.getZ() >= minZ && spring.getZ() < minZ + 16
                    && level.getBlockState(spring).blocksMotion()) {
                level.setBlock(spring, Blocks.WATER.defaultBlockState(), 2);
                level.scheduleTick(spring, Fluids.WATER, 0);
                placed = true;
            }
        }
        return placed;
    }
}
