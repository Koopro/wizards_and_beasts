package at.koopro.wizardsandbeasts.client.story;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.vfx.VfxBudget;
import at.koopro.wizardsandbeasts.client.vfx.VfxQuads;
import at.koopro.wizardsandbeasts.client.vfx.VfxRenderTypes;
import at.koopro.wizardsandbeasts.network.story.OldTraceS2CPayload;
import at.koopro.wizardsandbeasts.world.story.OldTrace;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.NullMarked;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * An {@link OldTrace} drawn in gold dust: the specks drift together into the shape of whoever stood there, hold for a
 * while and are blown apart. The shapes are a Minecraft body's own boxes, so a figure reads as a person at once. In the
 * film the dust shows outlines without a face, and so it does here: nobody is named.
 */
@NullMarked
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class OldTraceVfx {

    private static final int GOLD = 0xFFD56A;
    private static final int PALE = 0xFFF2C0;
    private static final float GATHER = 26.0f;
    private static final float SCATTER = 30.0f;
    private static final int STEPS_LAST = 130;
    private static final double STRIDE = 0.62;
    private static final int SPECKS = 1000;

    /** One box of a body in texels: its middle from its pivot, half sizes, and how it is turned about the pivot. */
    private record Box(float px, float py, float pz, float cx, float cy, float cz, float hx, float hy, float hz, float xRot, float zRot) {}

    private record Speck(Vector3f at, Vector3f drift, float size, float phase, boolean pale) {}

    private record Shown(Vec3 at, List<Speck> specks, long from, long to) {}

    private record Print(Vec3 at, float yaw, boolean left, boolean paw, long from) {}

    private static final List<Shown> FIGURES = new ArrayList<>();
    private static final List<Print> PRINTS = new ArrayList<>();

    private OldTraceVfx() {}

    public static void play(OldTraceS2CPayload pkt) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        Vec3 origin = Vec3.atBottomCenterOf(pkt.mark());
        float turn = turn(pkt.facing());
        // The same mark asked again starts over instead of showing everybody twice.
        FIGURES.removeIf(shown -> shown.at().distanceToSqr(origin) < 30 * 30);
        PRINTS.removeIf(print -> print.at().distanceToSqr(origin) < 30 * 30);
        float share = Math.max(0.35f, VfxBudget.qualityScale());
        for (OldTrace.Figure figure : pkt.trace().figures()) {
            FIGURES.add(new Shown(origin.add(turned(figure.at(), turn)),
                    specks(figure, figure.yaw() + turn, Math.round(SPECKS * share * Math.clamp(figure.size() * figure.size(), 0.5f, 2.5f)), level.random),
                    now + figure.from(), now + Math.max(figure.to(), figure.from() + (int) GATHER)));
        }
        for (OldTrace.Walk walk : pkt.trace().walks()) {
            tread(walk, origin, turn, now);
        }
    }

    /** How far a scene drawn for a mark that faces south is turned, in degrees of yaw. */
    private static float turn(Direction facing) {
        return facing.toYRot();
    }

    private static Vec3 turned(Vec3 at, float yaw) {
        double rad = Math.toRadians(yaw);
        double c = Math.cos(rad);
        double s = Math.sin(rad);
        return new Vec3(at.x * c - at.z * s, at.y, at.x * s + at.z * c);
    }

    private static void tread(OldTrace.Walk walk, Vec3 origin, float turn, long now) {
        double left = 0.0;
        int count = 0;
        for (int i = 1; i < walk.points().size(); i++) {
            Vec3 a = origin.add(turned(walk.points().get(i - 1), turn));
            Vec3 b = origin.add(turned(walk.points().get(i), turn));
            Vec3 way = b.subtract(a);
            double length = way.horizontalDistance();
            float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
            for (double d = left; d < length; d += STRIDE) {
                PRINTS.add(new Print(a.add(way.scale(d / length)), yaw, count % 2 == 0, walk.paws(),
                        now + walk.from() + (long) count * walk.ticksPerStep()));
                count++;
                left = d + STRIDE - length;
            }
        }
    }

    // -- bodies -------------------------------------------------------------------------------------------------------

    private static Box limb(float px, float py, float pz, float hx, float length, float hz, float xRot, float zRot) {
        return new Box(px, py, pz, 0, -length / 2, 0, hx, length / 2, hz, xRot, zRot);
    }

    private static List<Box> body(OldTrace.Pose pose) {
        List<Box> boxes = new ArrayList<>();
        switch (pose) {
            case WOLF -> {
                // Lupin's shape in the film: long in the leg, hunched, the head low and forward.
                boxes.add(new Box(0, 21, 2, 0, 0, 0, 4.5f, 4.5f, 7, 24, 0));
                boxes.add(new Box(0, 24, 9, 0, 0, 3, 3, 3, 3.5f, 20, 0));
                boxes.add(new Box(0, 22, 15, 0, 0, 2, 1.5f, 1.5f, 3, 10, 0));
                boxes.add(new Box(-2.5f, 27, 10, 0, 1.5f, 0, 0.8f, 2, 0.8f, -20, 0));
                boxes.add(new Box(2.5f, 27, 10, 0, 1.5f, 0, 0.8f, 2, 0.8f, -20, 0));
                boxes.add(limb(-4, 22, 6, 1.5f, 21, 1.5f, -12, 0));
                boxes.add(limb(4, 22, 6, 1.5f, 21, 1.5f, 8, 0));
                boxes.add(limb(-3, 17, -4, 1.8f, 17, 1.8f, 14, 0));
                boxes.add(limb(3, 17, -4, 1.8f, 17, 1.8f, -8, 0));
            }
            case CREATURE -> {
                boxes.add(new Box(0, 5, 0, 0, 0, 0, 3, 3, 5, 0, 0));
                boxes.add(new Box(0, 7, 5, 0, 0, 2, 2, 2, 2.5f, 0, 0));
                boxes.add(limb(-2, 3, 3, 1, 3, 1, 0, 0));
                boxes.add(limb(2, 3, 3, 1, 3, 1, 0, 0));
                boxes.add(limb(-2, 3, -3, 1, 3, 1, 0, 0));
                boxes.add(limb(2, 3, -3, 1, 3, 1, 0, 0));
            }
            case LIE -> {
                boxes.add(new Box(0, 3, 0, 0, 0, 0, 4, 2, 6, 0, 0));
                boxes.add(new Box(0, 4, 10, 0, 0, 0, 4, 4, 4, 0, 0));
                boxes.add(new Box(-2, 3, -12, 0, 0, 0, 2, 2, 6, 0, 0));
                boxes.add(new Box(2, 3, -12, 0, 0, 0, 2, 2, 6, 0, 0));
                boxes.add(new Box(-6, 3, 0, 0, 0, 0, 2, 2, 6, 0, 0));
                boxes.add(new Box(6, 3, 0, 0, 0, 0, 2, 2, 6, 0, 0));
            }
            default -> {
                float drop = pose == OldTrace.Pose.SIT ? 10 : pose == OldTrace.Pose.KNEEL ? 6 : 0;
                float hip = 12 - drop;
                float armR = switch (pose) {
                    case CAST, REACH -> -85;
                    case CARRY -> -55;
                    case SIT, KNEEL -> -32;
                    default -> 6;
                };
                float armL = switch (pose) {
                    case REACH -> -85;
                    case CARRY -> -55;
                    case SIT, KNEEL -> -32;
                    case CAST -> 14;
                    default -> -6;
                };
                boxes.add(new Box(0, hip + 12, 0, 0, 4, 0, 4, 4, 4, pose == OldTrace.Pose.KNEEL ? 22 : 0, 0));
                boxes.add(new Box(0, hip, 0, 0, 6, 0, 4, 6, 2, 0, 0));
                boxes.add(limb(-6, hip + 11, 0, 2, 12, 2, armR, 0));
                boxes.add(limb(6, hip + 11, 0, 2, 12, 2, armL, 0));
                if (pose == OldTrace.Pose.SIT) {
                    boxes.add(limb(-2, hip + 1, 0, 2, 12, 2, -82, 0));
                    boxes.add(limb(2, hip + 1, 0, 2, 12, 2, -82, 0));
                } else if (pose == OldTrace.Pose.KNEEL) {
                    boxes.add(limb(-2, hip, 0, 2, 6, 2, 0, 0));
                    boxes.add(new Box(-2, 2, -4, 0, 0, 0, 2, 2, 5, 0, 0));
                    boxes.add(limb(2, hip, 0, 2, 7, 2, -80, 0));
                    boxes.add(limb(2, hip, 6, 2, 6, 2, 0, 0));
                } else {
                    boxes.add(limb(-2, hip, 0, 2, 12, 2, 0, 0));
                    boxes.add(limb(2, hip, 0, 2, 12, 2, 0, 0));
                }
                if (pose == OldTrace.Pose.CARRY) {
                    boxes.add(new Box(0, hip + 5, 9, 0, 0, 0, 5, 3.5f, 3, 0, 0));
                }
                if (pose == OldTrace.Pose.CAST) {
                    boxes.add(new Box(-6, hip + 11, 12, 0, -1, 4, 0.5f, 0.5f, 4, 0, 0));
                }
            }
        }
        return boxes;
    }

    /** Specks over every box, as many as its surface asks for, two in three of them on the edges so the outline reads. */
    private static List<Speck> specks(OldTrace.Figure figure, float yaw, int wanted, RandomSource random) {
        List<Box> boxes = body(figure.pose());
        float total = 0;
        for (Box b : boxes) {
            total += area(b);
        }
        List<Speck> out = new ArrayList<>(wanted);
        float scale = figure.size() * 0.9375f / 16.0f;
        for (Box b : boxes) {
            int n = Math.max(12, Math.round(wanted * area(b) / total));
            for (int i = 0; i < n; i++) {
                float[] p = {random.nextFloat() * 2 - 1, random.nextFloat() * 2 - 1, random.nextFloat() * 2 - 1};
                p[random.nextInt(3)] = random.nextBoolean() ? 1 : -1;
                if (i % 3 != 0) {
                    p[random.nextInt(3)] = random.nextBoolean() ? 1 : -1;
                }
                Vector3f at = new Vector3f(b.cx() + p[0] * b.hx(), b.cy() + p[1] * b.hy(), b.cz() + p[2] * b.hz())
                        .rotateX(b.xRot() * Mth.DEG_TO_RAD).rotateZ(b.zRot() * Mth.DEG_TO_RAD)
                        .add(b.px(), b.py(), b.pz()).mul(scale).rotateY(-yaw * Mth.DEG_TO_RAD);
                Vector3f drift = new Vector3f((random.nextFloat() - 0.5f) * 1.6f, random.nextFloat() * 0.9f,
                        (random.nextFloat() - 0.5f) * 1.6f);
                out.add(new Speck(at, drift, 0.018f + random.nextFloat() * 0.016f, random.nextFloat() * Mth.TWO_PI,
                        random.nextInt(5) == 0));
            }
        }
        return out;
    }

    private static float area(Box b) {
        return b.hx() * b.hy() + b.hy() * b.hz() + b.hx() * b.hz();
    }

    // -- drawing ------------------------------------------------------------------------------------------------------

    @SubscribeEvent
    static void onRenderLevel(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        Minecraft mc = Minecraft.getInstance();
        if (FIGURES.isEmpty() && PRINTS.isEmpty() || mc.level == null) {
            return;
        }
        long now = mc.level.getGameTime();
        FIGURES.removeIf(shown -> now > shown.to() + SCATTER);
        PRINTS.removeIf(print -> now > print.from() + STEPS_LAST);
        float time = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var camera = event.getLevelRenderState().cameraRenderState;
        Vector3f right = new Vector3f(1, 0, 0).rotate(camera.orientation);
        Vector3f up = new Vector3f(0, 1, 0).rotate(camera.orientation);
        PoseStack.Pose pose = event.getPoseStack().last();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = VfxRenderTypes.quad(VfxQuads.GLOW_DISC);
        VertexConsumer vc = buffers.getBuffer(type);
        for (Shown shown : FIGURES) {
            figure(vc, pose, shown, now, time, camera.pos, right, up);
        }
        for (Print print : PRINTS) {
            print(vc, pose, print, now - print.from() + time, camera.pos);
        }
        buffers.endBatch(type);
    }

    private static void figure(VertexConsumer vc, PoseStack.Pose pose, Shown shown, long now, float partial, Vec3 cam,
                               Vector3f right, Vector3f up) {
        float age = now - shown.from() + partial;
        if (age < 0) {
            return;
        }
        float left = shown.to() + SCATTER - now - partial;
        float in = Mth.clamp(age / GATHER, 0, 1);
        float out = Mth.clamp(left / SCATTER, 0, 1);
        float apart = (1 - in) * (1 - in) + (1 - out) * (1 - out);
        float alpha = Math.min(in, out);
        float ox = (float) (shown.at().x - cam.x);
        float oy = (float) (shown.at().y - cam.y);
        float oz = (float) (shown.at().z - cam.z);
        for (Speck s : shown.specks()) {
            float glint = 0.62f + 0.38f * Mth.sin(s.phase() + age * 0.21f);
            float sway = 0.012f * Mth.sin(s.phase() * 3 + age * 0.09f);
            float x = ox + s.at().x + s.drift().x * apart + sway;
            float y = oy + s.at().y + s.drift().y * apart + sway;
            float z = oz + s.at().z + s.drift().z * apart;
            int colour = Math.round(alpha * glint * 235) << 24 | (s.pale() ? PALE : GOLD);
            quad(vc, pose, x, y, z, right.x * s.size(), right.y * s.size(), right.z * s.size(),
                    up.x * s.size(), up.y * s.size(), up.z * s.size(), colour);
        }
    }

    /** A sole and a heel, or a paw's pad and two toes, flat on the ground. */
    private static void print(VertexConsumer vc, PoseStack.Pose pose, Print print, float age, Vec3 cam) {
        if (age < 0) {
            return;
        }
        float alpha = Math.min(Mth.clamp(age / 5, 0, 1), Mth.clamp((STEPS_LAST - age) / 40, 0, 1));
        int colour = Math.round(alpha * 225) << 24 | GOLD;
        float rad = print.yaw() * Mth.DEG_TO_RAD;
        float fx = -Mth.sin(rad);
        float fz = Mth.cos(rad);
        float sx = fz;
        float sz = -fx;
        float side = print.left() ? 0.13f : -0.13f;
        float x = (float) (print.at().x - cam.x) + sx * side;
        float y = (float) (print.at().y - cam.y) + 0.022f;
        float z = (float) (print.at().z - cam.z) + sz * side;
        if (print.paw()) {
            pad(vc, pose, x, y, z, fx, fz, sx, sz, -0.03f, 0, 0.07f, 0.06f, colour);
            pad(vc, pose, x, y, z, fx, fz, sx, sz, 0.09f, -0.05f, 0.035f, 0.045f, colour);
            pad(vc, pose, x, y, z, fx, fz, sx, sz, 0.09f, 0.05f, 0.035f, 0.045f, colour);
        } else {
            pad(vc, pose, x, y, z, fx, fz, sx, sz, 0.055f, 0, 0.058f, 0.085f, colour);
            pad(vc, pose, x, y, z, fx, fz, sx, sz, -0.1f, 0, 0.045f, 0.045f, colour);
        }
    }

    private static void pad(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float fx, float fz, float sx,
                            float sz, float ahead, float aside, float halfWide, float halfLong, int colour) {
        quad(vc, pose, x + fx * ahead + sx * aside, y, z + fz * ahead + sz * aside,
                sx * halfWide, 0, sz * halfWide, fx * halfLong, 0, fz * halfLong, colour);
    }

    /** The middle of the glow disc is plain white: a hard little square, like every other speck in this game. */
    private static void quad(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float ax, float ay, float az,
                             float bx, float by, float bz, int colour) {
        vertex(vc, pose, x - ax - bx, y - ay - by, z - az - bz, colour);
        vertex(vc, pose, x - ax + bx, y - ay + by, z - az + bz, colour);
        vertex(vc, pose, x + ax + bx, y + ay + by, z + az + bz, colour);
        vertex(vc, pose, x + ax - bx, y + ay - by, z + az - bz, colour);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, int colour) {
        vc.addVertex(pose, x, y, z).setColor(colour).setUv(0.5f, 0.5f).setLight(LightTexture.FULL_BRIGHT);
    }

    /** For a capture: whether anything is being shown. */
    public static boolean showing() {
        return !FIGURES.isEmpty() || !PRINTS.isEmpty();
    }

    @SubscribeEvent
    static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        FIGURES.clear();
        PRINTS.clear();
    }
}
