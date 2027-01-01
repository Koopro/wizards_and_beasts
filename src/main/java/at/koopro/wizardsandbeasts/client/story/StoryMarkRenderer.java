package at.koopro.wizardsandbeasts.client.story;

import at.koopro.wizardsandbeasts.world.story.StoryMarkBlock;
import at.koopro.wizardsandbeasts.world.story.StoryMarkBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The words of a {@link StoryMarkBlock}: ink or scratches flat on the wall behind it, or the Potters' memorial coming up
 * out of the ground. The memorial's board is vanilla oak, its letters gilt, and the names of those who wrote on it stand
 * crooked round the edge.
 */
@NullMarked
public final class StoryMarkRenderer implements BlockEntityRenderer<StoryMarkBlockEntity, StoryMarkRenderer.State> {

    private static final Identifier PLANKS = Identifier.withDefaultNamespace("textures/block/oak_planks.png");
    private static final String KEY = "story.wizards_and_beasts.";
    private static final int MOST_LINES = 12;
    private static final float FADE = 24.0f;
    private static final float RISE = 34.0f;
    /** Called-up ink shines a little, or nobody would find it on rough stone: pale letters with a dark rim. */
    private static final int INK = 0xF6EBC6;
    private static final int INK_RIM = 0x2A2036;
    private static final int SCRATCH = 0xE4DCCB;
    private static final int GILT = 0xFFF0C14B;
    /** Where the visitors' names go: x and y from the board's middle in blocks, and how crooked. */
    private static final float[][] SCRAWLS = {
            {-0.55f, 0.54f, 5}, {0.5f, 0.55f, -4}, {-0.52f, -0.48f, -4}, {0.5f, -0.46f, 5}, {0.0f, -0.55f, 2},
            {-0.72f, 0.18f, 74}, {0.74f, 0.12f, -78}, {-0.2f, 0.6f, -3}, {-0.72f, -0.26f, 82}, {0.74f, -0.26f, -70}};

    public static final class State extends BlockEntityRenderState {
        StoryMarkBlockEntity.Kind kind = StoryMarkBlockEntity.Kind.CARVING;
        float yRot;
        float shown;
        List<FormattedCharSequence> lines = List.of();
        List<Integer> widths = List.of();
        List<FormattedCharSequence> names = List.of();
        List<Integer> nameWidths = List.of();
    }

    private final Font font;

    public StoryMarkRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.font();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(StoryMarkBlockEntity mark, State state, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(mark, state, partialTick, cameraPos, breakProgress);
        state.kind = mark.kind();
        state.yRot = -mark.getBlockState().getValue(StoryMarkBlock.FACING).toYRot();
        state.shown = shown(mark, partialTick);
        if (state.shown <= 0) {
            return;
        }
        List<FormattedCharSequence> lines = new ArrayList<>();
        List<Integer> widths = new ArrayList<>();
        for (int n = 1; n <= MOST_LINES && Language.getInstance().has(KEY + mark.story() + "." + n); n++) {
            FormattedCharSequence line = Component.translatable(KEY + mark.story() + "." + n).getVisualOrderText();
            lines.add(line);
            widths.add(font.width(line));
        }
        state.lines = lines;
        state.widths = widths;
        List<FormattedCharSequence> names = new ArrayList<>();
        List<Integer> nameWidths = new ArrayList<>();
        for (String name : mark.names()) {
            FormattedCharSequence text = Component.literal(name).getVisualOrderText();
            names.add(text);
            nameWidths.add(font.width(text));
        }
        state.names = names;
        state.nameWidths = nameWidths;
    }

