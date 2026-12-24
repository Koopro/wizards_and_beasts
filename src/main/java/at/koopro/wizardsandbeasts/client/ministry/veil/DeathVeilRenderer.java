package at.koopro.wizardsandbeasts.client.ministry.veil;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.ministry.building.veil.DeathVeilBlock;
import at.koopro.wizardsandbeasts.ministry.building.veil.DeathVeilBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Draws the veil: one tattered black cloth over the whole opening of the arch, swaying in air that does not move
 * (CANON, OotP ch. 34), and before and behind it thin cold mist, which is what the film hangs there instead of cloth.
 *
 * <p>In the veil's own frame x runs along the arch, y up from the dais and z through it. The cloth is wider than the
 * opening everywhere, so its edges lie inside the stone and no gap shows as it sways; its holes and its torn hem are the
 * texture's.
 */
public final class DeathVeilRenderer implements BlockEntityRenderer<DeathVeilBlockEntity, DeathVeilRenderer.State> {

    private static final Identifier CLOTH = texture("death_veil");
    private static final Identifier MIST = texture("death_veil_mist");

    private static final float HEIGHT = 8.125f;
    private static final float HALF_WIDTH = 2.75f;
    /** From here up the arch closes to its point, and the cloth with it. */
    private static final float SHOULDER = 5f;
    private static final int WISPS = 14;
    private static final int WISP_STEPS = 6;
    private static final double NEAR = 20;
    private static final int CLOTH_LIGHT = 10;

    public static final class State extends BlockEntityRenderState {
        boolean turned;
        float time;
        /** Flutter, 0 to 1, with the sign of the way somebody went. */
        float blow;
        boolean near;
        int upperLight;
    }

