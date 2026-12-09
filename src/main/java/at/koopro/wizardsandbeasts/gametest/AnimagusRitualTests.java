package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.ability.PlayerAbilityHelper;
import at.koopro.wizardsandbeasts.animagus.ritual.AnimagusMastery;
import at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitual;
import at.koopro.wizardsandbeasts.animagus.ritual.AnimagusVision;
import at.koopro.wizardsandbeasts.form.control.FormController;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.WandItemRegistry;
import at.koopro.wizardsandbeasts.util.WandHelper;
import at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitual.Stage;
import at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitualService;
import at.koopro.wizardsandbeasts.animagus.ritual.AnimagusRitualService.Sky;
import at.koopro.wizardsandbeasts.animagus.ritual.RitualItems;
import at.koopro.wizardsandbeasts.animagus.ritual.RitualPhialBlock;
import at.koopro.wizardsandbeasts.animagus.ritual.RitualPhialBlock.Contents;
import at.koopro.wizardsandbeasts.registry.BrewIngredientRegistry;
import at.koopro.wizardsandbeasts.skill.SkillSystemAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/**
 * The Animagus ritual, step by step (heritage remake P5a; CANON_ANIMAGUS.md §1). The sky is faked per player
 * ({@link AnimagusRitualService#testSky}) because the clock and weather are the whole test world's.
 */
public final class AnimagusRitualTests {

    /** Own height: the phial's open sky and the dew's dark must not be anyone else's blocks. */
    private static final int HEIGHT = 268;
    private static final long DAY = 24000L;
    /** A full-moon day far from the real clock (day % 8 == 0). */
    private static final long LEAF_DAY = 800L;

