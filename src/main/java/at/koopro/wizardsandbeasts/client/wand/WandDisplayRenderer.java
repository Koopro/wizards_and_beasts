package at.koopro.wizardsandbeasts.client.wand;

import at.koopro.wizardsandbeasts.wand.display.WandBoxBlock;
import at.koopro.wizardsandbeasts.wand.display.WandDisplayBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * The real wand in a wand box (only while its lid is off) or across a wand stand: the wand renderer draws it with
 * its own look, laid along the block's long side. Sizes and heights are in model pixels, front to the north, as
 * {@code tools/wand_kit/box/boxkit.py} builds the models.
 */
public final class WandDisplayRenderer implements BlockEntityRenderer<WandDisplayBlockEntity, WandDisplayRenderer.State> {

    /** Box: the velvet runs x 2..14, its top at y 2; the wand is shrunk to fit if long. */
    private static final float BOX_ROOM = 12.0f, BOX_SCALE = 0.42f, BOX_REST_Y = 2.0f;
    /** Stand: the fork's notch is at y 5, the forks 5 px apart; a long wand may overhang them. */
    private static final float STAND_ROOM = 15.0f, STAND_SCALE = 0.45f, STAND_REST_Y = 5.0f;
    /** Half the grip's thickness in model units: where the wand's axis sits above what it rests on. */
    private static final float GRIP_RADIUS = 1.0f;

    public static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        boolean shown;
        float yRot;
        float scale;
        float buttX;
        float axisY;
    }

    @Override
    public @NonNull State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(@NonNull WandDisplayBlockEntity display, @NonNull State state, float partialTick,
                                   @NonNull Vec3 cameraPos, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(display, state, partialTick, cameraPos, breakProgress);
        BlockState block = display.getBlockState();
        boolean box = block.getBlock() instanceof WandBoxBlock;
        state.shown = !display.wand().isEmpty() && display.getLevel() != null && (!box || block.getValue(WandBoxBlock.OPEN));
        if (!state.shown) {
            state.item.clear();
            return;
        }
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.item, display.wand(),
                ItemDisplayContext.NONE, display.getLevel(), null, (int) display.getBlockPos().asLong());
        Direction facing = block.getValue(HorizontalDirectionalBlock.FACING);
        state.yRot = (facing.toYRot() + 180.0f) % 360.0f;
        float length = WandLookCache.look(display.getLevel().registryAccess(), display.wand()).drawnLength();
        float room = box ? BOX_ROOM : STAND_ROOM;
        state.scale = Math.min(box ? BOX_SCALE : STAND_SCALE, room / length);
        state.buttX = 8.0f - length * state.scale / 2.0f;
        state.axisY = (box ? BOX_REST_Y : STAND_REST_Y) + GRIP_RADIUS * state.scale;
    }

    @Override
    public void submit(@NonNull State state, @NonNull PoseStack pose, @NonNull SubmitNodeCollector collector,
                       @NonNull CameraRenderState camera) {
        if (!state.shown) {
            return;
        }
        pose.pushPose();
        // Model space: front to the north, as the blockstate turns the model.
        pose.translate(0.5f, 0.0f, 0.5f);
        pose.mulPose(Axis.YP.rotationDegrees(-state.yRot));
        pose.translate(-0.5f, 0.0f, -0.5f);
        // Lay the wand along +x, its butt at buttX, its axis over the middle of the box.
        pose.translate(state.buttX / 16.0f, state.axisY / 16.0f, 0.5f);
        pose.mulPose(Axis.ZP.rotationDegrees(-90.0f));
        pose.scale(state.scale, state.scale, state.scale);
        // No re-centring here: with no display transform the item layer shifts by -0.5 on every axis
        // (ItemTransform.NO_TRANSFORM) and GeckoLib's item renderer shifts back by (0.5, 0.51, 0.5), so the
        // wand's own origin (its butt, on its axis) already lands on this point.
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    @Override
    public int getViewDistance() {
        return 32;
    }
}
