package at.koopro.wizardsandbeasts.client.beam;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Draws <strong>one</strong> straight beam segment as an oriented box with concentric bloom
 * layers. A {@link BeamShape} calls this once (laser) or many times (lightning). Nothing here
 * knows about the beam's overall shape — that is the shape's job.
 *
 * <p>Because {@code SubmitNodeCollector.submitCustomGeometry} hands back an immutable
 * {@link com.mojang.blaze3d.vertex.PoseStack.Pose} rather than a push/poppable {@code PoseStack},
 * orientation is applied to a scratch {@link Matrix4f} set from the base pose per segment instead of
 * {@code poseStack.mulPose(...)}. The rotation sequence — and therefore the math — is identical.
 */
public final class BeamGeometry {

    /** Reused per segment; see {@link #segment}. */
    private static final Matrix4f SCRATCH = new Matrix4f();

    /** One pixel in blocks. Style sizes are authored in pixels to match Blockbench models. */
    private static final float PX = 1f / 16f;

    private BeamGeometry() {}

    /** Draw the glow: the shells, the sparks along the rod, the flare's shells and the sparks at the end. */
    static final int GLOW = 1;
    /** Draw the core: the rod, its spine and the flare's hot centre. */
    static final int CORE = 2;
    static final int ALL = GLOW | CORE;

    /**
     * Draws a whole beam path in this style, in as many draws as its blending needs (see
     * {@link BeamStyle#splitPasses}). Every shape ends here: a laser is a path of two points, a bolt its jittered
     * joints, a tether its sagging curve.
     *
     * <p>In one draw everything glowing goes first and the cores last, over the whole path rather than segment by
     * segment: the translucent type keeps emission order and culls back faces, so a core emitted before the next
     * segment's shells was painted over at every joint of a bolt (capture, 2026-12-22).
     *
     * @param path     joints from the wand to the end, in the pose's space; at least two
     * @param progress 0..1 of the path grown in, spread over its segments so a bolt grows piece by piece
     * @param seed     per-caster seed, for the sparks
     */
    static void submitPath(BeamStyle style, Vec3[] path, float progress, int seed, PoseStack poseStack,
                           SubmitNodeCollector collector, int ticks, float partialTick) {
        if (path.length < 2 || progress <= 0f) {
            return;
        }
        if (style.splitPasses()) {
            collector.submitCustomGeometry(poseStack, BeamRenderTypes.BEAM_ADDITIVE, (pose, consumer) ->
                    drawPath(style, path, progress, seed, pose.pose(), consumer, ticks, partialTick, GLOW));
            collector.submitCustomGeometry(poseStack, BeamRenderTypes.translucent(), (pose, consumer) ->
                    drawPath(style, path, progress, seed, pose.pose(), consumer, ticks, partialTick, CORE));
        } else {
            BeamStyle drawn = BeamRenderTypes.graded(style);
            collector.submitCustomGeometry(poseStack, BeamRenderTypes.forStyle(style), (pose, consumer) -> {
                drawPath(drawn, path, progress, seed, pose.pose(), consumer, ticks, partialTick, GLOW);
                drawPath(drawn, path, progress, seed, pose.pose(), consumer, ticks, partialTick, CORE);
            });
        }
    }

    /** One pass ({@link #GLOW} or {@link #CORE}) over every grown segment of {@code path}, plus flare and end. */
    static void drawPath(BeamStyle style, Vec3[] path, float progress, int seed, Matrix4f basePose,
                         VertexConsumer consumer, int ticks, float partialTick, int pass) {
        int segments = path.length - 1;
        Vec3 reached = path[0];
        for (int i = 0; i < segments; i++) {
            float segStart = (float) i / segments;
            float segEnd = (float) (i + 1) / segments;
            float segProgress = progress <= segStart ? 0f
                    : progress >= segEnd ? 1f
                    : (progress - segStart) / (segEnd - segStart);
            if (segProgress <= 0f) {
                break;
            }
            segment(style, path[i], path[i + 1], segProgress, basePose, consumer, ticks, partialTick, pass);
            reached = path[i].lerp(path[i + 1], segProgress);
        }
        if (style.flareSize() > 0) {
            flare(style, path[0], basePose, consumer, ticks, partialTick, pass);
        }
        if ((pass & GLOW) != 0 && progress >= 1f && style.endSparks() > 0f) {
            endSparks(style, reached, seed, basePose, consumer, ticks);
        }
    }

