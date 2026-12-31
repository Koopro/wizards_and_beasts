package at.koopro.wizardsandbeasts.client.pose;

import at.koopro.wizardsandbeasts.network.spell.SpellCastAnimationS2CPayload;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The cast phase blend, the hold semantics, and the clear signal. */
class CastPoseTest {

    /** Both views end where vanilla holds the wand, or the end of every cast would be a jump. */
    @Test
    void everyGestureStartsAndEndsAtRestInBothViews() {
        for (CastGesture gesture : gestures()) {
            CastGesture.Key end = gesture.settleAt(1f);
            assertEquals(CastPoseConstants.NEUTRAL, end.pose());
            assertEquals(CastPoseConstants.FP_NEUTRAL, end.first());
            assertEquals(gesture.windup(), gesture.strikeAt(0f).pose(), "the strike must start where the gather waits");
            assertEquals(gesture.release(), gesture.strikeAt(1f).pose());
            assertEquals(gesture.release(), gesture.settleAt(0f).pose(), "the settle must start where the strike ended");
        }
    }

    /** No key may jump: between two frames of a 60 fps strike the arm turns, it does not teleport. */
    @Test
    void noGestureJumpsBetweenItsKeys() {
        for (CastGesture gesture : gestures()) {
            CastGesture.Key last = gesture.gatherAt(0f);
            for (int i = 1; i <= 400; i++) {
                float held = gesture.holdTicks() * i / 400f;
                last = assertClose(last, gesture.gatherAt(held));
            }
            for (int i = 0; i <= 400; i++) {
                last = assertClose(last, gesture.strikeAt(i / 400f));
            }
            for (int i = 0; i <= 400; i++) {
                last = assertClose(last, gesture.settleAt(i / 400f));
            }
        }
    }

    private static CastGesture.Key assertClose(CastGesture.Key a, CastGesture.Key b) {
        assertEquals(a.pose().castingArm().xRot(), b.pose().castingArm().xRot(), 6f);
        assertEquals(a.pose().castingArm().yRot(), b.pose().castingArm().yRot(), 6f);
        assertEquals(a.pose().wrist().along(), b.pose().wrist().along(), 6f);
        assertEquals(a.first().across(), b.first().across(), 0.05f);
        assertEquals(a.first().roll(), b.first().roll(), 6f);
        return b;
    }

    private static Set<CastGesture> gestures() {
        Set<CastGesture> all = new LinkedHashSet<>(CastGestures.assigned().values());
        all.addAll(List.of(CastGestures.THRUST, CastGestures.SLASH, CastGestures.PULL, CastGestures.PARRY,
                CastGestures.WAVE, CastGestures.LIFT, CastGestures.DARK));
        return all;
    }

    private static ClientCastAnimationState.ActiveCast running(int ticks) {
        return new ClientCastAnimationState.ActiveCast("test", ticks, 0.35f, 0.6f, 0L,
                SpellCastAnimationS2CPayload.NO_HOLD);
    }

    private static ClientCastAnimationState.ActiveCast held(int phase) {
        return new ClientCastAnimationState.ActiveCast("test", 1, 0.35f, 0.6f, 0L, phase);
    }

    @Test
    void theBlendWalksNeutralThroughWindupReleaseAndBackToNeutral() {
        var cast = running(20);

        assertEquals(CastPoseConstants.NEUTRAL, CastPoseConstants.at(cast, 0f),
                "a cast starts from neutral");
        assertEquals(CastGestures.THRUST.windup(), CastPoseConstants.at(cast, 0.35f),
                "the end of wind-up is the wind-up pose");
        assertEquals(CastGestures.THRUST.release(), CastPoseConstants.at(cast, 0.6f),
                "the end of release is the release pose");
        assertEquals(CastPoseConstants.NEUTRAL, CastPoseConstants.at(cast, 1f),
                "recovery lands on neutral — the end of a cast is not casting");
    }

