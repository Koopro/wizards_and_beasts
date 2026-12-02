package at.koopro.wizardsandbeasts.brew.process;

import at.koopro.wizardsandbeasts.brew.process.PotState.Status;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The rules of {@link PotEvaluator}, on small procedures written here. */
class PotEvaluatorTest {

    private static final String MOON = "wizards_and_beasts:moonstone";
    private static final String HELLEBORE = "wizards_and_beasts:hellebore_syrup";
    private static final long SIMMER = 1400;

    /** The Draught of Peace's board (OP12) at a given grade. */
    private static BrewProcedure peace(int grade) {
        return new BrewProcedure("test:peace", "test:peace", grade, BrewProcedure.Family.PLAIN, List.of(
                BrewStep.heat(HeatLevel.MEDIUM),
                BrewStep.add(MOON, PrepForm.POWDERED, 1).withCue(0x8A929C, Cue.Vapour.NONE),
                BrewStep.stir(StirDirection.ANTICLOCKWISE, 3),
                BrewStep.simmer(SIMMER),
                BrewStep.add(HELLEBORE, PrepForm.RAW, 2).asCritical().withCue(0xBCC4CC, Cue.Vapour.SILVER)),
                new BrewProcedure.Failure(BrewProcedure.FailureKind.SMOKE, 0x3A3A3E, Optional.empty()),
                List.of("minecraft:sugar"), Optional.empty(), 3);
    }

    private static PotEvent.Add add(long t, String item, PrepForm prep) {
        return new PotEvent.Add(t, item, Set.of(), prep, -1);
    }

    private static PotEvent.Stir stir(long t, StirDirection d) {
        return new PotEvent.Stir(t, d);
    }

    /** Fill, heat, moonstone, three stirs: everything up to the simmer, starting at {@code t0}. */
    private static List<PotEvent> beforeSimmer(long t0) {
        List<PotEvent> e = new ArrayList<>();
        e.add(new PotEvent.Heat(t0, HeatLevel.OFF));
        e.add(new PotEvent.Heat(t0 + 1, HeatLevel.MEDIUM));
        e.add(add(t0 + 10, MOON, PrepForm.POWDERED));
        for (int i = 0; i < 3; i++) e.add(stir(t0 + 20 + i, StirDirection.ANTICLOCKWISE));
        return e;
    }

    private static PotState eval(BrewProcedure p, CauldronMetal m, List<PotEvent> e, long now) {
        return PotEvaluator.evaluate(p, m, e, now, 42L);
    }

    @Test
    void theBoardFollowedExactlyIsBottledAtFullMarks() {
        List<PotEvent> e = beforeSimmer(0);
        long t = 23 + CauldronMetal.BRASS.settleTicks() + CauldronMetal.BRASS.scaled(SIMMER) + 10;
        e.add(add(t, HELLEBORE, PrepForm.RAW));
        e.add(add(t + 1, HELLEBORE, PrepForm.RAW));
        PotState ready = eval(peace(5), CauldronMetal.BRASS, e, t + 2);
        assertEquals(Status.READY, ready.status());
        assertEquals(Cue.Vapour.SILVER, ready.cue().vapour(), "a right Draught of Peace gives off silver vapour (OP12)");
        e.add(new PotEvent.Bottle(t + 3));
        PotState bottled = eval(peace(5), CauldronMetal.BRASS, e, t + 3);
        assertEquals(Status.BOTTLED, bottled.status());
        assertEquals(List.of(), bottled.slips());
        assertEquals(100, bottled.accuracy());
    }

    @Test
    void turningTheDialPastOtherStopsIsNeverASlip() {
        List<PotEvent> e = new ArrayList<>();
        e.add(new PotEvent.Heat(0, HeatLevel.OFF));
        e.add(new PotEvent.Heat(1, HeatLevel.LOW));
        e.add(new PotEvent.Heat(2, HeatLevel.HIGH));
        e.add(new PotEvent.Heat(3, HeatLevel.MEDIUM));
        e.add(add(10, MOON, PrepForm.POWDERED));
        PotState s = eval(peace(5), CauldronMetal.BRASS, e, 11);
        assertEquals(List.of(), s.slips());
        assertEquals(2, s.step(), "heat met, moonstone in; the stir is next");
    }

