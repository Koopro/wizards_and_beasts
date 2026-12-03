package at.koopro.wizardsandbeasts.client.form.geo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.base.GeoRenderer;
import software.bernie.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * GeckoLib's glow layer, drawn only for a texture that has a {@code _glowmask} next to it.
 *
 * <p>One renderer draws every form and every coat, and only some ship a mask (the werewolf's amber eyes, the
 * Obscurus's embers). The stock layer paints a full-bright magenta checker when the mask is missing, so the check is
 * per texture here, cached; {@code GeoRendererHelper.applyGlowIfPresent} can only decide once per renderer.
 */
@NullMarked
final class MaskedGlowLayer<T extends GeoAnimatable, O, R extends GeoRenderState> extends AutoGlowingGeoLayer<T, O, R> {

    private static final Map<Identifier, Boolean> PRESENT = new ConcurrentHashMap<>();

    MaskedGlowLayer(GeoRenderer<T, O, R> renderer) {
        super(renderer);
    }

    @Override
    protected @Nullable RenderType getRenderType(R renderState) {
        Identifier mask = getTextureResource(renderState);
        boolean present = PRESENT.computeIfAbsent(mask,
                id -> Minecraft.getInstance().getResourceManager().getResource(id).isPresent());
        return present ? super.getRenderType(renderState) : null;
    }

    /** Forget what was found, after a resource reload. */
    static void reset() {
        PRESENT.clear();
    }
}
