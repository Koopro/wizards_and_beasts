package at.koopro.wizardsandbeasts.client.armor;

import at.koopro.wizardsandbeasts.item.armor.CapeItem;
import at.koopro.wizardsandbeasts.client.equipment.CapturedBodyPose;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import software.bernie.geckolib.constant.dataticket.DataTicket;
import software.bernie.geckolib.renderer.GeoArmorRenderer.ArmorSegment;
import software.bernie.geckolib.renderer.base.BoneSnapshots;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.base.RenderPassInfo;

/**
 * Every cape cut ({@code school_cape}, {@code travel_cloak}, ...), one model per cut, sheets from
 * {@code tools/wardrobe_model.py}. Swings {@code capeRoot} with vanilla's own cape physics and folds
 * {@code capeHem} clear of the robe's trailing half ({@link ClothMotion#capeRoot},
 * {@link ClothMotion#capeHem}); the inputs come from the wearer's state through {@link #MOTION}.
 */
public class CapeRenderer<R extends HumanoidRenderState & GeoRenderState>
        extends WizardArmorRenderer<CapeItem, R> {

    /**
     * {@code {capeLean, capeFlap, strideAmplitude}} for the wearer this frame, set by
     * {@code WornGeoCurioRenderer} from the avatar's render state. Absent (a non-player wearer):
     * the cape hangs at vanilla's resting angle.
     */
    public static final DataTicket<float[]> MOTION = DataTicket.create("wardrobe_cape_motion", float[].class);

    /** The cut that closes round the wearer: its front and flanks hang with the legs, only its back swings. */
    private static final String CLOSED_CUT = "travel_cloak";

    /**
     * Share of the cape's swing a closed cloak's back takes. At the full angle the back stands off the flanks and
     * the cloak reads as two pieces (seen in game, 2026-12-31).
     */
    private static final float CLOSED_SWING = 0.4f;

    private final float swing;

    public CapeRenderer(String assetName) {
        super(assetName);
        this.swing = CLOSED_CUT.equals(assetName) ? CLOSED_SWING : 1f;
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<R> renderPassInfo, BoneSnapshots snapshots) {
        super.adjustModelBonesForRender(renderPassInfo, snapshots);
        float[] motion = renderPassInfo.renderState().getGeckolibData(MOTION);
        float lean = motion == null ? 0f : motion[0];
        float flap = motion == null ? 0f : motion[1];
        float stride = motion == null ? 0f : motion[2];
        snapshots.ifPresent(ClothMotion.CAPE_ROOT, s -> s.setRotX(swing * ClothMotion.capeRoot(lean, flap)));
        // Under a leaning body the closed cloak's lower part hangs plumb with its flanks instead of standing out.
        CapturedBodyPose pose = renderPassInfo.renderState().getGeckolibData(CapturedBodyPose.TICKET);
        float plumb = swing == 1f || pose == null ? 0f
                : ClothMotion.hipSkirt(Math.max(0f, pose.xRot(ArmorSegment.CHEST)));
        snapshots.ifPresent(ClothMotion.CAPE_HEM,
                s -> s.setRotX(swing * ClothMotion.capeHem(lean, flap, stride) + plumb));
    }
}
