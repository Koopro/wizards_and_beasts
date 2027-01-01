package at.koopro.wizardsandbeasts.client.pose;

import at.koopro.wizardsandbeasts.client.pose.CastGesture.Key;
import at.koopro.wizardsandbeasts.client.pose.CastPoseConstants.CastPose;
import at.koopro.wizardsandbeasts.client.pose.CastPoseConstants.FirstPersonPose;
import at.koopro.wizardsandbeasts.client.pose.CastPoseConstants.Wrist;
import at.koopro.wizardsandbeasts.client.pose.FlightPoseConstants.PartRotation;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.SpellCategory;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The wand movements, and which spell plays which.
 *
 * <p>Six shared movements carry most spells and twenty have their own (chosen 2026-12-30). Film duelling works that way:
 * its choreographer drilled a small vocabulary of attacks and blocks, not one move per spell. The books describe a
 * handful, Wingardium Leviosa's swish and flick the best known; the others here come from a film or a game or are
 * invented, and each says which ({@code WAND_CAST_POSE_SCHEMA} §3).
 *
 * <p>Angles are {@link CastPoseConstants}' convention, written for a right-handed caster.
 */
@NullMarked
public final class CastGestures {

    private CastGestures() {}

    // ── the six shared movements ─────────────────────────────────────────────

    /** Wand drawn back at the ribs, then driven straight at the target; the free arm swings back. {@code film}. */
    public static final CastGesture THRUST = new CastGesture(List.of(),
            key(0f, pose(-62f, 18f, 0f).chest(0f, 30f).head(2f).aim(0.3f).wrist(55f, 0f).off(-50f, -10f, 0f, 0.7f),
                    fp(0.06f, 0.00f, -0.16f, -14f, -4f, 0f)),
            List.of(key(1f, pose(-92f, -4f, 0f).chest(0f, -12f).aim(1f).wrist(92f, 0f).off(24f, 0f, -8f, 0.8f),
                    fp(-0.14f, 0.26f, 0.34f, 4f, 6f, 24f))),
            List.of(key(0.3f, pose(-88f, -2f, 0f).chest(0f, -9f).aim(1f).wrist(90f, 6f).off(18f, 0f, -6f, 0.6f),
                    fp(-0.12f, 0.22f, 0.28f, 3f, 5f, 18f))),
            5);

    /** From over the shoulder, down and across the body. {@code film}. */
    public static final CastGesture SLASH = new CastGesture(List.of(),
            key(0f, pose(-150f, 24f, 0f).chest(0f, 24f).head(-4f).wrist(45f, 0f),
                    fp(0.02f, 0.18f, -0.04f, -22f, -8f, -16f)),
            List.of(key(1f, pose(-92f, -20f, 0f).chest(3f, -18f).head(2f).aim(1f).wrist(92f, 0f),
                    fp(-0.20f, 0.20f, 0.26f, 4f, 10f, 36f))),
            List.of(key(0.25f, pose(-46f, -44f, 0f).chest(8f, -28f).head(4f).aim(0.6f).wrist(100f, 0f),
                    fp(-0.46f, -0.02f, 0.20f, 10f, 18f, 62f))),
            5);

    /** Points at the thing, then snaps back over the shoulder as if on a line. {@code invented}. */
    public static final CastGesture PULL = new CastGesture(List.of(),
            key(0f, pose(-92f, -2f, 0f).chest(0f, -8f).aim(1f).wrist(90f, 0f),
                    fp(-0.12f, 0.24f, 0.30f, 4f, 6f, 22f)),
            List.of(key(1f, pose(-108f, 4f, 0f).chest(0f, 2f).head(-3f).aim(0.6f).wrist(40f, 0f),
                    fp(0.00f, 0.26f, 0.06f, -30f, 0f, 0f))),
            List.of(key(0.35f, pose(-62f, 24f, 0f).chest(-4f, 24f).head(-3f).aim(0.2f).wrist(15f, 0f)
                            .off(-46f, 20f, 0f, 0.7f),
                    fp(0.12f, 0.06f, -0.24f, -34f, -8f, 0f))),
            5);

    /**
     * Wand upright before the face, free hand braced behind it, then pushed out and held there. Source: {@code film}
     * for the upright block, {@code invented} for the free hand.
     */
    public static final CastGesture PARRY = new CastGesture(List.of(),
            key(0f, pose(-96f, -40f, 0f).chest(3f, -12f).head(3f).wrist(4f, 0f).off(-70f, 26f, 0f, 0.8f),
                    fp(-0.34f, 0.10f, -0.04f, -6f, 0f, 14f)),
            List.of(key(1f, pose(-98f, -14f, 0f).chest(-2f, 12f).aim(0.5f).wrist(2f, 0f).off(-84f, 18f, 0f, 1f),
                    fp(-0.32f, 0.26f, 0.16f, -4f, 0f, 4f))),
            List.of(key(0.45f, pose(-94f, -12f, 0f).chest(-2f, 10f).aim(0.5f).wrist(4f, 0f).off(-76f, 16f, 0f, 0.8f),
                    fp(-0.30f, 0.22f, 0.14f, -4f, 0f, 3f))),
            5);