    /** 0 to 1: how far the ink has come out, or the board up. */
    private static float shown(StoryMarkBlockEntity mark, float partialTick) {
        boolean now = mark.getBlockState().getValue(StoryMarkBlock.SHOWN);
        Level level = mark.getLevel();
        if (level == null || mark.kind() == StoryMarkBlockEntity.Kind.CARVING) {
            return now ? 1 : 0;
        }
        long time = level.getGameTime();
        if (now != mark.wasShown) {
            // First seen already up (a chunk just loaded): nothing to watch.
            mark.changedAt = mark.changedAt == Long.MIN_VALUE ? time - 1000 : time;
            mark.wasShown = now;
        } else if (mark.changedAt == Long.MIN_VALUE) {
            mark.changedAt = time - 1000;
        }
        float over = mark.kind() == StoryMarkBlockEntity.Kind.MEMORIAL ? RISE : FADE;
        float part = Mth.clamp((time - mark.changedAt + partialTick) / over, 0, 1);
        return now ? part : 1 - part;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.shown <= 0 || state.lines.isEmpty()) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5f, 0.5f, 0.5f);
        pose.mulPose(Axis.YP.rotationDegrees(state.yRot));
        if (state.kind == StoryMarkBlockEntity.Kind.MEMORIAL) {
            memorial(state, pose, collector);
        } else {
            boolean ink = state.kind == StoryMarkBlockEntity.Kind.WRITING;
            pose.translate(0.0f, 0.0f, -0.494f);
            int alpha = Math.max(5, Math.round(state.shown * 255));
            write(state.lines, state.widths, pose, collector, 0.0145f, alpha << 24 | (ink ? INK : SCRATCH),
                    ink ? LightTexture.FULL_BRIGHT : state.lightCoords, ink ? alpha << 24 | INK_RIM : 0);
        }
        pose.popPose();
    }

    private static void write(List<FormattedCharSequence> lines, List<Integer> widths, PoseStack pose,
                              SubmitNodeCollector collector, float size, int colour, int light, int rim) {
        pose.pushPose();
        pose.scale(size, -size, size);
        float top = -lines.size() * 10 / 2.0f;
        for (int i = 0; i < lines.size(); i++) {
            collector.submitText(pose, -widths.get(i) / 2.0f, top + i * 10, lines.get(i), false, Font.DisplayMode.POLYGON_OFFSET,
                    light, colour, 0, rim);
        }
        pose.popPose();
    }

    private static void memorial(State state, PoseStack pose, SubmitNodeCollector collector) {
        float eased = 1 - (1 - state.shown) * (1 - state.shown);
        // The board's middle stands 0.45 above the mark's; down, all of it is under the grass.
        pose.translate(0.0f, 0.45f - 1.9f * (1 - eased), 0.0f);
        int light = state.lightCoords;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(PLANKS), (at, vc) -> {
            box(at, vc, light, -0.9f, -0.62f, -0.06f, 0.9f, 0.68f, 0.06f);
            box(at, vc, light, -0.72f, -1.4f, -0.045f, -0.56f, -0.62f, 0.045f);
            box(at, vc, light, 0.56f, -1.4f, -0.045f, 0.72f, -0.62f, 0.045f);
        });
        pose.pushPose();
        pose.translate(0.0f, 0.03f, 0.064f);
        write(state.lines, state.widths, pose, collector, 0.0078f, GILT, light, 0);
        for (int i = 0; i < state.names.size() && i < SCRAWLS.length; i++) {
            pose.pushPose();
            pose.translate(SCRAWLS[i][0], SCRAWLS[i][1], 0.001f);
            pose.mulPose(Axis.ZP.rotationDegrees(SCRAWLS[i][2]));
            pose.scale(0.0085f, -0.0085f, 0.0085f);
            collector.submitText(pose, -state.nameWidths.get(i) / 2.0f, -4, state.names.get(i), false,
                    Font.DisplayMode.POLYGON_OFFSET, light, 0xFF160D06, 0, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    /** A plank box with one texel to a sixteenth of a block, like any block. */
    private static void box(PoseStack.Pose at, VertexConsumer vc, int light, float x0, float y0, float z0, float x1, float y1, float z1) {
        face(at, vc, light, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, x1 - x0, y1 - y0, 0, 0, 1);
        face(at, vc, light, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1 - x0, y1 - y0, 0, 0, -1);
        face(at, vc, light, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, z1 - z0, y1 - y0, 1, 0, 0);
        face(at, vc, light, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, z1 - z0, y1 - y0, -1, 0, 0);
        face(at, vc, light, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, x1 - x0, z1 - z0, 0, 1, 0);
        face(at, vc, light, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, x1 - x0, z1 - z0, 0, -1, 0);
    }

    private static void face(PoseStack.Pose at, VertexConsumer vc, int light, float ax, float ay, float az, float bx, float by,
                             float bz, float cx, float cy, float cz, float dx, float dy, float dz, float u, float v, float nx,
                             float ny, float nz) {
        vertex(at, vc, light, ax, ay, az, 0, v, nx, ny, nz);
        vertex(at, vc, light, bx, by, bz, u, v, nx, ny, nz);
        vertex(at, vc, light, cx, cy, cz, u, 0, nx, ny, nz);
        vertex(at, vc, light, dx, dy, dz, 0, 0, nx, ny, nz);
    }

    private static void vertex(PoseStack.Pose at, VertexConsumer vc, int light, float x, float y, float z, float u, float v,
                               float nx, float ny, float nz) {
        vc.addVertex(at, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(at, nx, ny, nz);
    }

    @Override
    public AABB getRenderBoundingBox(StoryMarkBlockEntity mark) {
        return new AABB(mark.getBlockPos()).inflate(1.2);
    }

    @Override
    public int getViewDistance() {
        return 32;
    }
}
