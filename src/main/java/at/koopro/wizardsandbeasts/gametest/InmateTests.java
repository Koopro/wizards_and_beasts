package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.azkaban.data.AzkabanWorldData;
import at.koopro.wizardsandbeasts.azkaban.inmate.InmatePeople;
import at.koopro.wizardsandbeasts.azkaban.inmate.InmateRecord;
import at.koopro.wizardsandbeasts.azkaban.inmate.Inmates;
import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSentences;
import at.koopro.wizardsandbeasts.azkaban.prison.AzkabanSite;
import at.koopro.wizardsandbeasts.azkaban.prison.PrisonerState;
import at.koopro.wizardsandbeasts.azkaban.structure.blueprint.AzkabanBlueprint;
import at.koopro.wizardsandbeasts.entity.azkaban.DementorAura;
import at.koopro.wizardsandbeasts.location.LocationDefinition;
import at.koopro.wizardsandbeasts.location.LocationPresence;
import at.koopro.wizardsandbeasts.location.LocationProgression;
import at.koopro.wizardsandbeasts.location.Locations;
import at.koopro.wizardsandbeasts.ministry.law.MagicalOffence;
import at.koopro.wizardsandbeasts.ministry.MinistryRecords;
import at.koopro.wizardsandbeasts.ministry.trace.LegalClass;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryCaseData;
import at.koopro.wizardsandbeasts.ministry.trace.MinistryTrace;
import at.koopro.wizardsandbeasts.ministry.trace.NpcCase;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.registry.CanonItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.settlement.npc.NpcTalk;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.settlement.street.Shifts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.NullMarked;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/** The prisoners of Azkaban: nine cells in a row, six of a lower gallery and three of an upper one, and who is in them. */
@NullMarked
final class InmateTests {

    private static final int Y = 120;
    private static final int LOW = 6;
    private static final int HIGH = 3;
    private static final int WIDE = 4;
    private static final Identifier LOCATION = id("azkaban_inmates");
    private static final Identifier MINISTRY = id("ministry");
    private static final AzkabanBlueprint.ChestRoom CHEST = new AzkabanBlueprint.ChestRoom("ritual", 2, -1);

