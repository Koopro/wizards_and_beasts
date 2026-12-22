package at.koopro.wizardsandbeasts.client.entity;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.entity.inferius.InferiusEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.NullMarked;
import software.bernie.geckolib.constant.dataticket.DataTicket;
import software.bernie.geckolib.event.entity.CompileEntityRenderStateEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.base.GeoRenderState;

/**
 * Draws an Inferius as the dead player it is: their skin turned to a corpse's ({@link CorpseSkins}) on the player's
 * body, with the slim arms if the skin has them. The two rigs share every bone, so one animation file moves both.
 */
public class InferiusRenderer<R extends EntityRenderState & GeoRenderState> extends GeoEntityRenderer<InferiusEntity, R> {

    private static final DataTicket<Identifier> SKIN = DataTicket.create("wizards_and_beasts_corpse_skin", Identifier.class);
    private static final DataTicket<Boolean> SLIM = DataTicket.create("wizards_and_beasts_corpse_slim", Boolean.class);

    public InferiusRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 0.5f;
    }

    /** It falls by its own {@code death} clip, not by tipping over sideways. */
    @Override
    protected float getDeathMaxRotation(@NonNull GeoRenderState renderState) {
        return 0f;
    }

    @NullMarked
    private static final class Model extends DefaultedEntityGeoModel<InferiusEntity> {

        private final Identifier slimModel =
                buildFormattedModelPath(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "inferius_slim"));

        Model() {
            super(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "inferius"));
        }

        @Override
        public Identifier getModelResource(GeoRenderState renderState) {
            return renderState.getOrDefaultGeckolibData(SLIM, Boolean.FALSE) ? slimModel
                    : super.getModelResource(renderState);
        }

        @Override
        public Identifier getTextureResource(GeoRenderState renderState) {
            Identifier skin = renderState.getGeckolibData(SKIN);
            return skin == null ? super.getTextureResource(renderState) : skin;
        }
    }

    @NullMarked
    @EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
    public static final class Stamp {

        private Stamp() {}

        @SubscribeEvent
        public static void onCompileRenderState(CompileEntityRenderStateEvent<?, ?> event) {
            if (event.getAnimatable() instanceof InferiusEntity inferius) {
                CorpseSkins.Corpse corpse = CorpseSkins.of(inferius);
                if (corpse != null) {
                    event.addData(SKIN, corpse.texture());
                    event.addData(SLIM, corpse.slim());
                }
            }
        }
    }
}
