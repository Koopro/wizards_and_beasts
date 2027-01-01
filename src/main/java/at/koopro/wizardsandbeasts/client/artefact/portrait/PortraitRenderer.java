package at.koopro.wizardsandbeasts.client.artefact.portrait;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.artefact.portrait.PortraitLife;
import at.koopro.wizardsandbeasts.artefact.portrait.PortraitVisit;
import at.koopro.wizardsandbeasts.artefact.portrait.Portraits;
import at.koopro.wizardsandbeasts.artefact.portrait.Sitter;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.PaintingRenderer;
import net.minecraft.client.renderer.entity.state.PaintingRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Draws the wizarding portraits in layers: the canvas, whoever is in it, and the frame, which stands out from the
 * wall. Every other painting is left to vanilla.
 *
 * <p>A sheet ({@code textures/portrait}) holds the canvas, frame and back side by side, ten heads and four bodies. Sitters
 * move by whole pixels and are cut off at the frame, so the picture never stops being a Minecraft painting.
 */
@NullMarked
public final class PortraitRenderer extends PaintingRenderer {

    private static final float SHEET_W = 320f, SHEET_H = 144f;
    private static final int HEADS = 64, BODIES = 96, CELL = 32, BODY_H = 40, RIM = 3;
    /** The heads on a sheet, left to right. */
    private static final int FRONT = 0, LEFT = 1, RIGHT = 2, FAR_LEFT = 3, FAR_RIGHT = 4, DOWN = 5, BLINK = 6, SPEAK = 7,
            EXCLAIM = 8, SLEEP = 9;
    private static final double ATTENTION = 9.0;

    /** Somebody drawn in a frame; offsets in pixels from where they would sit. */
    private record Figure(Sitter sitter, int x, int y, int head, int body, int nod) {}

    public static final class State extends PaintingRenderState {
        @Nullable Sitter sitter;
        @Nullable Figure owner;
        @Nullable Figure guest;
        float swing;
        float widest;
    }

    public PortraitRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public PaintingRenderState createRenderState() {
        return new State();
    }

    @Override
    protected AABB getBoundingBoxForCulling(Painting painting) {
        AABB box = super.getBoundingBoxForCulling(painting);
        return Sitter.of(painting) != null && Portraits.life(painting).openedAt() != 0 ? box.inflate(3.0) : box;
    }

    @Override
    public void extractRenderState(Painting painting, PaintingRenderState base, float partialTick) {
        super.extractRenderState(painting, base, partialTick);
        if (!(base instanceof State state)) {
            return;
        }
        Sitter sitter = Sitter.of(painting);
        state.sitter = sitter;
        state.owner = null;
        state.guest = null;
        if (sitter == null) {
            return;
        }
        Level level = painting.level();
        long now = level.getGameTime();
        float time = now + partialTick;
        PortraitLife life = Portraits.life(painting);
        state.swing = life.swing(time);
        state.widest = state.swing > 0f && againstWall(painting, sitter) ? 87f : 104f;
        int seed = painting.getUUID().hashCode() & 0xFFFF;
        PortraitVisit guest = life.guest().orElse(null);
        PortraitVisit away = life.away().orElse(null);
        float guestOut = guest == null ? 2f : guest.outOfHost(time);
        boolean together = guest != null && guest.together(now);
        int half = sitter.width() * 8;

        // the owner moves up for company
        int aside = guest == null ? 0 : -guest.hostSide() * Math.round(Mth.clamp(1.6f - guestOut * 1.6f, 0f, 1f) * (half - 9));
        float out = away == null ? 0f : away.outOfHome(time);
        if (out < 1f) {
            if (out > 0f) {
                state.owner = walking(sitter, away.homeSide(), out, 0, half, time, time < away.arrives());
            } else if (life.asleep(now, level.getDayTime())) {
                state.owner = new Figure(sitter, aside, 0, SLEEP, 0, ((now + seed) / 28 & 1) == 0 ? 0 : 1);
            } else {
                boolean talks = now < life.talksUntil() || together && turnToTalk(now, seed);
                int head = talks ? mouth(now, seed) : together && guest != null ? look(guest.hostSide(), now, seed)
                        : attention(painting, sitter, now, seed);
                int body = talks && ((now + seed) / 22 & 1) == 0 ? 1 : 0;
                state.owner = new Figure(sitter, aside, 0, head, body, 0);
            }
        }
        if (guest != null && guestOut <= 1f) {
            Sitter who = guest.sitter();
            int stand = guest.hostSide() * (half - 8);
            if (guestOut > 0f) {
                state.guest = walking(who, guest.hostSide(), guestOut, stand, half, time, time >= guest.departs());
            } else {
                boolean talks = !turnToTalk(now, seed) && now >= life.talksUntil();
                state.guest = new Figure(who, stand, 0, talks ? mouth(now, seed + 7) : look(-guest.hostSide(), now, seed), talks && (now / 26 & 1) == 0 ? 1 : 0, 0);
            }
        }
    }