    /** Mid-phase must actually interpolate, or the pose snaps between three static frames. */
    @Test
    void midPhaseIsBetweenItsEndpoints() {
        var cast = running(20);
        float mid = CastPoseConstants.at(cast, 0.175f).castingArm().xRot();
        float end = CastGestures.THRUST.windup().castingArm().xRot();
        assertTrue(mid < 0f && mid > end,
                "halfway into wind-up should be between neutral and the wind-up pose, got " + mid);
    }

    /**
     * A spell leaves toward the crosshair, so the arm must be level and follow the look, and the wrist must have laid the
     * wand along the arm. Before the wrist the wand stood up from an arm that pointed at the target.
     */
    @Test
    void everyStrikeThatThrowsSomethingPointsTheWandAtTheTarget() {
        for (CastGesture gesture : List.of(CastGestures.THRUST, CastGestures.SLASH, CastGestures.WAVE, CastGestures.DARK,
                CastGestures.EXPELLIARMUS, CastGestures.AVADA_KEDAVRA, CastGestures.CRUCIO, CastGestures.SECTUMSEMPRA,
                CastGestures.RIDDIKULUS, CastGestures.ALOHOMORA, CastGestures.FIENDFYRE, CastGestures.IMPERIO,
                CastGestures.PETRIFICUS_TOTALUS, CastGestures.TARANTALLEGRA)) {
            var release = gesture.release();
            // Level arm plus the wrist's turn past the arm's line: zero is a wand pointing straight along the look.
            float off = release.castingArm().xRot() + release.wrist().along();
            assertEquals(0f, off, 12f, "the wand points off the look by " + off);
            assertEquals(1f, release.aim(), 0f, "the strike must follow the look entirely");
        }
    }

    /** Book: the wand swishes across, then flicks up, and is held raised while the object floats. */
    @Test
    void leviosaSwishesAcrossThenFlicksUp() {
        CastGesture leviosa = CastGestures.LEVIOSA;
        var swish = leviosa.strikeAt(0.45f).pose();
        assertTrue(Math.abs(leviosa.windup().castingArm().yRot() - swish.castingArm().yRot()) >= 45f,
                "the swish must sweep the arm across");
        assertTrue(leviosa.release().castingArm().xRot() < swish.castingArm().xRot() - 15f,
                "the flick must lift the wand above the swish");
    }

    /** Book: "an upward flick". The wrist turns further than the arm, or it is the shared lift again. */
    @Test
    void levicorpusFlicksUpFromTheWrist() {
        CastGesture jerk = CastGestures.JERK_UP;
        assertTrue(jerk.windup().wrist().along() - jerk.release().wrist().along() >= 70f, "the wrist must snap up");
        assertTrue(jerk.windup().castingArm().xRot() - jerk.release().castingArm().xRot() < 45f, "that is a raised arm");
    }

    /** Book: Snape traces the wounds. The point must cross them, there and back, while held and after the release. */
    @Test
    void vulneraSanenturPassesOverTheWound() {
        CastGesture trace = CastGestures.VULNERA_SANENTUR;
        for (float[] sides : new float[][]{{trace.gatherAt(0f).pose().castingArm().yRot(),
                trace.gatherAt(trace.holdTicks() * 0.35f).pose().castingArm().yRot()},
                {trace.settleAt(0.6f).pose().castingArm().yRot(), trace.settleAt(0.3f).pose().castingArm().yRot()}}) {
            assertTrue(sides[0] > 10f && sides[1] < -10f, "the point stayed on one side: " + sides[0] + ", " + sides[1]);
        }
    }

    /** The Patronus circles belong to the hold: the strike is two ticks long and could not show them. */
    @Test
    void aDrawnGatherPlaysOnceAndRests() {
        CastGesture patronus = CastGestures.PATRONUS;
        assertNotEquals(patronus.gatherAt(3f), patronus.gatherAt(9f));
        assertEquals(patronus.gather(), patronus.gatherAt(patronus.holdTicks()));
        assertEquals(patronus.gather(), patronus.gatherAt(9999f));
    }

