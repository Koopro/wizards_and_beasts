package at.koopro.wizardsandbeasts.client.travel;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.GeoRendererHelper;
import at.koopro.wizardsandbeasts.travel.knightbus.KnightBusEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.base.GeoRenderState;

/** The Knight Bus: far longer than the box it is hit by, and lit from within. */
public class KnightBusRenderer<R extends EntityRenderState & GeoRenderState> extends GeoEntityRenderer<KnightBusEntity, R> {

    public KnightBusRenderer(EntityRendererProvider.Context context) {
        super(context, new DefaultedEntityGeoModel<>(
                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "knight_bus")));
        this.shadowRadius = 2.0f;
    }

    @Override
    protected AABB getBoundingBoxForCulling(KnightBusEntity bus) {
        return bus.getBoundingBox().inflate(3.0, 0.5, 3.0);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static EntityRendererProvider<KnightBusEntity> provider() {
        return context -> GeoRendererHelper.applyGlowIfPresent(new KnightBusRenderer(context), "knight_bus");
    }
}