    @Test
    void actingMidSimmerIsTooSoonAndCostsTheGradesPrice() {
        List<PotEvent> e = beforeSimmer(0);
        e.add(add(100, HELLEBORE, PrepForm.RAW));
        e.add(add(101, HELLEBORE, PrepForm.RAW));
        e.add(new PotEvent.Bottle(102));
        PotState s = eval(peace(4), CauldronMetal.BRASS, e, 102);
        assertEquals(List.of(new Slip(3, Slip.Kind.TOO_SOON, false)), s.slips());
        assertEquals(100 - Strictness.FORGIVING.slipCost(), s.accuracy());
        assertEquals(Status.BOTTLED, s.status());
    }

    @Test
    void simmerCountsOnlyAtTheSetHeatAndAfterThePotSettles() {
        List<PotEvent> e = beforeSimmer(0);
        long required = CauldronMetal.PEWTER.scaled(SIMMER);
        // the dial is put up to high for a while: the simmer does not count then
        e.add(new PotEvent.Heat(30, HeatLevel.HIGH));
        e.add(new PotEvent.Heat(80, HeatLevel.MEDIUM));
        long settled = 80 + CauldronMetal.PEWTER.settleTicks();
        PotState mid = eval(peace(5), CauldronMetal.PEWTER, e, settled + required - 1);
        assertEquals(3, mid.step(), "still simmering one tick before the end");
        assertEquals(1, mid.waitTicks());
        PotState after = eval(peace(5), CauldronMetal.PEWTER, e, settled + required);
        assertEquals(4, after.step());
    }

    @Test
    void copperSimmersAQuarterFaster() {
        assertEquals(Math.round(SIMMER * 0.75), CauldronMetal.COPPER.scaled(SIMMER));
        assertTrue(CauldronMetal.COPPER.scaled(SIMMER) < CauldronMetal.BRASS.scaled(SIMMER));
        assertTrue(CauldronMetal.BRASS.scaled(SIMMER) < CauldronMetal.PEWTER.scaled(SIMMER));
    }

    @Test
    void aFinishedSimmerLeftBoilingIsOverbrewed() {
        List<PotEvent> e = beforeSimmer(0);
        long done = 23 + CauldronMetal.BRASS.scaled(SIMMER) + CauldronMetal.BRASS.settleTicks();
        long late = done + 2 * CauldronMetal.BRASS.scaled(SIMMER);
        e.add(add(late, HELLEBORE, PrepForm.RAW));
        PotState s = eval(peace(5), CauldronMetal.BRASS, e, late);
        assertEquals(List.of(new Slip(4, Slip.Kind.OVERBREWED, false)), s.slips());
    }

    @Test
    void aFinishedSimmerTakenOffTheHeatIsNotOverbrewed() {
        List<PotEvent> e = beforeSimmer(0);
        long done = 23 + CauldronMetal.BRASS.scaled(SIMMER) + CauldronMetal.BRASS.settleTicks();
        e.add(new PotEvent.Heat(done + 5, HeatLevel.OFF));
        e.add(add(done + 10 * SIMMER, HELLEBORE, PrepForm.RAW));
        assertEquals(List.of(), eval(peace(5), CauldronMetal.BRASS, e, done + 10 * SIMMER).slips());
    }

    @Test
    void theHeatOutTooLongMidSimmerCoolsIt_ButGoldHoldsIt() {
        List<PotEvent> e = beforeSimmer(0);
        e.add(new PotEvent.Heat(200, HeatLevel.OFF));
        long back = 200 + 300;
        e.add(new PotEvent.Heat(back, HeatLevel.MEDIUM));
        PotState brass = eval(peace(5), CauldronMetal.BRASS, e, back + 1);
        assertEquals(List.of(new Slip(3, Slip.Kind.COOLED, false)), brass.slips());
        PotState gold = eval(peace(5), CauldronMetal.GOLD, e, back + 1);
        assertEquals(List.of(), gold.slips(), "gold holds its heat for " + CauldronMetal.GOLD.coolGraceTicks());
    }

