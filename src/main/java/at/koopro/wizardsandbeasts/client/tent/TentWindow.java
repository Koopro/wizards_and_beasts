package at.koopro.wizardsandbeasts.client.tent;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.integration.iris.ShaderPacks;
import at.koopro.wizardsandbeasts.registry.ModDimensions;
import at.koopro.wizardsandbeasts.tent.TentPassage;
import at.koopro.wizardsandbeasts.tent.TentView;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Draws what lies behind a tent's entrance. The far side is drawn into a picture of its own, seen from where the viewer
 * would be over there, and the picture is then laid into the entrance, pixel on pixel.
 *
 * <p>It is laid on the inside of an open box behind the threshold instead of on a flat pane, so it does not break off
 * when the eye passes the threshold.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class TentWindow {

    /** How deep the box behind the threshold is: nearly the whole tent, and nearly the room's wall. */
    private static final double DEPTH_IN_TENT = 2.6;
    private static final double DEPTH_IN_WALL = 1.9;
    /** The box is this much narrower than the entrance, or its sides would flicker against the frame's. */
    private static final float SLACK = 0.02f;

    private static final float NEARER = 0.998f;

    private static final Identifier SHADER = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "core/tent_window");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "pipeline/tent_window"))
            .withVertexShader(SHADER)
            .withFragmentShader(SHADER)
            .withSampler("Sampler0")
            .withCull(false)
            .withVertexFormat(DefaultVertexFormat.POSITION, VertexFormat.Mode.QUADS)
            .build();

    private static final int DAY_SKY = 0xFF78A7FF;
    private static final int DAY_HAZE = 0xFFC0D8FF;
    private static final int NIGHT_SKY = 0xFF020308;
    private static final int NIGHT_HAZE = 0xFF0B0E18;
    private static final int NO_SKY = 0xFF0A0806;

    /** Blocks over which the country outside goes into the haze. */
    private static final float FADE = 9.0f;

    private static @Nullable RenderTarget picture;
    private static @Nullable GpuBuffer fog;
    private static int fogBack;
    private static int fogHaze;

    private TentWindow() {}

    static double depth(TentView view) {
        return view.dimension().equals(ModDimensions.EXTENSION_REALM) ? DEPTH_IN_WALL : DEPTH_IN_TENT;
    }

    @SubscribeEvent
    public static void onRegisterPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(PIPELINE);
    }

    @SubscribeEvent
    public static void onAfterOpaque(RenderLevelStageEvent.AfterOpaqueBlocks event) {
        if (!ShaderPacks.inUse()) {
            draw(event);
        }
    }

    /**
     * A shader pack takes over everything drawn while the world is, whatever target it was meant for: the room ended up
     * standing in the open country instead of in the picture. Once the pack is done, drawing is the game's own again and
     * the world's depth is still there to hide the entrance behind things.
     */
    @SubscribeEvent
    public static void onAfterLevel(RenderLevelStageEvent.AfterLevel event) {
        if (ShaderPacks.inUse()) {
            draw(event);
        }
    }

    private static void draw(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Vec3 eye = event.getLevelRenderState().cameraRenderState.pos;
        TentViews.Sight behind = TentStep.stillShown(mc.level, eye);
        if (behind != null && behind.mesh != null && behind.shown != null) {
            // Drawn a hair nearer than the real blocks, along the line of sight, so those come up unseen behind it.
            blocks(mc, behind.mesh, behind.shown, eye, new Matrix4f(event.getModelViewMatrix()).scale(NEARER),
                    mc.getMainRenderTarget(), OptionalInt.empty(), OptionalDouble.empty());
        }
        for (TentViews.Sight sight : TentViews.before(mc.level, eye)) {
            if (sight.mesh != null && sight.shown != null) {
                paint(mc, sight, sight.mesh, sight.shown, event);
                lay(mc, sight.shown, eye, event.getModelViewMatrix());
            }
        }
    }

    /** Draws the far side as seen from {@code eye} carried through the entrance. */
    private static void paint(Minecraft mc, TentViews.Sight sight, TentMesh mesh, TentView view, RenderLevelStageEvent event) {
        CameraRenderState camera = event.getLevelRenderState().cameraRenderState;
        RenderTarget main = mc.getMainRenderTarget();
        if (picture == null) {
            picture = new TextureTarget("Tent view", main.width, main.height, true);
        } else if (picture.width != main.width || picture.height != main.height) {
            picture.resize(main.width, main.height);
        }
        TentPassage passage = view.passage();
        Vec3 far = passage.carry(camera.pos);
        // Turned back from the far side's directions to the viewer's, then looked at as the viewer looks. The offset goes
        // in separately because the fog is measured from it.
        Matrix4f turn = new Matrix4f(event.getModelViewMatrix()).rotateY((float) Math.toRadians(90.0 * passage.quarterTurns()));
        GpuBufferSlice before = RenderSystem.getShaderFog();
        if (view.darken() >= 0) {
            RenderSystem.setShaderFog(horizon(view, passage.thereInto().getUnitVec3().dot(passage.there().subtract(far))));
        }
        blocks(mc, mesh, view, far, turn, picture, OptionalInt.of(ARGB.color(0, haze(view))), OptionalDouble.of(1.0));
        TentGhosts.draw(mc, sight, view, picture, turn, far, camera, mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        RenderSystem.setShaderFog(before);
    }

    /** Fog that has closed where the view of the country outside ends, measured from an eye so far behind the entrance. */
    private static GpuBufferSlice horizon(TentView view, double behind) {
        int back = Math.max(0, (int) Math.ceil(behind));
        int haze = haze(view);
        if (fog == null || back != fogBack || haze != fogHaze) {
            if (fog != null) {
                fog.close();
            }
            fogBack = back;
            fogHaze = haze;
            float end = TentView.OUT_DEEP - 1.0f + back;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                fog = RenderSystem.getDevice().createBuffer(() -> "Tent horizon", GpuBuffer.USAGE_UNIFORM,
                        Std140Builder.onStack(stack, FogRenderer.FOG_UBO_SIZE).putVec4(ARGB.vector4fFromARGB32(haze))
                                .putFloat(Float.MAX_VALUE).putFloat(Float.MAX_VALUE).putFloat(end - FADE).putFloat(end)
                                .putFloat(Float.MAX_VALUE).putFloat(Float.MAX_VALUE).get());
            }
        }
        return fog.slice();
    }

    /** Draws the blocks as seen from {@code eye}, which is measured on their side. */
    private static void blocks(Minecraft mc, TentMesh mesh, TentView view, Vec3 eye, Matrix4f turn, RenderTarget onto,
                               OptionalInt clear, OptionalDouble clearDepth) {
        Vector3f offset = new Vector3f((float) (view.min().getX() - eye.x), (float) (view.min().getY() - eye.y),
                (float) (view.min().getZ() - eye.z));
        GpuBufferSlice transform = RenderSystem.getDynamicUniforms()
                .writeTransform(turn, new Vector4f(1.0f, 1.0f, 1.0f, 1.0f), offset, new Matrix4f());
        int most = mesh.layers.values().stream().mapToInt(TentMesh.Layer::indices).max().orElse(0);
        RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GpuBuffer indices = most == 0 ? null : quads.getBuffer(most);
        // Nothing drawn stays at no opacity, and the entrance fills it with the sky.
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Tent view",
                onto.getColorTextureView(), clear, onto.getDepthTextureView(), clearDepth)) {
            if (indices == null) {
                return;
            }
            RenderSystem.bindDefaultUniforms(pass);
            pass.bindTexture("Sampler2", mc.gameRenderer.lightTexture().getTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
            pass.setIndexBuffer(indices, quads.type());
            for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
                TentMesh.Layer drawn = mesh.layers.get(layer);
                if (drawn == null) {
                    continue;
                }
                pass.setPipeline(switch (layer) {
                    case SOLID -> RenderPipelines.SOLID_BLOCK;
                    case CUTOUT -> RenderPipelines.CUTOUT_BLOCK;
                    case TRANSLUCENT, TRIPWIRE -> RenderPipelines.TRIPWIRE_BLOCK;
                });
                pass.setUniform("DynamicTransforms", transform);
                pass.bindTexture("Sampler0", mc.getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView(),
                        RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST, true));
                pass.setVertexBuffer(0, drawn.vertices());
                pass.drawIndexed(0, 0, drawn.indices(), 1);
            }
        }
    }

    /** Lays the picture into the entrance. */
    private static void lay(Minecraft mc, TentView view, Vec3 eye, Matrix4f look) {
        if (picture == null) {
            return;
        }
        BufferBuilder box = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        TentPassage passage = view.passage();
        Vector3f o = passage.here().subtract(eye).toVector3f();
        Direction into = passage.into();
        Direction right = into.getClockWise();
        float half = (float) TentPassage.WIDTH / 2.0f - SLACK;
        float high = (float) TentPassage.HEIGHT - SLACK;
        float deep = (float) depth(view);
        float sill = SLACK;
        quad(box, o, into, right, new float[][]{{-half, 0, deep}, {half, 0, deep}, {half, high, deep}, {-half, high, deep}});
        quad(box, o, into, right, new float[][]{{-half, 0, 0}, {-half, 0, deep}, {-half, high, deep}, {-half, high, 0}});
        quad(box, o, into, right, new float[][]{{half, 0, 0}, {half, 0, deep}, {half, high, deep}, {half, high, 0}});
        quad(box, o, into, right, new float[][]{{-half, sill, 0}, {half, sill, 0}, {half, sill, deep}, {-half, sill, deep}});
        quad(box, o, into, right, new float[][]{{-half, high, 0}, {half, high, 0}, {half, high, deep}, {-half, high, deep}});
        try (MeshData mesh = box.buildOrThrow()) {
            GpuBuffer vertices = PIPELINE.getVertexFormat().uploadImmediateVertexBuffer(mesh.vertexBuffer());
            RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
            GpuBuffer indices = quads.getBuffer(mesh.drawState().indexCount());
            int haze = haze(view);
            GpuBufferSlice transform = RenderSystem.getDynamicUniforms().writeTransform(look, ARGB.vector4fFromARGB32(sky(view)),
                    new Vector3f(ARGB.redFloat(haze), ARGB.greenFloat(haze), ARGB.blueFloat(haze)), new Matrix4f());
            RenderTarget main = mc.getMainRenderTarget();
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "Tent entrance",
                    main.getColorTextureView(), OptionalInt.empty(), main.getDepthTextureView(), OptionalDouble.empty())) {
                pass.setPipeline(PIPELINE);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", transform);
                pass.bindTexture("Sampler0", picture.getColorTextureView(),
                        RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
                pass.setVertexBuffer(0, vertices);
                pass.setIndexBuffer(indices, quads.type());
                pass.drawIndexed(0, 0, mesh.drawState().indexCount(), 1);
            }
        }
    }

    private static void quad(BufferBuilder to, Vector3f o, Direction into, Direction right, float[][] corners) {
        for (float[] c : corners) {
            to.addVertex(o.x + right.getStepX() * c[0] + into.getStepX() * c[2], o.y + c[1],
                    o.z + right.getStepZ() * c[0] + into.getStepZ() * c[2]);
        }
    }

    private static int sky(TentView view) {
        return view.darken() < 0 ? NO_SKY : ARGB.srgbLerp(night(view),
                view.biome().value().getAttributes().applyModifier(EnvironmentAttributes.SKY_COLOR, DAY_SKY) | 0xFF000000, NIGHT_SKY);
    }

    private static int haze(TentView view) {
        return view.darken() < 0 ? NO_SKY : ARGB.srgbLerp(night(view),
                view.biome().value().getAttributes().applyModifier(EnvironmentAttributes.FOG_COLOR, DAY_HAZE) | 0xFF000000, NIGHT_HAZE);
    }

    private static float night(TentView view) {
        return Math.min(1.0f, view.darken() / 11.0f);
    }
}
