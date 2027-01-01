package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.bestiary.BestiaryDataHelper;
import at.koopro.wizardsandbeasts.bestiary.DiscoveryTier;
import at.koopro.wizardsandbeasts.currency.vault.PlayerVaultData;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.heritage.data.PlayerProfessionData;
import at.koopro.wizardsandbeasts.education.exam.OWLExaminationHandler;
import at.koopro.wizardsandbeasts.education.exam.OWLGrade;
import at.koopro.wizardsandbeasts.education.exam.OWLSubject;
import at.koopro.wizardsandbeasts.career.Profession;
import at.koopro.wizardsandbeasts.career.CareerProfile;
import at.koopro.wizardsandbeasts.career.CareerWork;
import at.koopro.wizardsandbeasts.career.track.ActivityType;
import at.koopro.wizardsandbeasts.career.track.CareerLadder;
import at.koopro.wizardsandbeasts.career.track.CareerProgression;
import at.koopro.wizardsandbeasts.career.track.CareerTracks;
import at.koopro.wizardsandbeasts.career.track.CareerView;
import at.koopro.wizardsandbeasts.career.track.PlayerCareerProgress;
import at.koopro.wizardsandbeasts.career.track.PlayerCareerProgress.ActiveContract;
import at.koopro.wizardsandbeasts.career.track.PlayerCareerProgress.TrackRecord;
import at.koopro.wizardsandbeasts.education.exam.data.PlayerOWLData;
import at.koopro.wizardsandbeasts.entity.goblin.GoblinTellerEntity;
import at.koopro.wizardsandbeasts.location.LocationDefinition;
import at.koopro.wizardsandbeasts.location.LocationProgression;
import at.koopro.wizardsandbeasts.location.LocationService;
import at.koopro.wizardsandbeasts.location.LocationView;
import at.koopro.wizardsandbeasts.location.Locations;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.module.ModuleState;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.registry.WandItemRegistry;
import at.koopro.wizardsandbeasts.spell.proficiency.SpellPractice;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import org.jspecify.annotations.NullMarked;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;
import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.retire;

/**
 * Career tracks end to end, through the real seams: the O.W.L. career choice, bestiary pages deepened by
 * {@link BestiaryDataHelper#setTier}, Gringotts billing, and the attachment that saves it all. The
 * Magizoologist track is the shipped data, loaded by the server's own datapack reload.
 */
@NullMarked
final class CareerTests {

    private static final String MAGIZOOLOGIST = "magizoologist";