    @Test
    void wrongPrepWrongIngredientAndTooMuchAreTheirOwnSlips() {
        List<PotEvent> e = new ArrayList<>();
        e.add(new PotEvent.Heat(0, HeatLevel.MEDIUM));
        e.add(add(5, MOON, PrepForm.RAW));                                   // not powdered
        e.add(add(6, MOON, PrepForm.POWDERED));                              // one more moonstone
        e.add(add(7, "minecraft:dirt", PrepForm.RAW));                        // something else
        PotState s = eval(peace(4), CauldronMetal.BRASS, e, 8);
        assertEquals(List.of(new Slip(1, Slip.Kind.WRONG_PREP, false), new Slip(2, Slip.Kind.TOO_MUCH, false),
                new Slip(2, Slip.Kind.OUT_OF_ORDER, false)), s.slips());
    }

    @Test
    void aStirTheWrongWayIsASlipAndTheStepWaits() {
        List<PotEvent> e = new ArrayList<>();
        e.add(new PotEvent.Heat(0, HeatLevel.MEDIUM));
        e.add(add(5, MOON, PrepForm.POWDERED));
        e.add(stir(6, StirDirection.CLOCKWISE));
        PotState s = eval(peace(4), CauldronMetal.BRASS, e, 7);
        assertEquals(List.of(new Slip(2, Slip.Kind.WRONG_STIR, false)), s.slips());
        assertEquals(2, s.step());
        assertEquals(0, s.progress());
    }

    @Test
    void forgivingNeverRuinsOwlRuinsOnTheThirdSlip() {
        List<PotEvent> e = new ArrayList<>();
        e.add(new PotEvent.Heat(0, HeatLevel.MEDIUM));
        e.add(add(5, MOON, PrepForm.POWDERED));
        for (int i = 0; i < 3; i++) e.add(stir(6 + i, StirDirection.CLOCKWISE));
        assertEquals(Status.BREWING, eval(peace(4), CauldronMetal.BRASS, e, 10).status());
        assertEquals(Status.RUINED, eval(peace(5), CauldronMetal.BRASS, e, 10).status());
    }

    @Test
    void aCriticalSlipRuinsANewtBrewButOnlyCostsAForgivingOne() {
        List<PotEvent> e = beforeSimmer(0);
        long t = 23 + CauldronMetal.BRASS.settleTicks() + CauldronMetal.BRASS.scaled(SIMMER) + 10;
        e.add(add(t, "minecraft:dirt", PrepForm.RAW));                        // instead of hellebore
        assertEquals(Status.RUINED, eval(peace(6), CauldronMetal.BRASS, e, t).status());
        PotState forgiving = eval(peace(3), CauldronMetal.BRASS, e, t);
        assertEquals(Status.BREWING, forgiving.status());
        assertEquals(100 - Strictness.FORGIVING.criticalCost(), forgiving.accuracy());
    }

    @Test
    void forgettingTheHelleboreIsRuinous_OP12() {
        List<PotEvent> e = beforeSimmer(0);
        long t = 23 + CauldronMetal.BRASS.settleTicks() + CauldronMetal.BRASS.scaled(SIMMER) + 10;
        e.add(new PotEvent.Bottle(t));
        PotState s = eval(peace(5), CauldronMetal.BRASS, e, t);
        assertEquals(Status.RUINED, s.status());
        assertEquals(0x3A3A3E, s.cue().colour(), "a ruined pot shows its failure colour");
        assertEquals(Cue.Vapour.SMOKE, s.cue().vapour());
    }

    @Test
    void sugarSpoilsWhateverTheGrade() {
        List<PotEvent> e = new ArrayList<>();
        e.add(new PotEvent.Heat(0, HeatLevel.MEDIUM));
        e.add(add(5, "minecraft:sugar", PrepForm.RAW));
        PotState s = eval(peace(1), CauldronMetal.BRASS, e, 6);
        assertEquals(Status.RUINED, s.status());
        assertEquals(Slip.Kind.FORBIDDEN, s.slips().get(0).kind());
    }

    // ---- Neville and the metals ------------------------------------------------------------------------------

