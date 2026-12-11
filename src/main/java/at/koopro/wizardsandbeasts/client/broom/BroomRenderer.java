package at.koopro.wizardsandbeasts.client.broom;

import at.koopro.wizardsandbeasts.broom.BroomDefinition;
import at.koopro.wizardsandbeasts.broom.BroomGeometry;
import at.koopro.wizardsandbeasts.broom.BroomSlot;
import at.koopro.wizardsandbeasts.entity.broom.BroomEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import org.jspecify.annotations.NonNull;
import software.bernie.geckolib.constant.dataticket.DataTicket;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.base.BoneSnapshots;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.base.RenderPassInfo;

import java.util.Map;

/**
 * Renders the master broom rig, showing one variant per slot.
 *
 * <p>Until now this renderer only applied tilt. The rig holds every part of every broom at once —
 * five shafts, five bundles, four caps and so on — and nothing ever hid the ones a given broom does
 * not use, so every broom in the world drew all 24 variants stacked inside each other. The data
 * layer had shipped {@code model_slots} and the model had shipped the bones; the piece that reads
 * one and hides the other was missing.
 *
 * <p>Selection is captured into a {@link DataTicket} on the render state during
 * {@link #addRenderData}, which runs with the entity in hand, and read back in
 * {@link #adjustModelBonesForRender}, which does not touch the entity at all.
 */