    /** Both passes of one segment, in the order a single draw needs them. */
    static void segment(BeamStyle style, Vec3 from, Vec3 to, float progress,
                        Matrix4f basePose, VertexConsumer consumer,
                        int ticks, float partialTick) {
        segment(style, from, to, progress, basePose, consumer, ticks, partialTick, GLOW);
        segment(style, from, to, progress, basePose, consumer, ticks, partialTick, CORE);
    }

    /**
     * @param from   segment start, in the same space as the base pose (i.e. entity-relative)
     * @param to     segment end
     * @param progress 0..1 fraction of the {@code from→to} length that has grown in
     * @param basePose the matrix the collector's callback handed us (entity → camera)
     * @param pass   {@link #GLOW}, {@link #CORE} or both
     */
    static void segment(BeamStyle style, Vec3 from, Vec3 to, float progress,
                        Matrix4f basePose, VertexConsumer consumer,
                        int ticks, float partialTick, int pass) {
        if (progress <= 0f) {
            return;
        }
        float length = (float) (from.distanceTo(to) * progress);
        if (length < 1e-4f) {
            return;
        }

        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));

        // Copy the base pose, translate to the segment origin, then orient. The final +90° about X
        // turns "box grows up (+Y)" into "box grows along the beam direction", which lets the box
        // build stupidly along local +Y below without knowing anything about the aim.
        // One scratch matrix and in-place rotations: this runs per segment per frame (a lightning chain is several
        // segments, a clash several chains), and the copy plus four quaternions were all garbage. Render thread only,
        // and segments never nest, so sharing the scratch is safe.
        Matrix4f m = SCRATCH.set(basePose);
        m.translate((float) from.x, (float) from.y, (float) from.z);
        m.rotateY((float) Math.toRadians(-yaw));
        m.rotateX((float) Math.toRadians(pitch));
        m.rotateX((float) (Math.PI / 2.0));
        if (style.spin() != 0f) {
            m.rotateY((float) Math.toRadians(((ticks + partialTick) * style.spin()) % 360f));
        }

        // Everything below sits on the texel grid (VISUAL_STYLE_GUIDE §2, §7): whole-pixel sizes,
        // flat tones, no sub-pixel falloff. Each glow shell is one whole pixel outside the last, a flat
        // step of a ramp from the core tone to the glow tone; up to six of them (2026-12-22, the owner
        // asked for beams as thick and lit as Palladium's), so the light is in the stack of hard steps,
        // never in a smooth gradient.
        int wPx = Math.max(1, Math.round(style.width()));
        int hPx = Math.max(1, Math.round(style.height()));
        float halfW = wPx * PX * 0.5f;
        float halfH = hPx * PX * 0.5f;
        int shells = Math.min(style.bloomLayers(), BeamStyle.MAX_SHELLS);

        if ((pass & GLOW) != 0) {
            // INNER GLOW — emitted outermost first: the translucent type keeps emission order and culls back faces,
            // so each nested box lays its front over the one outside it. Drawn the other way round, the shells' front
            // faces covered one another and a white-cored jet came out pastel (capture, 2026-11-17).
            float wave = pulseWave(style, ticks, partialTick);
            for (int i = shells; i >= 1; i--) {
                float t = shells == 1 ? 1f : (i - 1) / (float) (shells - 1);
                int tone = mix(mix(style.coreColor(), style.glowColor(), 0.5f), style.glowColor(), t);
                float d = i * PX;
                // The pulse breathes the outer shells hardest: the rod stays put, the light around it swells.
                float breath = i == shells && shells > 1 ? wave * wave : wave;
                emitBox(m, consumer, -halfW - d, -d, -halfH - d, halfW + d, length + d, halfH + d,
                        tone, style.glowOpacity() * shellStep(i, shells) * breath);
            }

            // OUTER GLOW — sparse single pixels just outside the shells, on the four faces of the grid,
            // re-rolled every two ticks so they crawl along the beam. Transparency here is sparseness,
            // not a gradient: each spark is a whole pixel at one opacity. The share lit is the style's
            // sparkDensity out of 256 (0.375 → 96, the value this renderer shipped with).
            int sparkChance = Math.round(Mth.clamp(style.sparkDensity(), 0f, 1f) * 256f);
            if (style.glowOpacity() > 0f && sparkChance > 0) {
                float reach = (Math.max(wPx, hPx) * 0.5f + shells + 1) * PX;
                int seed = Float.floatToIntBits((float) from.x) * 31 + Float.floatToIntBits((float) from.z) * 17
                        + Float.floatToIntBits((float) from.y);
                int bucket = ticks / 2;
                int steps = (int) (length / (SPARK_SPACING * PX));
                for (int k = 0; k < steps; k++) {
                    int h = hash(seed, k, bucket);
                    if ((h & 0xFF) >= sparkChance) {
                        continue;
                    }
                    float y = (k * SPARK_SPACING + ((h >>> 8) % SPARK_SPACING)) * PX;
                    float side = ((h >>> 12) & 1) == 0 ? reach : -reach;
                    boolean onX = ((h >>> 13) & 1) == 0;
                    float x = onX ? side : 0f;
                    float z = onX ? 0f : side;
                    emitBox(m, consumer, x - PX * 0.5f, y, z - PX * 0.5f, x + PX * 0.5f, y + PX, z + PX * 0.5f,
                            mix(style.glowColor(), 0xFFFFFF, 0.35f), style.glowOpacity() * SPARK_OPACITY);
                }
            }
        }

        // CORE — the solid rod, plus a one-pixel spine in the lit tone when the rod is wide enough
        // to carry one, so the centre reads as structure and not as a flat bar.
        if ((pass & CORE) != 0 && style.coreOpacity() > 0f) {
            emitBox(m, consumer, -halfW, 0, -halfH, halfW, length, halfH, style.coreColor(), style.coreOpacity());
            if (wPx >= 2 && hPx >= 2) {
                emitBox(m, consumer, -PX * 0.5f, 0, -PX * 0.5f, PX * 0.5f, length, PX * 0.5f,
                        mix(style.coreColor(), 0xFFFFFF, 0.6f), style.coreOpacity());
            }
        }
    }

    /**
     * The muzzle flare: a cube of the core's light at the wand tip, {@code flareSize} pixels across, wrapped in up to
     * two of the beam's shells, swelling with the pulse by one whole pixel. Axis-aligned on purpose: it is a knot of
     * light where the spell leaves the wand, not part of the rod.
     */
    static void flare(BeamStyle style, Vec3 at, Matrix4f basePose, VertexConsumer consumer, int ticks,
                      float partialTick, int pass) {
        Matrix4f m = SCRATCH.set(basePose);
        m.translate((float) at.x, (float) at.y, (float) at.z);
        float wave = pulseWave(style, ticks, partialTick);
        int size = style.flareSize() + (style.pulse() > 0f && wave > 1f - style.pulse() * 0.5f ? 1 : 0);
        float half = size * PX * 0.5f;
        int shells = Math.min(2, Math.min(style.bloomLayers(), BeamStyle.MAX_SHELLS));
        if ((pass & GLOW) != 0) {
            for (int i = shells; i >= 1; i--) {
                float d = half + i * PX;
                emitBox(m, consumer, -d, -d, -d, d, d, d, i == 1 ? mix(style.coreColor(), style.glowColor(), 0.5f)
                        : style.glowColor(), style.glowOpacity() * SHELL_STEPS[i - 1] * wave);
            }
        }
        if ((pass & CORE) != 0 && style.coreOpacity() > 0f) {
            emitBox(m, consumer, -half, -half, -half, half, half, half, mix(style.coreColor(), 0xFFFFFF, 0.6f),
                    style.coreOpacity());
        }
    }

    /**
     * Sparks thrown off where the beam ends: whole-pixel cubes scattered in a ball a few pixels past the beam's own
     * glow, re-rolled every two ticks. {@code endSparks} is the share of {@value #END_SPARK_CANDIDATES} candidates lit.
     * The server's impact burst still marks a hit on a body; these mark that the beam is pouring into something.
     */
    static void endSparks(BeamStyle style, Vec3 at, int seed, Matrix4f basePose, VertexConsumer consumer, int ticks) {
        int lit = Math.round(Mth.clamp(style.endSparks(), 0f, 1f) * END_SPARK_CANDIDATES);
        if (lit <= 0 || style.glowOpacity() <= 0f) {
            return;
        }
        Matrix4f m = SCRATCH.set(basePose);
        m.translate((float) at.x, (float) at.y, (float) at.z);
        int shells = Math.min(style.bloomLayers(), BeamStyle.MAX_SHELLS);
        int radius = Math.round(Math.max(style.width(), style.height()) * 0.5f) + shells + 3;
        int bucket = ticks / 2;
        for (int k = 0; k < lit; k++) {
            int h = hash(seed, k + 7919, bucket);
            // Whole-pixel offsets inside the cube of the radius, so every spark sits on the texel grid.
            int x = Math.floorMod(h, 2 * radius + 1) - radius;
            int y = Math.floorMod(h >>> 8, 2 * radius + 1) - radius;
            int z = Math.floorMod(h >>> 16, 2 * radius + 1) - radius;
            int tone = (h & 0x40) == 0 ? mix(style.glowColor(), 0xFFFFFF, 0.45f) : style.glowColor();
            emitBox(m, consumer, x * PX, y * PX, z * PX, (x + 1) * PX, (y + 1) * PX, (z + 1) * PX,
                    tone, style.glowOpacity());
        }
    }

    /**
     * The pulse as a brightness factor in {@code [1 - pulse, 1]}, a sine over {@code pulseTicks}. 1 when the style
     * does not pulse.
     */
    static float pulseWave(BeamStyle style, int ticks, float partialTick) {
        float amount = Mth.clamp(style.pulse(), 0f, 1f);
        if (amount <= 0f) {
            return 1f;
        }
        float period = Math.max(2, style.pulseTicks());
        float phase = ((ticks + partialTick) % period) / period;
        float sine = 0.5f + 0.5f * Mth.sin(phase * (float) (Math.PI * 2.0));
        return 1f - amount * (1f - sine);
    }

    /**
     * The opacity step of shell {@code i} (1 = innermost) of {@code shells}. Up to two shells keep the stepped pair
     * the renderer always drew (a bright band, a faint edge). From three on it is a straight ramp from 0.9 down to
     * 0.12, so six shells read as one thick column of light that thins at its rim rather than as six rings.
     */
    static float shellStep(int i, int shells) {
        if (shells <= SHELL_STEPS.length) {
            return SHELL_STEPS[i - 1];
        }
        return 0.9f - 0.78f * (i - 1) / (shells - 1);
    }

    /**
     * A spell bolt in flight: the beam's rod and shells, but drawn as a comet that is thick at the head and thins in
     * whole-pixel steps toward the tail. A bolt drawn as {@link #segment} was a uniform rod in a uniform box, which
     * read as a lit tube carried through the air rather than as a jet of light (spell showcase, 2026-12-16).
     *
     * <p>Head third: the full core with its spine; middle: a pixel thinner; last sixth: one pixel at reduced opacity.
     * The shells only wrap the front of the bolt, the outer one less of it than the inner, so the colour gathers at
     * the head. No sparks: the bolt's own trail particles do that job behind it.
     *
     * @param tail where the jet's tail is drawn, in the base pose's space
     * @param head the bolt itself
     */
    public static void comet(BeamStyle style, Vec3 tail, Vec3 head, Matrix4f basePose, VertexConsumer consumer) {
        float length = (float) tail.distanceTo(head);
        if (length < 1e-4f) {
            return;
        }
        double dx = head.x - tail.x;
        double dy = head.y - tail.y;
        double dz = head.z - tail.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90f;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        Matrix4f m = SCRATCH.set(basePose);
        m.translate((float) tail.x, (float) tail.y, (float) tail.z);
        m.rotateY((float) Math.toRadians(-yaw));
        m.rotateX((float) Math.toRadians(pitch));
        m.rotateX((float) (Math.PI / 2.0));

        int wPx = Math.max(1, Math.round(style.width()));
        int hPx = Math.max(1, Math.round(style.height()));
        // A bolt keeps its two shells whatever the beam renderer can draw: the comet shape is authored for two.
        int shells = Math.min(style.bloomLayers(), COMET_SHELL_REACH.length);
        for (int i = shells; i >= 1; i--) {
            float t = shells == 1 ? 1f : (i - 1) / (float) (shells - 1);
            int tone = mix(mix(style.coreColor(), style.glowColor(), 0.5f), style.glowColor(), t);
            float d = i * PX;
            float from = length * (1f - COMET_SHELL_REACH[i - 1]);
            emitBox(m, consumer, -wPx * PX * 0.5f - d, from, -hPx * PX * 0.5f - d,
                    wPx * PX * 0.5f + d, length + d, hPx * PX * 0.5f + d,
                    tone, style.glowOpacity() * SHELL_STEPS[i - 1]);
        }
        if (style.coreOpacity() <= 0f) {
            return;
        }
        float headFrom = length * COMET_HEAD_FROM;
        float midFrom = length * COMET_MID_FROM;
        emitBox(m, consumer, -wPx * PX * 0.5f, headFrom, -hPx * PX * 0.5f, wPx * PX * 0.5f, length, hPx * PX * 0.5f,
                style.coreColor(), style.coreOpacity());
        if (wPx >= 2 && hPx >= 2) {
            emitBox(m, consumer, -PX * 0.5f, headFrom, -PX * 0.5f, PX * 0.5f, length, PX * 0.5f,
                    mix(style.coreColor(), 0xFFFFFF, 0.6f), style.coreOpacity());
        }
        int midW = Math.max(1, wPx - 1);
        int midH = Math.max(1, hPx - 1);
        emitBox(m, consumer, -midW * PX * 0.5f, midFrom, -midH * PX * 0.5f, midW * PX * 0.5f, headFrom,
                midH * PX * 0.5f, style.coreColor(), style.coreOpacity());
        emitBox(m, consumer, -PX * 0.5f, 0, -PX * 0.5f, PX * 0.5f, midFrom, PX * 0.5f,
                mix(style.coreColor(), style.glowColor(), 0.5f), style.coreOpacity() * 0.6f);
    }

    /** How much of a comet's length each shell wraps, from the head back: inner shell first. */
    static final float[] COMET_SHELL_REACH = {0.7f, 0.4f};
    /** Fractions of a comet's length (from the tail) where the full-width head and the thinner middle begin. */
    static final float COMET_HEAD_FROM = 0.55f;
    static final float COMET_MID_FROM = 0.18f;

    /**
     * Inner-glow opacity per shell for one or two shells, stepped: a bright band, then a faint edge. More shells use
     * the ramp in {@link #shellStep}; the comet always draws these two.
     */
    private static final float[] SHELL_STEPS = {0.65f, 0.28f};
    /** Spark candidates around a beam's end; {@code endSparks} lights a share of them. */
    static final int END_SPARK_CANDIDATES = 16;
    /** One spark candidate per this many pixels of beam. */
    private static final int SPARK_SPACING = 3;
    private static final float SPARK_OPACITY = 1.0f;

    private static int hash(int seed, int k, int bucket) {
        int h = seed * 0x9E3779B1 ^ k * 0x85EBCA77 ^ bucket * 0xC2B2AE3D;
        h ^= h >>> 15;
        h *= 0x2545F491;
        h ^= h >>> 13;
        return h;
    }

    static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    /**
     * Draws all 6 faces of the box. The caps matter under additive blending: without them a segment
     * end is the one place where light does not accumulate, so segment ends read darker than the
     * middle — visible as a dark notch at every joint of a {@link Lightning} chain and as a blunt,
     * unlit stub at the muzzle and impact point of a {@link Laser}.
     */
    private static void emitBox(Matrix4f m, VertexConsumer c, float x0, float y0, float z0,
                                float x1, float y1, float z1, int rgb, float alpha) {
        float a = Mth.clamp(alpha, 0f, 1f);
        if (a <= 0f) {
            return;
        }
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float bl = (rgb & 0xFF) / 255f;

        // Outward-CCW winding. The additive pipeline draws both sides (see BeamRenderTypes), so the
        // far wall of the tube adds light too; the translucent one still culls back faces.
        quad(m, c, r, g, bl, a, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1); // +X
        quad(m, c, r, g, bl, a, x0, y0, z1, x0, y1, z1, x0, y1, z0, x0, y0, z0); // -X
        quad(m, c, r, g, bl, a, x1, y0, z1, x1, y1, z1, x0, y1, z1, x0, y0, z1); // +Z
        quad(m, c, r, g, bl, a, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0); // -Z
        // Caps. Local +Y is the beam direction, so these are the far and near ends of the segment.
        quad(m, c, r, g, bl, a, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0); // +Y
        quad(m, c, r, g, bl, a, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1); // -Y
    }

    private static void quad(Matrix4f m, VertexConsumer c, float r, float g, float b, float a,
                             float x0, float y0, float z0, float x1, float y1, float z1,
                             float x2, float y2, float z2, float x3, float y3, float z3) {
        vertex(c, m, x0, y0, z0, r, g, b, a);
        vertex(c, m, x1, y1, z1, r, g, b, a);
        vertex(c, m, x2, y2, z2, r, g, b, a);
        vertex(c, m, x3, y3, z3, r, g, b, a);
    }

    /** Carries everything the beacon's format wants as well; a format without these parts skips them. */
    private static void vertex(VertexConsumer c, Matrix4f m, float x, float y, float z, float r, float g, float b, float a) {
        c.addVertex(m, x, y, z).setColor(r, g, b, a).setUv(0.5f, 0.5f).setLight(LightTexture.FULL_BRIGHT).setNormal(0f, 1f, 0f);
    }
}