    /**
     * A level sweep from the wand side across to the other: the wave from right to left that <i>Wonderbook: Book of
     * Spells</i> gives the Water-Making Spell. {@code game} for water, {@code invented} for the rest.
     */
    public static final CastGesture WAVE = new CastGesture(List.of(),
            key(0f, pose(-82f, 46f, 0f).chest(0f, 24f).head(2f).aim(0.6f).wrist(88f, 0f),
                    fp(0.30f, 0.04f, 0.04f, 4f, -26f, 0f)),
            List.of(key(1f, pose(-90f, 0f, 0f).chest(0f, 0f).aim(1f).wrist(90f, 0f),
                    fp(-0.12f, 0.20f, 0.26f, 4f, 6f, 16f))),
            List.of(key(0.35f, pose(-84f, -36f, 0f).chest(0f, -20f).aim(0.8f).wrist(88f, 0f),
                    fp(-0.50f, 0.14f, 0.14f, 2f, 24f, 34f))),
            6);

    /** The point comes up from the hip to over the brow and the head follows it. {@code invented}. */
    public static final CastGesture LIFT = new CastGesture(List.of(),
            key(0f, pose(-50f, 6f, 0f).chest(2f, 6f).head(4f).wrist(95f, 0f),
                    fp(-0.06f, -0.12f, 0.10f, 16f, 4f, 0f)),
            List.of(key(1f, pose(-104f, -2f, 0f).chest(-2f, -3f).head(-6f).aim(0.4f).wrist(48f, 0f),
                    fp(-0.16f, 0.22f, 0.16f, -12f, 4f, 0f))),
            List.of(key(0.2f, pose(-118f, -2f, 0f).chest(-3f, -4f).head(-9f).aim(0.3f).wrist(32f, 0f),
                            fp(-0.16f, 0.30f, 0.12f, -20f, 4f, 0f)),
                    key(0.6f, pose(-104f, 0f, 0f).chest(-1f, -2f).head(-5f).aim(0.3f).wrist(50f, 0f),
                            fp(-0.12f, 0.20f, 0.12f, -12f, 3f, 0f))),
            5);

    /**
     * Every Dark Arts spell without its own movement: low and back at the hip, head down, whipped up from below, so a
     * dark cast reads from across a field. {@code invented}.
     */
    public static final CastGesture DARK = new CastGesture(List.of(),
            key(0f, pose(22f, -8f, 14f).chest(0f, -24f).head(8f).wrist(60f, 0f),
                    fp(0.10f, -0.20f, -0.12f, 10f, -10f, -14f)),
            List.of(key(1f, pose(-86f, -8f, -6f).chest(6f, 24f).head(8f).aim(1f).wrist(94f, 0f),
                    fp(-0.14f, 0.24f, 0.32f, 4f, 6f, 30f))),
            List.of(key(0.3f, pose(-78f, -6f, -4f).chest(5f, 20f).head(6f).aim(1f).wrist(92f, 0f),
                    fp(-0.12f, 0.20f, 0.27f, 3f, 5f, 24f))),
            5);

    // ── spells with a movement of their own ──────────────────────────────────

    /**
     * Wingardium Leviosa's "swish and flick" (<i>Philosopher's Stone</i> ch. 10), {@code book}. A channelled spell, so
     * the whole movement plays as the channel opens and the raised wand is held while the object floats.
     */
    public static final CastGesture LEVIOSA = new CastGesture(List.of(),
            key(0f, pose(-76f, 36f, 0f).chest(0f, 16f).aim(0.5f).wrist(90f, 0f),
                    fp(0.28f, 0.00f, 0.10f, 6f, -24f, 0f)),
            List.of(key(0.45f, pose(-82f, -22f, 0f).chest(0f, -12f).aim(0.5f).wrist(94f, 0f),
                            fp(-0.42f, 0.14f, 0.16f, 4f, 20f, 30f)),
                    key(0.65f, pose(-72f, -14f, 0f).chest(0f, -8f).aim(0.5f).wrist(108f, 0f),
                            fp(-0.36f, 0.04f, 0.18f, 10f, 14f, 20f)),
                    key(1f, pose(-106f, -4f, 0f).chest(-2f, -4f).head(-6f).aim(0.7f).wrist(56f, 0f),
                            fp(-0.20f, 0.24f, 0.18f, -14f, 6f, 0f))),
            List.of(key(0.3f, pose(-84f, 0f, 0f).chest(0f, -2f).aim(0.5f).wrist(80f, 0f),
                    fp(-0.12f, 0.08f, 0.12f, 2f, 4f, 0f))),
            9);

