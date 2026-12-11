package at.koopro.wizardsandbeasts.client.bestiary.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.gui.render.state.BlitRenderState;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.CameraRenderState;
import com.mojang.blaze3d.platform.Lighting;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.NullMarked;

/**
 * Draws a {@link FigureRenderState}: exactly what vanilla's GUI entity renderer does (the creature by its own
 * production renderer, into an offscreen picture), then blits the picture either as it is or multiplied by black.
 * The blit is premultiplied-alpha, so black keeps every pixel's coverage and drops its colour: the model's true
 * outline, glow layers and all, as one flat shape.
 */
@NullMarked
public final class FigureRenderer extends PictureInPictureRenderer<FigureRenderState> {

    private static final int SILHOUETTE = 0xFF000000;
    public FigureRenderer(MultiBufferSource.BufferSource buffers) {
        super(buffers);
    }

    @Override
    public Class<FigureRenderState> getRenderStateClass() {
        return FigureRenderState.class;
    }

    @Override
    protected void renderToTexture(FigureRenderState state, PoseStack pose) {
        Minecraft.getInstance().gameRenderer.getLighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
        Vector3f t = state.translation();
        pose.translate(t.x, t.y, t.z);
        pose.mulPose(state.rotation());
        Quaternionf camera = state.overrideCameraAngle();
        FeatureRenderDispatcher features = Minecraft.getInstance().gameRenderer.getFeatureRenderDispatcher();
        CameraRenderState cameraState = new CameraRenderState();
        if (camera != null) {
            cameraState.orientation = camera.conjugate(new Quaternionf()).rotateY((float) Math.PI);
        }
        Minecraft.getInstance().getEntityRenderDispatcher()
                .submit(state.renderState(), cameraState, 0.0, 0.0, 0.0, pose, features.getSubmitNodeStorage());
        features.renderAllFeatures();
    }

    @Override
    protected void blitTexture(FigureRenderState state, GuiRenderState gui) {
        super.blitTexture(state, state.silhouette() ? new Inked(gui) : gui);
    }

    /**
     * Hands the picture's one blit on to the real GUI state with its colour set to black. The picture's texture is
     * the superclass's own, so the blit is recoloured on its way out rather than rebuilt here.
     */
    private static final class Inked extends GuiRenderState {
        private final GuiRenderState target;

        Inked(GuiRenderState target) {
            this.target = target;
        }

        @Override
        public void submitBlitToCurrentLayer(BlitRenderState blit) {
            target.submitBlitToCurrentLayer(new BlitRenderState(blit.pipeline(), blit.textureSetup(), blit.pose(),
                    blit.x0(), blit.y0(), blit.x1(), blit.y1(), blit.u0(), blit.u1(), blit.v0(), blit.v1(), SILHOUETTE,
                    blit.scissorArea(), blit.bounds()));
        }
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2.0F;
    }

    @Override
    protected String getTextureLabel() {
        return "bestiary figure";
    }
}