    /** PS8 in miniature: nettles on the fire, take it off, then the quills. */
    private static BrewProcedure boils() {
        return new BrewProcedure("test:boils", "test:boils", 1, BrewProcedure.Family.PLAIN, List.of(
                BrewStep.heat(HeatLevel.MEDIUM),
                BrewStep.add("n", PrepForm.RAW, 1),
                BrewStep.heat(HeatLevel.OFF).asCritical(),
                BrewStep.add("quill", PrepForm.RAW, 1)),
                new BrewProcedure.Failure(BrewProcedure.FailureKind.MELT, 0x7CFF3A, Optional.of("boils")),
                List.of(), Optional.empty(), 3);
    }

    private static List<PotEvent> quillsOnTheFire() {
        return List.of(new PotEvent.Heat(0, HeatLevel.MEDIUM), add(5, "n", PrepForm.RAW), add(6, "quill", PrepForm.RAW));
    }

    @Test
    void quillsOnTheFireAreOutOfOrder_andAPewterPotCanMelt() {
        int melted = 0;
        for (long seed = 0; seed < 400; seed++) {
            PotState s = PotEvaluator.evaluate(boils(), CauldronMetal.PEWTER, quillsOnTheFire(), 7, seed);
            assertEquals(Slip.Kind.OUT_OF_ORDER, s.slips().get(0).kind());
            if (s.status() == Status.MELTED) melted++;
        }
        assertTrue(melted > 60 && melted < 140, "about a quarter of pewter pots melt, got " + melted + "/400");
        for (long seed = 0; seed < 400; seed++) {
            assertEquals(Status.READY,
                    PotEvaluator.evaluate(boils(), CauldronMetal.BRASS, quillsOnTheFire(), 7, seed).status(),
                    "brass never melts; a forgiving first-year brew survives the slip");
        }
    }

    @Test
    void replayingTheSameLogAlwaysGivesTheSameAnswer() {
        for (long seed = 0; seed < 50; seed++) {
            assertEquals(PotEvaluator.evaluate(boils(), CauldronMetal.PEWTER, quillsOnTheFire(), 7, seed),
                    PotEvaluator.evaluate(boils(), CauldronMetal.PEWTER, quillsOnTheFire(), 7, seed));
        }
    }

    @Test
    void aSelfStirringPotStirsItselfForASmallPrice() {
        List<PotEvent> e = new ArrayList<>();
        e.add(new PotEvent.Heat(0, HeatLevel.MEDIUM));
        e.add(add(5, MOON, PrepForm.POWDERED));
        long stirred = 5 + 3L * CauldronMetal.AUTO_STIR_TICKS;
        PotState s = eval(peace(5), CauldronMetal.SELF_STIRRING, e, stirred);
        assertEquals(3, s.step(), "the stir step did itself");
        assertEquals(List.of(), s.slips());
    }

    @Test
    void aThinImportLeaksDosesOverDays() {
        BrewProcedure p = new BrewProcedure("test:m", "test:m", 1, BrewProcedure.Family.PLAIN,
                List.of(BrewStep.mature(BrewStep.TICKS_PER_DAY * 30)), BrewProcedure.Failure.DEFAULT, List.of(),
                Optional.empty(), 3);
        List<PotEvent> e = List.of(new PotEvent.Heat(0, HeatLevel.OFF));
        long end = BrewStep.TICKS_PER_DAY * 30 + 1;
        assertEquals(3, eval(p, CauldronMetal.PEWTER, e, end).doses());
        int leaked = 0;
        for (long seed = 0; seed < 40; seed++) {
            leaked += 3 - PotEvaluator.evaluate(p, CauldronMetal.THIN_IMPORT, e, end, seed).doses();
        }
        assertTrue(leaked > 0, "thirty days in a thin import loses doses");
    }

    @Test
    void maturingCountsWhateverTheHeat() {
        BrewProcedure p = new BrewProcedure("test:m", "test:m", 1, BrewProcedure.Family.PLAIN,
                List.of(BrewStep.mature(BrewStep.TICKS_PER_DAY)), BrewProcedure.Failure.DEFAULT, List.of(),
                Optional.empty(), 3);
        List<PotEvent> e = List.of(new PotEvent.Heat(0, HeatLevel.OFF));
        assertEquals(Status.BREWING, eval(p, CauldronMetal.PEWTER, e, BrewStep.TICKS_PER_DAY - 1).status());
        assertEquals(Status.READY, eval(p, CauldronMetal.PEWTER, e, BrewStep.TICKS_PER_DAY).status());
    }