    /** Expelliarmus: from across the body, flung out to the wand side. {@code film}. */
    public static final CastGesture EXPELLIARMUS = new CastGesture(List.of(),
            key(0f, pose(-128f, -52f, 0f).chest(0f, -24f).head(-4f).wrist(50f, 0f),
                    fp(-0.46f, 0.24f, -0.06f, -22f, 24f, 20f)),
            List.of(key(1f, pose(-90f, 4f, 0f).chest(0f, 10f).aim(1f).wrist(92f, 0f),
                    fp(-0.12f, 0.24f, 0.30f, 4f, 4f, 12f))),
            List.of(key(0.25f, pose(-74f, 40f, 0f).chest(0f, 24f).aim(0.8f).wrist(92f, 0f),
                    fp(0.12f, 0.12f, 0.18f, 4f, -12f, -34f))),
            5);

    /**
     * Expecto Patronum: narrowing circles while the wand is held, then the arm opens out and up.
     * {@code invented}.
     */
    public static final CastGesture PATRONUS = new CastGesture(
            circles(30f, 18f, 1.5f, 15),
            key(0f, pose(-98f, 0f, 0f).chest(0f, 0f).aim(0.8f).wrist(80f, 0f),
                    fp(-0.12f, 0.14f, 0.18f, 0f, 4f, 0f)),
            List.of(key(1f, pose(-104f, -2f, 0f).chest(-4f, 4f).head(-6f).aim(0.8f).wrist(92f, 0f)
                            .off(-40f, 0f, -26f, 1f),
                    fp(-0.16f, 0.30f, 0.32f, 0f, 6f, 16f))),
            List.of(key(0.5f, pose(-112f, 0f, 0f).chest(-4f, 4f).head(-8f).aim(0.6f).wrist(84f, 0f)
                            .off(-35f, 0f, -20f, 0.8f),
                    fp(-0.14f, 0.30f, 0.26f, -4f, 5f, 12f))),
            18);

    /** Avada Kedavra: cocked high beside the head, then one straight jab with the body behind it. {@code film}. */
    public static final CastGesture AVADA_KEDAVRA = new CastGesture(List.of(),
            key(0f, pose(-132f, 10f, 12f).chest(-4f, 28f).head(-2f).wrist(70f, 0f),
                    fp(0.04f, 0.20f, -0.12f, -20f, -4f, 0f)),
            List.of(key(1f, pose(-96f, -2f, 0f).chest(6f, -18f).head(8f).aim(1f).wrist(94f, 0f),
                    fp(-0.16f, 0.28f, 0.40f, 6f, 6f, 26f))),
            List.of(key(0.5f, pose(-84f, 0f, 0f).chest(3f, -10f).head(4f).aim(1f).wrist(92f, 0f),
                    fp(-0.13f, 0.22f, 0.30f, 4f, 5f, 20f))),
            5);

    /** Crucio: drawn at the hip, then held out with the wrist turned over, as if twisting something. {@code invented}. */
    public static final CastGesture CRUCIO = new CastGesture(List.of(),
            key(0f, pose(10f, -4f, 16f).chest(0f, 26f).head(8f).wrist(70f, 0f),
                    fp(0.12f, -0.18f, -0.14f, 8f, -10f, -20f)),
            List.of(key(0.6f, pose(-86f, 10f, 0f).chest(4f, -6f).head(8f).aim(1f).wrist(90f, 0f),
                            fp(-0.08f, 0.20f, 0.30f, 6f, 2f, 0f)),
                    key(1f, pose(-92f, -8f, -10f).chest(6f, -16f).head(9f).aim(1f).wrist(100f, 0f),
                            fp(-0.18f, 0.24f, 0.34f, 8f, 8f, 44f))),
            List.of(key(0.35f, pose(-70f, -4f, -6f).chest(3f, -8f).head(5f).aim(0.8f).wrist(92f, 0f),
                    fp(-0.16f, 0.02f, 0.26f, 10f, 6f, 20f))),
            7);

    /** Sectumsempra: two cuts, down across and back up; the film has it lash like a sword. {@code film}. */
    public static final CastGesture SECTUMSEMPRA = new CastGesture(List.of(),
            key(0f, pose(-146f, 30f, 0f).chest(0f, 28f).head(2f).wrist(50f, 0f),
                    fp(0.02f, 0.18f, -0.04f, -22f, -8f, -18f)),
            List.of(key(1f, pose(-90f, -14f, 0f).chest(4f, -14f).head(6f).aim(1f).wrist(94f, 0f),
                    fp(-0.18f, 0.20f, 0.28f, 4f, 9f, 38f))),
            List.of(key(0.18f, pose(-48f, -42f, 0f).chest(8f, -28f).head(8f).aim(0.8f).wrist(98f, 0f),
                            fp(-0.46f, -0.02f, 0.20f, 10f, 18f, 64f)),
                    key(0.45f, pose(-116f, 34f, 0f).chest(-2f, 24f).head(2f).aim(0.6f).wrist(84f, 0f),
                            fp(0.08f, 0.22f, 0.16f, -4f, -10f, -30f))),
            5);

