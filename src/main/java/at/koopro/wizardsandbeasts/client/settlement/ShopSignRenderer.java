package at.koopro.wizardsandbeasts.client.settlement;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.settlement.post.SettlementPostBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * The little board on a shop's street door that says whether it is open. Drawn by the post behind the counter, so no
 * street template needs one and no shop built before has to be rebuilt, and it hangs on the leaf: it swings with it.
 */
@NullMarked
public final class ShopSignRenderer implements BlockEntityRenderer<SettlementPostBlockEntity, ShopSignRenderer.State> {

    private static final Identifier BOARD =
            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/entity/shop_sign.png");
    /** The board and its cord, in texels: 10 by 5 under a 4 high triangle of cord. */
    private static final int WIDE = 10;
    private static final int HIGH = 9;
    private static final int BOARD_HIGH = 5;
    /** Where the board's foot hangs, over the door's own foot, in texels. */
    private static final float FOOT = 18.0f;
    private static final float THICK = 0.6f;
    private static final int OPEN_INK = 0xFF2F5A2A;
    private static final int SHUT_INK = 0xFF7A1F1C;

    public static final class State extends BlockEntityRenderState {
        boolean hangs;
        float x;
        float y;
        float z;
        float yRot;
        float leaf;
        boolean shut;
        int light;
        FormattedCharSequence text = FormattedCharSequence.EMPTY;
        int width;
    }

    private final Font font;

    public ShopSignRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SettlementPostBlockEntity post, State state, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(post, state, partialTick, cameraPos, breakProgress);
        BlockPos door = post.signDoor();
        BlockState leaf = door == null || post.getLevel() == null ? null : post.getLevel().getBlockState(door);
        state.hangs = leaf != null && leaf.getBlock() instanceof DoorBlock;
        if (!state.hangs) {
            return;
        }
        Direction inward = leaf.getValue(DoorBlock.FACING);
        // The side the leaf lies on: the street's when shut, and turned about its hinge when open.
        boolean open = leaf.getValue(DoorBlock.OPEN);
        boolean right = leaf.getValue(DoorBlock.HINGE) == DoorHingeSide.RIGHT;
        Direction face = open ? (right ? inward.getCounterClockWise() : inward.getClockWise()).getOpposite() : inward;
        // face points from the board into the leaf.
        BlockPos pos = post.getBlockPos();
        state.x = door.getX() - pos.getX() + 0.5f;
        state.y = door.getY() - pos.getY();
        state.z = door.getZ() - pos.getZ() + 0.5f;
        state.yRot = -face.getOpposite().toYRot();
        state.leaf = open ? -5.0f / 16.0f : 0.5f;
        state.shut = post.shut();
        state.light = LevelRenderer.getLightColor(post.getLevel(), door.relative(inward.getOpposite()).above());
        state.text = Component.translatable(post.shut() ? "npc.wizards_and_beasts.shop.sign.closed"
                : "npc.wizards_and_beasts.shop.sign.open").getVisualOrderText();
        state.width = font.width(state.text);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.hangs) {
            return;
        }
        pose.pushPose();
        pose.translate(state.x, state.y, state.z);
        pose.mulPose(Axis.YP.rotationDegrees(state.yRot));
        // From here +z looks out of the leaf's street face: at the block's edge when shut, and when open three texels from
        // the other one, where the leaf leans on the frame.
        pose.translate(0.0f, FOOT / 16.0f, state.leaf + 0.002f);
        float half = WIDE / 32.0f;
        float top = HIGH / 16.0f;
        float board = BOARD_HIGH / 16.0f;
        float out = THICK / 16.0f;
        int light = state.light;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(BOARD), (at, vc) -> {
            quad(at, vc, light, -half, board, 0.01f, half, top, 0.0f, 0.0f, WIDE / 16.0f, (HIGH - BOARD_HIGH) / 16.0f);
            quad(at, vc, light, -half, 0.0f, out, half, board, 0.0f, (HIGH - BOARD_HIGH) / 16.0f, WIDE / 16.0f, HIGH / 16.0f);
            edge(at, vc, light, -half, 0.0f, half, 0.0f, out);
            edge(at, vc, light, half, board, -half, board, out);
            edge(at, vc, light, -half, board, -half, 0.0f, out);
            edge(at, vc, light, half, 0.0f, half, board, out);
        });
        float size = Math.min(0.0115f, (WIDE - 2) / 16.0f / Math.max(1, state.width));
        pose.translate(0.0f, board / 2.0f + 4.0f * size, out + 0.004f);
        pose.scale(size, -size, size);
        collector.submitText(pose, -state.width / 2.0f, 0.0f, state.text, false, Font.DisplayMode.POLYGON_OFFSET, light,
                state.shut ? SHUT_INK : OPEN_INK, 0, 0);
        pose.popPose();
    }

    private static void quad(PoseStack.Pose at, VertexConsumer vc, int light, float x0, float y0, float z, float x1, float y1,
                             float u0, float v0, float u1, float v1) {
        vertex(at, vc, light, x0, y0, z, u0, v1, 0.0f, 0.0f, 1.0f);
        vertex(at, vc, light, x1, y0, z, u1, v1, 0.0f, 0.0f, 1.0f);
        vertex(at, vc, light, x1, y1, z, u1, v0, 0.0f, 0.0f, 1.0f);
        vertex(at, vc, light, x0, y1, z, u0, v0, 0.0f, 0.0f, 1.0f);
    }

    /** One of the board's four narrow sides, in the colour of its rim. */
    private static void edge(PoseStack.Pose at, VertexConsumer vc, int light, float x0, float y0, float x1, float y1, float out) {
        float nx = Math.signum(y0 - y1) * (x0 == x1 ? 1.0f : 0.0f);
        float ny = y0 == y1 ? (x1 > x0 ? -1.0f : 1.0f) : 0.0f;
        float u = 11.5f / 16.0f;
        vertex(at, vc, light, x0, y0, 0.0f, u, u, nx, ny, 0.0f);
        vertex(at, vc, light, x1, y1, 0.0f, u, u, nx, ny, 0.0f);
        vertex(at, vc, light, x1, y1, out, u, u, nx, ny, 0.0f);
        vertex(at, vc, light, x0, y0, out, u, u, nx, ny, 0.0f);
    }

    private static void vertex(PoseStack.Pose at, VertexConsumer vc, int light, float x, float y, float z, float u, float v,
                               float nx, float ny, float nz) {
        vc.addVertex(at, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(at, nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(SettlementPostBlockEntity post) {
        BlockPos door = post.signDoor();
        return door == null ? new AABB(post.getBlockPos()) : AABB.encapsulatingFullBlocks(door, door.above()).inflate(1.0);
    }

    @Override
    public int getViewDistance() {
        return 48;
    }
}