    /** In a corner it opens only as far as the wall beside its hinges. */
    private static boolean againstWall(Painting painting, Sitter sitter) {
        Vec3 beside = painting.getBoundingBox().getCenter().add(painting.getDirection().getUnitVec3().scale(0.3))
                .add(painting.getDirection().getClockWise().getUnitVec3().scale(sitter.width() / 2.0 + 0.3));
        BlockPos pos = BlockPos.containing(beside);
        return !painting.level().getBlockState(pos).getCollisionShape(painting.level(), pos).isEmpty();
    }

    /** Two in one frame speak by turns. */
    private static boolean turnToTalk(long now, int seed) {
        return Mth.murmurHash3Mixer((int) (now / 45) + seed) % 2 == 0;
    }

    private static int mouth(long now, int seed) {
        return switch (Math.floorMod(Mth.murmurHash3Mixer((int) (now / 3) * 31 + seed), 5)) {
            case 0, 1 -> SPEAK;
            case 2, 3 -> EXCLAIM;
            default -> FRONT;
        };
    }

    private static int look(int side, long now, int seed) {
        return (now + seed) % 97 < 18 ? FRONT : side < 0 ? FAR_LEFT : FAR_RIGHT;
    }

    /** Out of the frame or into it: two steps a second, by whole pixels, looking where they go. */
    private static Figure walking(Sitter sitter, int side, float out, int stand, int half, float time, boolean leaving) {
        int edge = side * (half + CELL / 2);
        int step = (int) (time / 5f);
        int direction = leaving ? side : -side;
        return new Figure(sitter, Math.round(Mth.lerp(out, stand, edge)), (step & 1) == 0 ? 0 : -1,
                direction < 0 ? FAR_LEFT : FAR_RIGHT, 2 + (step & 1), 0);
    }

    /** Where a sitter at leisure looks: at whoever stands before the picture, or about the room. */
    private static int attention(Painting painting, Sitter sitter, long now, int seed) {
        if ((now + seed) % 84 < 3) {
            return BLINK;
        }
        Vec3 eyes = new Vec3(painting.getX(), painting.getBoundingBox().maxY - (sitter.neck() - 6) / 16.0, painting.getZ());
        Player watched = null;
        double nearest = ATTENTION * ATTENTION;
        for (Player player : painting.level().players()) {
            double distance = player.getEyePosition().distanceToSqr(eyes);
            if (distance < nearest && !player.isInvisible() && !player.isSpectator()
                    && player.position().subtract(eyes).dot(painting.getDirection().getUnitVec3()) > 0) {
                nearest = distance;
                watched = player;
            }
        }
        if (watched == null) {
            return switch (Math.floorMod(Mth.murmurHash3Mixer((int) ((now + seed) / 70) + seed), 6)) {
                case 0 -> LEFT;
                case 1 -> RIGHT;
                case 2 -> DOWN;
                default -> FRONT;
            };
        }
        Vec3 to = watched.getEyePosition().subtract(eyes);
        double side = Math.toDegrees(Math.atan2(to.dot(painting.getDirection().getCounterClockWise().getUnitVec3()),
                to.dot(painting.getDirection().getUnitVec3())));
        if (Math.abs(side) > 48) {
            return side < 0 ? FAR_LEFT : FAR_RIGHT;
        }
        if (Math.abs(side) > 16) {
            return side < 0 ? LEFT : RIGHT;
        }
        return to.y < -0.45 * to.horizontalDistance() ? DOWN : FRONT;
    }