    /**
     * Riddikulus: one loop while the wand is held and a flick at the Boggart. <i>Prisoner of Azkaban</i> has Lupin
     * drill a movement but never describes it, so {@code invented}.
     */
    public static final CastGesture RIDDIKULUS = new CastGesture(
            circles(22f, 10f, 1f, 10),
            key(0f, pose(-88f, 14f, 0f).chest(0f, 10f).aim(0.6f).wrist(60f, 0f),
                    fp(0.06f, 0.12f, -0.02f, -16f, -6f, 0f)),
            List.of(key(1f, pose(-90f, -4f, 0f).chest(0f, -8f).head(-2f).aim(1f).wrist(100f, 0f),
                    fp(-0.14f, 0.24f, 0.30f, 8f, 6f, 22f))),
            List.of(key(0.25f, pose(-96f, -2f, 0f).chest(0f, -5f).aim(0.8f).wrist(72f, 0f),
                    fp(-0.14f, 0.14f, 0.22f, -6f, 6f, 0f))),
            11);

    /** Alohomora: the point goes in and turns, like a key. {@code invented}. */
    public static final CastGesture ALOHOMORA = new CastGesture(List.of(),
            key(0f, pose(-66f, 8f, 0f).chest(0f, 8f).aim(0.6f).wrist(84f, 0f),
                    fp(-0.06f, 0.08f, 0.02f, 0f, 4f, -14f)),
            List.of(key(1f, pose(-82f, 0f, 0f).chest(2f, 0f).head(3f).aim(1f).wrist(92f, 0f),
                    fp(-0.14f, 0.20f, 0.30f, 6f, 6f, -14f))),
            List.of(key(0.35f, pose(-84f, -2f, 26f).chest(2f, -2f).head(3f).aim(1f).wrist(92f, 0f),
                    fp(-0.14f, 0.20f, 0.30f, 6f, 6f, 46f))),
            5);

    /** Fiendfyre: a great circle overhead before the fire is thrown out with both arms. {@code invented}. */
    public static final CastGesture FIENDFYRE = new CastGesture(
            List.of(key(0f, pose(-120f, 50f, 0f).chest(0f, 26f).wrist(80f, 0f), fp(0.30f, 0.20f, 0f, -10f, -26f, 0f)),
                    key(0.5f, pose(-165f, 0f, 0f).chest(-6f, 0f).head(-10f).wrist(60f, 0f),
                            fp(-0.12f, 0.40f, -0.06f, -30f, 0f, 0f)),
                    key(0.8f, pose(-125f, -46f, 0f).chest(0f, -24f).wrist(80f, 0f),
                            fp(-0.50f, 0.22f, 0f, -10f, 26f, 0f))),
            key(0f, pose(-160f, 14f, 0f).chest(-6f, 18f).head(-6f).wrist(50f, 0f).off(-150f, 0f, -14f, 0.6f),
                    fp(0.06f, 0.36f, -0.12f, -32f, -6f, 0f)),
            List.of(key(1f, pose(-88f, -4f, 0f).chest(8f, -10f).head(4f).aim(1f).wrist(92f, 0f).off(-80f, 8f, 0f, 0.9f),
                    fp(-0.14f, 0.26f, 0.34f, 4f, 6f, 24f))),
            List.of(key(0.45f, pose(-86f, -4f, 0f).chest(6f, -8f).head(3f).aim(1f).wrist(92f, 0f).off(-70f, 8f, 0f, 0.7f),
                    fp(-0.13f, 0.23f, 0.30f, 3f, 5f, 20f))),
            16);

    /** Arresto Momentum: the wand high, then pressed slowly down, as if calming something falling. {@code invented}. */
    public static final CastGesture ARRESTO_MOMENTUM = new CastGesture(List.of(),
            key(0f, pose(-128f, 0f, 0f).chest(-3f, 6f).head(-6f).wrist(70f, 0f).off(-90f, 0f, 0f, 0.5f),
                    fp(-0.08f, 0.32f, 0.04f, -18f, 2f, 0f)),
            List.of(key(1f, pose(-108f, -4f, 0f).chest(0f, 0f).aim(0.6f).wrist(86f, 0f).off(-92f, 10f, 0f, 1f),
                    fp(-0.20f, 0.18f, 0.32f, 4f, 6f, 0f))),
            List.of(key(0.6f, pose(-64f, -4f, 0f).chest(5f, 0f).head(6f).aim(0.6f).wrist(88f, 0f).off(-54f, 10f, 0f, 0.8f),
                    fp(-0.18f, 0.02f, 0.22f, 10f, 6f, 10f))),
            5);

    // ── ten more (2026-12-31), each with a source where there is one ──────────

    /**
     * Levicorpus' "upward flick" (<i>Half-Blood Prince</i> ch. 12) and the wand James jerks upwards to let Snape down
     * (<i>Order of the Phoenix</i> ch. 28), {@code book}. The arm hardly travels: the wrist does it, where the
     * {@link #LIFT} raises the whole arm.
     */
    public static final CastGesture JERK_UP = new CastGesture(List.of(),
            key(0f, pose(-78f, -4f, 0f).chest(3f, -8f).head(3f).aim(0.8f).wrist(94f, 0f),
                    fp(-0.12f, 0.12f, 0.30f, 12f, 6f, 10f)),
            List.of(key(1f, pose(-90f, -2f, 0f).chest(-4f, 4f).head(-5f).aim(0.6f).wrist(12f, 0f),
                    fp(-0.14f, 0.26f, 0.12f, -30f, 5f, 0f))),
            List.of(key(0.2f, pose(-98f, 0f, 0f).chest(-6f, 6f).head(-10f).aim(0.5f).wrist(0f, 0f),
                            fp(-0.14f, 0.34f, 0.06f, -42f, 5f, 0f)),
                    key(0.55f, pose(-92f, 0f, 0f).chest(-5f, 5f).head(-8f).aim(0.5f).wrist(6f, 0f),
                            fp(-0.13f, 0.28f, 0.08f, -32f, 4f, 0f))),
            5);

