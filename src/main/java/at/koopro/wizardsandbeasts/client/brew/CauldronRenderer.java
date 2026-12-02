package at.koopro.wizardsandbeasts.client.brew;

import at.koopro.wizardsandbeasts.block.brew.CauldronBlockEntity;
import at.koopro.wizardsandbeasts.block.brew.WizardingCauldronBlock;
import at.koopro.wizardsandbeasts.brew.CauldronVisual;
import at.koopro.wizardsandbeasts.brew.process.CauldronMetal;
import at.koopro.wizardsandbeasts.brew.process.HeatLevel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import software.bernie.geckolib.cache.model.GeoBone;
import software.bernie.geckolib.cache.model.cuboid.CuboidGeoBone;
import software.bernie.geckolib.cache.model.cuboid.GeoCube;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.constant.dataticket.DataTicket;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.base.BoneSnapshots;
import software.bernie.geckolib.renderer.base.GeoRenderState;
import software.bernie.geckolib.renderer.base.GeoRenderer;
import software.bernie.geckolib.renderer.base.RenderPassInfo;
import software.bernie.geckolib.renderer.layer.builtin.CustomBoneTextureGeoLayer;

/**
 * Draws a brewing cauldron (brewing remake P4): the P0 pot rig ({@code tools/brew_cauldron_rig.py}), one sheet per
 * metal ({@link CauldronGeoModel}), and the brew in it in the colour the pot's last step left it (its {@code Cue}).
 *
 * <p>The liquid is painted pale grey and drawn by {@link LiquidLayer} with the cue colour multiplied in, so one sheet
 * serves every step of every recipe and a passer-by can read a pot from across the room (Living Death blue, then
 * blackcurrant, lilac, clear: HBP9). The pot itself is never tinted.
 *
 * <p>No animation clips: every pose is computed here per frame from the synced pot, the way the wand bench hides its
 * tools. Every bone is set every frame, because a snapshot keeps whatever the pot drawn before it left there.
 * <ul>
 *   <li>{@code liquid}: hidden when empty; a little lower while only water and ingredients sit cold, simmering it bobs
 *       faster the hotter the pot; a ruin sinks.</li>
 *   <li>{@code stirrer} (ladle + glints): the self-stirring pot only; it turns by itself while the brew is on.</li>
 *   <li>{@code patch}: Percy's riveted patch, the imported pot only. {@code seams}: the collapsible's fold lines.</li>
 * </ul>
 */
