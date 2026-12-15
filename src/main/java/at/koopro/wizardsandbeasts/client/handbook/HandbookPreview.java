package at.koopro.wizardsandbeasts.client.handbook;

import at.koopro.wizardsandbeasts.client.gui.util.GuiScaleHelper;
import net.minecraft.client.gui.GuiGraphics;

/** The preview uses screen pixels, while the page and its controls use scaled book coordinates. */
final class HandbookPreview {
    private HandbookPreview() {}

    static void draw(GuiGraphics g, GuiScaleHelper.Layout layout, ConstructionGuide guide,
                     int x0, int y0, int x1, int y1) {
        float scale = layout.scale();
        int px = layout.panelX();
        int py = layout.panelY();
        int sx0 = Math.round(px + (x0 - px) * scale);
        int sy0 = Math.round(py + (y0 - py) * scale);
        int sx1 = Math.round(px + (x1 - px) * scale);
        int sy1 = Math.round(py + (y1 - py) * scale);
        float perBlock = Math.min(x1 - x0, y1 - y0) / (float) Math.max(1, guide.extent()) * 1.2f * scale;
        g.pose().pushMatrix();
        g.pose().identity();
        g.submitPictureInPictureRenderState(new StructurePreviewRenderState(guide.blocks(), guide.drop(), guide.yaw(), 22.0f,
                perBlock, sx0, sy0, sx1, sy1, null));
        g.pose().popMatrix();
    }
}
