package at.koopro.wizardsandbeasts.client.bestiary.gui;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.state.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * One creature on a Bestiary plate: the vanilla GUI entity picture plus whether it is drawn as a solid black shape.
 * A creature the reader has not yet watched is the real model, turnable, but no more than its outline.
 */
@NullMarked
public record FigureRenderState(EntityRenderState renderState, Vector3f translation, Quaternionf rotation,
                                @Nullable Quaternionf overrideCameraAngle, boolean silhouette,
                                int x0, int y0, int x1, int y1, float scale,
                                @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds)
        implements PictureInPictureRenderState {

    public FigureRenderState(EntityRenderState renderState, Vector3f translation, Quaternionf rotation,
                             @Nullable Quaternionf overrideCameraAngle, boolean silhouette,
                             int x0, int y0, int x1, int y1, float scale, @Nullable ScreenRectangle scissorArea) {
        this(renderState, translation, rotation, overrideCameraAngle, silhouette, x0, y0, x1, y1, scale, scissorArea,
                PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea));
    }
}