@NullMarked
public class CauldronRenderer<R extends BlockEntityRenderState & GeoRenderState>
        extends GeoBlockRenderer<CauldronBlockEntity, R> {

    /** The brew's colour, opaque ARGB. */
    public static final DataTicket<Integer> LIQUID_COLOUR = DataTicket.create("wb_cauldron_liquid", Integer.class);
    /** Game time plus partial tick, for the simmer bob and the stirrer. */
    public static final DataTicket<Float> TIME = DataTicket.create("wb_cauldron_time", Float.class);
    /** {@link HeatLevel} ordinal under the pot. */
    public static final DataTicket<Integer> HEAT = DataTicket.create("wb_cauldron_heat", Integer.class);

    static final String LIQUID = "liquid";

    public CauldronRenderer() {
        super(new CauldronGeoModel());
        withRenderLayer(LiquidLayer::new);
    }

    @Override
    public void addRenderData(CauldronBlockEntity pot, @Nullable Void relatedObject, R renderState, float partialTick) {
        renderState.addGeckolibData(LIQUID_COLOUR, 0xFF000000 | pot.cueColour());
        long time = pot.getLevel() == null ? 0L : pot.getLevel().getGameTime();
        renderState.addGeckolibData(TIME, (float) (time % 24000L) + partialTick);
        renderState.addGeckolibData(HEAT, pot.heat().ordinal());
    }

    static CauldronVisual visual(GeoRenderState state) {
        BlockState block = state.getGeckolibData(DataTickets.BLOCKSTATE);
        return block != null && block.hasProperty(CauldronVisual.PROPERTY)
                ? block.getValue(CauldronVisual.PROPERTY) : CauldronVisual.EMPTY;
    }

    static CauldronMetal metal(GeoRenderState state) {
        BlockState block = state.getGeckolibData(DataTickets.BLOCKSTATE);
        return block != null && block.getBlock() instanceof WizardingCauldronBlock pot ? pot.metal() : CauldronMetal.PEWTER;
    }

    /** Where the liquid stands, in pixels from its authored height. */
    static float liquidOffset(CauldronVisual visual, int heat, float time) {
        return switch (visual) {
            case EMPTY, WATER -> -0.5f;
            case INGREDIENTS -> -0.3f;
            case BREWING -> (float) Math.sin(time * (0.12f + 0.06f * heat)) * (0.15f + 0.1f * heat);
            case DONE -> 0.5f;
            case SPOILED -> -1.0f;
        };
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<R> info, BoneSnapshots snapshots) {
        super.adjustModelBonesForRender(info, snapshots);
        R state = info.renderState();
        CauldronVisual visual = visual(state);
        CauldronMetal metal = metal(state);
        float time = state.getOrDefaultGeckolibData(TIME, 0f);
        int heat = state.getOrDefaultGeckolibData(HEAT, 0);

        float level = liquidOffset(visual, heat, time);
        snapshots.ifPresent(LIQUID, s -> s.setTranslation(0, level, 0));

        boolean stirs = metal == CauldronMetal.SELF_STIRRING;
        boolean turning = stirs && visual == CauldronVisual.BREWING;
        float angle = turning ? time * 0.15f : 0.6f;
        snapshots.ifPresent("stirrer", s -> s.skipRender(!stirs).skipChildrenRender(!stirs).setRotY(angle));
        snapshots.ifPresent("glints", s -> s.skipRender(!turning));
        boolean patched = metal == CauldronMetal.THIN_IMPORT;
        snapshots.ifPresent("patch", s -> s.skipRender(!patched));
        boolean folds = metal == CauldronMetal.COLLAPSIBLE;
        snapshots.ifPresent("seams", s -> s.skipRender(!folds));
    }

    /** One block of margin clears the stirrer, which reaches above the rim. */
    @Override
    public AABB getRenderBoundingBox(CauldronBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos()).inflate(1.0);
    }

    /**
     * The {@code liquid} bone, drawn from the pot's own sheet with the brew's colour multiplied in. GeckoLib's
     * {@link CustomBoneTextureGeoLayer} already lifts one bone out of the main pass and draws it on its own; this
     * keeps that and changes only the colour (and draws nothing in an empty pot).
     */
    static final class LiquidLayer<R extends BlockEntityRenderState & GeoRenderState>
            extends CustomBoneTextureGeoLayer<CauldronBlockEntity, Void, R> {

        LiquidLayer(GeoRenderer<CauldronBlockEntity, Void, R> renderer) {
            super(renderer, LIQUID, Identifier.withDefaultNamespace("missingno"));
        }

        @Override
        protected Identifier getTextureResource(R renderState) {
            return renderer.getTextureLocation(renderState);
        }

        @Override
        protected void renderBone(RenderPassInfo<R> info, GeoBone bone, SubmitNodeCollector renderTasks) {
            R state = info.renderState();
            if (visual(state) == CauldronVisual.EMPTY || !(bone instanceof CuboidGeoBone cuboid)) return;
            int colour = state.getOrDefaultGeckolibData(LIQUID_COLOUR, 0xFF3A78AA);
            RenderType type = getRenderType(state, getTextureResource(state));
            if (type == null) return;
            int light = info.packedLight();
            int overlay = info.packedOverlay();
            renderTasks.submitCustomGeometry(info.poseStack(), type, (pose, buffer) -> {
                PoseStack poseStack = info.poseStack();
                poseStack.pushPose();
                poseStack.last().set(pose);
                bone.translateAwayFromPivotPoint(poseStack);
                for (GeoCube cube : cuboid.cubes) {
                    renderCube(cube, poseStack, buffer, light, overlay, colour, 1f, 1f);
                }
                poseStack.popPose();
            });
        }
    }
}