    private AnimagusRitualTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("animagus_ritual_leaf_and_swallow",
                "the leaf goes under the tongue only on a full-moon night; eating anything swallows it",
                AnimagusRitualTests::leafAndSwallow);
        tests.add("animagus_ritual_whole_rite",
                "leaf in the phial at the next full moon, hair + dew + chrysalis, dark, six recitals, storm, red, drunk",
                AnimagusRitualTests::wholeRite);
        tests.add("animagus_ritual_cloud_and_sun",
                "a cloudy full moon spends the leaf; daylight on the sealed phial spoils it",
                AnimagusRitualTests::cloudAndSun);
        tests.add("animagus_ritual_disturbed_brews_murky",
                "someone else touching the phial makes the storm leave a murky mouthful, not a red one",
                AnimagusRitualTests::disturbedBrewsMurky);
        tests.add("animagus_first_change",
                "the red mouthful: pain, the animal named, the change; the wand stays behind; a beginner is held a while",
                AnimagusRitualTests::firstChange);
        tests.add("animagus_first_change_in_fear",
                "moving once the animal is shown lets the animal mind hold them until dawn; a reversal spell still works",
                AnimagusRitualTests::firstChangeInFear);
        tests.add("animagus_spectacles_become_rings",
                "spectacles worn at the drink become the spectacle rings on the animal's coat (McGonagall's rule, on the stag)",
                AnimagusRitualTests::spectaclesBecomeRings);
        tests.add("animagus_registry",
                "registering puts the animal and markings on the public register and makes changes lawful; revoking strikes it",
                AnimagusRitualTests::registry);
        tests.add("animagus_forced_reversal",
                "the reversal effect brings an Animagus back even through a beginner's hold; a werewolf or a human is untouched",
                AnimagusRitualTests::forcedReversal);
        tests.add("animagus_murky_warns_then_botches",
                "a murky mouthful is refused once with a warning; drunk anyway it leaves a permanent half-change, lifted only by an operator",
                AnimagusRitualTests::murkyBotches);
        tests.add("vampire_bat_flies",
                "a vampire takes the bat by will and gets wings (may fly, light gravity), lost again on landing back; a dhampir cannot",
                AnimagusRitualTests::vampireBat);
        tests.add("animagus_ritual_dew",
                "dew wants a sunless spot and seven days; feet on it start the count again",
                AnimagusRitualTests::dew);
    }

    // ── scenarios ───────────────────────────────────────────────────────

    private static void leafAndSwallow(GameTestHelper helper) {
        ServerPlayer p = wizard(helper, "LeafHolder");
        try {
            sky(p, LEAF_DAY, 6000, false, false);
            check(helper, !AnimagusRitualService.tuckLeaf(p), () -> "a leaf went in by daylight");
            sky(p, LEAF_DAY + 4, 18000, false, false);
            check(helper, !AnimagusRitualService.tuckLeaf(p), () -> "a leaf went in at the new moon");
            sky(p, LEAF_DAY, 18000, false, false);
            check(helper, AnimagusRitualService.tuckLeaf(p), () -> "no leaf on a full-moon night");
            check(helper, ritual(p).stage() == Stage.LEAF && ritual(p).leafDay() == LEAF_DAY,
                    () -> "leaf not recorded: " + ritual(p));
            AnimagusRitualService.ateOrDrank(p);
            check(helper, ritual(p).stage() == Stage.NONE && ritual(p).restarts() == 1,
                    () -> "eating did not swallow the leaf: " + ritual(p));
            helper.succeed();
        } finally {
            retire(helper, p);
        }
    }

    private static void wholeRite(GameTestHelper helper) {
        ServerPlayer p = wizard(helper, "Prongs");
        BlockPos phial = stand(helper, 1);
        try {
            AnimagusRitualService.set(p, AnimagusRitual.NONE.withLeaf(LEAF_DAY));
            sky(p, LEAF_DAY + 3, 18000, false, false);
            touch(helper, p, phial, ItemStack.EMPTY);
            check(helper, ritual(p).stage() == Stage.LEAF, () -> "the leaf went into the phial early");
            sealUnderTheMoon(helper, p, phial);

            touch(helper, p, phial, new ItemStack(RitualItems.DEATHS_HEAD_CHRYSALIS.get()));
            touch(helper, p, phial, new ItemStack(RitualItems.DEW_TEASPOON.get()));
            check(helper, ritual(p).stage() == Stage.BREWING, () -> "full without a hair: " + ritual(p));
            p.setShiftKeyDown(true);
            touch(helper, p, phial, ItemStack.EMPTY);
            p.setShiftKeyDown(false);
            check(helper, ritual(p).stage() == Stage.STORED, () -> "not stored after all three: " + ritual(p));
            check(helper, contents(helper, phial) == Contents.FULL, () -> "the phial does not show full");

            // Into the dark: a roof over it, and the next morning it is still good.
            helper.setBlock(phial.above(2), Blocks.STONE);
            sky(p, LEAF_DAY + 9, 3000, false, false);
            AnimagusRitualService.tick(p);
            check(helper, ritual(p).stage() == Stage.STORED, () -> "a roofed phial spoiled: " + ritual(p));

            // A storm before the second heartbeat brews nothing.
            sky(p, LEAF_DAY + 9, 3000, true, true);
            AnimagusRitualService.tick(p);
            check(helper, ritual(p).stage() == Stage.STORED, () -> "brewed before the heartbeat");

            // Noon is no time to recite; then six sunrises and sundowns, the same dawn counted once.
            sky(p, LEAF_DAY + 9, 6000, false, false);
            AnimagusRitualService.recite(p);
            check(helper, ritual(p).recitals() == 0, () -> "a noon recital counted");
            for (int i = 0; i < 3; i++) {
                long day = LEAF_DAY + 10 + i;
                sky(p, day, 500, false, false);
                AnimagusRitualService.recite(p);
                AnimagusRitualService.recite(p);
                sky(p, day, 12500, false, false);
                AnimagusRitualService.recite(p);
            }
            check(helper, ritual(p).recitals() == 6, () -> "recitals: " + ritual(p).recitals());

            sky(p, LEAF_DAY + 13, 15000, true, true);
            AnimagusRitualService.tick(p);
            check(helper, ritual(p).stage() == Stage.BREWED && contents(helper, phial) == Contents.RED,
                    () -> "the storm left no red mouthful: " + ritual(p));

            touch(helper, p, phial, ItemStack.EMPTY);
            check(helper, ritual(p).stage() == Stage.DRAUGHT && contents(helper, phial) == Contents.EMPTY,
                    () -> "not poured: " + ritual(p));
            ItemStack draught = find(p, RitualItems.ANIMAGUS_DRAUGHT.get().asItem());
            check(helper, !draught.isEmpty(), () -> "no draught in hand");

            ServerPlayer other = wizard(helper, "Wormtail");
            try {
                check(helper, !AnimagusRitualService.mayDrink(other, draught, InteractionHand.MAIN_HAND),
                        () -> "someone else could drink it");
            } finally {
                retire(helper, other);
            }
            AnimagusRitualService.drink(p, draught, false);
            check(helper, PlayerAbilityHelper.isAnimagusUnlocked(p), () -> "drunk, and no Animagus");
            check(helper, PlayerAbilityHelper.getAnimagusFormId(p) != null, () -> "an Animagus with no animal");
            check(helper, ritual(p).stage() == Stage.NONE && ritual(p).restarts() == 0,
                    () -> "the rite did not close cleanly: " + ritual(p));
            helper.succeed();
        } finally {
            retire(helper, p);
            clear(helper, phial);
        }
    }

    private static void cloudAndSun(GameTestHelper helper) {
        ServerPlayer p = wizard(helper, "CloudWatcher");
        BlockPos phial = stand(helper, 4);
        try {
            AnimagusRitualService.set(p, AnimagusRitual.NONE.withLeaf(LEAF_DAY));
            sky(p, LEAF_DAY + 8, 15000, true, false);
            touch(helper, p, phial, ItemStack.EMPTY);
            check(helper, ritual(p).stage() == Stage.NONE && ritual(p).restarts() == 1,
                    () -> "a cloudy full moon took the leaf: " + ritual(p));

            AnimagusRitualService.set(p, AnimagusRitual.NONE.withLeaf(LEAF_DAY));
            sealUnderTheMoon(helper, p, phial);
            sky(p, LEAF_DAY + 9, 3000, false, false);
            AnimagusRitualService.tick(p);
            check(helper, ritual(p).stage() == Stage.NONE && contents(helper, phial) == Contents.EMPTY,
                    () -> "sunlight did not spoil the phial: " + ritual(p));

            AnimagusRitualService.set(p, AnimagusRitual.NONE.withLeaf(LEAF_DAY));
            sky(p, LEAF_DAY + 9, 3000, false, false);
            AnimagusRitualService.tick(p);
            check(helper, ritual(p).stage() == Stage.NONE, () -> "a leaf held past its full moon was kept");
            helper.succeed();
        } finally {
            retire(helper, p);
            clear(helper, phial);
        }
    }

    private static void disturbedBrewsMurky(GameTestHelper helper) {
        ServerPlayer p = wizard(helper, "Skeeter");
        ServerPlayer meddler = wizard(helper, "Meddler");
        BlockPos phial = stand(helper, 7);
        try {
            AnimagusRitualService.set(p, AnimagusRitual.NONE.withLeaf(LEAF_DAY));
            sealUnderTheMoon(helper, p, phial);
            helper.setBlock(phial.above(2), Blocks.STONE);
            AnimagusRitualService.set(p, ritual(p).withHair().withDew().withChrysalis());
            touch(helper, meddler, phial, ItemStack.EMPTY);
            check(helper, ritual(p).tainted(), () -> "a stranger's touch went unnoticed");
            for (int i = 0; i < 6; i++) {
                sky(p, LEAF_DAY + 10 + i, 500, false, false);
                AnimagusRitualService.recite(p);
            }
            sky(p, LEAF_DAY + 16, 15000, true, true);
            AnimagusRitualService.tick(p);
            check(helper, contents(helper, phial) == Contents.MURKY, () -> "a disturbed phial brewed red");
            touch(helper, p, phial, ItemStack.EMPTY);
            ItemStack murky = find(p, RitualItems.MURKY_ANIMAGUS_DRAUGHT.get().asItem());
            check(helper, !murky.isEmpty(), () -> "no murky mouthful");
            AnimagusRitualService.drink(p, murky, true);
            check(helper, !PlayerAbilityHelper.isAnimagusUnlocked(p) && ritual(p).stage() == Stage.NONE
                            && at.koopro.wizardsandbeasts.animagus.mishap.AnimagusMishap.has(p),
                    () -> "a murky brew made an Animagus, or no mishap");
            helper.succeed();
        } finally {
            retire(helper, p);
            retire(helper, meddler);
            clear(helper, phial);
            helper.setBlock(phial.above(2), Blocks.AIR);
        }
    }

    private static void dew(GameTestHelper helper) {
        ServerPlayer p = wizard(helper, "DewGatherer");
        BlockPos floor = new BlockPos(10, HEIGHT, 1);
        BlockPos open = new BlockPos(13, HEIGHT, 1);
        WizardTestSupport.forceChunks(helper, new BlockPos(8, HEIGHT, 0), new BlockPos(15, HEIGHT + 4, 3));
        // A stone cell over the floor block: no sky light reaches the air above it.
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                for (int y = 0; y <= 2; y++) {
                    boolean cell = x == 0 && z == 0 && y == 1;
                    helper.setBlock(floor.offset(x, y, z), cell ? Blocks.AIR : Blocks.STONE);
                }
            }
        }
        helper.setBlock(open, Blocks.STONE);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RitualItems.SILVER_TEASPOON.get()));
        helper.startSequence()
                .thenWaitUntil(() -> check(helper, helper.getLevel().getBrightness(LightLayer.SKY,
                        helper.absolutePos(floor.above())) == 0, () -> "setup: the cell is not dark yet"))
                .thenExecute(() -> {
                    sky(p, 1000L, 6000, false, false);
                    AnimagusRitualService.useTeaspoon(p, helper.absolutePos(open), InteractionHand.MAIN_HAND);
                    check(helper, ritual(p).dewSpot().isEmpty(), () -> "dew marked under the open sky");
                    AnimagusRitualService.useTeaspoon(p, helper.absolutePos(floor), InteractionHand.MAIN_HAND);
                    check(helper, ritual(p).dewSpot().isPresent(), () -> "the dark spot was not marked");
                    sky(p, 1006L, 6000, false, false);
                    AnimagusRitualService.useTeaspoon(p, helper.absolutePos(floor), InteractionHand.MAIN_HAND);
                    check(helper, p.getMainHandItem().is(RitualItems.SILVER_TEASPOON.get()),
                            () -> "dew taken after six days: " + p.getMainHandItem() + " " + ritual(p));
                    AnimagusRitualService.dewTrodden(p);
                    sky(p, 1012L, 6000, false, false);
                    AnimagusRitualService.useTeaspoon(p, helper.absolutePos(floor), InteractionHand.MAIN_HAND);
                    check(helper, p.getMainHandItem().is(RitualItems.SILVER_TEASPOON.get()),
                            () -> "feet on the spot did not start the count again");
                    sky(p, 1013L, 6000, false, false);
                    AnimagusRitualService.useTeaspoon(p, helper.absolutePos(floor), InteractionHand.MAIN_HAND);
                    check(helper, p.getMainHandItem().is(RitualItems.DEW_TEASPOON.get()),
                            () -> "no dew after seven untouched days");
                })
                .thenExecute(() -> {
                    retire(helper, p);
                    for (int x = -1; x <= 1; x++) {
                        for (int z = -1; z <= 1; z++) {
                            for (int y = 0; y <= 2; y++) {
                                helper.setBlock(floor.offset(x, y, z), Blocks.AIR);
                            }
                        }
                    }
                    helper.setBlock(open, Blocks.AIR);
                })
                .thenSucceed();
    }

    private static void firstChange(GameTestHelper helper) {
        ServerPlayer p = wizard(helper, "FirstChange");
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(WandItemRegistry.WAND.get()));
        AnimagusRitualService.set(p, AnimagusRitual.NONE.withLeaf(LEAF_DAY).poured());
        ItemStack draught = AnimagusRitualService.draughtFor(p, false);
        helper.startSequence()
                .thenExecute(() -> {
                    check(helper, AnimagusRitualService.mayDrink(p, draught, InteractionHand.MAIN_HAND),
                            () -> "could not drink with the wand in the other hand");
                    AnimagusRitualService.drink(p, draught, false);
                    check(helper, AnimagusVision.watching(p), () -> "no vision after the drink");
                })
                .thenIdle(AnimagusVision.CHANGE_AT + 30)
                .thenExecute(() -> {
                    check(helper, FormController.state(p).phase() == FormState.Phase.IN_FORM,
                            () -> "no first change: " + FormController.state(p));
                    check(helper, !WandHelper.isWand(p.getOffhandItem()), () -> "the wand changed with them");
                    AnimagusMastery m = p.getData(ModAttachments.ANIMAGUS_MASTERY.get());
                    check(helper, m.changes() == 1 && !m.animalMind() && m.locked(p.level().getGameTime()),
                            () -> "not held as a beginner: " + m);
                    check(helper, FormController.leave(p, FormState.Cause.WILL).refusal().isPresent(),
                            () -> "a beginner willed themselves straight back");
                })
                .thenExecute(() -> {
                    FormController.force(p, null, FormState.Cause.ADMIN);
                    retire(helper, p);
                })
                .thenSucceed();
    }

    private static void firstChangeInFear(GameTestHelper helper) {
        ServerPlayer p = wizard(helper, "Frightened");
        AnimagusRitualService.set(p, AnimagusRitual.NONE.withLeaf(LEAF_DAY).poured());
        ItemStack draught = AnimagusRitualService.draughtFor(p, false);
        helper.startSequence()
                .thenExecute(() -> AnimagusRitualService.drink(p, draught, false))
                .thenIdle(AnimagusVision.SHOW_AT + 5)
                .thenExecute(() -> p.teleportTo(p.getX() + 2.0, p.getY(), p.getZ()))
                .thenIdle(AnimagusVision.CHANGE_AT - AnimagusVision.SHOW_AT + 30)
                .thenExecute(() -> {
                    AnimagusMastery m = p.getData(ModAttachments.ANIMAGUS_MASTERY.get());
                    check(helper, m.animalMind(), () -> "fear did not let the animal mind in: " + m);
                    check(helper, FormController.leave(p, FormState.Cause.WILL).refusal().isPresent(),
                            () -> "the will beat the animal mind");
                    check(helper, FormController.leave(p, FormState.Cause.SPELL).refusal().isEmpty(),
                            () -> "a reversal spell could not bring them back");
                })
                .thenExecute(() -> {
                    FormController.force(p, null, FormState.Cause.ADMIN);
                    retire(helper, p);
                })
                .thenSucceed();
    }

    private static void spectaclesBecomeRings(GameTestHelper helper) {
        ServerPlayer p = wizard(helper, "Minerva");
        // The stag: the cat moved onto Mojang's model (owner 2026-12-04), which draws no rings.
        PlayerAbilityHelper.setAnimagusFormId(p, "animagus_stag");
        check(helper, at.koopro.wizardsandbeasts.equipment.EquipmentAPI.tryEquip(p,
                new ItemStack(at.koopro.wizardsandbeasts.registry.ArmorItemRegistry.SPECTACLES.get())),
                () -> "setup: spectacles would not go on");
        AnimagusRitualService.set(p, AnimagusRitual.NONE.withLeaf(LEAF_DAY).poured());
        ItemStack draught = AnimagusRitualService.draughtFor(p, false);
        helper.startSequence()
                .thenExecute(() -> AnimagusRitualService.drink(p, draught, false))
                .thenIdle(AnimagusVision.CHANGE_AT + 30)
                .thenExecute(() -> {
                    String coat = p.getData(ModAttachments.ANIMAGUS_MASTERY.get()).coat();
                    check(helper, coat.endsWith("_spectacles"), () -> "no rings on the stag: " + coat);
                    check(helper, FormController.state(p).variant().equals(coat),
                            () -> "drawn as " + FormController.state(p).variant() + ", recorded " + coat);
                })
                .thenExecute(() -> {
                    FormController.force(p, null, FormState.Cause.ADMIN);
                    retire(helper, p);
                })
                .thenSucceed();
    }

    private static void registry(GameTestHelper helper) {
        ServerPlayer p = wizard(helper, "Minerva2");
        ServerPlayer muggle = wizard(helper, "NotAnAnimagus");
        try {
            check(helper, !at.koopro.wizardsandbeasts.animagus.registry.AnimagusRegister.register(muggle),
                    () -> "a non-Animagus went on the register");
            PlayerAbilityHelper.setAnimagusUnlocked(p, true);
            PlayerAbilityHelper.setAnimagusFormId(p, "animagus_cat");
            p.setData(ModAttachments.ANIMAGUS_MASTERY.get(), AnimagusMastery.NONE.withCoat("silver_tabby_spectacles"));
            check(helper, at.koopro.wizardsandbeasts.animagus.registry.AnimagusRegister.register(p),
                    () -> "an Animagus could not register");
            check(helper, PlayerAbilityHelper.isAnimagusRegistered(p), () -> "registered, but the law does not know");
            var entry = at.koopro.wizardsandbeasts.animagus.registry.AnimagusRegister.get(p.level().getServer())
                    .entries().stream().filter(e -> e.who().equals(p.getUUID())).findFirst();
            check(helper, entry.isPresent() && entry.get().coat().equals("silver_tabby_spectacles")
                    && entry.get().form().equals("animagus_cat"), () -> "the register line is wrong: " + entry);
            String text = at.koopro.wizardsandbeasts.animagus.registry.AnimagusRegister
                    .describe("animagus_cat", "silver_tabby_spectacles").getString();
            check(helper, text.contains("silver tabby") || text.contains("Silver"), () -> "description: " + text);
            at.koopro.wizardsandbeasts.animagus.registry.AnimagusRegister.revoke(p);
            check(helper, !PlayerAbilityHelper.isAnimagusRegistered(p)
                    && at.koopro.wizardsandbeasts.animagus.registry.AnimagusRegister.get(p.level().getServer())
                    .entries().stream().noneMatch(e -> e.who().equals(p.getUUID())), () -> "revoke left a trace");
            helper.succeed();
        } finally {
            retire(helper, p);
            retire(helper, muggle);
        }
    }

    private static void forcedReversal(GameTestHelper helper) {
        ServerPlayer p = wizard(helper, "Wormtail2");
        ServerPlayer human = wizard(helper, "Bystander");
        net.minecraft.resources.Identifier rat = net.minecraft.resources.Identifier.fromNamespaceAndPath(
                at.koopro.wizardsandbeasts.WizardsAndBeastsMod.MODID, "animagus_rat");
        helper.startSequence()
                .thenExecute(() -> {
                    PlayerAbilityHelper.setAnimagusUnlocked(p, true);
                    PlayerAbilityHelper.setAnimagusFormId(p, "animagus_rat");
                    FormController.force(p, rat, FormState.Cause.ADMIN);
                    p.setData(ModAttachments.ANIMAGUS_MASTERY.get(),
                            AnimagusMastery.NONE.changed(p.level().getGameTime()));
                    check(helper, FormController.leave(p, FormState.Cause.WILL).refusal().isPresent(),
                            () -> "setup: the beginner's hold is not on");
                    reverse(helper, p, human);
                    reverse(helper, human, p);
                    check(helper, FormController.state(human).phase() == FormState.Phase.HUMAN,
                            () -> "the spell did something to a human");
                })
                .thenIdle(40)
                .thenExecute(() -> check(helper, FormController.state(p).phase() == FormState.Phase.HUMAN,
                        () -> "Pettigrew is still a rat: " + FormController.state(p)))
                .thenExecute(() -> {
                    FormController.force(p, null, FormState.Cause.ADMIN);
                    retire(helper, p);
                    retire(helper, human);
                })
                .thenSucceed();
    }

    private static void reverse(GameTestHelper helper, ServerPlayer target, ServerPlayer caster) {
        new at.koopro.wizardsandbeasts.spell.effect.SpellEffectComponent.RevertAnimagus().apply(
                new at.koopro.wizardsandbeasts.spell.effect.SpellEffectContext(caster, target, helper.getLevel(),
                        target.position(), 1f, 1f, 1f));
    }

    private static void murkyBotches(GameTestHelper helper) {
        ServerPlayer p = wizard(helper, "Botcher");
        try {
            p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(WandItemRegistry.WAND.get()));
            AnimagusRitualService.set(p, AnimagusRitual.NONE.withLeaf(LEAF_DAY).poured());
            ItemStack murky = AnimagusRitualService.draughtFor(p, true);
            check(helper, !AnimagusRitualService.mayDrink(p, murky, InteractionHand.MAIN_HAND),
                    () -> "a murky mouthful went down without a warning");
            check(helper, AnimagusRitualService.mayDrink(p, murky, InteractionHand.MAIN_HAND),
                    () -> "drinking it anyway, after the warning, was refused");
            AnimagusRitualService.drink(p, murky, true);
            check(helper, at.koopro.wizardsandbeasts.animagus.mishap.AnimagusMishap.has(p),
                    () -> "no mishap from a botched brew");
            check(helper, !PlayerAbilityHelper.isAnimagusUnlocked(p), () -> "a botched brew made an Animagus");
            var form = at.koopro.wizardsandbeasts.animagus.AnimagusFormSource.formOf(p);
            check(helper, form.isPresent() && FormController.enter(p, form.get(), FormState.Cause.WILL)
                    .refusal().isPresent(), () -> "the botched one could still change");
            at.koopro.wizardsandbeasts.animagus.mishap.AnimagusMishap.cure(p);
            check(helper, !at.koopro.wizardsandbeasts.animagus.mishap.AnimagusMishap.has(p),
                    () -> "the operator's cure did nothing");
            helper.succeed();
        } finally {
            retire(helper, p);
        }
    }

    private static void vampireBat(GameTestHelper helper) {
        ServerPlayer vampire = wizard(helper, "Sanguini");
        ServerPlayer dhampir = wizard(helper, "Halfblood");
        var bat = at.koopro.wizardsandbeasts.heritage.vampire.VampireBatSource.FORM;
        helper.startSequence()
                .thenExecute(() -> {
                    at.koopro.wizardsandbeasts.heritage.HeritageAPI.commit(vampire,
                            at.koopro.wizardsandbeasts.heritage.Heritage.VAMPIRE,
                            at.koopro.wizardsandbeasts.heritage.HeritageVariant.VAMPIRE_BORN);
                    at.koopro.wizardsandbeasts.heritage.HeritageAPI.commit(dhampir,
                            at.koopro.wizardsandbeasts.heritage.Heritage.VAMPIRE,
                            at.koopro.wizardsandbeasts.heritage.HeritageVariant.VAMPIRE_DHAMPIR);
                    check(helper, FormController.enter(dhampir, bat, FormState.Cause.WILL).refusal().isPresent(),
                            () -> "a dhampir took the bat");
                    check(helper, FormController.enter(vampire, bat, FormState.Cause.WILL).refusal().isEmpty(),
                            () -> "a born vampire could not take the bat");
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    check(helper, FormController.state(vampire).phase() == FormState.Phase.IN_FORM,
                            () -> "not settled in the bat: " + FormController.state(vampire));
                    check(helper, vampire.getAbilities().mayfly, () -> "the bat has no wings");
                    var gravity = vampire.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.GRAVITY);
                    check(helper, gravity != null && gravity.getValue() < 0.05, () -> "gravity not lightened");
                    FormController.leave(vampire, FormState.Cause.WILL);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    check(helper, !vampire.getAbilities().mayfly, () -> "the wings stayed after the bat");
                    FormController.force(vampire, null, FormState.Cause.ADMIN);
                    retire(helper, vampire);
                    retire(helper, dhampir);
                })
                .thenSucceed();
    }

    // ── setup ───────────────────────────────────────────────────────────

    private static ServerPlayer wizard(GameTestHelper helper, String name) {
        ServerPlayer p = WizardTestSupport.placeMockPlayer(helper, name, GameType.SURVIVAL);
        WizardTestSupport.parkAtOrigin(helper, p);
        SkillSystemAPI.forceUnlock(p, "animagus_study");
        return p;
    }

    private static void retire(GameTestHelper helper, ServerPlayer p) {
        AnimagusRitualService.testSky(p, null);
        WizardTestSupport.retire(helper, p);
    }

    /** Stone at {@code x}, and a ritual phial set on it from a crystal phial. Returns the phial's relative pos. */
    private static BlockPos stand(GameTestHelper helper, int x) {
        BlockPos base = new BlockPos(x, HEIGHT, 1);
        WizardTestSupport.forceChunks(helper, base, base.above(3));
        helper.setBlock(base, Blocks.STONE);
        ServerPlayer placer = WizardTestSupport.placeMockPlayer(helper, "Placer" + x, GameType.SURVIVAL);
        try {
            placer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BrewIngredientRegistry.CRYSTAL_PHIAL.get()));
            check(helper, AnimagusRitualService.placePhial(placer, helper.absolutePos(base), Direction.UP,
                    placer.getMainHandItem()), () -> "setup: no phial placed");
        } finally {
            WizardTestSupport.retire(helper, placer);
        }
        return base.above();
    }

    private static void clear(GameTestHelper helper, BlockPos phial) {
        helper.setBlock(phial, Blocks.AIR);
        helper.setBlock(phial.below(), Blocks.AIR);
        helper.setBlock(phial.above(2), Blocks.AIR);
    }

    private static void sealUnderTheMoon(GameTestHelper helper, ServerPlayer p, BlockPos phial) {
        sky(p, LEAF_DAY + 8, 18000, false, false);
        touch(helper, p, phial, ItemStack.EMPTY);
        check(helper, ritual(p).stage() == Stage.BREWING && contents(helper, phial) == Contents.LEAF,
                () -> "the leaf did not go in at the full moon: " + ritual(p));
    }

    private static void touch(GameTestHelper helper, ServerPlayer p, BlockPos phial, ItemStack stack) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos at = helper.absolutePos(phial);
        AnimagusRitualService.usePhial(p, at, helper.getLevel().getBlockState(at), p.getMainHandItem());
    }

    private static void sky(ServerPlayer p, long day, long timeOfDay, boolean cloudy, boolean thunder) {
        AnimagusRitualService.testSky(p, new Sky(day * DAY + timeOfDay, cloudy, thunder));
    }

    private static AnimagusRitual ritual(ServerPlayer p) {
        return AnimagusRitualService.get(p);
    }

    private static Contents contents(GameTestHelper helper, BlockPos phial) {
        var state = helper.getLevel().getBlockState(helper.absolutePos(phial));
        return state.is(RitualItems.RITUAL_PHIAL.get()) ? state.getValue(RitualPhialBlock.CONTENTS) : null;
    }

    private static ItemStack find(ServerPlayer p, net.minecraft.world.item.Item item) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }
}