    // ---- the Prince ------------------------------------------------------------------------------------------

    /** Living Death's last two steps (HBP9), Prince variants and all. */
    private static BrewProcedure livingDeath() {
        return new BrewProcedure("test:ld", "test:ld", 6, BrewProcedure.Family.PLAIN, List.of(
                BrewStep.add("bean", PrepForm.SLICED, 1).asCritical()
                        .withPrince(new BrewStep.Prince(Optional.of(PrepForm.CRUSHED), Optional.empty(), Optional.empty(),
                                Optional.empty())),
                BrewStep.stir(StirDirection.ANTICLOCKWISE, 7).asCritical().withCue(0xA696C8, Cue.Vapour.NONE)
                        .withPrince(new BrewStep.Prince(Optional.empty(), Optional.of(List.of(
                                new BrewStep.StirRun(StirDirection.ANTICLOCKWISE, 7),
                                new BrewStep.StirRun(StirDirection.CLOCKWISE, 1))), Optional.of(0xD2E2E8),
                                Optional.empty()))),
                BrewProcedure.Failure.DEFAULT, List.of(), Optional.empty(), 3);
    }

    private static List<PotEvent> sevenAnti(List<PotEvent> e, long t0) {
        for (int i = 0; i < 7; i++) e.add(stir(t0 + i, StirDirection.ANTICLOCKWISE));
        return e;
    }

    @Test
    void theTextbookWayIsRightAndTurnsLilac() {
        List<PotEvent> e = new ArrayList<>(List.of(add(0, "bean", PrepForm.SLICED)));
        sevenAnti(e, 1);
        e.add(new PotEvent.Bottle(20));
        PotState s = eval(livingDeath(), CauldronMetal.BRASS, e, 20);
        assertEquals(Status.BOTTLED, s.status());
        assertEquals(100, s.accuracy());
        assertEquals(0xA696C8, s.cue().colour());
    }

    @Test
    void thePrincesWayIsAlsoRight_worthMore_andRunsClearAsWater() {
        List<PotEvent> e = new ArrayList<>(List.of(add(0, "bean", PrepForm.CRUSHED)));
        sevenAnti(e, 1);
        e.add(stir(8, StirDirection.CLOCKWISE));
        e.add(new PotEvent.Bottle(20));
        PotState s = eval(livingDeath(), CauldronMetal.BRASS, e, 20);
        assertEquals(Status.BOTTLED, s.status());
        assertEquals(List.of(), s.slips());
        assertEquals(2, s.princeUsed());
        assertEquals(100 + 2 * PotEvaluator.PRINCE_BONUS, s.accuracy());
        assertEquals(0xD2E2E8, s.cue().colour(), "clear as water (HBP9)");
    }

    @Test
    void anyOtherPrepOnACriticalNewtStepRuinsIt() {
        PotState s = eval(livingDeath(), CauldronMetal.BRASS, List.of(add(0, "bean", PrepForm.POWDERED)), 1);
        assertEquals(Status.RUINED, s.status());
    }

    @Test
    void slipsTintThePotTowardsItsFailureColour() {
        List<PotEvent> e = new ArrayList<>();
        e.add(new PotEvent.Heat(0, HeatLevel.MEDIUM));
        e.add(add(5, MOON, PrepForm.POWDERED));
        PotState clean = eval(peace(4), CauldronMetal.BRASS, e, 6);
        e.add(stir(6, StirDirection.CLOCKWISE));
        PotState slipped = eval(peace(4), CauldronMetal.BRASS, e, 7);
        assertEquals(0x8A929C, clean.cue().colour());
        assertEquals(Cue.blend(0x8A929C, 0x3A3A3E, PotEvaluator.SLIP_TINT), slipped.cue().colour());
    }

    @Test
    void timesBeforeTickZeroAreRealTimes() {
        // a pot aged in a brand-new world has events before tick 0; they must not collapse onto tick 0
        List<PotEvent> e = beforeSimmer(-5000);
        long done = -5000 + 23 + CauldronMetal.BRASS.settleTicks() + CauldronMetal.BRASS.scaled(SIMMER);
        assertEquals(4, eval(peace(5), CauldronMetal.BRASS, e, done + 1).step(), "the simmer ran from its own time");
    }
}
