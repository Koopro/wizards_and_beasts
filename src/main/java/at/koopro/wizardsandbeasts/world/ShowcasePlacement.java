package at.koopro.wizardsandbeasts.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureEntityInfo;

/** Programmatic placement of authored showcase rooms. Never mutate the manager's cached template. */
public final class ShowcasePlacement extends StructureProcessor {
    private static final ShowcasePlacement INSTANCE = new ShowcasePlacement();

    private ShowcasePlacement() {}

    public static StructurePlaceSettings settings() {
        return new StructurePlaceSettings().addProcessor(INSTANCE);
    }

    @Override
    protected StructureProcessorType<ShowcasePlacement> getType() {
        return () -> MapCodec.unit(INSTANCE);
    }

    @Override
    public StructureEntityInfo processEntity(LevelReader world, BlockPos seed, StructureEntityInfo raw,
                                             StructureEntityInfo placed, StructurePlaceSettings settings,
                                             StructureTemplate template) {
        // NeoForge has transformed pos and blockPos. The separate anchor read by BlockAttachedEntity
        // during deserialization still holds template-local coordinates.
        if (!"minecraft:painting".equals(placed.nbt.getStringOr("id", ""))) return placed;
        var tag = placed.nbt.copy();
        var pos = placed.blockPos;
        tag.putIntArray("block_pos", new int[]{pos.getX(), pos.getY(), pos.getZ()});
        return new StructureEntityInfo(placed.pos, pos, tag);
    }
}
