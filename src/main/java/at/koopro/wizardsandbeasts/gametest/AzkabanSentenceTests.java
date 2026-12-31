package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.apparition.ApparitionServerLogic;
import at.koopro.wizardsandbeasts.apparition.ApparitionStartResult;
import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSentences;
import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSite;
import at.koopro.wizardsandbeasts.azkaban.prison.PrisonerState;
import at.koopro.wizardsandbeasts.azkaban.prison.SentenceRules;
import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.AzkabanBlueprint;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.entity.azkaban.DementorAura;
import at.koopro.wizardsandbeasts.entity.azkaban.DementorEntity;
import at.koopro.wizardsandbeasts.entity.azkaban.goal.DementorKissGoal;
import at.koopro.wizardsandbeasts.equipment.curios.CuriosEquipment;
import at.koopro.wizardsandbeasts.form.control.FormController;
import at.koopro.wizardsandbeasts.form.state.FormState;
import at.koopro.wizardsandbeasts.ministry.MinistryRecords;
import at.koopro.wizardsandbeasts.ministry.data.PlayerMinistryRecord;
import at.koopro.wizardsandbeasts.ministry.law.MagicalOffence;
import at.koopro.wizardsandbeasts.ministry.trace.CaseStage;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryCaseData;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace;
import at.koopro.wizardsandbeasts.ministry.trace.OpenCase;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.registry.ArmorItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModEntities;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/**
 * A sentence in Azkaban, served, worked off, and broken out of. The test world has no sea for the island, so each
 * scenario builds one cell and tells the prison that this is it.
 */
public final class AzkabanSentenceTests {

    private static final int Y = 120;
    private static final BlockPos FEET = new BlockPos(2, Y, 2);
    private static final BlockPos DOOR = new BlockPos(2, Y, 7);
    private static final BlockPos OUTSIDE = new BlockPos(2, Y, 9);
    private static final BlockPos CAULDRON = new BlockPos(3, Y, 1);
    private static final BlockPos ARRESTED = new BlockPos(2, Y, 13);
    private static final int TRAVEL = 70;