    private static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/entity/" + name + ".png");
    }

    @Override
    public @NonNull State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(@NonNull DeathVeilBlockEntity veil, @NonNull State state, float partialTick,
                                   @NonNull Vec3 cameraPos, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(veil, state, partialTick, cameraPos, breakProgress);
        Level level = veil.getLevel();
        state.turned = state.blockState.getValueOrElse(DeathVeilBlock.AXIS, Direction.Axis.X) == Direction.Axis.Z;
        state.time = level == null ? 0f : level.getGameTime() % 1_000_000L + partialTick;
        state.blow = veil.flutter(partialTick) * veil.towards();
        state.near = Vec3.atCenterOf(veil.getBlockPos()).closerThan(cameraPos, NEAR);
        state.upperLight = level == null ? state.lightCoords : LevelRenderer.getLightColor(level, veil.getBlockPos().above(4));
    }

    @Override
    public void submit(@NonNull State state, @NonNull PoseStack poseStack, @NonNull SubmitNodeCollector collector,
                       @NonNull CameraRenderState camera) {
        float time = state.time;
        float blow = state.blow;
        int lower = lit(state.lightCoords);
        int upper = lit(state.upperLight);
        int columns = state.near ? 22 : 11;
        int rows = state.near ? 26 : 13;
        float[][] x = new float[rows + 1][columns + 1];
        float[][] y = new float[rows + 1][columns + 1];
        float[][] z = new float[rows + 1][columns + 1];
        for (int row = 0; row <= rows; row++) {
            float hangs = HEIGHT * row / rows;
            float half = halfWidth(hangs);
            for (int column = 0; column <= columns; column++) {
                x[row][column] = half * (2f * column / columns - 1f);
                y[row][column] = hangs + lift(x[row][column], hangs, time, blow);
                z[row][column] = depth(x[row][column], hangs, time, blow);
            }
        }
        poseStack.pushPose();
        poseStack.translate(0.5f, 0f, 0.5f);
        if (state.turned) {
            poseStack.mulPose(Axis.YP.rotationDegrees(90f));   // x along the world's -z, z along its +x
        }
        // Culled, with both faces drawn in the same place: each side is lit as itself, and they never fight.
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(CLOTH), (pose, buffer) -> {
            for (int row = 0; row < rows; row++) {
                for (int column = 0; column < columns; column++) {
                    cloth(pose, buffer, x, y, z, row, column, 1f, lower, upper);
                    cloth(pose, buffer, x, y, z, row, column + 1, 1f, lower, upper);
                    cloth(pose, buffer, x, y, z, row + 1, column + 1, 1f, lower, upper);
                    cloth(pose, buffer, x, y, z, row + 1, column, 1f, lower, upper);
                    cloth(pose, buffer, x, y, z, row + 1, column, -1f, lower, upper);
                    cloth(pose, buffer, x, y, z, row + 1, column + 1, -1f, lower, upper);
                    cloth(pose, buffer, x, y, z, row, column + 1, -1f, lower, upper);
                    cloth(pose, buffer, x, y, z, row, column, -1f, lower, upper);
                }
            }
        });
        // After the cloth: the mist writes no depth, and cloth drawn later would cover what hangs before it.
        collector.order(1).submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(MIST), (pose, buffer) -> {
            for (int i = 0; i < WISPS; i++) {
                wisp(pose, buffer, i, time, blow);
            }
        });
        poseStack.popPose();
    }

    @Override
    public @NonNull AABB getRenderBoundingBox(@NonNull DeathVeilBlockEntity veil) {
        BlockPos pos = veil.getBlockPos();
        return new AABB(pos).inflate(3, 0, 3).expandTowards(0, 8, 0);
    }

    @Override
    public int getViewDistance() {
        return 48;
    }

    // ---- the cloth

    /** The mist's own faint light on the cloth, or black cloth in a dark pit is a hole without folds. */
    private static int lit(int light) {
        return LightTexture.pack(Math.max(CLOTH_LIGHT, LightTexture.block(light)), LightTexture.sky(light));
    }

    private static float halfWidth(float y) {
        return HALF_WIDTH - Math.max(0f, y - SHOULDER) * 0.5f;
    }

    /** How far the cloth hangs off its plane: standing folds, a slow uneven sway, and the wind of somebody passing. */
    static float depth(float x, float y, float time, float blow) {
        float free = 1f - y / HEIGHT;                                  // 0 where it is held, 1 at the hem
        float folds = (0.05f + 0.09f * free) * Mth.sin(x * 4.6f + 0.8f * Mth.sin(y * 0.8f) + 0.25f * Mth.sin(time * 0.021f))
                + 0.035f * Mth.sin(x * 10.7f + 1f + y * 0.45f);
        float breath = 0.6f + 0.4f * Mth.sin(time * 0.013f) * Mth.sin(time * 0.0083f + 1f);
        float sway = free * breath * (0.13f * Mth.sin(time * 0.037f + y * 0.5f)
                + 0.08f * Mth.sin(time * 0.061f + x * 0.9f + y * 1.1f));
        if (blow == 0f) {
            return folds + sway;
        }
        float belly = 1.5f * free * Mth.cos(x * Mth.HALF_PI / HALF_WIDTH) * (0.8f + 0.2f * Mth.sin(time * 0.55f));
        float ripple = free * (0.3f * Mth.sin(y * 2.1f + time * 0.85f) + 0.2f * Mth.sin(x * 2.3f - time * 1.2f));
        return folds + sway + blow * belly + Math.abs(blow) * ripple;
    }

    /** Wind takes the hem up with it, tongue by tongue. */
    private static float lift(float x, float y, float time, float blow) {
        float free = Math.max(0f, 1f - y / 4.5f);
        return Math.abs(blow) * free * free * (0.75f + 0.45f * Mth.sin(x * 2.6f + time * 0.8f) + 0.25f * Mth.sin(x * 5.3f - time * 1.3f));
    }

    private static void cloth(PoseStack.Pose pose, VertexConsumer buffer, float[][] x, float[][] y, float[][] z, int row, int column,
                              float side, int lower, int upper) {
        int rows = x.length - 1;
        int columns = x[row].length - 1;
        int left = Math.max(0, column - 1);
        int right = Math.min(columns, column + 1);
        int below = Math.max(0, row - 1);
        int above = Math.min(rows, row + 1);
        float slopeX = (z[row][right] - z[row][left]) / (x[row][right] - x[row][left]);
        float slopeY = (z[above][column] - z[below][column]) / (HEIGHT * (above - below) / rows);
        float length = side / Mth.sqrt(slopeX * slopeX + slopeY * slopeY + 1f);
        float hangs = HEIGHT * row / rows;
        // The folds of black cloth are seen by what little light runs along them.
        int shade = Mth.clamp((int) (185f + 190f * slopeX * side + 260f * z[row][column] * side), 70, 255);
        buffer.addVertex(pose, x[row][column], y[row][column], z[row][column])
                .setColor(shade, shade, shade, 255)
                .setUv((x[row][column] + HALF_WIDTH) / (2f * HALF_WIDTH), 1f - hangs / HEIGHT)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(hangs > 4f ? upper : lower)
                .setNormal(pose, -slopeX * length, -slopeY * length, length);
    }

    // ---- the mist

    /** One thread of mist: comes, climbs a little along the cloth, and is gone; every one in its own time. */
    private static void wisp(PoseStack.Pose pose, VertexConsumer buffer, int index, float time, float blow) {
        float period = 170f + 110f * random(index, 1);
        float life = time / period + random(index, 2);
        int turn = Mth.floor(life);
        life -= turn;
        int seed = index + turn * 31;
        float strength = Mth.sin(Mth.PI * life) * (0.3f + 0.12f * random(seed, 3) + 0.3f * Math.abs(blow));
        float tall = 2f + 1.6f * random(seed, 4);
        float wide = 0.35f + 0.35f * random(seed, 5);
        float bottom = 0.1f + 2.6f * random(seed, 6) + 1.1f * life;
        float middle = (2f * random(seed, 7) - 1f) * 1.7f;
        float off = (index % 2 == 0 ? 1f : -1f) * (0.12f + 0.12f * random(seed, 8));
        int alpha = Mth.clamp((int) (255f * strength), 0, 255);
        for (int step = 0; step < WISP_STEPS; step++) {
            float low = step / (float) WISP_STEPS;
            float high = (step + 1f) / WISP_STEPS;
            mist(pose, buffer, middle, wide, bottom + tall * low, off, low, false, time, blow, index, alpha);
            mist(pose, buffer, middle, wide, bottom + tall * low, off, low, true, time, blow, index, alpha);
            mist(pose, buffer, middle, wide, bottom + tall * high, off, high, true, time, blow, index, alpha);
            mist(pose, buffer, middle, wide, bottom + tall * high, off, high, false, time, blow, index, alpha);
        }
    }

    private static void mist(PoseStack.Pose pose, VertexConsumer buffer, float middle, float wide, float y, float off,
                             float along, boolean right, float time, float blow, int index, int alpha) {
        float narrow = Math.max(0.3f, halfWidth(y) - 0.75f);
        float x = Mth.clamp(middle + 0.22f * Mth.sin(y * 1.3f + time * 0.03f + index * 2f), -narrow, narrow)
                + (right ? wide : -wide);
        buffer.addVertex(pose, x, y, depth(x, y, time, blow) + off)
                .setColor(168, 190, 214, alpha)
                .setUv(right ? 1f : 0f, 1f - along)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0)
                .setNormal(pose, 0f, 0f, 1f);
    }

    /** A steady number from 0 to 1 for a wisp. */
    private static float random(int seed, int salt) {
        int h = (seed * 73_856_093) ^ (salt * 19_349_663);
        h = (h ^ (h >>> 13)) * 1_274_126_177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65_535f;
    }
}