public class BroomRenderer<R extends EntityRenderState & GeoRenderState>
        extends GeoEntityRenderer<BroomEntity, R> {

    /** Base GeckoLib asset name: the geometry, the animation file and the fallback sheet. */
    private static final String BASE_ASSET = "broom";

    public static final DataTicket<Float> PITCH_TILT =
            DataTicket.create("broom_pitch_tilt", Float.class);
    public static final DataTicket<Float> ROLL_TILT =
            DataTicket.create("broom_roll_tilt", Float.class);
    public static final DataTicket<Float> FORWARD_LEAN =
            DataTicket.create("broom_forward_lean", Float.class);
    /** Blocks the model is drawn above the broom's position: the seat lift plus the hover bob. */
    public static final DataTicket<Float> MODEL_LIFT =
            DataTicket.create("broom_model_lift", Float.class);

    /**
     * The slot → variant map this broom draws.
     *
     * <p>Carried as data rather than resolved at render time because the render pass has no entity:
     * by then the broom is a render state, and {@code BroomDefinitionRegistry} is server-synced data
     * that must be read while the entity is still reachable.
     */
    @SuppressWarnings("unchecked")
    public static final DataTicket<Map<BroomSlot, Identifier>> MODEL_SLOTS =
            DataTicket.create("broom_model_slots", (Class<Map<BroomSlot, Identifier>>) (Class<?>) Map.class);

    /** Degrees the tail swings sideways per degree of bank. */
    private static final float TAIL_SWING_PER_ROLL = 0.3f;

    public BroomRenderer(EntityRendererProvider.Context context) {
        super(context, new BroomVariantGeoModel(BASE_ASSET));
        // The rigs are authored about 4.4 blocks long. See BroomGeometry for why half.
        withScale(BroomGeometry.MODEL_SCALE);
    }

    @Override
    public void addRenderData(BroomEntity broom, Void unused, R renderState, float partialTick) {
        super.addRenderData(broom, unused, renderState, partialTick);

        renderState.addGeckolibData(PITCH_TILT,
                Mth.lerp(partialTick, broom.getPrevPitchTilt(), broom.getPitchTilt()));
        renderState.addGeckolibData(ROLL_TILT,
                Mth.lerp(partialTick, broom.getPrevRollTilt(), broom.getRollTilt()));
        renderState.addGeckolibData(FORWARD_LEAN,
                Mth.lerp(partialTick, broom.getPrevForwardLean(), broom.getForwardLean()));
        BroomDefinition definition = broom.resolveDefinition();
        renderState.addGeckolibData(MODEL_LIFT,
                (float) definition.seat().modelLift() + BroomVisuals.bob(broom, partialTick));
        renderState.addGeckolibData(MODEL_SLOTS, definition.modelSlots());
        renderState.addGeckolibData(BroomVariantGeoModel.ASSETS, definition.assets());
    }

    /**
     * Multiplies the definition's {@code wood_tint} into the render colour.
     *
     * <p>Mirrors {@code TintedBeastRenderer}: an opaque white tint is the no-op, anything else is
     * multiplied in. Note this tints the <em>whole</em> model — GeckoLib's render colour is one value
     * per pass, so the binding band and the bristles take the wood colour too. Exempting the band
     * needs a second render layer; logged rather than bodged.
     *
     * <p>A broom that ships its own sheet is never tinted, whatever its JSON says. Its sheet is
     * already painted in final colour, so a tint on top would multiply the wood in twice and drag
     * the band and the bristles down with it — the exact whole-model problem the paragraph above
     * describes, applied to art that had no need of it. The two are alternatives: paint a sheet, or
     * tint the shared one.
     */
    @Override
    public int getRenderColor(@NonNull BroomEntity broom, Void unused, float partialTick) {
        int base = super.getRenderColor(broom, unused, partialTick);
        BroomDefinition definition = broom.resolveDefinition();
        int tint = definition.woodTint();
        return definition.hasOwnTexture() || tint == BroomDefinition.UNTINTED
                ? base
                : ARGB.multiply(base, tint);
    }

    /**
     * Lifts the model to its rider's hip before GeckoLib scales and turns it.
     *
     * <p>A broom's position is its rider's feet ({@code BroomGeometry}), so the shaft is drawn
     * {@code modelLift} above it. Done here, before the scale, so the lift is in blocks rather than in
     * half-size model space; and before the rotation, so it stays vertical however the broom is turned.
     */
    @Override
    public void preRenderPass(RenderPassInfo<R> info, SubmitNodeCollector renderTasks) {
        super.preRenderPass(info, renderTasks);
        info.poseStack().translate(0.0f, info.getOrDefaultGeckolibData(MODEL_LIFT, 0f), 0.0f);
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<R> info, BoneSnapshots bones) {
        super.adjustModelBonesForRender(info, bones);

        float pitchTilt   = info.getOrDefaultGeckolibData(PITCH_TILT, 0f);
        float rollTilt    = info.getOrDefaultGeckolibData(ROLL_TILT, 0f);
        float forwardLean = info.getOrDefaultGeckolibData(FORWARD_LEAN, 0f);

        bones.ifPresent("broom_body", snapshot -> {
            snapshot.setRotX((pitchTilt + forwardLean) * Mth.DEG_TO_RAD);
            snapshot.setRotZ(rollTilt * Mth.DEG_TO_RAD);
        });

        // The tail is the heaviest, loosest part of a broom: in a bank it swings out of the bend, a share of the
        // roll the body already shows, laid on top of whatever the flight clip is doing to it.
        bones.ifPresent("bristles", snapshot ->
                snapshot.setRotY(snapshot.getRotY() + rollTilt * TAIL_SWING_PER_ROLL * Mth.DEG_TO_RAD));

        applyBoneVisibility(bones,
                info.getOrDefaultGeckolibData(MODEL_SLOTS, BroomSlot.defaults()));
    }

    /**
     * Shows the selected variant in each slot and hides every other.
     *
     * <p>Every variant is addressed explicitly rather than by hiding the slot's container bone and
     * re-showing one child: {@code skipChildrenRender} stops the renderer descending into a bone at
     * all, so a hidden container cannot have one child brought back. The container bones stay
     * visible because the animations key off them — {@code fly_forward} rotates {@code bristles},
     * not {@code bristles_birch}, which is what lets one clip cover every variant of a slot.
     *
     * <p>An unset optional slot hides all of its variants and draws nothing, which is the point of
     * {@link BroomSlot#isRequired()} being false for four of the six.
     */
    private static void applyBoneVisibility(BoneSnapshots bones, Map<BroomSlot, Identifier> slots) {
        for (BroomSlot slot : BroomSlot.renderOrder()) {
            Identifier selected = slots.get(slot);
            String selectedBone = selected == null ? null : slot.boneName(selected.getPath());

            for (String variant : slot.variants()) {
                String boneName = slot.boneName(variant);
                boolean visible = boneName.equals(selectedBone);
                bones.ifPresent(boneName, snapshot -> {
                    snapshot.skipRender(!visible);
                    snapshot.skipChildrenRender(!visible);
                });
            }
        }
    }
}
