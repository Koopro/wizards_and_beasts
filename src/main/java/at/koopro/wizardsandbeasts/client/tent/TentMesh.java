package at.koopro.wizardsandbeasts.client.tent;

import at.koopro.wizardsandbeasts.tent.TentView;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** The other side of a tent's entrance as triangles, measured from {@link TentView#min()}. */
@NullMarked
final class TentMesh implements AutoCloseable {

    record Layer(GpuBuffer vertices, int indices) {}

    final Map<ChunkSectionLayer, Layer> layers = new EnumMap<>(ChunkSectionLayer.class);

    /** The built geometry, before it is on the graphics card. */
    record Draft(Map<ChunkSectionLayer, ByteBufferBuilder> memory, Map<ChunkSectionLayer, MeshData> meshes) implements AutoCloseable {
        @Override
        public void close() {
            meshes.values().forEach(MeshData::close);
            memory.values().forEach(ByteBufferBuilder::close);
        }
    }

    /** Runs off the main thread, as chunk sections do. */
    static Draft draft(TentView view) {
        BlockRenderDispatcher renderer = Minecraft.getInstance().getBlockRenderer();
        TentCountry country = new TentCountry(view);
        Map<ChunkSectionLayer, ByteBufferBuilder> memory = new EnumMap<>(ChunkSectionLayer.class);
        Map<ChunkSectionLayer, BufferBuilder> builders = new EnumMap<>(ChunkSectionLayer.class);
        java.util.function.Function<ChunkSectionLayer, VertexConsumer> buffers = layer -> builders.computeIfAbsent(layer,
                l -> new BufferBuilder(memory.computeIfAbsent(l, k -> new ByteBufferBuilder(1 << 16)),
                        VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK));
        PoseStack pose = new PoseStack();
        RandomSource random = RandomSource.create();
        List<BlockModelPart> parts = new ArrayList<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        ModelBlockRenderer.enableCaching();
        try {
            for (int y = 0; y < view.sizeY(); y++) {
                for (int z = 0; z < view.sizeZ(); z++) {
                    for (int x = 0; x < view.sizeX(); x++) {
                        BlockState state = view.stateAt(x, y, z);
                        if (state.isAir()) {
                            continue;
                        }
                        at.setWithOffset(view.min(), x, y, z);
                        FluidState fluid = state.getFluidState();
                        if (!fluid.isEmpty()) {
                            VertexConsumer out = new Shifted(buffers.apply(ItemBlockRenderTypes.getRenderLayer(fluid)),
                                    x - SectionPos.sectionRelative(at.getX()), y - SectionPos.sectionRelative(at.getY()),
                                    z - SectionPos.sectionRelative(at.getZ()));
                            renderer.renderLiquid(at, country, out, state, fluid);
                        }
                        if (state.getRenderShape() == RenderShape.MODEL) {
                            random.setSeed(state.getSeed(at));
                            renderer.getBlockModel(state).collectParts(country, at, state, random, parts);
                            pose.pushPose();
                            pose.translate(x, y, z);
                            renderer.renderBatched(state, at, country, pose, buffers, true, parts);
                            pose.popPose();
                            parts.clear();
                        }
                    }
                }
            }
        } finally {
            ModelBlockRenderer.clearCache();
        }
        Map<ChunkSectionLayer, MeshData> meshes = new EnumMap<>(ChunkSectionLayer.class);
        builders.forEach((layer, builder) -> {
            MeshData mesh = builder.build();
            if (mesh != null) {
                meshes.put(layer, mesh);
            }
        });
        return new Draft(memory, meshes);
    }

    TentMesh(Draft draft) {
        draft.meshes().forEach((layer, mesh) -> layers.put(layer, new Layer(
                RenderSystem.getDevice().createBuffer(() -> "Tent view " + layer.label(), GpuBuffer.USAGE_VERTEX, mesh.vertexBuffer()),
                mesh.drawState().indexCount())));
    }

    @Override
    public void close() {
        layers.values().forEach(layer -> layer.vertices.close());
        layers.clear();
    }

    /** Fluids are written at their place in the chunk section; this puts them at their place in the view. */
    private record Shifted(VertexConsumer to, float dx, float dy, float dz) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            to.addVertex(x + dx, y + dy, z + dz);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            to.setColor(r, g, b, a);
            return this;
        }

        @Override
        public VertexConsumer setColor(int color) {
            to.setColor(color);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            to.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            to.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            to.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            to.setNormal(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            to.setLineWidth(width);
            return this;
        }
    }
}