    /**
     * Vulnera Sanentur: Snape "traced it over the deep wounds" (<i>Half-Blood Prince</i> ch. 24), {@code book}. Bent
     * over the hurt, the point passes slowly from side to side, the free hand held over it.
     */
    public static final CastGesture VULNERA_SANENTUR = new CastGesture(
            List.of(key(0f, pose(-62f, 24f, 0f).chest(8f, 10f).head(8f).aim(0.8f).wrist(98f, 0f).off(-50f, 14f, 0f, 0.6f),
                            fp(0.16f, 0.02f, 0.16f, 14f, -14f, 0f)),
                    key(0.35f, pose(-64f, -26f, 0f).chest(10f, -10f).head(9f).aim(0.8f).wrist(98f, 0f).off(-54f, 14f, 0f, 0.8f),
                            fp(-0.36f, 0.04f, 0.18f, 14f, 16f, 12f)),
                    key(0.7f, pose(-62f, 18f, 0f).chest(10f, 8f).head(9f).aim(0.8f).wrist(98f, 0f).off(-56f, 14f, 0f, 0.8f),
                            fp(0.10f, 0.02f, 0.18f, 14f, -10f, 0f))),
            key(0f, pose(-64f, -4f, 0f).chest(10f, 0f).head(9f).aim(0.8f).wrist(98f, 0f).off(-56f, 14f, 0f, 0.8f),
                    fp(-0.12f, 0.04f, 0.18f, 14f, 4f, 0f)),
            List.of(key(1f, pose(-74f, 12f, 0f).chest(8f, 6f).head(8f).aim(0.9f).wrist(96f, 0f).off(-64f, 14f, 0f, 0.9f),
                    fp(0.04f, 0.10f, 0.26f, 10f, -6f, 0f))),
            List.of(key(0.3f, pose(-70f, -26f, 0f).chest(9f, -10f).head(9f).aim(0.9f).wrist(98f, 0f).off(-64f, 14f, 0f, 0.9f),
                            fp(-0.38f, 0.08f, 0.24f, 12f, 16f, 12f)),
                    key(0.6f, pose(-68f, 18f, 0f).chest(9f, 8f).head(9f).aim(0.9f).wrist(98f, 0f).off(-62f, 14f, 0f, 0.8f),
                            fp(0.10f, 0.06f, 0.22f, 12f, -10f, 0f))),
            16);

    /**
     * Prior Incantato: the point is laid against the other wand's (<i>Goblet of Fire</i> ch. 9), {@code book}. The free
     * hand stands for whoever holds that wand.
     */
    public static final CastGesture PRIOR_INCANTATO = new CastGesture(List.of(),
            key(0f, pose(-70f, 26f, 0f).chest(3f, 14f).head(6f).aim(0.5f).wrist(92f, 20f).off(-78f, 10f, 0f, 1f),
                    fp(0.14f, 0.06f, 0.02f, 4f, -10f, 0f)),
            List.of(key(1f, pose(-78f, -20f, 0f).chest(4f, -4f).head(8f).aim(0.5f).wrist(90f, 30f).off(-80f, 22f, 0f, 1f),
                    fp(-0.26f, 0.16f, 0.24f, 4f, 24f, 8f))),
            List.of(key(0.45f, pose(-80f, -20f, 0f).chest(4f, -4f).head(8f).aim(0.5f).wrist(86f, 30f).off(-82f, 22f, 0f, 1f),
                            fp(-0.26f, 0.17f, 0.24f, 2f, 24f, 8f)),
                    key(0.75f, pose(-88f, 2f, 0f).chest(1f, 4f).head(2f).aim(0.5f).wrist(56f, 6f).off(-70f, 14f, 0f, 0.7f),
                            fp(-0.04f, 0.20f, 0.10f, -14f, 6f, 0f))),
            5);