    @Override
    public void submit(PaintingRenderState base, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!(base instanceof State state) || state.sitter == null) {
            super.submit(base, pose, collector, camera);
            return;
        }
        Sitter sitter = state.sitter;
        int w = sitter.width() * 16;
        int h = sitter.height() * 16;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.direction.get2DDataValue() * 90));
        if (state.swing > 0f) {
            pose.translate(w / 32f, 0f, 1 / 32f);
            pose.mulPose(Axis.YP.rotationDegrees(-state.widest * state.swing));
            pose.translate(-w / 32f, 0f, -1 / 32f);
        }
        int[] light = state.lightCoordsPerBlock.clone();
        collector.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(sheet(sitter)), (at, to) -> {
            Canvas canvas = new Canvas(at, to, light, w, h);
            canvas.box();
            canvas.flat(0, 0, 0, 0, w, h, -0.010f, 0);
        });
        if (state.guest != null) {
            figure(state.guest, sitter, w, h, light, pose, collector, -0.0145f);
        }
        if (state.owner != null) {
            figure(state.owner, sitter, w, h, light, pose, collector, -0.0235f);
        }
        collector.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(sheet(sitter)), (at, to) ->
                new Canvas(at, to, light, w, h).flat(w, 0, 0, 0, w, h, Canvas.FRONT, 0));
        pose.popPose();
    }

    private static Identifier sheet(Sitter sitter) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "textures/portrait/" + sitter.getSerializedName() + ".png");
    }

    private static void figure(Figure figure, Sitter host, int w, int h, int[] light, PoseStack pose,
                               SubmitNodeCollector collector, float z) {
        int neck = host.neck() + (figure.sitter() == host ? 0 : figure.sitter().drop() - host.drop()) + figure.y();
        int left = w / 2 - CELL / 2 + figure.x();
        collector.submitCustomGeometry(pose, RenderTypes.entityCutoutNoCull(sheet(figure.sitter())), (at, to) -> {
            Canvas canvas = new Canvas(at, to, light, w, h);
            canvas.flat(figure.body() * CELL, BODIES, left, neck - 2, CELL, BODY_H, z, RIM);
            canvas.flat(figure.head() * CELL, HEADS, left, neck - 24 + figure.nod(), CELL, CELL, z - 0.0045f, RIM);
        });
    }

    /** Writes pixel rectangles of a sheet onto the picture, cut at its rim and lit block by block. */
    private record Canvas(PoseStack.Pose pose, VertexConsumer out, int[] light, int w, int h) {

        static final float BACK = 1 / 32f, FRONT = -1 / 32f - 0.035f;

        /** The sheet's pixels from ({@code u}, {@code v}) laid at ({@code x}, {@code y}), as the viewer sees them. */
        void flat(int u, int v, int x, int y, int width, int height, float z, int rim) {
            int x0 = Math.max(x, rim), x1 = Math.min(x + width, w - rim);
            int y0 = Math.max(y, rim), y1 = Math.min(y + height, h - rim);
            for (int top = y0; top < y1; top = nextBlock(top)) {
                int bottom = Math.min(nextBlock(top), y1);
                for (int from = x0; from < x1; from = nextBlock(from)) {
                    int until = Math.min(nextBlock(from), x1);
                    int lit = lightAt(from, top);
                    float u0 = (u + from - x) / SHEET_W, u1 = (u + until - x) / SHEET_W;
                    float v0 = (v + top - y) / SHEET_H, v1 = (v + bottom - y) / SHEET_H;
                    vertex(from, bottom, z, u0, v1, lit, 0, 0, -1);
                    vertex(until, bottom, z, u1, v1, lit, 0, 0, -1);
                    vertex(until, top, z, u1, v0, lit, 0, 0, -1);
                    vertex(from, top, z, u0, v0, lit, 0, 0, -1);
                }
            }
        }

        /** The frame's sides, outer and inner, in its own dark gold, and the boards and stretcher at its back. */
        void box() {
            float gold = (w + 0.5f) / SHEET_W, goldV = 8.5f / SHEET_H;
            float dark = (w + w - 0.5f) / SHEET_W;
            side(0, 0, 0, h, FRONT, BACK, gold, goldV, 1, 0);
            side(w, h, w, 0, FRONT, BACK, dark, goldV, -1, 0);
            side(w, 0, 0, 0, FRONT, BACK, gold, goldV, 0, 1);
            side(0, h, w, h, FRONT, BACK, dark, goldV, 0, -1);
            float shade = (w + 2.5f) / SHEET_W;
            side(RIM, h - RIM, RIM, RIM, FRONT, 0f, shade, goldV, -1, 0);
            side(w - RIM, RIM, w - RIM, h - RIM, FRONT, 0f, shade, goldV, 1, 0);
            side(RIM, RIM, w - RIM, RIM, FRONT, 0f, shade, goldV, 0, -1);
            side(w - RIM, h - RIM, RIM, h - RIM, FRONT, 0f, shade, goldV, 0, 1);
            // the back has its own picture, the third on the sheet, as somebody in the opening sees it
            int lit = lightAt(0, 0);
            float u0 = 2f * w / SHEET_W, u1 = 3f * w / SHEET_W, v1 = h / SHEET_H;
            vertex(w, h, BACK, u0, v1, lit, 0, 0, 1);
            vertex(0, h, BACK, u1, v1, lit, 0, 0, 1);
            vertex(0, 0, BACK, u1, 0f, lit, 0, 0, 1);
            vertex(w, 0, BACK, u0, 0f, lit, 0, 0, 1);
        }

        private void side(int xa, int ya, int xb, int yb, float near, float far, float u, float v, int nx, int ny) {
            int lit = lightAt(Math.min(xa, w - 1), Math.min(ya, h - 1));
            vertex(xa, ya, near, u, v, lit, nx, ny, 0);
            vertex(xb, yb, near, u, v, lit, nx, ny, 0);
            vertex(xb, yb, far, u, v, lit, nx, ny, 0);
            vertex(xa, ya, far, u, v, lit, nx, ny, 0);
        }

        private static int nextBlock(int pixel) {
            return (pixel / 16 + 1) * 16;
        }

        /** Vanilla counts the blocks from the viewer's right and from the floor. */
        private int lightAt(int x, int y) {
            int i = w / 16 - 1 - x / 16 + (h / 16 - 1 - y / 16) * (w / 16);
            return i >= 0 && i < light.length ? light[i] : light[0];
        }

        private void vertex(float x, float y, float z, float u, float v, int lit, int nx, int ny, int nz) {
            out.addVertex(pose, (w / 2f - x) / 16f, (h / 2f - y) / 16f, z).setColor(-1).setUv(u, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(lit).setNormal(pose, nx, ny, nz);
        }
    }
}