    private InmateTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.addAlone("inmates_sit_in_their_cells",
                "azkaban: prisoners sit where the seed puts them, behind a shut door, are never saved, no Dementor feels them, "
                        + "nothing leads them out, and they are gone with the last visitor or the module",
                InmateTests::sitInTheirCells, 600);
        tests.addAlone("inmates_make_room_for_a_player",
                "azkaban: a sentenced player gets an empty cell while there is one, and a prisoner's when there is none",
                InmateTests::makeRoom, 600);
        tests.addAlone("inmates_petition",
                "azkaban: a petition a week goes to the Ministry; a true one pays a Galleon and empties the cell, a lie the errand",
                InmateTests::petition, 600);
        tests.addAlone("inmates_chocolate_and_whisper",
                "azkaban: the old prisoner tells one true thing a day for chocolate, and one for nothing to a prisoner near by",
                InmateTests::chocolate, 600);
        tests.addAlone("inmates_death_eater_grabs_and_betrays",
                "azkaban: the Death Eater grabs whoever comes too close, not while they talk and not twice at once, and gives "
                        + "every case away once",
                InmateTests::grabs, 900);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
    }

    // ---- the prison

    private static BlockPos feet(int cell) {
        return new BlockPos(cell * WIDE + 2, Y, 2);
    }

    private static BlockPos door(int cell) {
        return feet(cell).south(5);
    }

    private static BlockPos outside(int cell) {
        return feet(cell).south(7);
    }

    private static AzkabanSite prison(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        int cells = LOW + HIGH;
        WizardTestSupport.forceChunks(helper, new BlockPos(0, Y - 1, 0), new BlockPos(cells * WIDE, Y + 3, 60));
        for (int x = 0; x <= cells * WIDE; x++) {
            for (int z = 0; z <= 14; z++) {
                helper.setBlock(new BlockPos(x, Y - 1, z), Blocks.STONE);
                for (int up = 0; up < 3; up++) {
                    boolean wall = z <= 7 && (x % WIDE == 0 || z == 0);
                    helper.setBlock(new BlockPos(x, Y + up, z), wall ? Blocks.STONE : z == 7 ? Blocks.IRON_BARS : Blocks.AIR);
                }
            }
        }
        BlockState door = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH)
                .setValue(DoorBlock.OPEN, true);
        List<AzkabanSite.Cell> all = new ArrayList<>();
        for (int cell = 0; cell < cells; cell++) {
            helper.setBlock(door(cell), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            helper.setBlock(door(cell).above(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            all.add(AzkabanSite.cell(cell < LOW ? 2 : 7, helper.absolutePos(feet(cell)), helper.absolutePos(door(cell)),
                    helper.absolutePos(outside(cell)), false));
        }
        BlockPos origin = helper.absolutePos(feet(0)).offset(-AzkabanBlueprint.CENTER_X, 0, -AzkabanBlueprint.CENTER_Z);
        AzkabanSite site = new AzkabanSite(origin, all, origin.offset(26, -20, 100), List.of(CHEST));
        AzkabanSite.stage(server, site);
        InmatePeople.clear();
        AzkabanWorldData data = AzkabanWorldData.get(helper.getLevel());
        WizardTestSupport.atEnd(helper, () -> {
            InmatePeople.clear();
            AzkabanSite.stage(server, null);
            data.pardon(0, -5, Shifts.now(server) - 1000); // no such week: only the old ones go
        });
        WizardDuelTests.lease(helper, Module.AZKABAN, Module.SETTLEMENTS, Module.MINISTRY, Module.GRINGOTTS);
        return site;
    }

    private static ServerPlayer visitor(GameTestHelper helper, String name, BlockPos at) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, UUID.randomUUID(), GameType.SURVIVAL);
        WizardTestSupport.atEnd(helper, () -> {
            AzkabanWorldData.get(helper.getLevel()).freeCell(player.getUUID());
            WizardTestSupport.retire(helper, player);
        });
        player.setNoGravity(true);
        stand(helper, player, at);
        return player;
    }

    private static void stand(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        Vec3 pos = Vec3.atBottomCenterOf(helper.absolutePos(at));
        player.snapTo(pos.x, pos.y, pos.z, 0.0f, 0.0f);
    }

    private static void look(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        InmatePeople.look(server, Shifts.now(server));
    }

    private static int cellOf(GameTestHelper helper, AzkabanSite site, String role) {
        return InmatePeople.who(helper.getLevel().getServer(), site).entrySet().stream()
                .filter(entry -> entry.getValue().equals(role)).map(Map.Entry::getKey).findFirst().orElseThrow();
    }

    private static SettlementNpcEntity inmate(int cell) {
        return Objects.requireNonNull(InmatePeople.in(cell), "nobody in cell " + cell);
    }

    private static void ready(GameTestHelper helper) {
        WizardTestSupport.checkChunksTick(helper, new BlockPos(0, Y, 0), new BlockPos((LOW + HIGH) * WIDE, Y, 14));
    }

    private static boolean use(ServerPlayer player, Identifier location, String service) {
        return LocationProgression.useService(player, location, id(service)) == LocationProgression.Result.DONE;
    }

    private static InmateRecord record(ServerPlayer player) {
        return player.getData(ModAttachments.INMATES.get());
    }

    private static long knuts(ServerPlayer player) {
        return player.getData(ModAttachments.VAULT_DATA.get()).getTotalInKnuts();
    }

    // ---- scenarios

    private static void sitInTheirCells(GameTestHelper helper) {
        AzkabanSite site = prison(helper);
        ServerPlayer player = visitor(helper, "wandb-azk-visitor", new BlockPos(2, Y, 12));
        var level = helper.getLevel();
        helper.startSequence()
                .thenWaitUntil(() -> ready(helper))
                .thenExecute(() -> {
                    look(helper);
                    Map<Integer, String> who = InmatePeople.who(level.getServer(), site);
                    check(helper, who.size() == 3 && InmatePeople.people().size() == 3,
                            () -> "wanted " + who + ", there are " + InmatePeople.people());
                    who.forEach((number, role) -> {
                        SettlementNpcEntity npc = inmate(number);
                        check(helper, npc.roleId().equals("wizards_and_beasts:" + role) && site.cell(number).holds(npc),
                                () -> npc.roleId() + " at " + npc.position() + ", wanted " + role + " in " + number);
                        check(helper, !npc.shouldBeSaved() && !npc.canBeLeashed(), () -> role + " would be saved or led away");
                        check(helper, !DementorAura.canFeedOn(npc), () -> "a Dementor feels " + role);
                        check(helper, !level.getBlockState(helper.absolutePos(door(number))).getValue(DoorBlock.OPEN),
                                () -> "the drawing left the door open, and so it still is");
                        check(helper, !npc.hurtServer(level, level.damageSources().lava(), 4.0f), () -> "lava hurt " + role);
                        npc.hurtServer(level, level.damageSources().playerAttack(player), 4.0f);
                        check(helper, npc.isAlive() && npc.getHealth() == npc.getMaxHealth(), () -> role + " was hurt or is gone");
                        // The bars are what a player's hand meets.
                        BlockPos bars = helper.absolutePos(door(number).east());
                        stand(helper, player, outside(number));
                        check(helper, InmatePeople.behind(level, player, bars) == npc, () -> "nobody answers behind " + bars);
                        npc.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
                        LocationDefinition def = Objects.requireNonNull(Locations.open(LOCATION));
                        check(helper, LocationPresence.host(player, def) == npc, () -> role + " cannot be talked to from the gallery");
                        // An open door is no way out.
                        AzkabanSentences.setDoor(level, site.cell(number), true);
                    });
                    stand(helper, player, new BlockPos(2, Y, 12));
                    BlockPos empty = helper.absolutePos(door(java.util.stream.IntStream.range(0, LOW).filter(i -> !who.containsKey(i))
                            .findFirst().orElseThrow()).east());
                    check(helper, InmatePeople.behind(level, player, empty) == null, () -> "somebody answers from an empty cell");
                })
                .thenIdle(200)
                .thenExecute(() -> {
                    look(helper);
                    check(helper, InmatePeople.people().size() == 3, () -> "after ten seconds: " + InmatePeople.people());
                    InmatePeople.who(level.getServer(), site).forEach((number, role) -> {
                        check(helper, site.cell(number).holds(inmate(number)), () -> role + " walked out to " + inmate(number).position());
                        inmate(number).snapTo(Vec3.atBottomCenterOf(helper.absolutePos(outside(number))));
                    });
                    look(helper);
                    InmatePeople.who(level.getServer(), site).forEach((number, role) -> check(helper,
                            site.cell(number).holds(inmate(number)), () -> role + " could be carried out"));
                    List<SettlementNpcEntity> before = InmatePeople.people();
                    ModuleManager.overrideCached(Module.AZKABAN, at.koopro.wizardsandbeasts.module.ModuleState.DISABLED);
                    look(helper);
                    check(helper, before.stream().allMatch(SettlementNpcEntity::isRemoved) && InmatePeople.people().isEmpty(),
                            () -> "stayed with the module off");
                })
                .thenSucceed();
    }

    private static void makeRoom(GameTestHelper helper) {
        AzkabanSite site = prison(helper);
        ServerPlayer player = visitor(helper, "wandb-azk-newcomer", new BlockPos(2, Y, 50));
        MinecraftServer server = helper.getLevel().getServer();
        AzkabanWorldData data = AzkabanWorldData.get(helper.getLevel());
        List<UUID> others = new ArrayList<>();
        WizardTestSupport.atEnd(helper, () -> others.forEach(data::freeCell));
        helper.startSequence()
                .thenWaitUntil(() -> ready(helper))
                .thenExecute(() -> {
                    look(helper);
                    Set<Integer> held = InmatePeople.held(server, site);
                    check(helper, held.size() == 3, () -> "held: " + held);
                    Set<Integer> given = new HashSet<>();
                    for (int i = 0; i < 40; i++) {
                        check(helper, AzkabanSentences.begin(player, MagicalOffence.CRUCIO, 5000), () -> "not sentenced");
                        given.add(AzkabanSentences.state(player).cell());
                        AzkabanSentences.release(player, AzkabanSentences.Release.OVERTURNED);
                    }
                    check(helper, given.stream().noneMatch(held::contains), () -> "given " + given + ", held " + held);
                    check(helper, given.stream().allMatch(cell -> cell >= LOW), () -> "an Unforgivable on a lower gallery: " + given);
                    // Every other cell goes to somebody, the last ones too.
                    for (int cell = 0; cell < LOW + HIGH; cell++) {
                        if (!held.contains(cell)) {
                            UUID other = UUID.randomUUID();
                            others.add(other);
                            data.assignCell(other, cell);
                        }
                    }
                    AzkabanSentences.begin(player, MagicalOffence.CRUCIO, 5000);
                    int cell = AzkabanSentences.state(player).cell();
                    check(helper, held.contains(cell) && cell >= LOW, () -> "with every cell but " + held + " taken: " + cell);
                })
                .thenIdle(70)
                .thenExecute(() -> {
                    int cell = AzkabanSentences.state(player).cell();
                    player.tickCount = 20;
                    AzkabanSentences.tick(player);
                    check(helper, AzkabanSentences.state(player).phase() == PrisonerState.Phase.CELL, () -> "not in the cell");
                    look(helper);
                    check(helper, InmatePeople.in(cell) == null && InmatePeople.people().size() == 2,
                            () -> "shares the cell with " + InmatePeople.in(cell));
                    AzkabanSentences.release(player, AzkabanSentences.Release.OVERTURNED);
                    look(helper);
                    check(helper, InmatePeople.in(cell) != null, () -> "the cell stays empty after the player");
                })
                .thenSucceed();
    }

    private static void petition(GameTestHelper helper) {
        AzkabanSite site = prison(helper);
        ServerPlayer player = visitor(helper, "wandb-azk-courier", new BlockPos(2, Y, 12));
        MinecraftServer server = helper.getLevel().getServer();
        long seed = server.overworld().getSeed() ^ site.origin().asLong();
        // A pardon outlives the scenario: whichever inmate scenario came next found one of the three cells empty.
        WizardTestSupport.atEnd(helper, () -> AzkabanWorldData.get(server.overworld()).forgetPardons());
        helper.startSequence()
                .thenWaitUntil(() -> ready(helper))
                .thenExecute(() -> {
                    look(helper);
                    int cell = cellOf(helper, site, Inmates.NEW);
                    long week = Inmates.week(Shifts.now(server));
                    stand(helper, player, outside(cell));
                    check(helper, LocationProgression.openAtHost(player, inmate(cell)), () -> "no board");
                    check(helper, use(player, LOCATION, "petition") && !use(player, LOCATION, "petition"),
                            () -> "one petition a week: " + record(player));
                    check(helper, record(player).petition().equals(Optional.of(new InmateRecord.Petition(cell, week))),
                            () -> "carries " + record(player));

                    SettlementNpcEntity head = Objects.requireNonNull(SettlementNpcEntity.visitor(helper.getLevel(),
                            "wizards_and_beasts:ministry_law_head", helper.absolutePos(new BlockPos(20, Y, 12)), 0.0f, null));
                    helper.getLevel().addFreshEntity(head);
                    WizardTestSupport.atEnd(helper, head::discard);
                    stand(helper, player, new BlockPos(20, Y, 13));
                    check(helper, LocationProgression.openAtHost(player, head), () -> "the Head has no board");
                    pays(helper, player, Inmates.innocent(seed, cell, week));
                    check(helper, !use(player, MINISTRY, "prison_petition"), () -> "handed in twice");
                    // And one of each kind, whatever this week's was.
                    for (boolean innocent : new boolean[] {true, false}) {
                        long then = week;
                        while (Inmates.innocent(seed, cell, then) != innocent) {
                            then++;
                        }
                        player.setData(ModAttachments.INMATES.get(), record(player).carrying(new InmateRecord.Petition(cell, then)));
                        pays(helper, player, innocent);
                    }
                    // Let go, he is there until the shift ends, and then for the rest of the week he is not.
                    AzkabanWorldData data = AzkabanWorldData.get(helper.getLevel());
                    long first = (week + 1) * 14;
                    data.pardon(cell, week + 1, first + 3);
                    stand(helper, player, new BlockPos(2, Y, 50));
                    InmatePeople.look(server, first + 2);
                    check(helper, InmatePeople.in(cell) != null, () -> "gone a shift too soon");
                    InmatePeople.look(server, first + 3);
                    check(helper, InmatePeople.in(cell) == null && !InmatePeople.people().isEmpty(), () -> "innocent, and still inside");
                    InmatePeople.look(server, first + 14);
                    check(helper, InmatePeople.in(cell) != null, () -> "nobody new the week after");
                })
                .thenSucceed();
    }

    private static void pays(GameTestHelper helper, ServerPlayer player, boolean innocent) {
        long before = knuts(player);
        int conduct = MinistryRecords.get(player).conduct();
        check(helper, use(player, MINISTRY, "prison_petition"), () -> "not taken: " + record(player));
        long paid = knuts(player) - before;
        int thanked = MinistryRecords.get(player).conduct() - conduct;
        check(helper, paid == (innocent ? 493 : 87) && thanked == (innocent ? 1 : 0) && record(player).petition().isEmpty(),
                () -> (innocent ? "true" : "a lie") + " paid " + paid + " Knuts and " + thanked + " conduct");
    }

    private static void chocolate(GameTestHelper helper) {
        AzkabanSite site = prison(helper);
        ServerPlayer player = visitor(helper, "wandb-azk-chocolate", new BlockPos(2, Y, 12));
        helper.startSequence()
                .thenWaitUntil(() -> ready(helper))
                .thenExecute(() -> {
                    look(helper);
                    int cell = cellOf(helper, site, Inmates.OLD);
                    stand(helper, player, outside(cell));
                    check(helper, LocationProgression.openAtHost(player, inmate(cell)), () -> "no board");
                    check(helper, !use(player, LOCATION, "old_truth"), () -> "talks for nothing");
                    player.getInventory().add(new ItemStack(CanonItemRegistry.CHOCOLATE_BAR.get(), 3));
                    check(helper, use(player, LOCATION, "old_truth") && !use(player, LOCATION, "old_truth"), () -> "one a day");
                    check(helper, player.getInventory().countItem(CanonItemRegistry.CHOCOLATE_BAR.get()) == 2,
                            () -> "chocolate left: " + player.getInventory().countItem(CanonItemRegistry.CHOCOLATE_BAR.get()));
                    look(helper);
                    check(helper, !record(player).whispered(), () -> "whispers to a visitor");
                    // Sentenced, two cells on.
                    player.setData(ModAttachments.PRISONER_STATE.get(), PrisonerState.NONE.lockedUp(cell == 0 ? 1 : cell - 1,
                            MinistryTrace.now(helper.getLevel().getServer())));
                    stand(helper, player, feet(cell == 0 ? 1 : cell - 1));
                    look(helper);
                    check(helper, record(player).whispered(), () -> "says nothing to a prisoner in the next cell");
                    player.setData(ModAttachments.PRISONER_STATE.get(), PrisonerState.NONE);
                })
                .thenSucceed();
    }

    private static void grabs(GameTestHelper helper) {
        AzkabanSite site = prison(helper);
        ServerPlayer player = visitor(helper, "wandb-azk-daring", new BlockPos(2, Y, 12));
        MinecraftServer server = helper.getLevel().getServer();
        MinistryCaseData cases = MinistryCaseData.get(server);
        long number = cases.allocateId();
        WizardTestSupport.atEnd(helper, () -> cases.removeNpcCase(number));
        int[] cell = {0};
        helper.startSequence()
                .thenWaitUntil(() -> ready(helper))
                .thenExecute(() -> {
                    look(helper);
                    cell[0] = cellOf(helper, site, Inmates.MAD);
                    SettlementNpcEntity mad = inmate(cell[0]);
                    long now = MinistryTrace.now(server);
                    cases.putNpcCase(new NpcCase(number, id("test"), "crucio", LegalClass.UNFORGIVABLE,
                            helper.getLevel().dimension().identifier(), mad.blockPosition().east(300), true,
                            mad.blockPosition().east(330), now, now + 1000, Optional.empty(), 0L, Optional.empty(), false));
                    stand(helper, player, door(cell[0]).south());
                    mad.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(door(cell[0]).north())));
                    mad.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND);
                    look(helper);
                    check(helper, player.getHealth() == 20.0f, () -> "grabs a player who reads the board");
                    NpcTalk.ask(player, LOCATION, "friends");
                    check(helper, record(player).betrayed().contains(number), () -> "gives nobody away: " + record(player));
                    int told = record(player).betrayed().size();
                    for (int i = 0; i < 5; i++) {
                        NpcTalk.ask(player, LOCATION, "friends");
                    }
                    check(helper, record(player).betrayed().stream().filter(id -> id == number).count() == 1
                            && record(player).betrayed().size() >= told, () -> "told twice: " + record(player));
                    // A step to the side, and the board is long closed.
                    player.snapTo(player.getX() + 0.4, player.getY(), player.getZ() - 0.2);
                    look(helper);
                    check(helper, player.getHealth() == 19.0f && player.hasEffect(MobEffects.SLOWNESS),
                            () -> "did not grab: " + player.getHealth() + ", she is at " + mad.position() + ", they at " + player.position());
                    player.invulnerableTime = 0;
                    look(helper);
                    check(helper, player.getHealth() == 19.0f, () -> "grabs twice at once");
                    stand(helper, player, outside(cell[0]).south());
                })
                .thenIdle(210)
                .thenExecute(() -> {
                    float before = player.getHealth();
                    inmate(cell[0]).snapTo(Vec3.atBottomCenterOf(helper.absolutePos(door(cell[0]).north())));
                    stand(helper, player, outside(cell[0]).south(2));
                    look(helper);
                    check(helper, player.getHealth() == before, () -> "arms as long as the gallery is wide");
                    stand(helper, player, door(cell[0]).south());
                    player.invulnerableTime = 0;
                    look(helper);
                    check(helper, player.getHealth() == before - 1.0f, () -> "tired of it after once: " + player.getHealth());
                })
                .thenSucceed();
    }
}