    /**
     * Imperio: the wand finds its victim, then leads it, as the false Moody led his spider with the wand
     * (<i>Goblet of Fire</i> ch. 14). {@code book} for the leading, {@code invented} for its shape.
     */
    public static final CastGesture IMPERIO = new CastGesture(List.of(),
            key(0f, pose(-84f, 20f, 0f).chest(0f, 16f).head(6f).aim(0.8f).wrist(66f, 0f),
                    fp(0.10f, 0.10f, 0.02f, -12f, -8f, 0f)),
            List.of(key(1f, pose(-90f, -4f, 0f).chest(2f, -6f).head(6f).aim(1f).wrist(92f, 0f),
                    fp(-0.14f, 0.22f, 0.30f, 4f, 6f, 10f))),
            List.of(key(0.3f, pose(-106f, -22f, 0f).chest(1f, -12f).head(4f).aim(1f).wrist(66f, 0f),
                            fp(-0.34f, 0.32f, 0.22f, -12f, 14f, 10f)),
                    key(0.6f, pose(-90f, 22f, 0f).chest(2f, 8f).head(5f).aim(1f).wrist(84f, 0f),
                            fp(0.10f, 0.20f, 0.24f, 2f, -10f, -8f))),
            5);

    /**
     * Reparo: two wizards mend a wrecked room with "one identical sweeping motion" (<i>Half-Blood Prince</i> ch. 4),
     * {@code book}: right across the room, and back to where the pieces meet ({@code invented}).
     */
    public static final CastGesture REPARO = new CastGesture(List.of(),
            key(0f, pose(-66f, 54f, 0f).chest(0f, 28f).head(3f).aim(0.6f).wrist(88f, 0f),
                    fp(0.12f, 0.08f, 0.10f, 6f, -14f, -14f)),
            List.of(key(1f, pose(-88f, 16f, 0f).chest(0f, 8f).aim(0.8f).wrist(88f, 0f),
                    fp(0.04f, 0.16f, 0.24f, 4f, -6f, 0f))),
            List.of(key(0.28f, pose(-104f, -40f, 0f).chest(-2f, -24f).head(-3f).aim(0.7f).wrist(80f, 0f),
                            fp(-0.50f, 0.28f, 0.14f, -4f, 26f, 26f)),
                    key(0.55f, pose(-116f, 0f, 0f).chest(-3f, 0f).head(-4f).aim(0.6f).wrist(62f, 0f),
                            fp(-0.12f, 0.34f, 0.14f, -16f, 4f, 0f)),
                    key(0.75f, pose(-80f, 0f, 0f).chest(2f, 0f).head(2f).aim(0.8f).wrist(94f, 0f),
                            fp(-0.12f, 0.10f, 0.26f, 6f, 5f, 0f))),
            5);

    /**
     * Lumos Maxima: flick, draw back, flick again, as the textbook Harry practises from has it (<i>Prisoner of
     * Azkaban</i>, the film). {@code film}.
     */
    public static final CastGesture LUMOS_MAXIMA = new CastGesture(
            List.of(key(0f, pose(-64f, 6f, 0f).chest(0f, 6f).aim(0.4f).wrist(74f, 0f), fp(0.02f, 0.02f, 0.04f, -4f, 0f, 0f)),
                    key(0.35f, pose(-92f, -2f, 0f).chest(2f, -6f).aim(0.4f).wrist(98f, 0f),
                            fp(-0.12f, 0.18f, 0.28f, 10f, 5f, 0f))),
            key(0f, pose(-142f, 14f, 0f).chest(-5f, 20f).head(-5f).wrist(44f, 0f).off(-40f, -6f, 0f, 0.6f),
                    fp(0.08f, 0.26f, -0.16f, -30f, -6f, 0f)),
            List.of(key(1f, pose(-116f, -4f, 0f).chest(-2f, -8f).head(-6f).aim(0.4f).wrist(86f, 0f).off(20f, 0f, -10f, 0.7f),
                    fp(-0.14f, 0.36f, 0.34f, -4f, 5f, 12f))),
            List.of(key(0.5f, pose(-122f, -4f, 0f).chest(-3f, -6f).head(-8f).aim(0.4f).wrist(82f, 0f).off(14f, 0f, -8f, 0.6f),
                    fp(-0.14f, 0.36f, 0.28f, -8f, 5f, 8f))),
            10);

    /** Nox: the raised point curls over and down, the hook the games draw for it, and the light goes. {@code game}. */
    public static final CastGesture NOX = new CastGesture(List.of(),
            key(0f, pose(-100f, 12f, 0f).chest(-1f, 6f).head(-3f).aim(0.3f).wrist(34f, 0f),
                    fp(0.02f, 0.22f, 0.04f, -18f, -2f, 0f)),
            List.of(key(1f, pose(-82f, -16f, 0f).chest(2f, -6f).head(3f).aim(0.3f).wrist(100f, 0f),
                    fp(-0.26f, 0.14f, 0.18f, 14f, 12f, 16f))),
            List.of(key(0.35f, pose(-46f, -24f, 0f).chest(4f, -8f).head(5f).aim(0.2f).wrist(116f, 0f),
                    fp(-0.30f, -0.12f, 0.14f, 28f, 12f, 20f))),
            5);

