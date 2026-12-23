package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.item.consumable.ElixirOfLife;
import at.koopro.wizardsandbeasts.registry.CanonItemRegistry;
import at.koopro.wizardsandbeasts.registry.ConsumableItemRegistry;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;
import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.retire;

/**
 * Canon depth (2026-11-19): objects that were registered and did nothing now do what the books and films
 * have them do. See documentation/lore/CANON_GAPS_2026_11.md.
 */
public final class CanonDepthTests {

    private CanonDepthTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("canon_depth_remedies_heal_and_cure",
                "canon: Murtlap Essence soothes boils and heals, the Blood-Replenishing Potion gives long regeneration, "
                        + "Essence of Dittany closes wounds harder than the herb",
                CanonDepthTests::remediesWork);
        tests.add("canon_depth_elixir_bottle_daily_rule",
                "canon: a bottled Elixir of Life holds death off for a day, and a second bottle the same day is refused "
                        + "and kept",
                CanonDepthTests::elixirBottle);
        tests.add("canon_depth_howler_seals_and_bursts",
                "canon: a blank Howler seals with its writer's name; in someone else's pocket it opens itself after a "
                        + "minute and burns, and never in its writer's",
                CanonDepthTests::howler);
        tests.add("canon_depth_howler_is_posted_by_name",
                "a Howler sealed with a name leaves with an owl; with a name nobody has, it stays sealed in the hand",
                CanonDepthTests::howlerPosted);
        tests.add("canon_depth_wheezes_work",
                "canon: a Skiving Snackbox gives four two-ended sweets; the orange end sickens, the purple end cures "
                        + "only that; a Dungbomb makes everyone near it retch",
                CanonDepthTests::wheezes);
        tests.add("canon_depth_remembrall_glows_for_real_things",
                "canon: a Remembrall stays clear for a wizard with nothing owed, glows while a Ministry fine is "
                        + "outstanding, and clears once it is paid",
                CanonDepthTests::remembrall);
        tests.add("canon_depth_revealing_spells",
                "canon: Revelio strips a disguise from a wizard in front of the caster; Homenum Revelio counts the "
                        + "people about and not the caster; Sectumsempra, Vulnera Sanentur, Homenum Revelio and Lumos "
                        + "Maxima are live",
                CanonDepthTests::revealing);
        tests.add("canon_depth_creature_quirks",
                "canon: a gnome is flung dizzy over the hedge; crouching while holding a Kappa's gaze is a bow; a "
                        + "feather lures the Zouwu",
                CanonDepthTests::creatureQuirks);
        tests.add("canon_depth_joke_shop_sells_the_wheezes",
                "canon: Gambol and Japes loads with a market, and every joke it sells is a real item",
                CanonDepthTests::jokeShop);
        tests.add("canon_depth_classroom_potions_load",
                "canon: the nine classroom and hospital potions load as brews, each with a recipe",
                CanonDepthTests::classroomPotions);
        tests.add("canon_depth_brew_mishaps",
                "canon: a brew that boils over splashes whoever stands by; a melted cauldron is gone",
                CanonDepthTests::brewMishaps);
        tests.add("canon_depth_daily_prophet_prints_the_news",
                "canon: the Daily Prophet's issue carries what happened on the server today",
                CanonDepthTests::prophet);
        tests.add("canon_depth_sorting_and_house_points",
                "canon: the Hat sorts an unsorted wizard once; points go to their house, up to the daily cap; the "
                        + "unsorted earn none",
                CanonDepthTests::sorting);
    }

    private static void revealing(GameTestHelper helper) {
        ServerPlayer auror = WizardTestSupport.placeMockPlayer(helper, "RevelioAuror", GameType.SURVIVAL);
        ServerPlayer graves = WizardTestSupport.placeMockPlayer(helper, "FalseGraves", GameType.SURVIVAL);
        try {
            var level = helper.getLevel();
            net.minecraft.world.phys.Vec3 spot = auror.position();
            graves.teleportTo(spot.x + 3, spot.y, spot.z);
            auror.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, graves.getEyePosition());
            at.koopro.wizardsandbeasts.disguise.DisguiseSystemAPI.applyIndefinite(graves,
                    java.util.UUID.randomUUID(), "Percival Graves");
            check(helper, at.koopro.wizardsandbeasts.disguise.DisguiseSystemAPI.isDisguised(graves),
                    () -> "the disguise did not take");
            int unmasked = at.koopro.wizardsandbeasts.spell.revelio.Revelio.unmask(level, auror, 12);
            check(helper, unmasked == 1 && !at.koopro.wizardsandbeasts.disguise.DisguiseSystemAPI.isDisguised(graves),
                    () -> "Revelio did not unmask the disguised wizard in front of the caster");

            var people = at.koopro.wizardsandbeasts.spell.revelio.HomenumRevelio.people(level, auror, 24);
            check(helper, people.contains(graves), () -> "Homenum Revelio missed a person three blocks away");
            check(helper, !people.contains(auror), () -> "Homenum Revelio counted the caster");

            ItemStack wand = new ItemStack(at.koopro.wizardsandbeasts.registry.WandItemRegistry.WAND.get());
            auror.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, wand);
            for (String cast : java.util.List.of("lumos", "stupefy", "expelliarmus", "accio")) {
                at.koopro.wizardsandbeasts.spell.trace.WandEcho.record(auror, cast);
            }
            check(helper, at.koopro.wizardsandbeasts.spell.trace.WandEcho.echo(auror.getMainHandItem())
                            .equals(java.util.List.of("accio", "expelliarmus", "stupefy")),
                    () -> "the wand does not remember its last three spells newest first: "
                            + at.koopro.wizardsandbeasts.spell.trace.WandEcho.echo(auror.getMainHandItem()));

            for (String id : java.util.List.of("sectumsempra", "vulnera_sanentur", "homenum_revelio", "lumos_maxima",
                    "rennervate", "prior_incantato", "appare_vestigium", "rictusempra", "everte_statum")) {
                var spell = at.koopro.wizardsandbeasts.spell.core.Spells.byId(id);
                check(helper, spell != null && spell.isImplemented(),
                        () -> id + " is not a live spell");
            }
            helper.succeed();
        } finally {
            retire(helper, auror);
            retire(helper, graves);
        }
    }

    private static void creatureQuirks(GameTestHelper helper) {
        Runnable lease = WizardTestSupport.leaseModule(at.koopro.wizardsandbeasts.module.Module.CREATURES);
        CreatureArena arena = CreatureArena.at(helper, 432);
        ServerPlayer keeper = WizardTestSupport.placeMockPlayer(helper, "Keeper", GameType.SURVIVAL);
        try {
            var level = helper.getLevel();
            var gnome = (at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity) arena.creature("gnome", 2, 0);
            keeper.teleportTo(gnome.getX() - 2, gnome.getY(), gnome.getZ());
            keeper.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, gnome.getEyePosition());
            new at.koopro.wizardsandbeasts.creature.ability.GnomeToss(1.6f, 200).toss(level, gnome, keeper);
            check(helper, gnome.getDeltaMovement().y > 0.5 && gnome.getDeltaMovement().x > 1.0,
                    () -> "the gnome was not flung over the hedge: " + gnome.getDeltaMovement());
            check(helper, gnome.hasEffect(MobEffects.SLOWNESS), () -> "the gnome landed without being dizzy");

            var kappa = (at.koopro.wizardsandbeasts.entity.creature.GenericBeastEntity) arena.creature("kappa", 2, 3);
            keeper.teleportTo(kappa.getX() - 3, kappa.getY(), kappa.getZ());
            keeper.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, kappa.getEyePosition());
            keeper.setShiftKeyDown(false);
            check(helper, !at.koopro.wizardsandbeasts.creature.ability.KappaBow.bowing(keeper, kappa),
                    () -> "standing straight counted as a bow");
            keeper.setShiftKeyDown(true);
            check(helper, at.koopro.wizardsandbeasts.creature.ability.KappaBow.bowing(keeper, kappa),
                    () -> "crouching while holding the Kappa's gaze did not count as a bow");
            keeper.setShiftKeyDown(false);

            var lure = new at.koopro.wizardsandbeasts.creature.ability.LuredByItem(
                    net.minecraft.resources.Identifier.withDefaultNamespace("feather"), 10.0);
            check(helper, !lure.lures(keeper), () -> "an empty hand lured the Zouwu");
            keeper.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                    new ItemStack(net.minecraft.world.item.Items.FEATHER));
            check(helper, lure.lures(keeper), () -> "a feather on a stick did not lure the Zouwu");
            helper.succeed();
        } finally {
            arena.clear();
            retire(helper, keeper);
            lease.run();
        }
    }

    private static void jokeShop(GameTestHelper helper) {
        var shop = at.koopro.wizardsandbeasts.location.Locations.get(net.minecraft.resources.Identifier
                .fromNamespaceAndPath("wizards_and_beasts", "gambol_and_japes"));
        check(helper, shop != null && shop.market().isPresent(), () -> "Gambol and Japes did not load with a market");
        java.util.Set<String> sold = new java.util.HashSet<>();
        for (var good : shop.market().get().sells()) {
            var id = good.item().orElseThrow();
            check(helper, net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(id),
                    () -> "Gambol and Japes sells " + id + ", which does not exist");
            sold.add(id.getPath());
        }
        for (String must : java.util.List.of("dungbomb", "filibusters_fireworks", "howler")) {
            check(helper, sold.contains(must), () -> "Gambol and Japes does not sell " + must);
        }
        // The twins' own products moved with them to number ninety-three (2026-12-23).
        var twins = at.koopro.wizardsandbeasts.location.Locations.get(net.minecraft.resources.Identifier
                .fromNamespaceAndPath("wizards_and_beasts", "weasleys_wizard_wheezes"));
        check(helper, twins != null && twins.market().isPresent(), () -> "the Weasleys' shop did not load with a market");
        for (String must : java.util.List.of("skiving_snackbox", "wildfire_whiz_bangs", "portable_swamp", "shield_hat")) {
            check(helper, twins.market().get().sells().stream()
                            .anyMatch(good -> good.item().orElseThrow().getPath().equals(must)),
                    () -> "the Weasleys do not sell " + must);
        }
        helper.succeed();
    }

    private static void classroomPotions(GameTestHelper helper) {
        for (String id : java.util.List.of("shrinking_solution", "swelling_solution", "deflating_draught",
                "cure_for_boils", "burn_healing_paste", "wit_sharpening_potion", "strengthening_solution",
                "calming_draught", "dreamless_sleep")) {
            String full = "wizards_and_beasts:" + id;
            check(helper, at.koopro.wizardsandbeasts.brew.Brews.byId(full) != null, () -> id + " did not load as a brew");
            check(helper, at.koopro.wizardsandbeasts.brew.process.BrewProcedures.byId(full) != null, () -> id + " has no recipe");
        }
        helper.succeed();
    }

    private static void brewMishaps(GameTestHelper helper) {
        ServerPlayer seamus = WizardTestSupport.placeMockPlayer(helper, "Seamus", GameType.SURVIVAL);
        try {
            var level = helper.getLevel();
            net.minecraft.core.BlockPos pot = helper.absolutePos(new net.minecraft.core.BlockPos(1, 2, 1));
            seamus.teleportTo(pot.getX() + 1.5, pot.getY(), pot.getZ() + 0.5);
            at.koopro.wizardsandbeasts.brew.BrewMishap.happen(level, pot,
                    at.koopro.wizardsandbeasts.brew.BrewMishap.Kind.BOIL_OVER, 0xFF44AA44);
            check(helper, seamus.hasEffect(MobEffects.NAUSEA), () -> "a boil-over did not splash the brewer beside it");
            level.setBlockAndUpdate(pot, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            boolean gone = at.koopro.wizardsandbeasts.brew.BrewMishap.happen(level, pot,
                    at.koopro.wizardsandbeasts.brew.BrewMishap.Kind.MELT, 0xFF44AA44);
            check(helper, gone && level.getBlockState(pot).isAir(), () -> "a melted cauldron is still standing");
            helper.succeed();
        } finally {
            retire(helper, seamus);
        }
    }

    private static void prophet(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        long day = at.koopro.wizardsandbeasts.prophet.DailyProphet.day(server);
        at.koopro.wizardsandbeasts.prophet.ProphetNews.get(server).report(day,
                "prophet.wizards_and_beasts.story.achievement", "Hermione", "Top of the year");
        var issue = at.koopro.wizardsandbeasts.prophet.DailyProphet.issue(server);
        check(helper, issue.size() >= 3, () -> "the issue printed no story: " + issue);
        boolean found = issue.stream().anyMatch(c -> c.getString().contains("Hermione"));
        check(helper, found, () -> "today's issue left out today's news: " + issue);
        helper.succeed();
    }

    private static void sorting(GameTestHelper helper) {
        ServerPlayer student = WizardTestSupport.placeMockPlayer(helper, "NewStudent", GameType.SURVIVAL);
        try {
            var server = helper.getLevel().getServer();
            at.koopro.wizardsandbeasts.house.HouseService.setHouse(student, null);
            check(helper, at.koopro.wizardsandbeasts.house.HouseService.award(student, 5) == 0,
                    () -> "an unsorted wizard earned house points");
            var house = at.koopro.wizardsandbeasts.house.HouseService.sort(student, false);
            check(helper, house != null && house == at.koopro.wizardsandbeasts.house.HouseService.houseOf(student),
                    () -> "the Hat sorted nobody");
            check(helper, at.koopro.wizardsandbeasts.house.HouseService.sort(student, true) == null,
                    () -> "a sorted wizard was sorted again");
            int before = at.koopro.wizardsandbeasts.house.HousePoints.get(server).of(house);
            int given = 0;
            for (int i = 0; i < 20; i++) {
                given += at.koopro.wizardsandbeasts.house.HouseService.award(student, 5);
            }
            int earned = given;
            check(helper, earned == at.koopro.wizardsandbeasts.house.HouseService.DAILY_CAP,
                    () -> "a day's everyday points were " + earned + ", not the cap");
            check(helper, at.koopro.wizardsandbeasts.house.HousePoints.get(server).of(house) == before + earned,
                    () -> "the points did not reach the house");
            helper.succeed();
        } finally {
            at.koopro.wizardsandbeasts.house.HouseService.setHouse(student, null);
            retire(helper, student);
        }
    }

    private static void remembrall(GameTestHelper helper) {
        ServerPlayer neville = WizardTestSupport.placeMockPlayer(helper, "Neville", GameType.SURVIVAL);
        try {
            ItemStack ball = new ItemStack(at.koopro.wizardsandbeasts.registry.TrinketItemRegistry.REMEMBRALL.get());
            at.koopro.wizardsandbeasts.item.trinket.RemembrallItem.refresh(ball, neville);
            check(helper, !ball.has(at.koopro.wizardsandbeasts.registry.ModDataComponents.REMEMBRALL_FORGOTTEN.get()),
                    () -> "a fresh wizard's Remembrall glowed: " + at.koopro.wizardsandbeasts.item.trinket.Remembrall.check(neville));
            at.koopro.wizardsandbeasts.ministry.MinistryRecords.mutate(neville, r -> r.withOutstandingFine(500L));
            at.koopro.wizardsandbeasts.item.trinket.RemembrallItem.refresh(ball, neville);
            check(helper, "A_FINE".equals(ball.get(
                            at.koopro.wizardsandbeasts.registry.ModDataComponents.REMEMBRALL_FORGOTTEN.get())),
                    () -> "an unpaid fine did not turn the smoke red");
            at.koopro.wizardsandbeasts.ministry.MinistryRecords.mutate(neville, r -> r.withOutstandingFine(0L));
            at.koopro.wizardsandbeasts.item.trinket.RemembrallItem.refresh(ball, neville);
            check(helper, !ball.has(at.koopro.wizardsandbeasts.registry.ModDataComponents.REMEMBRALL_FORGOTTEN.get()),
                    () -> "the smoke stayed red after the fine was paid");
            helper.succeed();
        } finally {
            retire(helper, neville);
        }
    }

    private static void howler(GameTestHelper helper) {
        ServerPlayer writer = WizardTestSupport.placeMockPlayer(helper, "HowlerWriter", GameType.SURVIVAL);
        ServerPlayer reader = WizardTestSupport.placeMockPlayer(helper, "HowlerReader", GameType.SURVIVAL);
        try {
            var level = helper.getLevel();
            ItemStack letter = new ItemStack(CanonItemRegistry.HOWLER.get());
            check(helper, at.koopro.wizardsandbeasts.item.trinket.HowlerItem.seal(letter,
                    writer.getGameProfile().name(), "you stole the car"), () -> "a blank Howler would not seal");
            check(helper, !at.koopro.wizardsandbeasts.item.trinket.HowlerItem.seal(letter, "x", "again"),
                    () -> "a sealed Howler sealed twice");

            letter.inventoryTick(level, writer, null);
            check(helper, !letter.isEmpty() && !letter.has(
                    at.koopro.wizardsandbeasts.registry.ModDataComponents.HOWLER_ARMED_AT.get()),
                    () -> "a Howler armed in its writer's own pocket");

            letter.inventoryTick(level, reader, null);
            Long armed = letter.get(at.koopro.wizardsandbeasts.registry.ModDataComponents.HOWLER_ARMED_AT.get());
            check(helper, armed != null, () -> "a Howler in the recipient's pocket never armed");
            letter.set(at.koopro.wizardsandbeasts.registry.ModDataComponents.HOWLER_ARMED_AT.get(),
                    level.getGameTime() - at.koopro.wizardsandbeasts.item.trinket.HowlerItem.FUSE_TICKS - 1);
            letter.inventoryTick(level, reader, null);
            check(helper, letter.isEmpty(), () -> "an ignored Howler did not burst");
            helper.succeed();
        } finally {
            retire(helper, writer);
            retire(helper, reader);
        }
    }

    private static void howlerPosted(GameTestHelper helper) {
        ServerPlayer writer = WizardTestSupport.placeMockPlayer(helper, "HowlerPoster", GameType.SURVIVAL);
        ServerPlayer reader = WizardTestSupport.placeMockPlayer(helper, "HowlerTarget", GameType.SURVIVAL);
        boolean owls = at.koopro.wizardsandbeasts.module.ModuleManager.isEnabled(
                at.koopro.wizardsandbeasts.module.Module.OWLS);
        try {
            var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
            writer.getInventory().clearContent();
            writer.setItemInHand(hand, new ItemStack(CanonItemRegistry.HOWLER.get()));
            at.koopro.wizardsandbeasts.network.trinket.HowlerSealC2SPayload.seal(writer, "come home", "NobodyAtAll");
            check(helper, at.koopro.wizardsandbeasts.item.trinket.HowlerItem.isSealed(writer.getItemInHand(hand)),
                    () -> "a Howler to an unknown name did not stay sealed in the hand");

            writer.setItemInHand(hand, new ItemStack(CanonItemRegistry.HOWLER.get()));
            var post = at.koopro.wizardsandbeasts.owlpost.OwlPostData.get(helper.getLevel().getServer().overworld());
            at.koopro.wizardsandbeasts.network.trinket.HowlerSealC2SPayload.seal(writer, "come home", "HowlerTarget");
            var inbound = post.inboundFor(reader.getUUID());
            if (owls) {
                check(helper, writer.getItemInHand(hand).isEmpty() && inbound.size() == 1
                                && at.koopro.wizardsandbeasts.item.trinket.HowlerItem.isSealed(inbound.getFirst().payload()),
                        () -> "a Howler with a name on it did not leave with an owl");
                inbound.forEach(parcel -> post.remove(parcel.id()));
            } else {
                check(helper, inbound.isEmpty() && !writer.getItemInHand(hand).isEmpty(),
                        () -> "with the owl post off the Howler must stay with its writer");
            }
            helper.succeed();
        } finally {
            retire(helper, writer);
            retire(helper, reader);
        }
    }

    private static void wheezes(GameTestHelper helper) {
        ServerPlayer skiver = WizardTestSupport.placeMockPlayer(helper, "Skiver", GameType.SURVIVAL);
        try {
            var level = helper.getLevel();
            skiver.getInventory().clearContent();
            ItemStack box = new ItemStack(CanonItemRegistry.SKIVING_SNACKBOX.get());
            skiver.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, box);
            box.use(level, skiver, net.minecraft.world.InteractionHand.MAIN_HAND);
            check(helper, skiver.getInventory().countItem(CanonItemRegistry.PUKING_PASTILLES.get()) == 1
                            && skiver.getInventory().countItem(CanonItemRegistry.FEVER_FUDGE.get()) == 1,
                    () -> "the snackbox did not hand over its sweets");

            skiver.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 400, 0));
            new ItemStack(CanonItemRegistry.PUKING_PASTILLES.get()).finishUsingItem(level, skiver);
            check(helper, skiver.hasEffect(MobEffects.NAUSEA), () -> "the orange end did not sicken");
            skiver.setShiftKeyDown(true);
            new ItemStack(CanonItemRegistry.PUKING_PASTILLES.get()).finishUsingItem(level, skiver);
            skiver.setShiftKeyDown(false);
            check(helper, !skiver.hasEffect(MobEffects.NAUSEA), () -> "the purple end did not cure");
            check(helper, skiver.hasEffect(MobEffects.BLINDNESS), () -> "the purple end cured something else");

            skiver.removeAllEffects();
            at.koopro.wizardsandbeasts.item.projectile.WheezesThrown.land(level,
                    at.koopro.wizardsandbeasts.entity.spell.WizardingThrownKind.DUNGBOMB, skiver.position(), null);
            check(helper, skiver.hasEffect(MobEffects.NAUSEA), () -> "a Dungbomb at their feet did not sicken");
            helper.succeed();
        } finally {
            retire(helper, skiver);
        }
    }

    private static void remediesWork(GameTestHelper helper) {
        ServerPlayer patient = WizardTestSupport.placeMockPlayer(helper, "RemedyPatient", GameType.SURVIVAL);
        try {
            var level = helper.getLevel();

            patient.setHealth(8f);
            patient.addEffect(new MobEffectInstance(ModEffects.FURNUNCULUS, 400, 0));
            new ItemStack(CanonItemRegistry.MURTLAP_ESSENCE.get()).finishUsingItem(level, patient);
            check(helper, !patient.hasEffect(ModEffects.FURNUNCULUS), () -> "Murtlap Essence left the boils");
            check(helper, patient.getHealth() > 8f, () -> "Murtlap Essence healed nothing");
            check(helper, patient.hasEffect(MobEffects.REGENERATION), () -> "Murtlap Essence gave no regeneration");

            patient.removeAllEffects();
            patient.setHealth(8f);
            new ItemStack(CanonItemRegistry.BLOOD_REPLENISHING_POTION.get()).finishUsingItem(level, patient);
            MobEffectInstance regen = patient.getEffect(MobEffects.REGENERATION);
            check(helper, regen != null && regen.getDuration() > 600,
                    () -> "the Blood-Replenishing Potion gave no long regeneration");

            patient.removeAllEffects();
            patient.setHealth(4f);
            new ItemStack(ConsumableItemRegistry.DITTANY.get()).finishUsingItem(level, patient);
            float herb = patient.getHealth() - 4f;
            patient.setHealth(4f);
            new ItemStack(CanonItemRegistry.ESSENCE_OF_DITTANY.get()).finishUsingItem(level, patient);
            float essence = patient.getHealth() - 4f;
            check(helper, essence > herb, () -> "Essence of Dittany healed " + essence + ", the herb " + herb);
            helper.succeed();
        } finally {
            retire(helper, patient);
        }
    }

    private static void elixirBottle(GameTestHelper helper) {
        ServerPlayer drinker = WizardTestSupport.placeMockPlayer(helper, "ElixirDrinker", GameType.SURVIVAL);
        try {
            var level = helper.getLevel();
            ItemStack bottles = new ItemStack(CanonItemRegistry.ELIXIR_OF_LIFE.get(), 2);
            bottles.finishUsingItem(level, drinker);
            check(helper, ElixirOfLife.sustains(drinker), () -> "the bottled Elixir did not take");
            check(helper, bottles.getCount() == 1, () -> "the first bottle was not spent");
            bottles.finishUsingItem(level, drinker);
            check(helper, bottles.getCount() == 1, () -> "a second bottle the same day was spent");
            helper.succeed();
        } finally {
            retire(helper, drinker);
        }
    }
}
