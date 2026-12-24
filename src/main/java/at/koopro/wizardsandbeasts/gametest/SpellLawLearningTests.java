package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.corruption.DarkCorruptionService;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.skill.SkillSystemAPI;
import at.koopro.wizardsandbeasts.spell.core.Spell;
import at.koopro.wizardsandbeasts.spell.core.Spells;
import at.koopro.wizardsandbeasts.spell.learning.DarkStudy;
import at.koopro.wizardsandbeasts.spell.learning.SpellLearningService;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/**
 * Wizarding law reaches the books, not only the courtroom.
 *
 * <p>What these scenarios pin is the shape of the rule rather than its numbers. Dark magic is not forbidden to
 * learn: Harry had Sectumsempra out of the margin of a schoolbook. What a book does not give is the strength behind
 * a curse, so study of the Dark Arts decides how well it works, not whether it may be read, and reading it leaves
 * its stain.
 */
public final class SpellLawLearningTests {

    private SpellLawLearningTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("spell_law_ordinary_magic_is_freely_learnable",
                "spell law: an unrestricted spell is taught with no extra friction",
                SpellLawLearningTests::ordinaryMagicIsFree);
        tests.add("spell_law_book_teaches_dark_magic_without_study",
                "spell law: a book teaches a dark spell to a student who never studied the Dark Arts",
                SpellLawLearningTests::bookTeachesWithoutStudy);
        tests.add("spell_law_study_gives_a_curse_its_strength",
                "spell law: a dark spell is half as strong until the study behind it is done",
                SpellLawLearningTests::studyGivesStrength);
        tests.add("spell_law_inspecting_a_book_costs_nothing",
                "spell law: a refused read leaves the reader unstained",
                SpellLawLearningTests::refusedReadCostsNothing);
    }

    // ── scenarios ───────────────────────────────────────────────────────────────────────────────

    /** Lumos is Lumos. The gate must not have made ordinary magic harder to come by. */
    private static void ordinaryMagicIsFree(GameTestHelper helper) {
        ServerPlayer student = student(helper, "LawStudent");
        try {
            Spell lumos = Spells.byId("lumos");
            WizardTestSupport.check(helper, lumos != null, () -> "lumos is not registered");

            SpellLearningService.LearnResult result =
                    SpellLearningService.validateLearnAttempt(student, lumos);
            WizardTestSupport.check(helper, result.success(),
                    () -> "an unrestricted spell was refused: " + result.message());

            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, student);
        }
    }

    /** Sectumsempra out of a book, as Harry had it: no study asked, the stain charged. */
    private static void bookTeachesWithoutStudy(GameTestHelper helper) {
        ServerPlayer student = student(helper, "UntrainedStudent");
        Runnable darkArts = WizardTestSupport.leaseModule(Module.DARK_ARTS);
        try {
            Spell sectumsempra = Spells.byId("sectumsempra");
            WizardTestSupport.check(helper, sectumsempra != null, () -> "sectumsempra is not registered");
            WizardTestSupport.check(helper, !DarkStudy.studied(student, sectumsempra),
                    () -> "a fresh student counts as having studied the Dark Arts");
            // The book's own order still holds: Diffindo first, and practised.
            String diffindo = Spells.byId("diffindo").getId();
            WizardTestSupport.spellData(student).learnSpell(diffindo);
            WizardTestSupport.spellData(student).setSuccessfulHits(diffindo, 50);
            float before = DarkCorruptionService.get(student);

            SpellLearningService.LearnResult result = SpellLearningService.tryLearnSpell(student, "sectumsempra");
            WizardTestSupport.check(helper, result.success(), () -> "the book refused: " + result.message());
            WizardTestSupport.check(helper, WizardTestSupport.spellData(student).knowsSpell(sectumsempra.getId()),
                    () -> "the lesson was reported but nothing was learned");
            WizardTestSupport.check(helper, DarkCorruptionService.get(student) > before,
                    () -> "reading dark magic left no stain");

            helper.succeed();
        } finally {
            darkArts.run();
            WizardTestSupport.retire(helper, student);
        }
    }

    /** What the skill web is for: the same curse at half its strength before the study, whole after it. */
    private static void studyGivesStrength(GameTestHelper helper) {
        ServerPlayer student = student(helper, "TrainedStudent");
        Runnable darkArts = WizardTestSupport.leaseModule(Module.DARK_ARTS);
        try {
            Spell sectumsempra = Spells.byId("sectumsempra");
            Spell crucio = Spells.byId("crucio");
            Spell lumos = Spells.byId("lumos");
            WizardTestSupport.check(helper, DarkStudy.power(student, lumos) == 1.0f, () -> "Lumos asks for the Dark Arts");
            WizardTestSupport.check(helper, DarkStudy.power(student, sectumsempra) == DarkStudy.UNSTUDIED_POWER
                            && DarkStudy.power(student, crucio) == DarkStudy.UNSTUDIED_POWER,
                    () -> "a curse is at full strength in untrained hands");

            SkillSystemAPI.forceUnlock(student, DarkStudy.STUDY_DARK_ARTS);
            WizardTestSupport.check(helper, DarkStudy.power(student, sectumsempra) == 1.0f,
                    () -> "Sectumsempra is still weak after the Dark Arts were begun");
            WizardTestSupport.check(helper, DarkStudy.power(student, crucio) == DarkStudy.UNSTUDIED_POWER,
                    () -> "an Unforgivable asks for no more than any dark spell");

            SkillSystemAPI.forceUnlock(student, DarkStudy.STUDY_CURSE_CONTROL);
            WizardTestSupport.check(helper, DarkStudy.power(student, crucio) == 1.0f,
                    () -> "curse control did not give the curse its strength");

            helper.succeed();
        } finally {
            darkArts.run();
            WizardTestSupport.retire(helper, student);
        }
    }

    /**
     * Picking a book up and being told no is not studying it. The stain is charged where the spell is
     * actually learned, never from the preview {@code SpellSourceItem} runs on the first right-click.
     */
    private static void refusedReadCostsNothing(GameTestHelper helper) {
        ServerPlayer student = student(helper, "CuriousStudent");
        Runnable darkArts = WizardTestSupport.leaseModule(Module.DARK_ARTS);
        try {
            float before = DarkCorruptionService.get(student);

            Spell crucio = Spells.byId("crucio");
            SpellLearningService.validateLearnAttempt(student, crucio);
            SpellLearningService.tryLearnSpell(student, "crucio");

            float after = DarkCorruptionService.get(student);
            WizardTestSupport.check(helper, after == before,
                    () -> "a refused read stained the reader: " + before + " -> " + after);

            helper.succeed();
        } finally {
            darkArts.run();
            WizardTestSupport.retire(helper, student);
        }
    }

    private static ServerPlayer student(GameTestHelper helper, String name) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, GameType.SURVIVAL);
        WizardTestSupport.parkAtOrigin(helper, player);
        HeritageAPI.commit(player, Heritage.WIZARDKIND, HeritageVariant.HALF_BLOOD);
        return player;
    }
}