    /**
     * Petrificus Totalus: up out of a hook, along a level line and off its end, as the games draw it, {@code game}. The
     * free arm goes stiff at the side like the victim's, {@code invented}.
     */
    public static final CastGesture PETRIFICUS_TOTALUS = new CastGesture(List.of(),
            key(0f, pose(-52f, -44f, 0f).chest(3f, -22f).head(3f).aim(0.6f).wrist(96f, 0f),
                    fp(-0.44f, -0.04f, 0.08f, 10f, 20f, 26f)),
            List.of(key(1f, pose(-90f, -6f, 0f).chest(0f, 0f).aim(1f).wrist(92f, 0f).off(0f, 0f, 0f, 1f),
                    fp(-0.16f, 0.24f, 0.32f, 4f, 8f, 10f))),
            List.of(key(0.3f, pose(-90f, 36f, 0f).chest(-2f, 10f).aim(1f).wrist(90f, 0f).off(0f, 0f, 0f, 1f),
                            fp(0.16f, 0.24f, 0.24f, 4f, -16f, -8f)),
                    key(0.6f, pose(-50f, 36f, 0f).chest(0f, 8f).aim(0.6f).wrist(92f, 0f).off(0f, 0f, 0f, 1f),
                            fp(0.16f, -0.06f, 0.18f, 16f, -14f, -8f))),
            5);

    /** Tarantallegra: the point hops like the legs it is about to set dancing, the figure the games draw. {@code game}. */
    public static final CastGesture TARANTALLEGRA = new CastGesture(List.of(),
            key(0f, pose(-62f, 24f, 0f).chest(0f, 16f).head(4f).aim(0.6f).wrist(84f, 0f),
                    fp(0.14f, -0.04f, 0.04f, 6f, -10f, 0f)),
            List.of(key(1f, pose(-88f, 10f, 0f).chest(0f, 6f).head(4f).aim(1f).wrist(94f, 0f),
                    fp(0.00f, 0.22f, 0.30f, 6f, 0f, 0f))),
            List.of(key(0.18f, pose(-68f, 16f, 0f).chest(2f, 8f).head(5f).aim(1f).wrist(98f, 0f),
                            fp(0.06f, 0.02f, 0.28f, 12f, -6f, -10f)),
                    key(0.36f, pose(-100f, 4f, 0f).chest(0f, 0f).head(2f).aim(1f).wrist(84f, 0f),
                            fp(-0.10f, 0.28f, 0.26f, -4f, 4f, 0f)),
                    key(0.54f, pose(-100f, -16f, 0f).chest(0f, -6f).head(2f).aim(1f).wrist(84f, 0f),
                            fp(-0.28f, 0.28f, 0.26f, -4f, 12f, 8f)),
                    key(0.74f, pose(-66f, -22f, 0f).chest(2f, -8f).head(5f).aim(0.8f).wrist(98f, 0f),
                            fp(-0.34f, 0.00f, 0.22f, 12f, 14f, 14f))),
            5);

    /**
     * The revealing charms: wand before the brow, then drawn aside with both hands, as one opens a curtain, while the
     * look goes round. {@code invented}; the games draw a different figure for each of them.
     */
    public static final CastGesture REVEAL = new CastGesture(List.of(),
            key(0f, pose(-104f, -38f, 0f).chest(2f, -8f).head(6f).aim(0.4f).wrist(10f, 0f).off(-96f, 34f, 0f, 1f),
                    fp(-0.36f, 0.16f, -0.02f, -8f, 0f, 14f)),
            List.of(key(1f, pose(-92f, 2f, 0f).chest(0f, 4f).head(0f).aim(0.6f).wrist(60f, 0f).off(-90f, 0f, 0f, 1f),
                    fp(-0.10f, 0.22f, 0.20f, -4f, 0f, 0f))),
            List.of(key(0.3f, pose(-84f, 48f, 0f).chest(-4f, 8f).head(-4f).aim(0.6f).wrist(84f, 0f).off(-82f, -46f, 0f, 1f),
                            fp(0.24f, 0.18f, 0.16f, 2f, -24f, -10f)),
                    key(0.6f, pose(-74f, 52f, 0f).chest(-4f, 10f).head(-3f).aim(0.6f).wrist(88f, 0f).off(-72f, -50f, 0f, 0.9f),
                            fp(0.26f, 0.12f, 0.14f, 4f, -26f, -10f))),
            5);

    // ── which spell plays which ──────────────────────────────────────────────

