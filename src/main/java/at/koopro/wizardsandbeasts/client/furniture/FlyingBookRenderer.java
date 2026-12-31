package at.koopro.wizardsandbeasts.client.furniture;

import at.koopro.wizardsandbeasts.block.furniture.FlyingBookEntity;
import at.koopro.wizardsandbeasts.block.furniture.PropPartBlock;
import at.koopro.wizardsandbeasts.registry.FurnitureBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.jspecify.annotations.NullMarked;

/**
 * A book on the wing: the two halves of the open book beat about its spine, wide and quick when it flies, a slow
 * breath when it hangs, and then a page turns over now and again. The parts are the furniture's own block models
 * ({@link PropPartBlock}); the book flies spine up, head first, so its covers are its wings.
 */
@NullMarked
public class FlyingBookRenderer extends EntityRenderer<FlyingBookEntity, FlyingBookRenderer.State> {

    /** The hinge both halves turn about, in the parts' own frame (sixteenths): along z, on the spine. */
    private static final float HINGE_X = 8f / 16f, HINGE_Y = 7.5f / 16f, PAGE_HINGE_Y = 9f / 16f;
    private static final float PAGE_EVERY = 100f, PAGE_TURN = 26f;

    public static final class State extends EntityRenderState {
        float yaw;
        float beat;
        float effort;
    }

    public FlyingBookRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = 0.25f;
        shadowStrength = 0.5f;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FlyingBookEntity book, State state, float partialTick) {
        super.extractRenderState(book, state, partialTick);
        state.yaw = book.getYRot(partialTick);
        state.beat = book.beat(partialTick);
        state.effort = book.effort(partialTick);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, pose, collector, camera);
        float stroke = Mth.sin(state.beat);
        // Hanging, the covers lie nearly open; flying, they beat from well above the spine to a little below it.
        float lift = Mth.lerp(state.effort, 14f + stroke * 8f, 24f + stroke * 38f);
        pose.pushPose();
        // The body rises as the covers go down.
        pose.translate(0f, 0.18f - stroke * Mth.lerp(state.effort, 0.03f, 0.06f), 0f);
        pose.mulPose(Axis.YP.rotationDegrees(180f - state.yaw));
        pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(state.effort, 22f, -8f)));
        pose.translate(-HINGE_X, -HINGE_Y, -0.5f);
        part(state, pose, collector, PropPartBlock.Part.BOOK_SPINE);
        half(state, pose, collector, PropPartBlock.Part.BOOK_LEFT, -lift);
        half(state, pose, collector, PropPartBlock.Part.BOOK_RIGHT, lift);
        float turn = state.ageInTicks % PAGE_EVERY;
        if (state.effort < 0.3f && turn < PAGE_TURN) {
            float f = turn / PAGE_TURN;
            float eased = f * f * (3f - 2f * f);
            pose.translate(HINGE_X, PAGE_HINGE_Y, 0f);
            pose.mulPose(Axis.ZP.rotationDegrees(lift + eased * (180f - 2f * lift)));
            pose.translate(-HINGE_X, -PAGE_HINGE_Y, 0f);
            part(state, pose, collector, PropPartBlock.Part.BOOK_PAGE);
        }
        pose.popPose();
    }

    private static void half(State state, PoseStack pose, SubmitNodeCollector collector, PropPartBlock.Part part, float degrees) {
        pose.pushPose();
        pose.translate(HINGE_X, HINGE_Y, 0f);
        pose.mulPose(Axis.ZP.rotationDegrees(degrees));
        pose.translate(-HINGE_X, -HINGE_Y, 0f);
        part(state, pose, collector, part);
        pose.popPose();
    }

    private static void part(State state, PoseStack pose, SubmitNodeCollector collector, PropPartBlock.Part part) {
        collector.submitBlock(pose, FurnitureBlocks.PROP_PART.get().defaultBlockState().setValue(PropPartBlock.PART, part),
                state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
    }
}
