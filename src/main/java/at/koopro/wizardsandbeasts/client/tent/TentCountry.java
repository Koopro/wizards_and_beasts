package at.koopro.wizardsandbeasts.client.tent;

import at.koopro.wizardsandbeasts.tent.TentView;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** The blocks of a {@link TentView} at their own coordinates, for the block renderer to read. Safe off the main thread. */
@NullMarked
record TentCountry(TentView view) implements BlockAndTintGetter {

    @Override
    public BlockState getBlockState(BlockPos pos) {
        BlockPos min = view.min();
        return view.stateAt(pos.getX() - min.getX(), pos.getY() - min.getY(), pos.getZ() - min.getZ());
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return getBlockState(pos).getFluidState();
    }

    /** All light is given as block light: the sky over there is not the one the viewer's light map knows about. */
    @Override
    public int getBrightness(LightLayer layer, BlockPos pos) {
        if (layer == LightLayer.SKY) {
            return 0;
        }
        int x = pos.getX() - view.min().getX();
        int y = pos.getY() - view.min().getY();
        int z = pos.getZ() - view.min().getZ();
        boolean open = view.darken() >= 0;
        if (x < 0 || y < 0 || z < 0 || x >= view.sizeX() || y >= view.sizeY() || z >= view.sizeZ()) {
            return open ? 15 - view.darken() : 0;
        }
        int packed = view.light()[view.index(x, y, z)] & 0xFF;
        return Math.max(packed & 15, open ? (packed >> 4) - view.darken() : 0);
    }

    @Override
    public int getRawBrightness(BlockPos pos, int darken) {
        return getBrightness(LightLayer.BLOCK, pos);
    }

    @Override
    public int getBlockTint(BlockPos pos, ColorResolver resolver) {
        return resolver.getColor(view.biome().value(), pos.getX(), pos.getZ());
    }

    @Override
    public float getShade(Direction side, boolean shade) {
        return !shade ? 1.0f : switch (side) {
            case DOWN -> 0.5f;
            case UP -> 1.0f;
            case NORTH, SOUTH -> 0.8f;
            case WEST, EAST -> 0.6f;
        };
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return LevelLightEngine.EMPTY;
    }

    @Override
    public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
        return null;
    }

    @Override
    public int getHeight() {
        return view.sizeY();
    }

    @Override
    public int getMinY() {
        return view.min().getY();
    }
}
