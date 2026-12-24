package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.block.brew.CauldronBlockEntity;
import at.koopro.wizardsandbeasts.block.brew.PotionBurnerBlock;
import at.koopro.wizardsandbeasts.brew.BrewMishap;
import at.koopro.wizardsandbeasts.brew.BrewQuality;
import at.koopro.wizardsandbeasts.brew.CauldronHeat;
import at.koopro.wizardsandbeasts.brew.CauldronVisual;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.brew.knowledge.BrewKnowledge;
import at.koopro.wizardsandbeasts.brew.knowledge.BrewRecipeBook;
import at.koopro.wizardsandbeasts.brew.page.BrewPage;
import at.koopro.wizardsandbeasts.registry.CanonItemRegistry;
import at.koopro.wizardsandbeasts.brew.prep.PrepStacks;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedure;
import at.koopro.wizardsandbeasts.brew.process.BrewProcedures;
import at.koopro.wizardsandbeasts.brew.process.BrewStep;
import at.koopro.wizardsandbeasts.brew.process.CauldronMetal;
import at.koopro.wizardsandbeasts.brew.process.HeatLevel;
import at.koopro.wizardsandbeasts.brew.process.PotState;
import at.koopro.wizardsandbeasts.brew.process.PrepForm;
import at.koopro.wizardsandbeasts.brew.process.Slip;
import at.koopro.wizardsandbeasts.brew.tuning.BrewTuningService;
import at.koopro.wizardsandbeasts.registry.BrewIngredientRegistry;
import at.koopro.wizardsandbeasts.registry.ConsumableItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/**
 * The step cauldron in a survival player's hands (brewing remake P3): water bucket, prepared ingredients, the ladle,
 * a glass bottle, each through the block's own use path, spaced past its anti-spam gap. Waiting is done by
 * {@link CauldronBlockEntity#ageBy}, which moves the pot's log into the past: the pot is judged from its log, so that
 * is the same as having waited.
 */
public final class PotTests {

    private static final String PEPPERUP = "wizards_and_beasts:pepperup_potion";
    private static final String DEFLATING = "wizards_and_beasts:deflating_draught";
    /** Ticks between two clicks: past the pot's anti-spam gap. */
    private static final int GAP = 5;