    /** A beam opens with its strike instead of appearing in it, then holds the end for as long as it runs. */
    @Test
    void aHeldBeamPlaysItsStrikeOnceAndHoldsIt() {
        var beam = held(1);
        CastGesture gesture = CastGestures.THRUST;
        assertEquals(gesture.gather().pose(), CastPoseConstants.keyAt(beam, 0.6f, 0f).pose());
        assertEquals(gesture.release(), CastPoseConstants.keyAt(beam, 0.6f, gesture.holdTicks()).pose());
        assertEquals(gesture.release(), CastPoseConstants.keyAt(beam, 0.6f, 9999f).pose());
    }

    /** D4: the pose layer owns the arm. */
    @Test
    void everyGestureMovesTheCastingArmAndNeverRollsTheChest() {
        for (CastGesture gesture : gestures()) {
            for (var pose : List.of(gesture.windup(), gesture.release())) {
                assertNotEquals(0f, pose.castingArm().xRot(), "every phase must move the casting arm");
                assertEquals(0f, pose.chest().zRot(), 1e-5f, "a roll here reads as a stagger");
            }
        }
    }

    // ── hold semantics ───────────────────────────────────────────────────────

    /** A held cast parks inside its phase and never advances, whatever the clock does. */
    @Test
    void aHeldCastDoesNotAdvance() {
        var cast = held(1);
        assertTrue(cast.held());
        float early = cast.progress(0L, 0f);
        float late = cast.progress(9999L, 0.5f);
        assertEquals(early, late, 1e-6f, "a held cast must not drift with the clock");
    }

    /** Holding a phase must land inside that phase, or the command shows the wrong pose. */
    @Test
    void eachHeldPhaseLandsInsideItself() {
        var windup = held(0);
        float p = windup.progress(0L, 0f);
        assertTrue(p > 0f && p <= windup.windupEnd(), "wind-up hold outside its window: " + p);

        var release = held(1);
        p = release.progress(0L, 0f);
        assertTrue(p > release.windupEnd() && p < release.releaseEnd(),
                "release hold outside its window: " + p);

        var recovery = held(2);
        p = recovery.progress(0L, 0f);
        assertTrue(p > recovery.releaseEnd() && p <= 1f, "recovery hold outside its window: " + p);
    }

    /** Held casts never expire — they exist to be looked at for as long as it takes. */
    @Test
    void aHeldCastNeverExpires() {
        assertFalse(held(1).expired(100_000L));
        assertTrue(running(20).expired(20L), "a running cast still expires normally");
    }

    // ── wire behaviour ───────────────────────────────────────────────────────

    /** Zero ticks is the clear signal, so "off" needs no second payload type. */
    @Test
    void aZeroTickPayloadClearsRatherThanStoringADegenerateCast() {
        ClientCastAnimationState.clear();
        ClientCastAnimationState.handle(new SpellCastAnimationS2CPayload(
                7, "test", 20, 0.35f, 0.6f, SpellCastAnimationS2CPayload.NO_HOLD), 0L, 0.0);
        assertEquals(1, ClientCastAnimationState.size());

        ClientCastAnimationState.handle(new SpellCastAnimationS2CPayload(
                7, "test", 0, 0f, 0f, SpellCastAnimationS2CPayload.NO_HOLD), 0L, 0.0);
        assertEquals(0, ClientCastAnimationState.size(), "zero ticks must clear the entry");
    }

    /** A cast that leaves render distance is never read again, so the tick sweep has to drop it. */
    @Test
    void finishedCastsAreSweptEvenIfNeverRead() {
        ClientCastAnimationState.clear();
        ClientCastAnimationState.handle(new SpellCastAnimationS2CPayload(
                9, "test", 10, 0.35f, 0.6f, SpellCastAnimationS2CPayload.NO_HOLD), 0L, 0.0);
        ClientCastAnimationState.tick(5L);
        assertEquals(1, ClientCastAnimationState.size(), "still running at tick 5");
        ClientCastAnimationState.tick(10L);
        assertEquals(0, ClientCastAnimationState.size(), "swept once finished");
    }

    @Test
    void sitsInTheCastingBand() {
        assertDoesNotThrow(() -> PoseBand.require(CastPosePass.PRIORITY, "cast"));
        assertTrue(CastPosePass.PRIORITY > FlightPosePass.PRIORITY,
                "a cast must read over a flight attitude, not under it");
    }
}