    private static final Map<String, CastGesture> BY_SPELL = Map.ofEntries(
            Map.entry("wingardium_leviosa", LEVIOSA),
            Map.entry("expelliarmus", EXPELLIARMUS),
            Map.entry("expecto_patronum", PATRONUS),
            Map.entry("avada_kedavra", AVADA_KEDAVRA),
            Map.entry("crucio", CRUCIO),
            Map.entry("sectumsempra", SECTUMSEMPRA),
            Map.entry("riddikulus", RIDDIKULUS),
            Map.entry("alohomora", ALOHOMORA),
            Map.entry("fiendfyre", FIENDFYRE),
            Map.entry("arresto_momentum", ARRESTO_MOMENTUM),
            Map.entry("levicorpus", JERK_UP),
            Map.entry("liberacorpus", JERK_UP),
            Map.entry("vulnera_sanentur", VULNERA_SANENTUR),
            Map.entry("prior_incantato", PRIOR_INCANTATO),
            Map.entry("imperio", IMPERIO),
            Map.entry("reparo", REPARO),
            Map.entry("lumos_maxima", LUMOS_MAXIMA),
            Map.entry("nox", NOX),
            Map.entry("petrificus_totalus", PETRIFICUS_TOTALUS),
            Map.entry("tarantallegra", TARANTALLEGRA),
            Map.entry("revelio", REVEAL),
            Map.entry("homenum_revelio", REVEAL),
            Map.entry("appare_vestigium", REVEAL),
            Map.entry("aparecium", REVEAL),
            // Everything below shares one of the six, where its category's own is not the fitting one.
            Map.entry("diffindo", SLASH),
            Map.entry("everte_statum", SLASH),
            Map.entry("confringo", SLASH),
            Map.entry("accio", PULL),
            Map.entry("finite_incantatem", PARRY),
            Map.entry("colloportus", PARRY),
            Map.entry("incendio", WAVE),
            Map.entry("glacius", WAVE),
            Map.entry("confundo", THRUST),
            Map.entry("engorgio", LIFT),
            Map.entry("reducio", THRUST),
            Map.entry("lumos", LIFT),
            Map.entry("rennervate", LIFT),
            // Flitwick banishes a cushion "with a sweep of his wand" (Goblet of Fire).
            Map.entry("depulso", WAVE),
            Map.entry("episkey", WAVE));

    /**
     * The movement a cast plays: the spell's own entry, else its category's, else the thrust. The category is read from
     * the spell registry, which the client holds too, so a datapack's spell moves like its kind.
     */
    public static CastGesture forSpell(String spellId) {
        CastGesture own = BY_SPELL.get(spellId.substring(spellId.indexOf(':') + 1));
        return own != null ? own : forCategory(category(spellId));
    }

    /** A category's movement. Null is a cast whose spell is unknown. */
    public static CastGesture forCategory(@Nullable SpellCategory category) {
        if (category == null) {
            return THRUST;
        }
        return switch (category) {
            case COMBAT -> THRUST;
            case UTILITY -> WAVE;
            case DEFENSE -> PARRY;
            case DARK_ARTS -> DARK;
        };
    }

    /** Spell paths with an entry of their own, for the test that each of them exists. */
    static Map<String, CastGesture> assigned() {
        return BY_SPELL;
    }

    private static @Nullable SpellCategory category(String spellId) {
        if (spellId.isEmpty()) {
            return null;
        }
        Spell spell = Spells.byId(spellId);
        return spell == null ? null : spell.getCategory();
    }

    // ── authoring helpers ────────────────────────────────────────────────────

    /** Circles the point draws in front of the caster, narrowing as they go: {@code turns} over {@code steps} keys. */
    private static List<Key> circles(float radius, float centreUp, float turns, int steps) {
        List<Key> keys = new ArrayList<>();
        for (int i = 0; i < steps; i++) {
            float share = i / (float) steps;
            double angle = -Math.PI / 2.0 + turns * 2.0 * Math.PI * share;
            float r = radius * (1f - 0.45f * share);
            float across = (float) Math.cos(angle) * r;
            float up = centreUp + (float) Math.sin(angle) * r;
            keys.add(key(share,
                    pose(-86f - up * 0.8f, across * 0.9f, 0f).chest(0f, across * 0.4f).head(-up * 0.12f).aim(0.6f)
                            .wrist(90f - up * 0.5f, 0f),
                    fp(-0.12f + across * 0.009f, 0.02f + up * 0.008f, 0.14f, 6f - up * 0.6f, -across * 0.6f, 0f)));
        }
        return keys;
    }

    private static Key key(float at, Draft pose, FirstPersonPose first) {
        return new Key(at, pose.build(), first);
    }

    private static FirstPersonPose fp(float across, float up, float forward, float pitch, float yaw, float roll) {
        return new FirstPersonPose(across, up, forward, pitch, yaw, roll);
    }

    private static Draft pose(float x, float y, float z) {
        return new Draft(new PartRotation(x, y, z));
    }

    /** Names the parts of a pose where it is written; eleven bare numbers in a row cannot be read. */
    private static final class Draft {
        private final PartRotation arm;
        private PartRotation chest = PartRotation.NONE;
        private PartRotation off = PartRotation.NONE;
        private Wrist wrist = Wrist.REST;
        private float offShare;
        private float head;
        private float aim;

        private Draft(PartRotation arm) {
            this.arm = arm;
        }

        private Draft chest(float bend, float twist) {
            chest = new PartRotation(bend, twist, 0f);
            return this;
        }

        private Draft head(float pitch) {
            head = pitch;
            return this;
        }

        private Draft aim(float share) {
            aim = share;
            return this;
        }

        private Draft wrist(float along, float turn) {
            wrist = new Wrist(along, turn);
            return this;
        }

        private Draft off(float x, float y, float z, float share) {
            off = new PartRotation(x, y, z);
            offShare = share;
            return this;
        }

        private CastPose build() {
            return new CastPose(arm, chest, head, aim, off, offShare, wrist);
        }
    }
}