    private PotTests() {
    }

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("pot_brews_and_pays_the_brewer", "pot: a Pepperup brewed by hand bottles and pays the brewer",
                PotTests::brewsAndPays);
        tests.add("pot_refuses_a_sword", "pot: nothing that does not stack goes in", PotTests::refusesASword);
        tests.add("pot_a_slip_costs_quality", "pot: a wrong stir bottles a weaker Pepperup than a clean one",
                PotTests::slipCostsQuality);
        tests.add("pot_unfinished_needs_a_deliberate_bottle", "pot: an unfinished brew bottles only when meant to",
                PotTests::unfinishedNeedsSneak);
        tests.add("pot_sugar_ruins_wolfsbane", "pot: sugar ruins Wolfsbane (PA8); the sludge pours away",
                PotTests::sugarRuinsWolfsbane);
        tests.add("pot_an_untaught_brew_teaches_itself", "pot: bottling a recipe nobody taught you teaches it",
                PotTests::experimentTeaches);
        tests.add("pot_burner_dial_sets_the_heat", "pot: the burner bench's dial sets the pot's heat; held items pass",
                PotTests::burnerDial);
        tests.add("pot_collapsible_folds_only_empty", "pot: a collapsible pot folds into the hand, only when empty",
                PotTests::collapsibleFolds);
        tests.add("pot_eggshell_refines_silver_solution", "pot: raw Occamy eggshell refines a Silver Solution in a silver pot",
                PotTests::eggshellRefinesSilver);
        tests.add("pot_incendio_lights_the_burner", "pot: a fire spell at a pot lights the burner under it, to low",
                PotTests::incendioLightsBurner);
        tests.add("pot_boil_over_raises_boils", "pot: a Cure for Boils boiling over raises boils on whoever it splashes",
                PotTests::boilOverRaisesBoils);
        tests.add("pot_book_holds_the_pot_to_its_recipe", "pot: choosing a recipe on the brewing page locks the pot to it",
                PotTests::bookHoldsThePot);
        tests.add("pot_advanced_brew_without_the_grade_is_weaker",
                "pot: Amortentia brewed without a N.E.W.T. still bottles, weaker than a graded brewer's, and says why once",
                PotTests::advancedBrewWithoutTheGrade);
        tests.add("wolfsbane_one_cup_on_the_night_is_not_enough",
                "wolfsbane: a dose counts for the mind only after doses on the days before (PA18)",
                PotTests::wolfsbaneCourse);
    }

    // ── scenarios ───────────────────────────────────────────────────────

    private static void brewsAndPays(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        ServerPlayer p = player(helper, "PotBrewer");
        CauldronBlockEntity pot = pot(helper, at, ModBlocks.WIZARDING_COPPER_CAULDRON.get(), Blocks.MAGMA_BLOCK);
        int pointsBefore = p.getData(ModAttachments.SKILL_DATA.get()).getPotionBrewPoints();
        GameTestSequence seq = helper.startSequence();
        clicks(seq, helper, p, at, pepperupActs(false));
        seq.thenExecute(() -> pot.ageBy(simmerTicks(PEPPERUP, CauldronMetal.COPPER)))
                .thenIdle(GAP)
                .thenExecute(() -> click(helper, p, at, new ItemStack(Items.GLASS_BOTTLE)))
                .thenExecute(() -> {
                    ItemStack made = find(p, PEPPERUP);
                    check(helper, !made.isEmpty(), () -> "no Pepperup came out: " + state(pot));
                    check(helper, made.has(ModDataComponents.BREW_QUALITY.get()), () -> "the bottle carries no quality");
                    check(helper, pot.dosesLeft() == 2, () -> "a Pepperup batch should hold three doses, left " + pot.dosesLeft());
                    int points = p.getData(ModAttachments.SKILL_DATA.get()).getPotionBrewPoints();
                    check(helper, points > pointsBefore, () -> "the brewer was not paid study points: " + points);
                    check(helper, p.getData(ModAttachments.BREW_RECIPE_BOOK.get()).brewed() == 1,
                            () -> "the batch was not counted in the Brewing Log");
                })
                .thenExecute(() -> WizardTestSupport.retire(helper, p))
                .thenSucceed();
    }

    private static void advancedBrewWithoutTheGrade(GameTestHelper helper) {
        ServerPlayer novice = player(helper, "PotNovice");
        ServerPlayer graded = player(helper, "PotGraded");
        try {
            // Amortentia wants a low heat, which is what a campfire gives.
            CauldronBlockEntity a = pot(helper, new BlockPos(1, 1, 1), ModBlocks.WIZARDING_COPPER_CAULDRON.get(), Blocks.CAMPFIRE);
            CauldronBlockEntity b = pot(helper, new BlockPos(4, 1, 1), ModBlocks.WIZARDING_COPPER_CAULDRON.get(), Blocks.CAMPFIRE);
            brewAmortentia(a, novice);
            brewAmortentia(b, graded);
            // Only the N.E.W.T., no Potions O.W.L.: that grade already moves a brewer's quality on its own.
            graded.setData(ModAttachments.OWL_DATA.get(), graded.getData(ModAttachments.OWL_DATA.get()).withNewtGrades(
                    java.util.Map.of(at.koopro.wizardsandbeasts.education.exam.OWLSubject.POTIONS,
                            at.koopro.wizardsandbeasts.education.exam.OWLGrade.A)));

            CauldronBlockEntity.BottleResult thin = a.bottle(novice, false);
            check(helper, thin.kind() == CauldronBlockEntity.BottleKind.BOTTLED && !thin.bottle().isEmpty(),
                    () -> "a brewer without the grade got no bottle: " + thin.kind() + ", " + state(a));
            check(helper, thin.unschooled() != null, () -> "nobody told the brewer why it is weak");
            check(helper, a.bottle(novice, false).unschooled() == null, () -> "the second dose explained it again");

            CauldronBlockEntity.BottleResult full = b.bottle(graded, false);
            check(helper, full.kind() == CauldronBlockEntity.BottleKind.BOTTLED && full.unschooled() == null,
                    () -> "a graded brewer: " + full.kind() + ", " + state(b));
            check(helper, BrewQuality.of(thin.bottle()) < BrewQuality.of(full.bottle()),
                    () -> "without the grade " + BrewQuality.of(thin.bottle()) + "%, with it " + BrewQuality.of(full.bottle()) + "%");
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, novice);
            WizardTestSupport.retire(helper, graded);
        }
    }

    private static void brewAmortentia(CauldronBlockEntity pot, ServerPlayer brewer) {
        pot.fill();
        // Mallowsweet is a plant with a block of its own, so its item is not one of the ingredient registry's.
        for (Item item : List.of(ingredient("ashwinder_egg"), ingredient("pearl_dust"),
                ModBlocks.MALLOWSWEET.get().asItem())) {
            pot.add(new ItemStack(item), brewer);
        }
        for (int i = 0; i < 7; i++) {
            pot.stir(at.koopro.wizardsandbeasts.brew.process.StirDirection.CLOCKWISE, brewer);
        }
        pot.ageBy(simmerTicks("wizards_and_beasts:amortentia", pot.metal()));
    }

    private static void refusesASword(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        ServerPlayer p = player(helper, "PotSword");
        CauldronBlockEntity pot = pot(helper, at, ModBlocks.PEWTER_CAULDRON.get(), Blocks.MAGMA_BLOCK);
        pot.fill();
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        click(helper, p, at, sword);
        check(helper, sword.getCount() == 1 && pot.events().size() == 1,
                () -> "the sword went in: " + sword + ", events " + pot.events());
        WizardTestSupport.retire(helper, p);
        helper.succeed();
    }

    private static void slipCostsQuality(GameTestHelper helper) {
        BlockPos clean = new BlockPos(1, 1, 1);
        BlockPos slipped = new BlockPos(4, 1, 1);
        ServerPlayer p = player(helper, "PotSlipper");
        CauldronBlockEntity a = pot(helper, clean, ModBlocks.WIZARDING_COPPER_CAULDRON.get(), Blocks.MAGMA_BLOCK);
        CauldronBlockEntity b = pot(helper, slipped, ModBlocks.WIZARDING_COPPER_CAULDRON.get(), Blocks.MAGMA_BLOCK);
        GameTestSequence seq = helper.startSequence();
        clicks(seq, helper, p, clean, pepperupActs(false));
        clicks(seq, helper, p, slipped, pepperupActs(true));
        long age = simmerTicks(PEPPERUP, CauldronMetal.COPPER);
        seq.thenExecute(() -> {
                    a.ageBy(age);
                    b.ageBy(age);
                    PotState sb = b.reading().state();
                    check(helper, sb != null && sb.slips().stream().anyMatch(s -> s.kind() == Slip.Kind.WRONG_STIR),
                            () -> "the wrong stir was not a slip: " + state(b));
                })
                .thenIdle(GAP)
                .thenExecute(() -> {
                    ItemStack good = a.bottle(p, false).bottle();
                    ItemStack worse = b.bottle(p, false).bottle();
                    int qa = BrewQuality.of(good);
                    int qb = BrewQuality.of(worse);
                    check(helper, !good.isEmpty() && !worse.isEmpty(), () -> "one of them did not bottle");
                    check(helper, qb < qa, () -> "the slipped batch is " + qb + "%, the clean one " + qa + "%");
                })
                .thenExecute(() -> WizardTestSupport.retire(helper, p))
                .thenSucceed();
    }

    private static void unfinishedNeedsSneak(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        ServerPlayer p = player(helper, "PotHasty");
        CauldronBlockEntity pot = pot(helper, at, ModBlocks.PEWTER_CAULDRON.get(), Blocks.MAGMA_BLOCK);
        List<ItemStack> acts = new ArrayList<>(pepperupActs(false).subList(0, 3));   // water, ginger, ginger
        GameTestSequence seq = helper.startSequence();
        clicks(seq, helper, p, at, acts);
        ItemStack bottles = new ItemStack(Items.GLASS_BOTTLE, 2);
        seq.thenExecute(() -> {
                    click(helper, p, at, bottles);
                    check(helper, bottles.getCount() == 2 && find(p, PEPPERUP).isEmpty(),
                            () -> "an unfinished pot bottled on a plain click");
                })
                .thenIdle(GAP)
                .thenExecute(() -> {
                    p.setShiftKeyDown(true);
                    click(helper, p, at, bottles);
                    p.setShiftKeyDown(false);
                    check(helper, bottles.getCount() == 1 && !find(p, PEPPERUP).isEmpty(),
                            () -> "a deliberate early bottle of a forgiving brew should bottle it: " + state(pot));
                })
                .thenExecute(() -> WizardTestSupport.retire(helper, p))
                .thenSucceed();
    }

    private static void sugarRuinsWolfsbane(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at.below().below(), Blocks.NETHERRACK);
        ServerPlayer p = player(helper, "PotSugar");
        CauldronBlockEntity pot = pot(helper, at, ModBlocks.BRASS_CAULDRON.get(), Blocks.FIRE);
        Item aconite = ingredient("aconite");
        List<ItemStack> acts = List.of(new ItemStack(Items.WATER_BUCKET),
                PrepStacks.prepared(new ItemStack(aconite), PrepForm.CHOPPED, 80),
                PrepStacks.prepared(new ItemStack(aconite), PrepForm.CHOPPED, 80),
                new ItemStack(Items.SUGAR));
        GameTestSequence seq = helper.startSequence();
        clicks(seq, helper, p, at, acts);
        seq.thenExecute(() -> {
                    check(helper, pot.isSpoiled(), () -> "sugar did not ruin the Wolfsbane: " + state(pot));
                    PotState s = pot.reading().state();
                    check(helper, s != null && s.slips().stream().anyMatch(x -> x.kind() == Slip.Kind.FORBIDDEN),
                            () -> "the ruin was not the sugar: " + state(pot));
                })
                .thenIdle(GAP)
                .thenExecute(() -> {
                    click(helper, p, at, ItemStack.EMPTY);
                    check(helper, !pot.isFilled(), () -> "an empty hand did not pour the ruin away");
                })
                .thenExecute(() -> WizardTestSupport.retire(helper, p))
                .thenSucceed();
    }

    private static void experimentTeaches(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        ServerPlayer p = player(helper, "PotExperimenter");
        p.setData(ModAttachments.BREW_RECIPE_BOOK.get(), BrewRecipeBook.EMPTY);
        CauldronBlockEntity pot = pot(helper, at, ModBlocks.PEWTER_CAULDRON.get(), Blocks.CAMPFIRE);
        List<ItemStack> acts = List.of(new ItemStack(Items.WATER_BUCKET), new ItemStack(ingredient("knotgrass")),
                PrepStacks.prepared(new ItemStack(ingredient("ginger_root")), PrepForm.SLICED, 80),
                ladle(true), ladle(true));
        GameTestSequence seq = helper.startSequence();
        clicks(seq, helper, p, at, acts);
        seq.thenExecute(() -> {
                    check(helper, !BrewKnowledge.knows(p, DEFLATING), () -> "setup: the brewer already knew it");
                    check(helper, DEFLATING.equals(pot.lockedRecipe()),
                            () -> "the pot did not recognise the Deflating Draught: " + state(pot));
                    pot.ageBy(simmerTicks(DEFLATING, CauldronMetal.PEWTER));
                })
                .thenIdle(GAP)
                .thenExecute(() -> click(helper, p, at, new ItemStack(Items.GLASS_BOTTLE)))
                .thenExecute(() -> {
                    check(helper, !find(p, "wizards_and_beasts:deflating_draught").isEmpty(),
                            () -> "no Deflating Draught came out: " + state(pot));
                    check(helper, BrewKnowledge.knows(p, DEFLATING), () -> "bottling it did not teach the recipe");
                })
                .thenExecute(() -> WizardTestSupport.retire(helper, p))
                .thenSucceed();
    }

    private static void burnerDial(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        BlockPos burner = at.below();
        ServerPlayer p = player(helper, "PotBurner");
        CauldronBlockEntity pot = pot(helper, at, ModBlocks.SILVER_CAULDRON.get(), ModBlocks.POTION_BURNER.get());
        pot.fill();
        GameTestSequence seq = helper.startSequence();
        seq.thenExecute(() -> {
                    click(helper, p, burner, ItemStack.EMPTY);
                    click(helper, p, burner, ItemStack.EMPTY);
                    check(helper, heatAt(helper, burner) == HeatLevel.MEDIUM,
                            () -> "two turns from off should be medium, is " + heatAt(helper, burner));
                    click(helper, p, burner, new ItemStack(ModBlocks.PEWTER_CAULDRON_ITEM.get()));
                    check(helper, heatAt(helper, burner) == HeatLevel.MEDIUM, () -> "a held pot turned the dial");
                })
                .thenIdle(12)
                .thenExecute(() -> {
                    check(helper, pot.heat() == HeatLevel.MEDIUM, () -> "the pot did not feel the burner: " + pot.heat());
                    p.setShiftKeyDown(true);
                    click(helper, p, burner, ItemStack.EMPTY);
                    click(helper, p, burner, ItemStack.EMPTY);
                    click(helper, p, burner, ItemStack.EMPTY);
                    p.setShiftKeyDown(false);
                    check(helper, heatAt(helper, burner) == HeatLevel.OFF, () -> "the dial did not stop at off");
                })
                .thenIdle(12)
                .thenExecute(() -> check(helper, pot.heat() == HeatLevel.OFF,
                        () -> "the pot stayed hot with the gas off: " + pot.heat()))
                .thenExecute(() -> WizardTestSupport.retire(helper, p))
                .thenSucceed();
    }

    private static HeatLevel heatAt(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(PotionBurnerBlock.HEAT);
    }

    private static void collapsibleFolds(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        ServerPlayer p = player(helper, "PotFolder");
        CauldronBlockEntity pot = pot(helper, at, ModBlocks.COLLAPSIBLE_CAULDRON.get(), Blocks.STONE);
        pot.fill();
        GameTestSequence seq = helper.startSequence();
        seq.thenExecute(() -> {
                    p.setShiftKeyDown(true);
                    click(helper, p, at, ItemStack.EMPTY);
                    p.setShiftKeyDown(false);
                    helper.assertBlockPresent(ModBlocks.COLLAPSIBLE_CAULDRON.get(), at);
                })
                .thenIdle(GAP)
                .thenExecute(() -> click(helper, p, at, new ItemStack(Items.BUCKET)))
                .thenIdle(GAP)
                .thenExecute(() -> {
                    check(helper, !pot.isFilled(), () -> "the bucket did not take the water back");
                    p.setShiftKeyDown(true);
                    click(helper, p, at, ItemStack.EMPTY);
                    p.setShiftKeyDown(false);
                    helper.assertBlockNotPresent(ModBlocks.COLLAPSIBLE_CAULDRON.get(), at);
                    check(helper, p.getInventory().countItem(ModBlocks.COLLAPSIBLE_CAULDRON_ITEM.get()) == 1,
                            () -> "the folded pot is not in the hand");
                })
                .thenIdle(GAP)
                .thenExecute(() -> {
                    // Set down again through the player's own use path: it unfolds into the open, empty pot.
                    int slot = p.getInventory().findSlotMatchingItem(
                            new ItemStack(ModBlocks.COLLAPSIBLE_CAULDRON_ITEM.get()));
                    check(helper, slot >= 0, () -> "no folded pot to set down");
                    ItemStack folded = p.getInventory().removeItemNoUpdate(slot);
                    p.setItemInHand(InteractionHand.MAIN_HAND, folded);
                    BlockPos ground = helper.absolutePos(at.below());
                    p.gameMode.useItemOn(p, helper.getLevel(), folded, InteractionHand.MAIN_HAND,
                            new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false));
                    helper.assertBlockPresent(ModBlocks.COLLAPSIBLE_CAULDRON.get(), at);
                    check(helper, helper.getLevel().getBlockEntity(helper.absolutePos(at))
                                    instanceof CauldronBlockEntity again && !again.isFilled() && again.events().isEmpty(),
                            () -> "the unfolded pot is not an open, empty pot");
                    check(helper, helper.getBlockState(at).getValue(CauldronVisual.PROPERTY) == CauldronVisual.EMPTY,
                            () -> "the unfolded pot does not look empty");
                    check(helper, p.getInventory().countItem(ModBlocks.COLLAPSIBLE_CAULDRON_ITEM.get()) == 0
                                    && p.getMainHandItem().isEmpty(),
                            () -> "setting the pot down did not use the folded pot up");
                })
                .thenExecute(() -> WizardTestSupport.retire(helper, p))
                .thenSucceed();
    }

    private static void eggshellRefinesSilver(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        ServerPlayer p = player(helper, "PotSilverer");
        CauldronBlockEntity pot = pot(helper, at, ModBlocks.SILVER_CAULDRON.get(), Blocks.MAGMA_BLOCK);
        Item moonstone = ingredient("moonstone");
        List<ItemStack> acts = new ArrayList<>(List.of(new ItemStack(Items.WATER_BUCKET),
                PrepStacks.prepared(new ItemStack(moonstone), PrepForm.POWDERED, 80),
                PrepStacks.prepared(new ItemStack(moonstone), PrepForm.POWDERED, 80),
                PrepStacks.prepared(new ItemStack(Items.AMETHYST_SHARD), PrepForm.CRUSHED, 80)));
        for (int i = 0; i < 4; i++) acts.add(ladle(false));
        GameTestSequence seq = helper.startSequence();
        clicks(seq, helper, p, at, acts);
        ItemStack shell = new ItemStack(ConsumableItemRegistry.OCCAMY_EGGSHELL.get());
        seq.thenExecute(() -> {
                    check(helper, "wizards_and_beasts:silver_solution".equals(pot.brewing()),
                            () -> "the silver pot is not brewing Silver Solution: " + state(pot));
                    click(helper, p, at, shell);
                    check(helper, "wizards_and_beasts:pure_silver_solution".equals(pot.brewing()),
                            () -> "the eggshell did not refine it: " + pot.brewing() + " " + state(pot));
                    check(helper, shell.isEmpty(), () -> "the eggshell was not used up");
                })
                .thenExecute(() -> WizardTestSupport.retire(helper, p))
                .thenSucceed();
    }

    private static void incendioLightsBurner(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 2, 1);
        pot(helper, at, ModBlocks.PEWTER_CAULDRON.get(), ModBlocks.POTION_BURNER.get());
        boolean lit = CauldronHeat.light(helper.getLevel(), helper.absolutePos(at));
        check(helper, lit, () -> "nothing was lit");
        check(helper, heatAt(helper, at.below()) == HeatLevel.LOW, () -> "the burner is " + heatAt(helper, at.below()));
        boolean again = CauldronHeat.light(helper.getLevel(), helper.absolutePos(at));
        check(helper, !again && heatAt(helper, at.below()) == HeatLevel.LOW, () -> "a lit burner was turned again");
        helper.succeed();
    }

    private static void boilOverRaisesBoils(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        ServerPlayer p = player(helper, "PotSplashed");
        pot(helper, at, ModBlocks.PEWTER_CAULDRON.get(), Blocks.STONE);
        BrewMishap.happen(helper.getLevel(), helper.absolutePos(at),
                BrewMishap.Kind.BOIL_OVER, 0xFF44AA44, "boils");
        check(helper, p.hasEffect(ModEffects.FURNUNCULUS),
                () -> "the splash raised no boils");
        WizardTestSupport.retire(helper, p);
        helper.succeed();
    }

    private static void bookHoldsThePot(GameTestHelper helper) {
        BlockPos at = new BlockPos(1, 1, 1);
        ServerPlayer p = player(helper, "PotReader");
        CauldronBlockEntity pot = pot(helper, at, ModBlocks.PEWTER_CAULDRON.get(), Blocks.STONE);
        BlockPos abs = helper.absolutePos(at);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(
                CanonItemRegistry.MAGICAL_DRAUGHTS_AND_POTIONS.get()));
        String shrinking = "wizards_and_beasts:shrinking_solution";
        String swelling = "wizards_and_beasts:swelling_solution";
        BrewPage.choose(p, abs, 0, "wizards_and_beasts:felix_felicis");
        check(helper, pot.lockedRecipe() == null, () -> "a recipe the book does not hold was chosen");
        // the book is opened before the water goes in: an empty pot keeps the choice through filling
        BrewPage.choose(p, abs, 0, shrinking);
        pot.fill();
        check(helper, shrinking.equals(pot.lockedRecipe()), () -> "the choice did not survive the water: " + pot.lockedRecipe());
        BrewPage.choose(p, abs, 0, swelling);
        check(helper, shrinking.equals(pot.lockedRecipe()), () -> "a chosen pot switched recipe: " + pot.lockedRecipe());
        WizardTestSupport.retire(helper, p);
        helper.succeed();
    }

    private static void wolfsbaneCourse(GameTestHelper helper) {
        ServerPlayer p = player(helper, "PotWolf");
        var course = ModAttachments.WOLFSBANE_COURSE.get();
        p.setData(course, at.koopro.wizardsandbeasts.heritage.werewolf.WolfsbaneCourse.EMPTY);
        long today = at.koopro.wizardsandbeasts.heritage.werewolf.WolfsbaneCourse.today(p);
        int need = at.koopro.wizardsandbeasts.heritage.werewolf.WerewolfConfig.wolfsbaneCourseDays;
        at.koopro.wizardsandbeasts.heritage.werewolf.Wolfsbane.apply(p);
        check(helper, p.getData(course).days().contains(today), () -> "the dose was not noted: " + p.getData(course));
        check(helper, need <= 0 || !at.koopro.wizardsandbeasts.heritage.werewolf.WerewolfRules.hasWolfsbane(p),
                () -> "one cup on the night kept the mind");
        var kept = p.getData(course);
        for (int d = 1; d <= need; d++) kept = kept.with(today - d);
        p.setData(course, kept);
        check(helper, at.koopro.wizardsandbeasts.heritage.werewolf.WerewolfRules.hasWolfsbane(p),
                () -> "a kept course did not keep the mind: " + p.getData(course));
        p.removeEffect(at.koopro.wizardsandbeasts.effect.ModEffects.WOLFSBANE);
        WizardTestSupport.retire(helper, p);
        helper.succeed();
    }

    // ── acts ─────────────────────────────────────────────────────────────

    /** Water, two sliced gingers, blaze powder, four clockwise stirs; {@code slip} adds one anticlockwise stir first. */
    static List<ItemStack> pepperupActs(boolean slip) {
        Item ginger = ingredient("ginger_root");
        List<ItemStack> acts = new ArrayList<>();
        acts.add(new ItemStack(Items.WATER_BUCKET));
        acts.add(PrepStacks.prepared(new ItemStack(ginger), PrepForm.SLICED, 80));
        acts.add(PrepStacks.prepared(new ItemStack(ginger), PrepForm.SLICED, 80));
        acts.add(new ItemStack(Items.BLAZE_POWDER));
        if (slip) acts.add(ladle(true));
        for (int i = 0; i < 4; i++) acts.add(ladle(false));
        return acts;
    }

    /** A ladle stack; {@code anticlockwise} marks it so {@link #click} sneaks. */
    private static ItemStack ladle(boolean anticlockwise) {
        ItemStack s = new ItemStack(BrewIngredientRegistry.LADLE.get());
        if (anticlockwise) s.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.literal("anticlockwise"));
        return s;
    }

    private static void clicks(GameTestSequence seq, GameTestHelper helper, ServerPlayer p, BlockPos at,
                               List<ItemStack> acts) {
        for (ItemStack act : acts) {
            seq.thenExecute(() -> click(helper, p, at, act)).thenIdle(GAP);
        }
    }

    /** The block's own use path, with {@code stack} in the main hand. A ladle named "anticlockwise" sneaks. */
    static void click(GameTestHelper helper, ServerPlayer p, BlockPos at, ItemStack stack) {
        BlockPos abs = helper.absolutePos(at);
        boolean sneak = stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        p.setShiftKeyDown(sneak || p.isShiftKeyDown());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        var state = helper.getLevel().getBlockState(abs);
        var result = state.useItemOn(stack, helper.getLevel(), p, InteractionHand.MAIN_HAND, hit);
        if (stack.isEmpty() || result == net.minecraft.world.InteractionResult.TRY_WITH_EMPTY_HAND) {
            state.useWithoutItem(helper.getLevel(), p, hit);
        }
        if (sneak) p.setShiftKeyDown(false);
    }

    // ── setup ───────────────────────────────────────────────────────────

    static CauldronBlockEntity pot(GameTestHelper helper, BlockPos at, Block block, Block heat) {
        helper.setBlock(at.below(), heat);
        helper.setBlock(at, block);
        if (!(helper.getLevel().getBlockEntity(helper.absolutePos(at)) instanceof CauldronBlockEntity pot)) {
            throw new IllegalStateException("no cauldron block entity at " + at);
        }
        return pot;
    }

    static Item ingredient(String id) {
        return BrewIngredientRegistry.ingredients().get(id).get();
    }

    /** Ticks a recipe's simmering and maturing take in this pot, with a little to spare (never overbrewing). */
    static long simmerTicks(String procedureId, CauldronMetal metal) {
        BrewProcedure p = BrewTuningService.forBrewing(BrewProcedures.byId(procedureId));
        long total = metal.settleTicks() + 5;
        for (BrewStep s : p.steps()) {
            if (s.kind() == BrewStep.Kind.SIMMER || s.kind() == BrewStep.Kind.MATURE) total += metal.scaled(s.ticks());
        }
        return total;
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer p = WizardTestSupport.placeMockPlayer(helper, name, GameType.SURVIVAL);
        WizardTestSupport.parkAtOrigin(helper, p);
        p.getInventory().clearContent();
        return p;
    }

    private static ItemStack find(ServerPlayer p, String brewId) {
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
            if (brewId.equals(s.get(ModDataComponents.BREW_ID.get()))) return s;
        }
        return ItemStack.EMPTY;
    }

    private static String state(CauldronBlockEntity pot) {
        var r = pot.reading();
        return (r.procedure() == null ? (r.muddled() ? "muddle" : "water") : r.procedure().id())
                + " " + (r.state() == null ? "" : r.state().status() + " step " + r.state().step() + " wait "
                + r.state().waitTicks() + " slips " + r.state().slips()) + " now "
                + (pot.getLevel() == null ? -1 : pot.getLevel().getGameTime()) + " events " + pot.events();
    }

    @SuppressWarnings("unused")
    private static void each(List<ItemStack> acts, Consumer<ItemStack> act) {
        acts.forEach(act);
    }
}
