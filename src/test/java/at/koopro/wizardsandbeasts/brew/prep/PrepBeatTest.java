package at.koopro.wizardsandbeasts.brew.prep;

import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PrepBeatTest {

    @Test
    void theMiddleOfTheWindowIsPerfectAndItsEdgesFine() {
        for (PrepTool t : PrepTool.values()) {
            int mid = (t.windowLo() + t.windowHi()) / 2;
            assertEquals(100, PrepBeat.quality(t, mid, PrepForm.SLICED), t + " middle");
            assertEquals(80, PrepBeat.quality(t, t.windowLo(), PrepForm.SLICED), t + " first tick of the window");
            assertEquals(80, PrepBeat.quality(t, t.windowHi(), PrepForm.SLICED), t + " last tick of the window");
        }
    }

    @Test
    void earlyIsRoughLateIsOverdoneBothFallToAFloor() {
        PrepTool knife = PrepTool.KNIFE;
        assertEquals(70, PrepBeat.quality(knife, knife.windowLo() - 2, PrepForm.SLICED));
        assertEquals(70, PrepBeat.quality(knife, knife.windowHi() + 2, PrepForm.SLICED));
        assertEquals(PrepBeat.FLOOR, PrepBeat.quality(knife, knife.windowHi() + 200, PrepForm.SLICED));
    }

    @Test
    void lettingGoAtOnceDoesNothing() {
        assertEquals(-1, PrepBeat.quality(PrepTool.MORTAR, PrepBeat.MIN_TICKS - 1, PrepForm.POWDERED));
        assertTrue(PrepBeat.quality(PrepTool.MORTAR, PrepBeat.MIN_TICKS, PrepForm.POWDERED) >= PrepBeat.FLOOR);
    }

    @Test
    void theSilverDaggerCrushesMoreOutOfIt_HBP9() {
        PrepTool d = PrepTool.DAGGER;
        int early = d.windowLo() - 2;
        assertEquals(PrepBeat.quality(d, early, PrepForm.JUICED) + PrepBeat.DAGGER_CRUSH_BONUS,
                PrepBeat.quality(d, early, PrepForm.CRUSHED));
        assertEquals(100, PrepBeat.quality(d, (d.windowLo() + d.windowHi()) / 2, PrepForm.CRUSHED), "capped");
    }

    @Test
    void qualityComesInTensSoPreparedStacksStack() {
        for (PrepTool t : PrepTool.values()) {
            for (int held = PrepBeat.MIN_TICKS; held < 80; held++) {
                assertEquals(0, PrepBeat.quality(t, held, PrepForm.CRUSHED) % 10, t + " at " + held);
            }
        }
    }

    @Test
    void sneakingTakesTheSecondForm() {
        PrepRule ginger = new PrepRule(net.minecraft.resources.Identifier.parse("wizards_and_beasts:ginger_root"),
                java.util.List.of(PrepForm.SLICED, PrepForm.CHOPPED), java.util.List.of(), java.util.List.of());
        assertEquals(PrepForm.SLICED, ginger.formFor(PrepTool.KNIFE, false).orElseThrow());
        assertEquals(PrepForm.CHOPPED, ginger.formFor(PrepTool.KNIFE, true).orElseThrow());
        assertTrue(ginger.formFor(PrepTool.MORTAR, false).isEmpty());
        PrepRule fang = new PrepRule(net.minecraft.resources.Identifier.parse("wizards_and_beasts:snake_fang"),
                java.util.List.of(), java.util.List.of(PrepForm.CRUSHED), java.util.List.of());
        assertEquals(PrepForm.CRUSHED, fang.formFor(PrepTool.MORTAR, true).orElseThrow(), "one form: sneaking or not");
    }
}
