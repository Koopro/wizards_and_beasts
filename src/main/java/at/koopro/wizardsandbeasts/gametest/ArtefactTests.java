package at.koopro.wizardsandbeasts.gametest;

import at.koopro.wizardsandbeasts.entity.azkaban.DementorAura;
import at.koopro.wizardsandbeasts.item.hallow.ShadesOfTheDead;
import at.koopro.wizardsandbeasts.memory.MemoryEntry;
import at.koopro.wizardsandbeasts.memory.MemoryService;
import at.koopro.wizardsandbeasts.memory.MemoryType;
import at.koopro.wizardsandbeasts.memory.PensieveService;
import at.koopro.wizardsandbeasts.memory.PlayerMemoryData;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleTags;
import at.koopro.wizardsandbeasts.travel.portkey.PortkeyService;
import at.koopro.wizardsandbeasts.registry.CanonItemRegistry;
import at.koopro.wizardsandbeasts.registry.DarkArtefactItemRegistry;
import at.koopro.wizardsandbeasts.registry.ModAttachments;
import at.koopro.wizardsandbeasts.registry.ModDataComponents;
import at.koopro.wizardsandbeasts.registry.TrinketItemRegistry;
import at.koopro.wizardsandbeasts.artefact.diary.DiaryMemory;
import at.koopro.wizardsandbeasts.artefact.diary.DiaryService;
import at.koopro.wizardsandbeasts.artefact.diary.DiaryTalk;
import at.koopro.wizardsandbeasts.artefact.timeturner.TimeTurnerRules;
import at.koopro.wizardsandbeasts.corruption.DarkCorruptionService;
import at.koopro.wizardsandbeasts.artefact.timeturner.TimeTurnerService;
import at.koopro.wizardsandbeasts.artefact.timeturner.TimeTurnerTrail;
import at.koopro.wizardsandbeasts.equipment.EquipmentAPI;
import at.koopro.wizardsandbeasts.event.item.HorcruxBearerTickHandler;
import at.koopro.wizardsandbeasts.item.darkartefact.HorcruxDestruction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static at.koopro.wizardsandbeasts.gametest.WizardTestSupport.check;

/**
 * Iconic artefacts doing the one thing each is for (documentation/status/MAGICAL_ARTEFACT_STATUS.md): the Time-Turner takes
 * its wearer back and leaves the world's clock alone, a Portkey carries everyone holding on and is spent, the
 * Resurrection Stone's shades keep Dementors from feeling you, and non-Dark artefacts are no longer Dark Arts.
 */
public final class ArtefactTests {

    private ArtefactTests() {}

    static void contribute(WizardTestSupport.Registrar tests) {
        tests.add("artefact_time_turner_takes_the_wearer_back",
                "artefact: a Time-Turner takes its wearer back to where they stood an hour ago, leaves the world's "
                        + "clock alone, spends the hours it went through, and forgets them when set aside",
                ArtefactTests::timeTurnerTakesTheWearerBack);
        tests.add("artefact_portkey_boot_takes_its_toucher_to_the_leaky_cauldron",
                "artefact: Stoatshead Hill's boot carries whoever touches it to the Leaky Cauldron and leaves the hill",
                ArtefactTests::portkeyBootGoesToTheLeakyCauldron);
        tests.add("artefact_portkey_carries_everyone_holding_on",
                "artefact: a Portkey carries its holder and whoever is touching them to where it was set, then is spent",
                ArtefactTests::portkeyCarriesEveryone);
        tests.add("artefact_resurrection_stone_shades_keep_dementors_off",
                "artefact: three turns of the Resurrection Stone call shades no Dementor can feel past; they leave "
                        + "when the Stone does",
                ArtefactTests::shadesKeepDementorsOff);
        tests.add("artefact_worn_horcrux_weighs_on_its_bearer",
                "artefact: Slytherin's Locket worn round the neck wears its bearer's mind down; a destroyed one does not",
                ArtefactTests::wornHorcruxWeighsOnItsBearer);
        tests.add("artefact_non_dark_artefacts_are_not_dark_arts",
                "artefact: the Pensieve, Two-Way Mirror, beaded bag and Foe-Glass are artefacts, not Dark artefacts",
                ArtefactTests::nonDarkArtefactsAreNotDarkArts);
        tests.add("artefact_pensieve_takes_pain_and_fills_vials",
                "artefact: a painful memory left in the Pensieve stops weighing on the Patronus and can be taken back, "
                        + "one happy memory counts twice, nothing happens without a Pensieve, and a memory vial "
                        + "carries a memory to a friend, who can look at it but gains nothing from it",
                ArtefactTests::pensieveTakesPainAndFillsVials);
        tests.add("artefact_riddles_diary_listens",
                "artefact: Riddle's diary keeps the writer's name and what they asked, refuses the way to the Chamber to "
                        + "someone it hardly knows at no extra price, and starts from nothing for another hand",
                ArtefactTests::riddlesDiaryListens);
    }