    private AzkabanSentenceTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("azkaban_sentence_is_served_and_worked_off",
                "azkaban: a sentence takes the belongings, runs in the cell, is shortened by work, and gives all back",
                AzkabanSentenceTests::servedAndWorkedOff, 800);
        tests.addAlone("azkaban_sentence_breakout_is_hunted",
                "azkaban: past the door a Dementor brings the prisoner back; off the island the Aurors look for them",
                AzkabanSentenceTests::breakoutIsHunted, 800);
        tests.addAlone("azkaban_sentence_animal_slips_out",
                "azkaban: an Animagus gets past the door without an alarm, and death is no way out",
                AzkabanSentenceTests::anAnimalSlipsOut, 800);
        tests.addAlone("azkaban_door_warns_before_it_costs",
                "azkaban: the first scrape near a Dementor only warns, scraping on is heard, and a letter explains the cell",
                AzkabanSentenceTests::theDoorWarnsFirst);
        tests.addAlone("azkaban_warden_is_no_prey",
                "azkaban: the warden stands at the desk in the role's clothes, and no Dementor feels them, nor a ghost",
                AzkabanSentenceTests::theWardenIsNoPrey, 100);
        tests.addAlone("azkaban_warden_stops_a_prisoner_in_his_sight",
                "azkaban: the warden overlooks who is behind him or creeps far off, calls to whoever he sees, and has them back in the cell",
                AzkabanSentenceTests::theWardenStopsThem, 800);
    }

    private static void theWardenIsNoPrey(GameTestHelper helper) {
        BlockPos feet = helper.absolutePos(new BlockPos(2, 2, 2));
        SettlementNpcEntity warden = SettlementNpcEntity.keeper(helper.getLevel(), "wizards_and_beasts:azkaban_warden",
                feet, AzkabanBlueprint.WARDEN_YAW);
        check(helper, warden != null && warden.role() != null && !warden.worn().isEmpty(),
                () -> "the warden has no role or no clothes");
        helper.getLevel().addFreshEntityWithPassengers(warden);
        check(helper, !DementorAura.canFeedOn(warden), () -> "a Dementor feels the warden");
        warden.setInvulnerable(false);
        check(helper, DementorAura.canFeedOn(warden), () -> "a Dementor feels nobody who keeps a shop");
        warden.discard();
        // One of these in a cell used to hold every Dementor of the prison at its wall.
        Entity ghost = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "ghost"))
                .create(helper.getLevel(), EntitySpawnReason.EVENT);
        check(helper, ghost instanceof LivingEntity spirit && !DementorAura.canFeedOn(spirit), () -> "a Dementor feels a ghost: " + ghost);
        helper.succeed();
    }

    private static void theWardenStopsThem(GameTestHelper helper) {
        ServerPlayer wizard = stage(helper, "wandb-azk-warden");
        SettlementNpcEntity[] warden = new SettlementNpcEntity[1];
        int[] left = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> WizardTestSupport.checkChunksTick(helper, new BlockPos(0, Y, 0), new BlockPos(4, Y, 14)))
                .thenExecute(() -> AzkabanSentences.begin(wizard, MagicalOffence.CRUCIO, 10_000))
                .thenIdle(TRAVEL)
                .thenExecute(() -> {
                    tick(wizard);
                    // Looking west along the row he stands in, away from the prisoner in the east.
                    warden[0] = SettlementNpcEntity.keeper(helper.getLevel(), "wizards_and_beasts:azkaban_warden",
                            helper.absolutePos(new BlockPos(1, Y, 12)), AzkabanBlueprint.WARDEN_YAW);
                    helper.getLevel().addFreshEntityWithPassengers(warden[0]);
                    WizardTestSupport.atEnd(helper, warden[0]::discard);
                    stand(helper, wizard, new BlockPos(4, Y, 12));
                    AzkabanSentences.tick(wizard);
                    check(helper, phase(wizard) == PrisonerState.Phase.LOOSE, () -> "not on the run");
                })
                .thenIdle(60)
                .thenExecute(() -> {
                    check(helper, phase(wizard) == PrisonerState.Phase.LOOSE && !wizard.hasEffect(ModEffects.STUPEFY)
                            && warden[0].getMainHandItem().isEmpty(), () -> "the warden has eyes in his back");
                    left[0] = record(wizard).sentenceTicks();
                    warden[0].snapTo(warden[0].getX() + 3.0, warden[0].getY(), warden[0].getZ());
                    stand(helper, wizard, new BlockPos(1, Y, 12));
                })
                .thenWaitUntil(() -> check(helper, !warden[0].getMainHandItem().isEmpty(),
                        () -> "the warden does not see who stands before him: he is at " + warden[0].position() + " looking "
                                + warden[0].getYHeadRot() + ", the prisoner at " + wizard.position() + " " + phase(wizard)))
                .thenIdle(SentenceRules.WARDEN_GRACE / 2)
                .thenExecute(() -> check(helper, phase(wizard) == PrisonerState.Phase.LOOSE && !wizard.hasEffect(ModEffects.STUPEFY),
                        () -> "no time to get out of his sight: " + phase(wizard)))
                .thenWaitUntil(() -> check(helper, phase(wizard) == PrisonerState.Phase.CELL && inCell(helper, wizard),
                        () -> "the warden let a prisoner go: " + AzkabanSentences.state(wizard)))
                .thenExecute(() -> {
                    check(helper, record(wizard).sentenceTicks() > left[0] + SentenceRules.CAUGHT_PENALTY - 100,
                            () -> "being caught cost nothing");
                    check(helper, warden[0].getMainHandItem().isEmpty(), () -> "the warden never put his wand away");

                    // Off the island and back again: the warden knows a fugitive too.
                    stand(helper, wizard, new BlockPos(1, Y, 12));
                    AzkabanSentences.tick(wizard);
                    stand(helper, wizard, OUTSIDE.offset(0, 0, 90));
                    AzkabanSentences.tick(wizard);
                    check(helper, AzkabanSentences.isFugitive(wizard), () -> "off the island and no fugitive");
                    stand(helper, wizard, new BlockPos(1, Y, 12));
                })
                .thenWaitUntil(() -> check(helper, AzkabanSentences.inCustody(wizard)
                                && MinistryCaseData.get(helper.getLevel().getServer()).dossier(wizard.getUUID()).openCase().isEmpty(),
                        () -> "a fugitive stood before the warden: " + AzkabanSentences.state(wizard)))
                .thenExecute(() -> AzkabanSentences.release(wizard, AzkabanSentences.Release.OVERTURNED))
                .thenSucceed();
    }

    private static void servedAndWorkedOff(GameTestHelper helper) {
        ServerPlayer wizard = stage(helper, "wandb-azk-serves");
        int[] before = {0};
        GameTestSequence run = helper.startSequence()
                .thenWaitUntil(() -> WizardTestSupport.checkChunksTick(helper, new BlockPos(0, Y, 0), new BlockPos(4, Y, 14)))
                .thenExecute(() -> {
                    MinistryRecords.mutate(wizard, record -> record.withOffence(MagicalOffence.CRUCIO, 10.0f));
                    AzkabanSentences.sentence(wizard, MagicalOffence.CRUCIO);
                    check(helper, phase(wizard) == PrisonerState.Phase.TAKEN,
                            () -> "the sentence did not begin: " + AzkabanSentences.state(wizard));
                    check(helper, record(wizard).sentenceTicks() == 20 * SentenceRules.TICKS_PER_MINUTE,
                            () -> "a first Unforgivable should cost the full term: " + record(wizard).sentenceTicks());
                    check(helper, !AzkabanSentences.begin(wizard, MagicalOffence.CRUCIO, 100),
                            () -> "somebody on the way to Azkaban was sentenced again");
                })
                .thenIdle(TRAVEL)
                .thenExecute(() -> {
                    tick(wizard);
                    check(helper, phase(wizard) == PrisonerState.Phase.CELL && inCell(helper, wizard),
                            () -> "not in the cell: " + AzkabanSentences.state(wizard) + " at " + wizard.position());
                    check(helper, !wizard.getInventory().hasAnyMatching(stack -> !stack.isEmpty() && !stack.is(Items.WRITTEN_BOOK)) && CuriosEquipment.worn(wizard, "necklace").isEmpty(),
                            () -> "more than the rules came into the cell");
                    check(helper, ApparitionServerLogic.evaluateStart(wizard) != ApparitionStartResult.STARTED,
                            () -> "a prisoner may Apparate");
                    before[0] = record(wizard).sentenceTicks();
                })
                .thenIdle(201);
        for (int stroke = 0; stroke < SentenceRules.CHORE_STROKES; stroke++) {
            run = run.thenExecute(() -> check(helper, AzkabanSentences.use(wizard, helper.absolutePos(CAULDRON)),
                            () -> "the cauldron is no work: " + AzkabanSentences.state(wizard)))
                    .thenIdle(SentenceRules.STROKE_TICKS + 1);
        }
        run.thenExecute(() -> {
                    int left = record(wizard).sentenceTicks();
                    check(helper, before[0] - left >= SentenceRules.CHORE_WORTH && before[0] - left < 2000,
                            () -> "one chore should be worth " + SentenceRules.CHORE_WORTH + ": " + before[0] + " to " + left);
                    check(helper, AzkabanSentences.state(wizard).chore() == PrisonerState.Chore.STRAW,
                            () -> "the next chore is the same: " + AzkabanSentences.state(wizard));
                    MinistryRecords.mutate(wizard, record -> record.withSentenceTicks(10));
                    tick(wizard);
                    check(helper, phase(wizard) == PrisonerState.Phase.FREE && record(wizard).sentenceTicks() == 0,
                            () -> "the sentence is over and the prisoner is not free: " + AzkabanSentences.state(wizard));
                    check(helper, wizard.blockPosition().equals(helper.absolutePos(ARRESTED)),
                            () -> "not taken back to where they were arrested: " + wizard.blockPosition());
                    checkBelongings(helper, wizard);
                })
                .thenSucceed();
    }

    /** Sirius Black's way: as an animal through the door, unheard. And a prisoner who dies wakes up where they were. */
    private static void anAnimalSlipsOut(GameTestHelper helper) {
        ServerPlayer wizard = stage(helper, "wandb-azk-animal");
        helper.startSequence()
                .thenWaitUntil(() -> WizardTestSupport.checkChunksTick(helper, new BlockPos(0, Y, 0), new BlockPos(4, Y, 14)))
                .thenExecute(() -> AzkabanSentences.begin(wizard, MagicalOffence.CRUCIO, 10_000))
                .thenIdle(TRAVEL)
                .thenExecute(() -> {
                    tick(wizard);
                    stand(helper, wizard, ARRESTED);
                    AzkabanSentences.onRespawn(wizard);
                    check(helper, phase(wizard) == PrisonerState.Phase.CELL && inCell(helper, wizard)
                                    && AzkabanSentences.state(wizard).belongings().size() == 2,
                            () -> "after a death the prisoner is not in the cell: " + AzkabanSentences.state(wizard));
                    Identifier cat = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "animagus_cat");
                    FormController.force(wizard, cat, FormState.Cause.ADMIN);
                    check(helper, FormController.wears(wizard, cat), () -> "the fixture is no cat");
                    AzkabanSentences.use(wizard, helper.absolutePos(DOOR));
                    AzkabanSentences.tick(wizard);
                    PrisonerState out = AzkabanSentences.state(wizard);
                    check(helper, out.phase() == PrisonerState.Phase.LOOSE && out.alarmUntil() == 0L && !open(helper),
                            () -> "the cat was heard, or did not get out: " + out);
                    check(helper, AzkabanSentences.feltFrom(wizard) == SentenceRules.feltFrom(true, false),
                            () -> "Dementors feel the cat like a person");
                    int left = record(wizard).sentenceTicks();
                    AzkabanSentences.onRespawn(wizard);
                    check(helper, phase(wizard) == PrisonerState.Phase.CELL
                                    && record(wizard).sentenceTicks() == left + SentenceRules.CAUGHT_PENALTY,
                            () -> "dying on the run was a way out: " + AzkabanSentences.state(wizard));
                    AzkabanSentences.release(wizard, AzkabanSentences.Release.OVERTURNED);
                    checkBelongings(helper, wizard);
                })
                .thenSucceed();
    }

    private static void theDoorWarnsFirst(GameTestHelper helper) {
        ServerPlayer wizard = stage(helper, "wandb-azk-scrapes");
        DementorEntity[] dementor = new DementorEntity[1];
        int[] left = new int[1];
        helper.startSequence()
                .thenWaitUntil(() -> WizardTestSupport.checkChunksTick(helper, new BlockPos(0, Y, 0), new BlockPos(4, Y, 14)))
                .thenExecute(() -> AzkabanSentences.begin(wizard, MagicalOffence.CRUCIO, 10_000))
                .thenIdle(TRAVEL)
                .thenExecute(() -> {
                    tick(wizard);
                    check(helper, phase(wizard) == PrisonerState.Phase.CELL, () -> "not in the cell");
                    check(helper, wizard.getInventory().hasAnyMatching(stack -> stack.is(Items.WRITTEN_BOOK)),
                            () -> "nothing in the cell says how a sentence is served");
                    wizard.setData(ModAttachments.PRISONER_STATE.get(), AzkabanSentences.state(wizard).withDoorStrokes(40));
                    dementor[0] = helper.spawn(ModEntities.DEMENTOR.get(), OUTSIDE);
                    dementor[0].setNoAi(true);
                    left[0] = record(wizard).sentenceTicks();
                    AzkabanSentences.use(wizard, helper.absolutePos(DOOR));
                })
                .thenIdle(SentenceRules.STROKE_TICKS + 1)
                .thenExecute(() -> {
                    AzkabanSentences.use(wizard, helper.absolutePos(DOOR));
                    check(helper, AzkabanSentences.state(wizard).doorStrokes() == 40 && record(wizard).sentenceTicks() <= left[0],
                            () -> "the warning already cost something: " + AzkabanSentences.state(wizard));
                })
                .thenIdle(SentenceRules.WARNING_GRACE)
                .thenExecute(() -> {
                    AzkabanSentences.use(wizard, helper.absolutePos(DOOR));
                    check(helper, AzkabanSentences.state(wizard).doorStrokes() == 20 && record(wizard).sentenceTicks() > left[0],
                            () -> "scraping on beside a Dementor went unheard: " + AzkabanSentences.state(wizard));
                    dementor[0].discard();
                })
                .thenIdle(SentenceRules.STROKE_TICKS + 1)
                .thenExecute(() -> {
                    AzkabanSentences.use(wizard, helper.absolutePos(DOOR));
                    check(helper, AzkabanSentences.state(wizard).doorStrokes() == 21,
                            () -> "with the Dementor gone the work did not go on: " + AzkabanSentences.state(wizard));
                    AzkabanSentences.release(wizard, AzkabanSentences.Release.OVERTURNED);
                    checkBelongings(helper, wizard);
                })
                .thenSucceed();
    }

    private static void breakoutIsHunted(GameTestHelper helper) {
        ServerPlayer wizard = stage(helper, "wandb-azk-escapes");
        MinecraftServer server = helper.getLevel().getServer();
        helper.startSequence()
                .thenWaitUntil(() -> WizardTestSupport.checkChunksTick(helper, new BlockPos(0, Y, 0), new BlockPos(4, Y, 14)))
                .thenExecute(() -> check(helper, AzkabanSentences.begin(wizard, MagicalOffence.CRUCIO, 10_000),
                        () -> "the sentence did not begin"))
                .thenIdle(TRAVEL)
                .thenExecute(() -> {
                    tick(wizard);
                    PrisonerState state = AzkabanSentences.state(wizard);
                    check(helper, state.phase() == PrisonerState.Phase.CELL, () -> "not in the cell: " + state);
                    check(helper, !open(helper), () -> "the cell door stands open");
                    wizard.setData(ModAttachments.PRISONER_STATE.get(),
                            state.withDoorStrokes(SentenceRules.DOOR_STROKES - 1));
                    AzkabanSentences.use(wizard, helper.absolutePos(DOOR));
                    check(helper, open(helper), () -> "the last stroke did not open the door");

                    // Past the door, and into the arms of a Dementor.
                    stand(helper, wizard, OUTSIDE);
                    AzkabanSentences.tick(wizard);
                    check(helper, phase(wizard) == PrisonerState.Phase.LOOSE
                                    && AzkabanSentences.state(wizard).alarmUntil() > MinistryTrace.now(server),
                            () -> "leaving the cell raised no alarm: " + AzkabanSentences.state(wizard));
                    int left = record(wizard).sentenceTicks();
                    wizard.setHealth(3.0f);
                    DementorEntity dementor = helper.spawn(ModEntities.DEMENTOR.get(), OUTSIDE.south());
                    dementor.setNoAi(true);
                    check(helper, DementorKissGoal.kiss(helper.getLevel(), dementor, wizard),
                            () -> "the Dementor could not take the prisoner back");
                    dementor.discard();
                    check(helper, phase(wizard) == PrisonerState.Phase.CELL && inCell(helper, wizard)
                                    && !wizard.hasEffect(ModEffects.SOUL_DRAINED) && !open(helper),
                            () -> "the prisoner was not put back: " + AzkabanSentences.state(wizard));
                    check(helper, record(wizard).sentenceTicks() == left + SentenceRules.CAUGHT_PENALTY,
                            () -> "being caught should cost " + SentenceRules.CAUGHT_PENALTY);

                    // Out again, by the locker, off the island.
                    stand(helper, wizard, OUTSIDE);
                    AzkabanSentences.tick(wizard);
                    int[] locker = AzkabanBlueprint.LOCKER_FROM;
                    check(helper, AzkabanSentences.use(wizard, origin(helper).offset(locker[0], locker[1], locker[2])),
                            () -> "the locker kept the belongings");
                    checkBelongings(helper, wizard);
                    stand(helper, wizard, OUTSIDE.offset(0, 0, 90));
                    AzkabanSentences.tick(wizard);
                    PlayerMinistryRecord escaped = record(wizard);
                    check(helper, phase(wizard) == PrisonerState.Phase.ESCAPED && escaped.fugitive()
                                    && escaped.sentenceTicks() > 0 && !escaped.isServingSentence()
                                    && escaped.offenceCount(MagicalOffence.AZKABAN_BREAKOUT) == 1,
                            () -> "off the island and no fugitive: " + escaped);
                    OpenCase hunt = MinistryCaseData.get(server).dossier(wizard.getUUID()).openCase().orElse(null);
                    check(helper, hunt != null && hunt.stage() == CaseStage.AURORS_ASSIGNED && hunt.nextSearch() > 0L,
                            () -> "nobody looks for the fugitive: " + hunt);

                    // They give themselves up: no second trial, back to a cell.
                    check(helper, MinistryTrace.answerSummons(wizard) == MinistryTrace.Answer.HEARD,
                            () -> "a fugitive could not surrender");
                    check(helper, phase(wizard) == PrisonerState.Phase.TAKEN && !record(wizard).fugitive()
                                    && record(wizard).sentenceTicks() == escaped.sentenceTicks() + SentenceRules.CAUGHT_PENALTY
                                    && MinistryCaseData.get(server).dossier(wizard.getUUID()).openCase().isEmpty(),
                            () -> "surrender did not lead back to the cell: " + record(wizard));

                    // The Minister's pardon ends it, wherever they are.
                    MinistryRecords.mutate(wizard, PlayerMinistryRecord::pardoned);
                    AzkabanSentences.tick(wizard);
                    check(helper, phase(wizard) == PrisonerState.Phase.FREE, () -> "a pardon left them a prisoner");
                    checkBelongings(helper, wizard);
                })
                .thenSucceed();
    }

    // ── the cell ──

    private static ServerPlayer stage(GameTestHelper helper, String name) {
        MinecraftServer server = helper.getLevel().getServer();
        // All of the stage: a chunk's border can run through it, and whoever stood beyond did not tick.
        WizardTestSupport.forceChunks(helper, new BlockPos(0, Y - 1, 0), new BlockPos(4, Y + 3, 14));
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 14; z++) {
                helper.setBlock(new BlockPos(x, Y - 1, z), Blocks.STONE);
                for (int up = 0; up < 3; up++) {
                    boolean wall = z <= 7 && (x == 0 || x == 4 || z == 0);
                    helper.setBlock(new BlockPos(x, Y + up, z), wall ? Blocks.STONE : z == 7 ? Blocks.IRON_BARS : Blocks.AIR);
                }
            }
        }
        BlockState door = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        helper.setBlock(DOOR, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        helper.setBlock(DOOR.above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        helper.setBlock(CAULDRON, Blocks.CAULDRON);

        AzkabanSite.Cell cell = AzkabanSite.cell(7, helper.absolutePos(FEET), helper.absolutePos(DOOR),
                helper.absolutePos(OUTSIDE), false);
        AzkabanSite.stage(server, new AzkabanSite(origin(helper), List.of(cell), origin(helper).offset(0, -40, 0), List.of()));
        Runnable ministry = WizardTestSupport.leaseModule(Module.MINISTRY);
        Runnable azkaban = WizardTestSupport.leaseModule(Module.AZKABAN);

        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, GameType.SURVIVAL);
        stand(helper, player, ARRESTED);
        player.setNoGravity(true);
        player.getInventory().setItem(20, new ItemStack(Items.DIAMOND, 3));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        check(helper, CuriosEquipment.equip(player, "necklace", new ItemStack(ArmorItemRegistry.SCARF.get())),
                () -> "the fixture could not put a scarf on");
        WizardTestSupport.atEnd(helper, () -> {
            WizardTestSupport.retire(helper, player);
            AzkabanSite.stage(server, null);
            ministry.run();
            azkaban.run();
        });
        return player;
    }

    /** The drawing's corner, so that its shaft stands over the cell. */
    private static BlockPos origin(GameTestHelper helper) {
        return helper.absolutePos(FEET).offset(-AzkabanBlueprint.CENTER_X, 0, -AzkabanBlueprint.CENTER_Z);
    }

    private static void stand(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(at));
        player.snapTo(pos.x, pos.y, pos.z, 0.0f, 0.0f);
    }

    /** One look at the prisoner on a full second, whatever the mock player's own ticks are doing. */
    private static void tick(ServerPlayer player) {
        player.tickCount = 20;
        AzkabanSentences.tick(player);
    }

    private static PrisonerState.Phase phase(ServerPlayer player) {
        return AzkabanSentences.state(player).phase();
    }

    private static PlayerMinistryRecord record(ServerPlayer player) {
        return MinistryRecords.get(player);
    }

    private static boolean inCell(GameTestHelper helper, ServerPlayer player) {
        return player.blockPosition().equals(helper.absolutePos(FEET));
    }

    private static boolean open(GameTestHelper helper) {
        return helper.getBlockState(DOOR).getValue(DoorBlock.OPEN);
    }

    private static void checkBelongings(GameTestHelper helper, ServerPlayer player) {
        check(helper, player.getInventory().getItem(20).is(Items.DIAMOND) && player.getInventory().getItem(20).getCount() == 3
                        && player.getItemBySlot(EquipmentSlot.HEAD).is(Items.LEATHER_HELMET)
                        && CuriosEquipment.worn(player, "necklace").size() == 1,
                () -> "the belongings did not come back as they were: " + player.getInventory().getItem(20)
                        + ", " + player.getItemBySlot(EquipmentSlot.HEAD));
    }
}