    private CareerTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("career_track_loads_and_opens_on_choice",
                "career: choosing Magizoologist opens a rank-0 record and a board of offers",
                CareerTests::opensOnChoice);
        tests.add("career_survey_contract_pays_through_real_hooks",
                "career: a survey contract is completed by bestiary pages and pays the vault and experience",
                CareerTests::surveyContract);
        tests.add("career_delivery_contract_takes_items_only_when_complete",
                "career: a delivery is refused short, then takes exactly the items and pays",
                CareerTests::deliveryContract);
        tests.add("career_promotion_needs_xp_and_milestones",
                "career: experience alone does not promote; with the milestone met the rank and wage rise",
                CareerTests::promotion);
        tests.add("career_journalist_earns_alone",
                "career: a reporter's parcel or flight is a day's work, once a day, and only a reporter's",
                CareerTests::journalistEarnsAlone);
        tests.add("career_contracts_are_dealt_at_the_workplace",
                "career: a Curse-Breaker takes work at Gringotts only, pays a colleague's fee there, and is told the way back",
                CareerTests::workplace);
        tests.add("career_workplace_has_the_right_desk",
                "career: at the Ministry the Beast Division deals with a Magizoologist, and an Unspeakable sends them on",
                CareerTests::rightDesk);
        tests.add("career_without_open_workplace_is_dealt_anywhere",
                "career: with the workplace's module off, contracts are taken from the planner as before",
                CareerTests::workplaceClosed);
        tests.add("career_board_refuses_unoffered_and_overfull",
                "career: a contract not on today's board, or past the hand limit, is refused",
                CareerTests::boardRules);
        tests.add("career_progress_survives_relog", "career: rank, experience and contracts are saved",
                CareerTests::survivesRelog);
        tests.add("career_without_track_is_unchanged",
                "career: a career with no track keeps its flat wage and records nothing",
                CareerTests::flatCareerUnchanged);
        tests.add("career_every_offered_career_leads_somewhere",
                "career: every career a player can take has ranks, and its wage rises along them",
                CareerTests::everyCareerHasALadder);
        tests.add("career_practice_counts_for_the_trade",
                "career: a Disarming Charm landed in practice pays a Hit Wizard experience, and no house points",
                CareerTests::practiceCountsForTheTrade);
    }

    // -- helpers ---------------------------------------------------------------------------------------

    private static ServerPlayer wizard(GameTestHelper helper, String name) {
        return wizard(helper, name, UUID.randomUUID());
    }

    private static ServerPlayer wizard(GameTestHelper helper, String name, UUID id) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, id, GameType.SURVIVAL);
        WizardTestSupport.parkAtOrigin(helper, player);
        HeritageAPI.commit(player, Heritage.WIZARDKIND, HeritageVariant.HALF_BLOOD);
        return player;
    }

    /** Gives the player the grades a Magizoologist needs and takes the career through the real choice. */
    private static void becomeMagizoologist(ServerPlayer player) {
        Map<OWLSubject, OWLGrade> grades = new EnumMap<>(OWLSubject.class);
        grades.put(OWLSubject.CARE_OF_MAGICAL_CREATURES, OWLGrade.E);
        grades.put(OWLSubject.CHARMS, OWLGrade.A);
        player.setData(ModAttachments.OWL_DATA.get(), new PlayerOWLData(grades, true, 1, 1L));
        OWLExaminationHandler.chooseProfession(player, Profession.MAGIZOOLOGIST);
    }

    private static TrackRecord record(ServerPlayer player) {
        return player.getData(ModAttachments.CAREER_PROGRESS.get()).track(MAGIZOOLOGIST);
    }

    private static void setRecord(ServerPlayer player, TrackRecord record) {
        player.setData(ModAttachments.CAREER_PROGRESS.get(),
                player.getData(ModAttachments.CAREER_PROGRESS.get()).with(MAGIZOOLOGIST, record));
    }

    private static long today(ServerPlayer player) {
        return SpellPractice.day(player.level().getGameTime());
    }

    private static Identifier creature(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
    }

    // -- scenarios -------------------------------------------------------------------------------------

    private static void opensOnChoice(GameTestHelper helper) {
        ServerPlayer player = wizard(helper, "CareerChooser");
        try {
            check(helper, CareerTracks.get(Profession.MAGIZOOLOGIST) != null,
                    () -> "the shipped magizoologist track did not load");
            becomeMagizoologist(player);
            check(helper, player.getData(ModAttachments.PROFESSION_DATA.get()).profession() == Profession.MAGIZOOLOGIST,
                    () -> "the career choice was refused");
            CareerView view = CareerProgression.view(player);
            check(helper, view.state() == CareerView.TRACK, () -> "the view is not a track view: " + view.state());
            check(helper, view.rankIndex() == 0 && view.rankCount() == 5,
                    () -> "rank " + view.rankIndex() + " of " + view.rankCount());
            check(helper, !view.offers().isEmpty(), () -> "a fresh Magizoologist was offered no contracts");
            check(helper, !view.goals().isEmpty(), () -> "the next rank names no milestone");
            helper.succeed();
        } finally {
            retire(helper, player);
        }
    }

    private static void surveyContract(GameTestHelper helper) {
        ServerPlayer player = wizard(helper, "Surveyor");
        try {
            becomeMagizoologist(player);
            setRecord(player, record(player).withActive(List.of(ActiveContract.taken("local_survey", today(player)))));
            // Today's wage already paid, so the vault moves by the contract alone (the same pages are also a
            // working day, which pays the wage — ProgressionTests cover that).
            player.setData(ModAttachments.PROFESSION_DATA.get(),
                    player.getData(ModAttachments.PROFESSION_DATA.get()).paidOn(today(player)));
            PlayerVaultData vault = player.getData(ModAttachments.VAULT_DATA.get());
            long before = vault.getTotalInKnuts();

            // Pages taken before the contract was in hand would not count; these are taken now, through the
            // real bestiary seam. A second look at one creature is not a second creature.
            BestiaryDataHelper.setTier(player, creature("niffler"), DiscoveryTier.OBSERVED);
            BestiaryDataHelper.setTier(player, creature("niffler"), DiscoveryTier.STUDIED);
            check(helper, record(player).activeContract("local_survey") != null
                            && record(player).activeContract("local_survey").progress() == 1,
                    () -> "one creature should count once toward a distinct survey");
            BestiaryDataHelper.setTier(player, creature("bowtruckle"), DiscoveryTier.OBSERVED);
            BestiaryDataHelper.setTier(player, creature("mooncalf"), DiscoveryTier.OBSERVED);

            TrackRecord after = record(player);
            check(helper, after.activeContract("local_survey") == null, () -> "the survey stayed open after three creatures");
            check(helper, after.contractsCompleted() == 1, () -> "completed " + after.contractsCompleted());
            // First field records also earn the Beast Division's finder's fee (ExplorationFees); that is not the survey.
            long fees = player.getData(ModAttachments.MONEY_JOURNAL.get()).entries().stream()
                    .filter(e -> e.flow().equals("exploration_fee")).mapToLong(e -> e.knuts()).sum();
            long paid = vault.getTotalInKnuts() - before - fees;
            check(helper, fees > 0, () -> "three first records paid no finder's fee");
            check(helper, paid == 435, () -> "the survey paid " + paid + " Knuts, not 435");
            // 4 page changes × experience (10 or 20, within caps) + 60 for the contract.
            check(helper, after.xp() >= 60 + 40, () -> "career experience " + after.xp());
            helper.succeed();
        } finally {
            retire(helper, player);
        }
    }

    private static void deliveryContract(GameTestHelper helper) {
        ServerPlayer player = wizard(helper, "HairCourier");
        try {
            becomeMagizoologist(player);
            setRecord(player, record(player).withActive(List.of(ActiveContract.taken("unicorn_hair", today(player)))));
            player.getInventory().add(new ItemStack(WandItemRegistry.UNICORN_HAIR.get(), 1));

            check(helper, CareerProgression.turnIn(player, "unicorn_hair") == CareerProgression.Result.NOT_ENOUGH,
                    () -> "one hair was accepted for a two-hair contract");
            check(helper, player.getInventory().countItem(WandItemRegistry.UNICORN_HAIR.get()) == 1,
                    () -> "a refused hand-in still took the hair");

            player.getInventory().add(new ItemStack(WandItemRegistry.UNICORN_HAIR.get(), 2));
            PlayerVaultData vault = player.getData(ModAttachments.VAULT_DATA.get());
            long before = vault.getTotalInKnuts();
            check(helper, CareerProgression.turnIn(player, "unicorn_hair") == CareerProgression.Result.DONE,
                    () -> "a full delivery was refused");
            check(helper, player.getInventory().countItem(WandItemRegistry.UNICORN_HAIR.get()) == 1,
                    () -> "the hand-in did not take exactly two hairs");
            check(helper, vault.getTotalInKnuts() - before == 638, () -> "the delivery paid the wrong amount");
            check(helper, record(player).activeContract("unicorn_hair") == null, () -> "the delivery stayed in hand");
            helper.succeed();
        } finally {
            retire(helper, player);
        }
    }

    private static void promotion(GameTestHelper helper) {
        ServerPlayer player = wizard(helper, "Promotee");
        try {
            becomeMagizoologist(player);
            // Experience to spare but only four of the five Observed pages the rank asks for.
            setRecord(player, record(player).withXp(500));
            for (String species : List.of("niffler", "bowtruckle", "mooncalf", "hippogriff")) {
                BestiaryDataHelper.setTier(player, creature(species), DiscoveryTier.OBSERVED);
            }
            check(helper, record(player).rank() == 0, () -> "promoted without the milestone");

            BestiaryDataHelper.setTier(player, creature("thestral"), DiscoveryTier.OBSERVED);
            check(helper, record(player).rank() == 1, () -> "not promoted with experience and five pages");
            // The rank issues its uniform (WARDROBE_RENAISSANCE E4): a travelling coat already stitched in field olive.
            net.minecraft.world.item.ItemStack coat = net.minecraft.world.item.ItemStack.EMPTY;
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                net.minecraft.world.item.ItemStack held = player.getInventory().getItem(slot);
                if (held.is(at.koopro.wizardsandbeasts.registry.ArmorItemRegistry.TRAVEL_COAT_CHEST.get())) {
                    coat = held;
                }
            }
            net.minecraft.world.item.ItemStack issued = coat;
            check(helper, !issued.isEmpty() && at.koopro.wizardsandbeasts.equipment.wardrobe.Outfit.of(issued).livery()
                            .map(net.minecraft.resources.Identifier::getPath).orElse("").equals("field_olive"),
                    () -> "the field naturalist's coat was not issued in field olive: " + issued);
            float multiplier = CareerProgression.wageMultiplier(player, Profession.MAGIZOOLOGIST);
            check(helper, Math.abs(multiplier - 1.25f) < 1e-4, () -> "rank 1 wage multiplier " + multiplier);

            PlayerVaultData vault = player.getData(ModAttachments.VAULT_DATA.get());
            long before = vault.getTotalInKnuts();
            player.setData(ModAttachments.PROFESSION_DATA.get(),
                    player.getData(ModAttachments.PROFESSION_DATA.get()).paidOn(-1));
            CareerWork.record(player, CareerWork.Kind.CREATURE_CARE);
            long expected = Math.round(CareerProfile.of(Profession.MAGIZOOLOGIST).dailyWage() * 1.25);
            check(helper, vault.getTotalInKnuts() - before == expected,
                    () -> "the day's wage at rank 1 was " + (vault.getTotalInKnuts() - before) + ", not " + expected);
            helper.succeed();
        } finally {
            retire(helper, player);
        }
    }

    private static void journalistEarnsAlone(GameTestHelper helper) {
        ServerPlayer player = wizard(helper, "CubReporter");
        try {
            player.setData(ModAttachments.PROFESSION_DATA.get(),
                    at.koopro.wizardsandbeasts.heritage.data.PlayerProfessionData.chosen(Profession.JOURNALIST, 1));
            PlayerVaultData vault = player.getData(ModAttachments.VAULT_DATA.get());
            long before = vault.getTotalInKnuts();
            CareerProgression.record(player, ActivityType.COURIER_DELIVERED, null);
            CareerProgression.record(player, ActivityType.AERIAL_SURVEY, null);
            long wage = CareerProfile.of(Profession.JOURNALIST).dailyWage();
            check(helper, vault.getTotalInKnuts() - before == wage,
                    () -> "a reporter's day paid " + (vault.getTotalInKnuts() - before) + ", not " + wage);
            helper.succeed();
        } finally {
            retire(helper, player);
        }
    }

    private static final Identifier GRINGOTTS = creature("gringotts");

    private static ServerPlayer curseBreaker(GameTestHelper helper, String name) {
        ServerPlayer player = wizard(helper, name);
        player.setData(ModAttachments.PROFESSION_DATA.get(),
                at.koopro.wizardsandbeasts.heritage.data.PlayerProfessionData.chosen(Profession.CURSE_BREAKER, 1));
        return player;
    }

    private static long appraisalFee(ServerPlayer player) {
        LocationDefinition bank = Locations.open(GRINGOTTS);
        return LocationService.Use.of(player, GRINGOTTS, bank, bank.service(creature("appraisal")), 0).fee();
    }

    private static void workplace(GameTestHelper helper) {
        ServerPlayer player = curseBreaker(helper, "BanksOwn");
        ServerPlayer customer = wizard(helper, "BanksGuest");
        try {
            CareerView away = CareerProgression.view(player);
            check(helper, !away.offers().isEmpty(), () -> "a fresh Curse-Breaker was offered nothing");
            check(helper, !away.atWork() && !away.workplace().getString().isEmpty() && !away.way().getString().isEmpty(),
                    () -> "the planner does not send a Curse-Breaker to work");
            String contract = away.offers().getFirst().id();
            check(helper, CareerProgression.acceptAtWork(player, contract) == CareerProgression.Result.NOT_AT_WORK,
                    () -> "a contract was taken away from work");
            check(helper, CareerProgression.view(player).active().isEmpty(), () -> "the refused contract is in hand");

            GoblinTellerEntity goblin = helper.spawn(ModEntities.GOBLIN_TELLER.get(), new BlockPos(1, 1, 1));
            goblin.setNoGravity(true);
            goblin.setNoAi(true);
            LocationProgression.openAtHost(player, goblin);
            LocationProgression.openAtHost(customer, goblin);
            LocationView board = LocationProgression.view(player, GRINGOTTS);
            check(helper, board != null && board.post().present() && !board.post().offers().isEmpty(),
                    () -> "Gringotts shows its Curse-Breaker no post");
            LocationView other = LocationProgression.view(customer, GRINGOTTS);
            check(helper, other != null && !other.post().present(), () -> "a customer was shown a post");
            check(helper, CareerProgression.view(player).atWork(), () -> "not at work beside the teller");
            check(helper, CareerProgression.acceptAtWork(player, contract) == CareerProgression.Result.DONE,
                    () -> "the contract was refused at work");

            check(helper, appraisalFee(customer) == 58 && appraisalFee(player) == 52,
                    () -> "fees " + appraisalFee(customer) + " and " + appraisalFee(player) + ", not 58 and 52");

            player.setPos(player.getX() + 100, player.getY(), player.getZ());
            CareerView later = CareerProgression.view(player);
            check(helper, !later.atWork() && later.way().getString().matches(".*\\d+.*"),
                    () -> "a known workplace is not pointed to: " + later.way().getString());
            check(helper, CareerProgression.turnInAtWork(player, contract) == CareerProgression.Result.NOT_AT_WORK,
                    () -> "goods were handed in a hundred blocks from work");
            helper.succeed();
        } finally {
            retire(helper, player);
            retire(helper, customer);
        }
    }

    private static void rightDesk(GameTestHelper helper) {
        ServerPlayer player = wizard(helper, "BeastDivision");
        try {
            becomeMagizoologist(player);
            Identifier ministry = creature("ministry");
            var official = helper.spawn(ModEntities.SETTLEMENT_NPC.get(), new BlockPos(1, 1, 1));
            official.setRoleId("wizards_and_beasts:ministry_unspeakable");
            official.setNoAi(true);
            LocationProgression.openAtHost(player, official);
            LocationView wrong = LocationProgression.view(player, ministry);
            check(helper, wrong != null && wrong.post().present() && !wrong.post().ask().getString().isEmpty()
                    && wrong.post().offers().isEmpty(), () -> "an Unspeakable deals with a Magizoologist's contracts");
            check(helper, !CareerProgression.view(player).atWork(), () -> "the wrong desk counts as work");

            official.setRoleId("wizards_and_beasts:ministry_beast_officer");
            LocationProgression.openAtHost(player, official);
            LocationView right = LocationProgression.view(player, ministry);
            check(helper, right != null && right.post().ask().getString().isEmpty() && !right.post().offers().isEmpty(),
                    () -> "the Beast Division has nothing for its Magizoologist");

            // Nobody is fined for coming to work.
            check(helper, at.koopro.wizardsandbeasts.ministry.licence.MinistryLicenceEvents.worksHere(player),
                    () -> "the Ministry does not know its own");
            player.setData(ModAttachments.PROFESSION_DATA.get(),
                    at.koopro.wizardsandbeasts.heritage.data.PlayerProfessionData.chosen(Profession.HERBOLOGIST, 1));
            check(helper, !at.koopro.wizardsandbeasts.ministry.licence.MinistryLicenceEvents.worksHere(player),
                    () -> "a Herbologist passes for a Ministry employee");
            helper.succeed();
        } finally {
            retire(helper, player);
        }
    }

    private static void workplaceClosed(GameTestHelper helper) {
        ServerPlayer player = wizard(helper, "WandHome");
        ModuleState before = ModuleManager.state(Module.WANDS);
        try {
            player.setData(ModAttachments.PROFESSION_DATA.get(),
                    at.koopro.wizardsandbeasts.heritage.data.PlayerProfessionData.chosen(Profession.WANDMAKER, 1));
            check(helper, !CareerProgression.view(player).atWork(), () -> "a Wandmaker needs no shop");
            ModuleManager.overrideCached(Module.WANDS, ModuleState.DISABLED);
            CareerView view = CareerProgression.view(player);
            check(helper, view.atWork() && view.workplace().getString().isEmpty(),
                    () -> "a closed shop still holds its Wandmaker's contracts back");
            check(helper, !view.offers().isEmpty() && CareerProgression.acceptAtWork(player, view.offers().getFirst().id())
                    == CareerProgression.Result.DONE, () -> "no contract could be taken with the shop closed");
            helper.succeed();
        } finally {
            ModuleManager.overrideCached(Module.WANDS, before);
            retire(helper, player);
        }
    }

    private static void boardRules(GameTestHelper helper) {
        ServerPlayer player = wizard(helper, "BoardReader");
        try {
            becomeMagizoologist(player);
            check(helper, CareerProgression.accept(player, "rare_research") == CareerProgression.Result.NOT_OFFERED,
                    () -> "a master's contract was taken by a trainee");
            List<CareerView.ContractLine> offers = CareerProgression.view(player).offers();
            check(helper, !offers.isEmpty(), () -> "no offers");
            String first = offers.getFirst().id();
            check(helper, CareerProgression.accept(player, first) == CareerProgression.Result.DONE,
                    () -> "an offered contract was refused");
            check(helper, record(player).activeContract(first) != null, () -> "the accepted contract is not in hand");
            check(helper, CareerProgression.view(player).offers().stream().noneMatch(o -> o.id().equals(first)),
                    () -> "a contract in hand is still on the board");

            // Fill the hand, then try one more.
            setRecord(player, record(player).withActive(List.of(
                    ActiveContract.taken("feeding_rounds", today(player)),
                    ActiveContract.taken("local_survey", today(player)))));
            List<CareerView.ContractLine> remaining = CareerProgression.view(player).offers();
            if (!remaining.isEmpty()) {
                check(helper, CareerProgression.accept(player, remaining.getFirst().id())
                                == CareerProgression.Result.BOARD_FULL,
                        () -> "a third contract was taken");
            }
            check(helper, CareerProgression.abandon(player, "feeding_rounds") == CareerProgression.Result.DONE
                            && record(player).activeContract("feeding_rounds") == null,
                    () -> "abandoning failed");
            helper.succeed();
        } finally {
            retire(helper, player);
        }
    }

    private static void survivesRelog(GameTestHelper helper) {
        UUID id = UUID.randomUUID();
        ServerPlayer before = wizard(helper, "CareerRelog", id);
        becomeMagizoologist(before);
        TrackRecord saved = record(before).withXp(321).withRank(2)
                .withActive(List.of(ActiveContract.taken("feeding_rounds", today(before))));
        setRecord(before, saved);
        retire(helper, before);

        ServerPlayer after = WizardTestSupport.placeMockPlayer(helper, "CareerRelog", id, GameType.SURVIVAL);
        try {
            TrackRecord loaded = record(after);
            check(helper, loaded.xp() == 321 && loaded.rank() == 2, () -> "loaded " + loaded);
            check(helper, loaded.activeContract("feeding_rounds") != null, () -> "the contract in hand was lost");
            helper.succeed();
        } finally {
            retire(helper, after);
        }
    }

    private static void flatCareerUnchanged(GameTestHelper helper) {
        // Every offered career has a track; the Arithmancer is offered to nobody, so no file can ever give it one.
        ServerPlayer player = wizard(helper, "FlatArithmancer");
        try {
            player.setData(ModAttachments.PROFESSION_DATA.get(), PlayerProfessionData.chosen(Profession.ARITHMANCER, 1));
            CareerProgression.record(player, ActivityType.CREATURE_FED, creature("niffler"));
            check(helper, player.getData(ModAttachments.CAREER_PROGRESS.get()).equals(PlayerCareerProgress.EMPTY),
                    () -> "a career without a track recorded progress");
            check(helper, CareerProgression.wageMultiplier(player, Profession.ARITHMANCER) == 1.0f,
                    () -> "a career without a track has a wage multiplier");
            check(helper, CareerProgression.view(player).state() == CareerView.FLAT_CAREER,
                    () -> "the Arithmancer's view is not the flat view");
            helper.succeed();
        } finally {
            retire(helper, player);
        }
    }

    private static void everyCareerHasALadder(GameTestHelper helper) {
        Map<Profession, CareerLadder> ladders = CareerLadder.all();
        for (Profession profession : Profession.values()) {
            if (!profession.offered()) {
                continue;
            }
            CareerLadder ladder = ladders.get(profession);
            check(helper, ladder != null && ladder.steps().size() >= 4, () -> profession + " leads nowhere");
            List<CareerLadder.Step> steps = ladder.steps();
            check(helper, steps.getLast().wageKnuts() > steps.getFirst().wageKnuts(),
                    () -> profession + " never earns more than on its first day");
        }
        helper.succeed();
    }

    private static void practiceCountsForTheTrade(GameTestHelper helper) {
        ServerPlayer player = wizard(helper, "Disarmer");
        try {
            player.setData(ModAttachments.PROFESSION_DATA.get(), PlayerProfessionData.chosen(Profession.HIT_WIZARD, 1));
            at.koopro.wizardsandbeasts.spell.proficiency.SpellProficiencyTracker.recordSuccessfulHit(player,
                    "wizards_and_beasts:expelliarmus");
            // A Java spell carries a bare id; the track names it in full like any other.
            at.koopro.wizardsandbeasts.spell.proficiency.SpellProficiencyTracker.recordSuccessfulHit(player, "protego");
            int xp = player.getData(ModAttachments.CAREER_PROGRESS.get()).track("hit_wizard").xp();
            check(helper, xp == 4, () -> "two spells of the trade paid " + xp + " experience, not 4");
            check(helper, !ActivityType.SPELL_PRACTISED.housePoints(), () -> "practice fills the house's daily cap");
            helper.succeed();
        } finally {
            retire(helper, player);
        }
    }
}