    private static void riddlesDiaryListens(GameTestHelper helper) {
        ServerPlayer writer = player(helper, "DiaryWriter", GameType.SURVIVAL);
        ServerPlayer other = player(helper, "DiaryOther", GameType.SURVIVAL);
        try {
            ItemStack diary = new ItemStack(DarkArtefactItemRegistry.RIDDLES_DIARY.get());
            writer.setItemInHand(InteractionHand.MAIN_HAND, diary);
            DiaryService.onWrite(writer, "My name is Ginny.");
            float oneLine = DarkCorruptionService.get(writer);
            check(helper, oneLine > 0f, () -> "writing cost nothing");
            DiaryService.onWrite(writer, "What is the Chamber of Secrets?");
            DiaryService.onWrite(writer, "Where is it?");
            DiaryMemory memory = diary.getOrDefault(ModDataComponents.DIARY_MEMORY.get(), DiaryMemory.NOBODY);
            check(helper, memory.name().equals("Ginny") && memory.lines() == 3, () -> "he remembers " + memory);
            check(helper, memory.last() == DiaryTalk.Topic.CHAMBER_WHERE && memory.knows(DiaryTalk.Topic.CHAMBER)
                    && !memory.knows(DiaryTalk.Topic.CHAMBER_WHERE), () -> "he remembers the talk wrongly: " + memory);
            check(helper, Math.abs(DarkCorruptionService.get(writer) - 3 * oneLine) < 0.01f,
                    () -> "a refusal was charged for: " + DarkCorruptionService.get(writer));

            writer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            other.setItemInHand(InteractionHand.MAIN_HAND, diary);
            DiaryService.onWrite(other, "It rained.");
            DiaryMemory theirs = diary.getOrDefault(ModDataComponents.DIARY_MEMORY.get(), DiaryMemory.NOBODY);
            check(helper, theirs.name().isEmpty() && theirs.topics().isEmpty() && theirs.lines() == 1,
                    () -> "he took one writer for another: " + theirs);
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, writer);
            WizardTestSupport.retire(helper, other);
        }
    }

    private static void pensieveTakesPainAndFillsVials(GameTestHelper helper) {
        ServerPlayer owner = player(helper, "PensieveOwner", GameType.SURVIVAL);
        ServerPlayer friend = player(helper, "PensieveFriend", GameType.SURVIVAL);
        try {
            MemoryService.tryFormMemory(owner, MemoryType.HAPPY, 0.5f, "sorted", 0L);
            MemoryService.tryFormMemory(owner, MemoryType.PAINFUL, 0.5f, "dementor", 0L);
            PlayerMemoryData data = owner.getData(ModAttachments.MEMORIES.get());
            MemoryEntry happy = only(data, MemoryType.HAPPY);
            MemoryEntry painful = only(data, MemoryType.PAINFUL);
            check(helper, !happy.place().isEmpty() && happy.dayTime() >= 0, () -> "no place or time kept: " + happy);
            check(helper, happy.witnesses().contains("PensieveFriend"), () -> "nobody seen: " + happy.witnesses());

            check(helper, !PensieveService.act(owner, PensieveService.Action.LEAVE_IN_BASIN, painful.key()),
                    () -> "left a memory in a Pensieve nobody carries");
            owner.getInventory().add(new ItemStack(TrinketItemRegistry.PENSIEVE.get()));
            check(helper, PensieveService.act(owner, PensieveService.Action.LEAVE_IN_BASIN, painful.key())
                    && MemoryService.patronusMemoryPenalty(owner) == 0f, () -> "pain in the basin still weighs");
            check(helper, PensieveService.act(owner, PensieveService.Action.TAKE_BACK, painful.key())
                    && MemoryService.patronusMemoryPenalty(owner) > 0f, () -> "pain taken back weighs nothing");

            float plain = MemoryService.patronusMemoryBonus(owner);
            check(helper, PensieveService.act(owner, PensieveService.Action.PATRONUS, happy.key())
                    && Math.abs(MemoryService.patronusMemoryBonus(owner) - 2 * plain) < 1e-4,
                    () -> "the Patronus memory does not count twice");
            check(helper, !PensieveService.act(owner, PensieveService.Action.PATRONUS, painful.key()),
                    () -> "a painful memory was taken for the Patronus");

            check(helper, !PensieveService.act(owner, PensieveService.Action.FILL_VIAL, happy.key()),
                    () -> "filled a vial that is not there");
            owner.getInventory().add(new ItemStack(CanonItemRegistry.MEMORY_VIAL.get(), 2));
            check(helper, PensieveService.act(owner, PensieveService.Action.FILL_VIAL, happy.key())
                    && PensieveService.emptyVials(owner) == 1, () -> "the vial was not filled");
            MemoryEntry carried = null;
            for (int i = 0; i < owner.getInventory().getContainerSize(); i++) {
                ItemStack stack = owner.getInventory().getItem(i);
                if (stack.has(ModDataComponents.VIAL_MEMORY.get())) {
                    carried = stack.get(ModDataComponents.VIAL_MEMORY.get());
                }
            }
            MemoryEntry gift = carried;
            check(helper, gift != null && gift.from().equals("PensieveOwner"), () -> "the vial holds " + gift);
            check(helper, !PensieveService.pourIn(owner, gift), () -> "the owner got their own memory twice");
            float before = MemoryService.patronusMemoryBonus(friend);
            check(helper, PensieveService.pourIn(friend, gift) && !PensieveService.pourIn(friend, gift),
                    () -> "the friend should get the memory exactly once");
            check(helper, MemoryService.patronusMemoryBonus(friend) == before,
                    () -> "a borrowed memory feeds the friend's Patronus");
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, owner);
            WizardTestSupport.retire(helper, friend);
        }
    }

    private static MemoryEntry only(PlayerMemoryData data, MemoryType type) {
        return data.memories().stream().filter(m -> m.type() == type).findFirst().orElseThrow();
    }

    private static void timeTurnerTakesTheWearerBack(GameTestHelper helper) {
        ServerPlayer wearer = player(helper, "TimeTurnerWearer", GameType.SURVIVAL);
        try {
            ServerLevel level = helper.getLevel();
            wearer.getInventory().add(new ItemStack(TrinketItemRegistry.TIME_TURNER.get()));
            long now = level.getGameTime();
            long dayTime = level.getDayTime();
            Vec3 then = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(3, 1, 0)));
            TimeTurnerTrail trail = wearer.getData(ModAttachments.TIME_TURNER_TRAIL.get());
            trail.record(new TimeTurnerRules.Moment(now - TimeTurnerRules.TICKS_PER_TURN,
                    level.dimension().identifier().toString(), then.x, then.y, then.z));

            check(helper, TimeTurnerService.turnBack(wearer, 2) == TimeTurnerService.Result.NOT_LONG_ENOUGH,
                    () -> "two hours back through one hour of trail");
            TimeTurnerService.Result result = TimeTurnerService.turnBack(wearer, 1);
            check(helper, result == TimeTurnerService.Result.BACK, () -> "one turn did not go back: " + result);
            check(helper, wearer.position().distanceTo(then) < 0.01,
                    () -> "the wearer is at " + wearer.position() + ", not where they stood: " + then);
            check(helper, level.getDayTime() == dayTime,
                    () -> "the world's clock moved: " + dayTime + " -> " + level.getDayTime());
            check(helper, TimeTurnerService.turnBack(wearer, 1) == TimeTurnerService.Result.NOT_LONG_ENOUGH,
                    () -> "the same hour was relived twice");

            trail.record(new TimeTurnerRules.Moment(now, level.dimension().identifier().toString(),
                    then.x, then.y, then.z));
            wearer.getInventory().clearContent();
            TimeTurnerService.record(wearer);
            check(helper, trail.isEmpty(), () -> "the trail outlived the Time-Turner being set aside");
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, wearer);
        }
    }

    private static void portkeyCarriesEveryone(GameTestHelper helper) {
        ServerPlayer holder = player(helper, "PortkeyHolder", GameType.SURVIVAL);
        ServerPlayer friend = player(helper, "PortkeyFriend", GameType.SURVIVAL);
        ServerPlayer stranger = player(helper, "PortkeyStranger", GameType.SURVIVAL);
        try {
            BlockPos origin = helper.absolutePos(BlockPos.ZERO);
            friend.teleportTo(origin.getX() + 1.2, origin.getY() + 1, origin.getZ() + 0.5);
            stranger.teleportTo(origin.getX() + 6.5, origin.getY() + 1, origin.getZ() + 0.5);
            BlockPos set = helper.absolutePos(new BlockPos(4, 1, 5));
            ItemStack portkey = new ItemStack(TrinketItemRegistry.PORTKEY.get());
            PortkeyService.set(portkey, helper.getLevel(), set);
            holder.setItemInHand(InteractionHand.MAIN_HAND, portkey);

            PortkeyService.Result result = PortkeyService.travel(holder, holder.getMainHandItem());
            check(helper, result == PortkeyService.Result.TRAVELLED, () -> "the Portkey did not go: " + result);
            Vec3 arrival = Vec3.atBottomCenterOf(set.above());
            check(helper, holder.position().distanceTo(arrival) < 0.01, () -> "the holder did not arrive");
            check(helper, friend.position().distanceTo(arrival) < 0.01, () -> "the one holding on was left behind");
            check(helper, stranger.position().distanceTo(arrival) > 3.0, () -> "someone not touching it was taken");
            check(helper, holder.getMainHandItem().isEmpty(), () -> "the Portkey was not spent by its journey");
            helper.succeed();
        } finally {
            WizardTestSupport.retire(helper, holder);
            WizardTestSupport.retire(helper, friend);
            WizardTestSupport.retire(helper, stranger);
        }
    }

    /**
     * The boot, touched. Where the world has a Leaky Cauldron the toucher lands beside it and the boot leaves the hill
     * (checked on real terrain by the settlement probe's {@code places} mode: the GameTest world is flat and has no
     * structure placements); where it has none, as here, nothing happens and the boot stays for a world that does.
     */
    private static void portkeyBootGoesToTheLeakyCauldron(GameTestHelper helper) {
        ServerPlayer walker = player(helper, "BootToucher", GameType.SURVIVAL);
        Runnable artefacts = WizardTestSupport.leaseModule(Module.ARTEFACTS);
        try {
            var level = helper.getLevel();
            BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
            var display = net.minecraft.world.entity.EntityType.ITEM_DISPLAY.create(level,
                    net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            var touch = net.minecraft.world.entity.EntityType.INTERACTION.create(level,
                    net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            for (var part : java.util.List.of(display, touch)) {
                part.snapTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5, 0f, 0f);
                part.addTag(at.koopro.wizardsandbeasts.travel.portkey.PortkeyBoot.TAG);
                level.addFreshEntity(part);
            }
            walker.teleportTo(origin.getX() + 1.5, origin.getY(), origin.getZ() + 0.5);
            Vec3 before = walker.position();
            BlockPos expected = PortkeyService.resolveLandmark(level, at.koopro.wizardsandbeasts.travel.portkey.PortkeyBoot.LANDMARK);

            walker.interactOn(touch, InteractionHand.MAIN_HAND);
            if (expected != null) {
                Vec3 arrival = Vec3.atBottomCenterOf(expected.above());
                check(helper, walker.position().distanceTo(arrival) < 0.01,
                        () -> "the toucher is at " + walker.position() + ", not by the Leaky Cauldron at " + arrival);
                check(helper, display.isRemoved() && touch.isRemoved(), () -> "the boot stayed on the hill");
            } else {
                check(helper, walker.position().distanceTo(before) < 0.01, () -> "the boot went nowhere and took them");
                check(helper, !display.isRemoved() && !touch.isRemoved(), () -> "the boot was spent on no journey");
                display.discard();
                touch.discard();
            }
            helper.succeed();
        } finally {
            artefacts.run();
            WizardTestSupport.retire(helper, walker);
        }
    }

    private static void shadesKeepDementorsOff(GameTestHelper helper) {
        ServerPlayer mourner = player(helper, "StoneTurner", GameType.SURVIVAL);
        Runnable darkArts = WizardTestSupport.leaseModule(Module.DARK_ARTS); // the Stone is a Dark artefact, shipped off
        try {
            check(helper, DementorAura.canFeedOn(mourner), () -> "setup: a Dementor could not feel a survival player");
            mourner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DarkArtefactItemRegistry.RESURRECTION_STONE.get()));
            for (int turn = 0; turn < 3; turn++) {
                DarkArtefactItemRegistry.RESURRECTION_STONE.get().use(helper.getLevel(), mourner, InteractionHand.MAIN_HAND);
            }
            check(helper, ShadesOfTheDead.walkWith(mourner), () -> "three turns did not call the shades");
            check(helper, !DementorAura.canFeedOn(mourner), () -> "a Dementor could still feel someone walking with the dead");

            mourner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            ShadesOfTheDead.update(mourner);
            check(helper, !ShadesOfTheDead.walkWith(mourner), () -> "the shades stayed after the Stone was let go");
            check(helper, DementorAura.canFeedOn(mourner), () -> "the cold did not return with the shades gone");
            helper.succeed();
        } finally {
            darkArts.run();
            WizardTestSupport.retire(helper, mourner);
        }
    }

    /** Worn, not held (both hands stay empty): in canon the locket works on whoever has it round the neck. */
    private static void wornHorcruxWeighsOnItsBearer(GameTestHelper helper) {
        ServerPlayer bearer = player(helper, "LocketBearer", GameType.SURVIVAL);
        Runnable darkArts = WizardTestSupport.leaseModule(Module.DARK_ARTS);
        try {
            ItemStack locket = new ItemStack(DarkArtefactItemRegistry.SLYTHERINS_LOCKET.get());
            check(helper, HorcruxDestruction.isIntact(locket), () -> "setup: a new locket holds no soul");
            check(helper, EquipmentAPI.tryEquip(bearer, locket), () -> "the locket could not be worn");
            check(helper, mindAfterOneDrain(bearer) < FULL_MIND, () -> "an intact locket round the neck did not weigh on its bearer");

            ItemStack worn = EquipmentAPI.findWorn(bearer, stack -> stack.is(DarkArtefactItemRegistry.SLYTHERINS_LOCKET.get()));
            check(helper, !worn.isEmpty(), () -> "setup: the locket is no longer worn");
            worn.set(ModDataComponents.SOUL_FRAGMENT_INTACT.get(), false);
            check(helper, !HorcruxDestruction.isIntact(EquipmentAPI.findWorn(bearer,
                            stack -> stack.is(DarkArtefactItemRegistry.SLYTHERINS_LOCKET.get()))),
                    () -> "setup: the worn locket is still intact");
            float mind = mindAfterOneDrain(bearer);
            check(helper, mind == FULL_MIND, () -> "a destroyed locket still weighed on its bearer: " + mind);
            helper.succeed();
        } finally {
            darkArts.run();
            WizardTestSupport.retire(helper, bearer);
        }
    }

    private static final float FULL_MIND = 100.0F;

    /** The bearer's mental stability after the handler's next drain, from a full mind. */
    private static float mindAfterOneDrain(ServerPlayer bearer) {
        bearer.setData(ModAttachments.MENTAL_STABILITY.get(), FULL_MIND);
        bearer.tickCount = 40; // the handler's drain interval
        HorcruxBearerTickHandler.onPlayerTick(new PlayerTickEvent.Post(bearer));
        return bearer.getData(ModAttachments.MENTAL_STABILITY.get());
    }

    private static void nonDarkArtefactsAreNotDarkArts(GameTestHelper helper) {
        for (var item : java.util.List.of(TrinketItemRegistry.PENSIEVE.get(), TrinketItemRegistry.TWO_WAY_MIRROR.get(),
                TrinketItemRegistry.HERMIONES_BEADED_BAG.get(), TrinketItemRegistry.FOE_GLASS.get())) {
            ItemStack stack = new ItemStack(item);
            check(helper, stack.is(ModuleTags.items(Module.ARTEFACTS)) && !stack.is(ModuleTags.items(Module.DARK_ARTS)),
                    () -> item + " is still filed under the Dark Arts");
        }
        check(helper, new ItemStack(TrinketItemRegistry.HAND_OF_GLORY.get()).is(ModuleTags.items(Module.DARK_ARTS)),
                () -> "the Hand of Glory stopped being a Dark artefact");
        helper.succeed();
    }

    private static ServerPlayer player(GameTestHelper helper, String name, GameType mode) {
        ServerPlayer player = WizardTestSupport.placeMockPlayer(helper, name, mode);
        WizardTestSupport.parkAtOrigin(helper, player);
        return player;
    }
}
