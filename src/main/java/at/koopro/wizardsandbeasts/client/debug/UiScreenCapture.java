package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.client.ability.wheel.AbilityWheelScreen;
import at.koopro.wizardsandbeasts.client.admin.AdminClientRequests;
import at.koopro.wizardsandbeasts.client.bestiary.gui.BestiaryScreen;
import at.koopro.wizardsandbeasts.client.gui.character.CharacterSheetScreen;
import at.koopro.wizardsandbeasts.client.ministry.gui.MinistryLicenceScreen;
import at.koopro.wizardsandbeasts.client.education.gui.OWLExamScreen;
import at.koopro.wizardsandbeasts.client.education.gui.OWLResultsReadOnlyScreen;
import at.koopro.wizardsandbeasts.client.career.gui.ProfessionSelectionScreen;
import at.koopro.wizardsandbeasts.client.skill.gui.SkillTreeScreen;
import at.koopro.wizardsandbeasts.client.spell.gui.SpellMenuScreen;
import at.koopro.wizardsandbeasts.education.exam.OWLGrade;
import at.koopro.wizardsandbeasts.education.exam.OWLSubject;
import at.koopro.wizardsandbeasts.wand.ollivander.OllivanderInteractHandler;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Photographs the player-facing screens through a real client, at the GUI scales players actually use,
 * so the shared UI language is judged by looking at every screen side by side.
 *
 * <p>Development only, and inert unless {@code WB_UI_CAPTURE} names an output folder under
 * {@code screenshots/}. {@code WB_UI_CAPTURE_WORLD} names the save to open (a disposable copy: the
 * wandmaker's bench is placed into it). The window is 1920x1080 and every screen is shot at GUI scale 3
 * and at 4 -- the scale vanilla's "Auto" picks at 1080p, and so the tightest a player normally sees. A
 * screen opened through a menu (the bench, Ollivander's trial) is opened the way the server opens it;
 * the rest are opened on the client as their keybinds do. {@code WB_UI_CAPTURE_ONLY} (comma-separated
 * names) narrows the run. The client quits after the last shot.
 *
 * <p>Scaling sweeps: {@code WB_UI_CAPTURE_SCALES} (comma-separated, default {@code 3,4}) picks the GUI
 * scales, and {@code WB_UI_CAPTURE_WINDOW} ({@code WIDTHxHEIGHT}, default {@code 1920x1080}) the window --
 * e.g. {@code 2560x1080} for ultrawide or {@code 1280x720} for a small screen. When a window is named,
 * the files carry it ({@code spell_wheel__1280x720__s3.png}) so sweeps can share one folder.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class UiScreenCapture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int LOAD_TICKS = 100;
    private static final int SETTLE_TICKS = 25;
    private static final String OUT = FMLEnvironment.isProduction() ? null : System.getenv("WB_UI_CAPTURE");
    private static final int[] SCALES = parseScales(System.getenv("WB_UI_CAPTURE_SCALES"));
    private static final String WINDOW = System.getenv("WB_UI_CAPTURE_WINDOW");
    private static final int WINDOW_W = windowSide(WINDOW, 0, 1920);
    private static final int WINDOW_H = windowSide(WINDOW, 1, 1080);

    /** One screen: its file name, and how to open it (on the client, or on the server for its player). */
    private record Step(String name, Runnable client, Consumer<ServerPlayer> server) {
        static Step client(String name, Runnable open) {
            return new Step(name, open, null);
        }

        static Step server(String name, Consumer<ServerPlayer> open) {
            return new Step(name, null, open);
        }
    }

    private static List<Step> steps = List.of();
    private static boolean opened;
    private static boolean running;
    private static int index = -1;
    private static int scale;
    private static int wait;
    private static boolean captureThisFrame;

    private UiScreenCapture() {}

    private static int[] parseScales(String spec) {
        if (spec == null || spec.isBlank()) {
            return new int[] {3, 4};
        }
        return java.util.Arrays.stream(spec.split(",")).map(String::trim).filter(t -> !t.isEmpty())
                .mapToInt(Integer::parseInt).toArray();
    }

    private static int windowSide(String spec, int index, int fallback) {
        if (spec == null || !spec.matches("\\d+x\\d+")) {
            return fallback;
        }
        return Integer.parseInt(spec.split("x")[index]);
    }

    /**
     * The loadout screen with something on it: up to seven spells of every category taught (placeholder
     * spells included, so their state is in the shot), two sockets bound, and a spell picked so the
     * details card is filled. The capture world is a disposable copy.
     */
    private static void openSpellLoadout(ServerPlayer player) {
        var data = player.getData(at.koopro.wizardsandbeasts.registry.ModAttachments.SPELL_DATA.get());
        Map<at.koopro.wizardsandbeasts.spell.core.SpellCategory, Integer> taught =
                new EnumMap<>(at.koopro.wizardsandbeasts.spell.core.SpellCategory.class);
        String first = null;
        String second = null;
        for (var spell : at.koopro.wizardsandbeasts.spell.core.Spells.all()) {
            int n = taught.merge(spell.getCategory(), 1, Integer::sum);
            if (n > 7) {
                continue;
            }
            data.learnSpell(spell.getId());
            if (spell.isImplemented()) {
                if (first == null) {
                    first = spell.getId();
                } else if (second == null && !spell.getCategory().equals(
                        at.koopro.wizardsandbeasts.spell.core.Spells.byId(first).getCategory())) {
                    second = spell.getId();
                }
            }
        }
        data.setLoadoutSpell(0, first);
        data.setLoadoutSpell(1, second);
        at.koopro.wizardsandbeasts.network.spell.SpellDataSyncS2CPayload.syncToPlayer(player);
        String pick = second;
        Minecraft.getInstance().execute(() -> open(new SpellMenuScreen(pick)));
    }

    /** Sixteen memorised places, the most a seasoned Apparator keeps: enough to make the list scroll. */
    /** The diary mid-conversation: four lines of yours sinking, each with his answer beside it. */
    private static void openFilledDiary() {
        open(new at.koopro.wizardsandbeasts.client.trinket.gui.DiaryWriteScreen());
        String key = "diary.wizards_and_beasts.";
        diaryLine("My name is Alex.", net.minecraft.network.chat.Component.translatable(key + "name", "Alex"), 0);
        diaryLine("Steve gave it to me. Who are you?",
                net.minecraft.network.chat.Component.translatable(key + "person.1", "Steve", "Alex"), 1);
        diaryLine("What do you know about the Chamber?",
                net.minecraft.network.chat.Component.translatable(key + "chamber", "Alex"), 2);
        diaryLine("Where is it?", net.minecraft.network.chat.Component.translatable(key + "chamber_where.below",
                net.minecraft.network.chat.Component.translatable(key + "way.n")), 3);
    }

    private static void diaryLine(String written, net.minecraft.network.chat.Component answer, int tier) {
        at.koopro.wizardsandbeasts.client.trinket.gui.DiaryWriteScreen.writeForPreview(written);
        at.koopro.wizardsandbeasts.client.trinket.gui.DiaryWriteScreen.appendReply(answer, tier);
    }

    /** Two people talking through a mirror. */
    private static void openMirror() {
        open(new at.koopro.wizardsandbeasts.client.trinket.gui.MirrorViewScreen(
                Minecraft.getInstance().player.getUUID(), Minecraft.getInstance().player.getName().getString()));
        at.koopro.wizardsandbeasts.client.trinket.gui.MirrorViewScreen.hear("Where are you?", true);
        at.koopro.wizardsandbeasts.client.trinket.gui.MirrorViewScreen.hear("Hogsmeade. There is a troll.", false);
        at.koopro.wizardsandbeasts.client.trinket.gui.MirrorViewScreen.hear(
                "Stay in the Three Broomsticks. I am on my way.", true);
    }

    private static void openApparition() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        List<at.koopro.wizardsandbeasts.apparition.ApparitionPoint> points = new java.util.ArrayList<>();
        String[] names = {"Home", "Diagon Alley gate", "Hogsmeade, the Three Broomsticks", "Ottery St Catchpole",
                "Mine", "Forest edge", "Lake", "Ministry visitors' entrance", "Shell Cottage", "Godric's Hollow",
                "Spinner's End", "The Burrow", "Little Hangleton", "Tower", "Camp", "Mountain pass"};
        for (int i = 0; i < names.length; i++) {
            var dimension = i == 6 ? net.minecraft.world.level.Level.NETHER : mc.level.dimension();
            points.add(new at.koopro.wizardsandbeasts.apparition.ApparitionPoint(names[i], dimension,
                    mc.player.position().add(40 * i, 0, -25 * i), 0f));
        }
        at.koopro.wizardsandbeasts.client.apparition.state.ClientApparitionPointsState.accept(points);
        open(new at.koopro.wizardsandbeasts.client.apparition.gui.ApparitionSelectorScreen(
                List.of("encumbered", "famished", "unlicensed"), -1));
    }

    private static List<Step> plan() {
        Map<OWLSubject, OWLGrade> grades = new EnumMap<>(OWLSubject.class);
        OWLGrade[] spread = OWLGrade.values();
        int i = 0;
        for (OWLSubject subject : OWLSubject.values()) {
            grades.put(subject, spread[i++ % spread.length]);
        }
        List<Step> all = new java.util.ArrayList<>(List.of(
                Step.client("character_sheet", () -> open(new CharacterSheetScreen())),
                Step.client("skill_web", () -> open(new SkillTreeScreen())),
                Step.client("spell_menu", () -> open(new SpellMenuScreen())),
                Step.server("spell_menu_loadout", UiScreenCapture::openSpellLoadout),
                Step.client("heritage_gate", () -> open(new at.koopro.wizardsandbeasts.client.heritage.gui.HeritageSelectionScreen())),
                Step.client("heritage_gate_unfolded", UiScreenCapture::openHeritageUnfolded),
                Step.client("heritage_confirm", UiScreenCapture::openHeritageConfirm),
                Step.client("ability_wheel", () -> open(new AbilityWheelScreen())),
                Step.client("bestiary", () -> open(new BestiaryScreen())),
                Step.server("bestiary_group", player -> {
                    Identifier niffler = Identifier.fromNamespaceAndPath("wizards_and_beasts", "niffler");
                    at.koopro.wizardsandbeasts.bestiary.BestiaryDataHelper.forceSetTier(player, niffler,
                            at.koopro.wizardsandbeasts.bestiary.DiscoveryTier.ENCOUNTERED);
                    Minecraft.getInstance().execute(() -> open(BestiaryScreen.openGroup(
                            at.koopro.wizardsandbeasts.bestiary.BestiaryGroup.SMALL)));
                }),
                Step.client("bestiary_entry", () -> open(BestiaryScreen.openAt(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("wizards_and_beasts", "niffler")))),
                Step.client("bestiary_entry_unknown", () -> open(BestiaryScreen.openAt(
                        Identifier.fromNamespaceAndPath("wizards_and_beasts", "hungarian_horntail")))),
                Step.server("bestiary_entry_dragon", player -> {
                    Identifier dragon = Identifier.fromNamespaceAndPath("wizards_and_beasts", "hungarian_horntail");
                    at.koopro.wizardsandbeasts.bestiary.BestiaryDataHelper.forceSetTier(player, dragon,
                            at.koopro.wizardsandbeasts.bestiary.DiscoveryTier.ENCOUNTERED);
                    Minecraft.getInstance().execute(() -> open(BestiaryScreen.openAt(dragon)));
                }),
                Step.client("handbook", () -> open(new at.koopro.wizardsandbeasts.client.handbook.HandbookScreen())),
                Step.client("handbook_part", () -> open(at.koopro.wizardsandbeasts.client.handbook.HandbookScreen.openPart(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("wizards_and_beasts", "wands"), false))),
                Step.client("handbook_map", () -> open(at.koopro.wizardsandbeasts.client.handbook.HandbookScreen.openPart(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("wizards_and_beasts", "wands"), true))),
                Step.client("handbook_entry", () -> open(at.koopro.wizardsandbeasts.client.handbook.HandbookScreen.openAt(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("wizards_and_beasts", "wands/bench"), 0, 0))),
                Step.client("handbook_last_read", () -> open(new at.koopro.wizardsandbeasts.client.handbook.HandbookScreen())),
                Step.client("handbook_spotlight", () -> open(at.koopro.wizardsandbeasts.client.handbook.HandbookScreen.openAt(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("wizards_and_beasts", "travel/floo_travel"), 0, 0))),
                Step.client("handbook_floo_build_mid", () -> open(at.koopro.wizardsandbeasts.client.handbook.HandbookScreen.openAt(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("wizards_and_beasts", "travel/floo_hearths"), 0, 2))),
                Step.client("handbook_floo_build_full", () -> open(at.koopro.wizardsandbeasts.client.handbook.HandbookScreen.openAt(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("wizards_and_beasts", "travel/floo_hearths"), 0, 99))),
                Step.client("owl_exam", () -> open(new OWLExamScreen())),
                Step.client("education_tab", () -> open(CharacterSheetScreen.onEducationTab())),
                Step.client("owl_sitting", UiScreenCapture::openSitting),
                Step.client("owl_results", () -> open(new OWLResultsReadOnlyScreen(grades, null))),
                Step.client("owl_profession", () -> open(new ProfessionSelectionScreen(grades))),
                Step.client("ministry_licence", () -> open(new MinistryLicenceScreen(false))),
                Step.client("ministry_telephone", () -> open(new at.koopro.wizardsandbeasts.client.ministry.gui.TelephoneScreen(
                        Minecraft.getInstance().player.blockPosition()))),
                Step.client("ministry_lift", () -> open(new at.koopro.wizardsandbeasts.client.ministry.gui.LiftScreen())),
                Step.client("ministry_licence_issued", UiScreenCapture::openIssuedLicence),
                Step.server("wandmakers_bench", UiScreenCapture::openBench),
                Step.server("wandmakers_bench_loaded", UiScreenCapture::openBenchLoaded),
                Step.server("wand_refine", UiScreenCapture::openRefine),
                Step.server("wand_restyle", p -> openRestyle(p, false, false)),
                Step.server("wand_restyle_holly", p -> openRestyle(p, true, false)),
                Step.server("wand_restyle_styled", p -> openRestyle(p, true, true)),
                Step.server("wand_restyle_pale", UiScreenCapture::openRestylePale),
                Step.server("wand_restyle_turned", p -> openRestyle(p, true, true)),
                Step.server("hermiones_bag", UiScreenCapture::openHermionesBag),
                Step.server("niffler_pouch", UiScreenCapture::openNifflerPouch),
                Step.client("gringotts", () -> open(new at.koopro.wizardsandbeasts.client.currency.gui.GringottsScreen())),
                Step.server("gringotts_filled", UiScreenCapture::openGringottsFilled),
                Step.server("gringotts_statement_data", UiScreenCapture::bookStatement),
                Step.client("gringotts_statement", () -> open(new at.koopro.wizardsandbeasts.client.currency.gui.BankStatementScreen(
                        new at.koopro.wizardsandbeasts.client.currency.gui.GringottsScreen()))),
                Step.client("floo_network", () -> open(new at.koopro.wizardsandbeasts.client.floo.gui.FlooNetworkScreen(
                        // One row per shelf: public landmarks, the player's own hearth, a friend's private one they
                        // have visited, and a sealed public one.
                        List.of(new at.koopro.wizardsandbeasts.floo.FlooDestinationDto("Diagon Alley", "Overworld", true, 0,
                                        at.koopro.wizardsandbeasts.floo.FlooDestinationDto.PUBLIC),
                                new at.koopro.wizardsandbeasts.floo.FlooDestinationDto("The Burrow", "Overworld", true, 3,
                                        at.koopro.wizardsandbeasts.floo.FlooDestinationDto.VISITED),
                                new at.koopro.wizardsandbeasts.floo.FlooDestinationDto("My Cottage", "Overworld", true, 0,
                                        at.koopro.wizardsandbeasts.floo.FlooDestinationDto.MINE),
                                new at.koopro.wizardsandbeasts.floo.FlooDestinationDto("Ministry of Magic, Atrium", "Overworld", true, 12,
                                        at.koopro.wizardsandbeasts.floo.FlooDestinationDto.PUBLIC | at.koopro.wizardsandbeasts.floo.FlooDestinationDto.VISITED),
                                new at.koopro.wizardsandbeasts.floo.FlooDestinationDto("Hogsmeade, Three Broomsticks", "Overworld", false, 5,
                                        at.koopro.wizardsandbeasts.floo.FlooDestinationDto.PUBLIC)),
                        "Home"))),
                Step.client("floo_registration", () -> open(new at.koopro.wizardsandbeasts.client.floo.gui.FlooRegistrationScreen(
                        Minecraft.getInstance().player.blockPosition(), "Home", 10))),
                Step.client("marauders_map", () -> {
                    MapCaptureScene.street();
                    open(new at.koopro.wizardsandbeasts.client.map.MaraudersMapScreen());
                }),
                Step.client("marauders_map_wild", () -> {
                    MapCaptureScene.wild();
                    open(new at.koopro.wizardsandbeasts.client.map.MaraudersMapScreen());
                }),
                Step.client("marauders_map_country", () -> {
                    MapCaptureScene.country();
                    open(at.koopro.wizardsandbeasts.client.map.MaraudersMapScreen.ofTheCountry());
                }),
                Step.client("skill_access_denied", () -> open(new at.koopro.wizardsandbeasts.client.skill.gui.SkillAccessDeniedScreen(
                        net.minecraft.network.chat.Component.literal("Capture: the skill web is closed on this server.")))),
                Step.client("pensieve", () -> open(new at.koopro.wizardsandbeasts.client.trinket.gui.PensieveScreen(
                        pensieve(0)))),
                Step.client("pensieve_painful", () -> open(new at.koopro.wizardsandbeasts.client.trinket.gui.PensieveScreen(
                        pensieve(7)))),
                Step.client("pensieve_borrowed", () -> open(new at.koopro.wizardsandbeasts.client.trinket.gui.PensieveScreen(
                        pensieve(6)))),
                Step.client("sorting_unsure", () -> open(new at.koopro.wizardsandbeasts.client.house.SortingScreen(
                        new at.koopro.wizardsandbeasts.house.SortingOfferS2CPayload("slytherin", false, List.of(
                                new at.koopro.wizardsandbeasts.house.SortingRules.Deed("wandlore", 13),
                                new at.koopro.wizardsandbeasts.house.SortingRules.Deed("dark_arts", 8)),
                                "entity.wizards_and_beasts.unicorn")))),
                Step.client("sorting_sure", () -> open(new at.koopro.wizardsandbeasts.client.house.SortingScreen(
                        new at.koopro.wizardsandbeasts.house.SortingOfferS2CPayload("gryffindor", true, List.of(), "")))),
                Step.client("howler_write", () -> open(new at.koopro.wizardsandbeasts.client.trinket.gui.HowlerWriteScreen())),
                Step.client("howler_written", () -> open(at.koopro.wizardsandbeasts.client.trinket.gui.HowlerWriteScreen.written(
                        "Koopro", "You left the dragon in my garden! It ate the shed! Come and fetch it this instant!"))),
                Step.client("map_oath", () -> open(new at.koopro.wizardsandbeasts.client.map.MapOathScreen())),
                Step.client("hud", () -> open(null)),
                Step.server("ollivander_trial", OllivanderInteractHandler::openTrial),
                Step.client("admin_control_center", AdminClientRequests::open),
                // The 2026-10-15 finishing pass: the screens the first audit did not reach.
                Step.client("spell_wheel", () -> open(new at.koopro.wizardsandbeasts.client.spell.wheel.SpellWheelScreen())),
                Step.client("apparition", UiScreenCapture::openApparition),
                Step.client("imperio", () -> open(new at.koopro.wizardsandbeasts.client.spell.gui.ImperioCommandScreen())),
                Step.client("mirror_call", () -> open(new at.koopro.wizardsandbeasts.client.trinket.gui.MirrorCallScreen(
                        java.util.UUID.randomUUID(), ""))),
                Step.client("mirror_view", UiScreenCapture::openMirror),
                Step.client("diary_write", () -> open(new at.koopro.wizardsandbeasts.client.trinket.gui.DiaryWriteScreen())),
                Step.client("diary_write_filled", UiScreenCapture::openFilledDiary),
                Step.client("diary_possession", () -> open(new at.koopro.wizardsandbeasts.client.trinket.gui.DiaryPossessionScreen(
                        net.minecraft.network.chat.Component.translatable("diary.wizards_and_beasts.other.3.0")))),
                Step.client("config", () -> open(new at.koopro.wizardsandbeasts.client.gui.config.WizardsConfigScreen(null))),
                Step.client("config_heritage", () -> open(
                        at.koopro.wizardsandbeasts.client.gui.config.WizardsConfigScreen.chapter(null, "heritage"))),
                Step.client("config_money", () -> open(
                        at.koopro.wizardsandbeasts.client.gui.config.WizardsConfigScreen.chapter(null, "money"))),
                Step.client("config_search", () -> open(
                        at.koopro.wizardsandbeasts.client.gui.config.WizardsConfigScreen.searching(null, "speed"))),
                Step.client("config_gate", () -> open(
                        at.koopro.wizardsandbeasts.client.gui.config.WizardsConfigScreen.darkArtsGate(null)))));
        // Every page of the sheet, as sheet_<page>: the progression hub is judged page by page.
        for (at.koopro.wizardsandbeasts.client.gui.character.SheetTab tab
                : at.koopro.wizardsandbeasts.client.gui.character.SheetTab.values()) {
            all.add(Step.client("sheet_" + tab.name().toLowerCase(java.util.Locale.ROOT),
                    () -> open(CharacterSheetScreen.onTab(tab))));
        }
        // The leaflets with the most on them: five grades, five ranks.
        for (at.koopro.wizardsandbeasts.career.Profession career : List.of(at.koopro.wizardsandbeasts.career.Profession.AUROR,
                at.koopro.wizardsandbeasts.career.Profession.HEALER, at.koopro.wizardsandbeasts.career.Profession.MAGIZOOLOGIST)) {
            all.add(Step.client("owl_profession_" + career.name().toLowerCase(java.util.Locale.ROOT),
                    () -> openLeaflet(new ProfessionSelectionScreen(grades), career)));
        }
        // Kit states (2026-11-18): one control under the pointer, another with keyboard focus, the rest at rest.
        all.add(Step.client("kit_states_profession", () -> showStates(new ProfessionSelectionScreen(grades))));
        all.add(Step.client("kit_states_spells", () -> showStates(new SpellMenuScreen())));
        all.add(Step.client("skill_web_confirm", UiScreenCapture::openSkillStartOver));
        all.add(Step.server("wardrobe", UiScreenCapture::openWardrobeDressed));
        all.add(Step.client("menagerie", UiScreenCapture::openMenagerieStocked));
        all.add(Step.client("brewing_log", () -> open(new at.koopro.wizardsandbeasts.client.brew.gui.BrewingLogScreen())));
        all.add(Step.client("journal", () -> open(new at.koopro.wizardsandbeasts.client.journey.gui.QuestJournalScreen())));
        all.add(Step.client("journal_done", () -> open(
                new at.koopro.wizardsandbeasts.client.journey.gui.QuestJournalScreen(true))));
        // Curios' own key, pressed as a player would: the wardrobe must be what opens (Curios' screen is redirected).
        all.add(Step.client("wardrobe_via_curios_key", UiScreenCapture::pressCuriosKey));
        all.add(Step.client("stat_hud", () -> {
            // Reflection, not the setter, so the same step runs on a dev build for the before shot.
            try {
                var f = at.koopro.wizardsandbeasts.client.hud.stats.StatHudOverlay.class.getDeclaredField("visible");
                f.setAccessible(true);
                f.setBoolean(null, true);
            } catch (ReflectiveOperationException e) {
                LOGGER.error("UI capture: cannot show the stats panel", e);
            }
            open(null);
        }));
        all.add(Step.server("inventory_icons", UiScreenCapture::openIconInventory));
        // Every mod effect's icon where players see it: five at a time (vanilla squeezes a longer list
        // until the rows overlap), in the inventory's effect panel and then in the HUD's status row.
        var effects = List.copyOf(at.koopro.wizardsandbeasts.effect.ModEffects.MOB_EFFECTS.getEntries());
        for (int b = 0; b * EFFECTS_PER_SHOT < effects.size(); b++) {
            var batch = effects.subList(b * EFFECTS_PER_SHOT, Math.min(effects.size(), (b + 1) * EFFECTS_PER_SHOT));
            all.add(Step.server("effects_" + b, p -> showEffects(p, batch)));
            all.add(Step.client("effects_hud_" + b, () -> open(null)));
        }
        // Last, because it gives the player a post: the sheet's career page with a rank to work towards and offers.
        for (at.koopro.wizardsandbeasts.career.Profession career : List.of(at.koopro.wizardsandbeasts.career.Profession.HEALER,
                at.koopro.wizardsandbeasts.career.Profession.AUROR)) {
            all.add(Step.server("sheet_profession_held_" + career.name().toLowerCase(java.util.Locale.ROOT), player -> {
                player.setData(at.koopro.wizardsandbeasts.registry.ModAttachments.PROFESSION_DATA.get(),
                        new at.koopro.wizardsandbeasts.heritage.data.PlayerProfessionData(
                                career, 1, -1L));
                at.koopro.wizardsandbeasts.education.exam.OWLExaminationHandler.syncToPlayer(player);
                at.koopro.wizardsandbeasts.career.track.CareerProgression.onCareerChosen(player);
                Minecraft.getInstance().execute(() -> open(CharacterSheetScreen.onTab(
                        at.koopro.wizardsandbeasts.client.gui.character.SheetTab.PROFESSION)));
            }));
        }
        all.add(Step.client("ability_wheel_all", UiScreenCapture::openAbilityWheelAll));
        String only = System.getenv("WB_UI_CAPTURE_ONLY");
        if (only == null || only.isBlank()) {
            return all;
        }
        List<String> wanted = List.of(only.split(","));
        return all.stream().filter(s -> wanted.contains(s.name())).toList();
    }

    private static void open(@org.jspecify.annotations.Nullable Screen screen) {
        Minecraft.getInstance().setScreen(screen);
        // Opening a screen after the world had the mouse re-centres the cursor, which then hovers whatever sits in
        // the middle (the sheet's Skills tab at GUI 3): park it again after, not only before.
        parkCursor(Minecraft.getInstance());
    }

    private static final int EFFECTS_PER_SHOT = 5;

    /**
     * Survival, so the inventory key's screen is the survival inventory with its full effect panel (creative swaps
     * in the creative tabs and a bare icon column), and invulnerable, because several mod effects hurt. The
     * capture world is a disposable copy.
     */
    private static void stageSurvival(ServerPlayer player) {
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.getAbilities().invulnerable = true;
        player.onUpdateAbilities();
    }

    /**
     * Icon families judged in real slots, beside their unchanged neighbours and two vanilla items for scale:
     * the Death Eater castings, the hair cuts, the wand-core feathers, and the broom fittings with the kit
     * they belong to.
     */
    private static final List<String> ICON_INVENTORY = List.of(
            "death_eater_mask", "death_eater_mask_1", "death_eater_mask_2", "death_eater_mask_3",
            "death_eater_mask_4", "death_eater_mask_5", "minecraft:string", "minecraft:feather", "minecraft:leather",
            "unicorn_hair", "veela_hair", "demiguise_hair", "thestral_tail_hair", "troll_whisker", "granian_hair",
            "rougarou_hair", "wampus_cat_hair", "dragon_heartstring",
            "phoenix_feather", "golden_snidget_feather", "thunderbird_tail_feather", "streamlined_twigs",
            "balanced_tail", "reinforced_binding", "anti_jinx_varnish", "braking_charm", "cushioning_charm",
            "courier_parcel", "enchanted_twig_bundle", "broom_polish", "broomstick_servicing_kit");

    /** Fills the main inventory with {@link #ICON_INVENTORY} and opens it. The capture world is a disposable copy. */
    private static void openIconInventory(ServerPlayer player) {
        stageSurvival(player);
        player.removeAllEffects();
        var inv = player.getInventory();
        for (int i = 0; i < 36; i++) {
            inv.setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
        }
        for (int i = 0; i < ICON_INVENTORY.size(); i++) {
            String id = ICON_INVENTORY.get(i);
            var item = BuiltInRegistries.ITEM.getValue(Identifier.parse(id.contains(":") ? id
                    : WizardsAndBeastsMod.MODID + ":" + id));
            // Rows read top to bottom in the screen: the main grid (9..35) first, then the hotbar.
            inv.setItem(i < 27 ? i + 9 : i - 27, new net.minecraft.world.item.ItemStack(item));
        }
        Minecraft.getInstance().execute(() -> {
            var mc = Minecraft.getInstance();
            if (mc.player != null) {
                open(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                // Opening re-centres the cursor over the slot grid; its tooltip would cover the shot.
                parkCursor(mc);
            }
        });
    }

    /**
     * Replaces the player's effects with {@code batch}, shown as a potion shows them, then opens the inventory so
     * the effect panel is in shot.
     */
    private static void showEffects(ServerPlayer player,
                                    List<? extends net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> batch) {
        stageSurvival(player);
        player.removeAllEffects();
        for (var effect : batch) {
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(effect, 20 * 600, 0, false, true, true));
        }
        Minecraft.getInstance().execute(() -> {
            var mc = Minecraft.getInstance();
            if (mc.player != null) {
                open(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
                // Opening re-centres the cursor over the slot grid; its tooltip would cover the shot.
                parkCursor(mc);
            }
        });
    }

    /**
     * The ability wheel with every wheel-eligible ability on it, so every icon is in one shot. The wheel reads
     * only the server's grant mirror, which has no public way in -- the harness writes it the way a
     * reflection-free test cannot. Dev only.
     */
    private static void openAbilityWheelAll() {
        Set<Identifier> all = new java.util.LinkedHashSet<>();
        for (var def : at.koopro.wizardsandbeasts.ability.def.AbilityDefinitionRegistry.wheelEligibleSorted()) {
            all.add(def.id());
        }
        try {
            var f = at.koopro.wizardsandbeasts.client.ability.state.ClientAbilitySelectionState.class
                    .getDeclaredField("usable");
            f.setAccessible(true);
            f.set(null, all);
        } catch (ReflectiveOperationException e) {
            LOGGER.error("UI capture: cannot fill the ability wheel", e);
        }
        open(new AbilityWheelScreen());
    }

    /**
     * The heritage gate with its "this is final" card open. The card has no public way in -- it is reached
     * only through Confirm -- so the harness presses it the way a reflection-free test cannot. Dev only.
     */
    /**
     * Opens {@code screen}, puts the pointer on its first themed control and gives the third keyboard focus, so one
     * shot shows rest, hover and focus side by side. The hover face eases in, which the settle time covers.
     */
    private static void showStates(net.minecraft.client.gui.screens.Screen screen) {
        open(screen);
        List<net.minecraft.client.gui.components.AbstractWidget> controls = new java.util.ArrayList<>();
        for (var child : screen.children()) {
            if (child instanceof at.koopro.wizardsandbeasts.client.gui.widget.ThemedButton
                    || child instanceof at.koopro.wizardsandbeasts.client.gui.widget.ThemedChip) {
                controls.add((net.minecraft.client.gui.components.AbstractWidget) child);
            }
        }
        if (controls.isEmpty()) {
            LOGGER.warn("UI capture: {} has no themed controls", screen.getClass().getSimpleName());
            return;
        }
        var hovered = controls.get(0);
        pointAt(Minecraft.getInstance(), hovered.getX() + hovered.getWidth() / 2, hovered.getY() + hovered.getHeight() / 2);
        if (controls.size() > 2) {
            screen.setFocused(controls.get(2));
        }
    }

    /** The skill web with its start-over question up, opened the way the button opens it. */
    private static void openSkillStartOver() {
        var screen = new at.koopro.wizardsandbeasts.client.skill.gui.SkillTreeScreen();
        open(screen);
        try {
            var f = screen.getClass().getDeclaredField("confirm");
            f.setAccessible(true);
            ((at.koopro.wizardsandbeasts.client.gui.ui.ConfirmDialog) f.get(screen)).open(
                    net.minecraft.network.chat.Component.translatable("screen.wizards_and_beasts.skill_tree.start_over.title"),
                    net.minecraft.network.chat.Component.translatable("screen.wizards_and_beasts.skill_tree.start_over.body", 12,
                            net.minecraft.network.chat.Component.translatable("skill.wizards_and_beasts.respec.fee.first_free")),
                    net.minecraft.network.chat.Component.translatable("screen.wizards_and_beasts.skill_tree.start_over"),
                    net.minecraft.network.chat.Component.translatable("gui.cancel"),
                    at.koopro.wizardsandbeasts.client.gui.McStylePanel.ButtonTone.DANGER, () -> { });
        } catch (ReflectiveOperationException e) {
            LOGGER.error("UI capture: cannot open the skill web's start-over question", e);
        }
    }

    /**
     * The wardrobe with a hat and a mask worn and a robe as a look, the face slot's eye shut: worn, look, empty and a
     * hidden slot in one shot. Uses the equipment API, so it is the same path a player's equip takes.
     */
    private static void openWardrobeDressed(ServerPlayer player) {
        at.koopro.wizardsandbeasts.equipment.curios.CuriosEquipment.clearCosmetics(player);
        at.koopro.wizardsandbeasts.equipment.EquipmentAPI.stripWearables(player, stack -> false);
        at.koopro.wizardsandbeasts.equipment.EquipmentAPI.tryEquip(player, new net.minecraft.world.item.ItemStack(
                at.koopro.wizardsandbeasts.registry.ArmorItemRegistry.WIZARD_HAT.get()));
        at.koopro.wizardsandbeasts.equipment.EquipmentAPI.tryEquip(player, new net.minecraft.world.item.ItemStack(
                at.koopro.wizardsandbeasts.registry.ArmorItemRegistry.DEATH_EATER_MASK.get()));
        at.koopro.wizardsandbeasts.equipment.curios.CuriosEquipment.equipCosmetic(player, "body",
                new net.minecraft.world.item.ItemStack(
                        at.koopro.wizardsandbeasts.registry.ArmorItemRegistry.STUDENT_ROBE_CHEST.get()));
        at.koopro.wizardsandbeasts.network.equipment.OpenWardrobeC2SPayload.open(player);
        var change = at.koopro.wizardsandbeasts.equipment.curios.WardrobeRenders.toggle(player, 1);
        if (change != null) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                    new at.koopro.wizardsandbeasts.network.equipment.WardrobeRenderPayloads.Sync(
                            change.entityId(), change.slotId(), change.index(), change.shown()));
        }
    }

    /**
     * The companions board with the companion showcase's three beasts claimed through the bond layer's own path (a
     * Niffler at full bond and trained, a unicorn half-trusting, a bowtruckle with parents). The roster syncs while
     * the screen is up, and the screen re-reads it every frame.
     */
    private static void openMenagerieStocked() {
        Minecraft mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (server != null && mc.player != null) {
            java.util.UUID id = mc.player.getUUID();
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player != null) {
                    CompanionShowcaseCapture.reset(player);
                    CompanionShowcaseCapture.keeper(player);
                }
            });
        }
        open(new at.koopro.wizardsandbeasts.client.companion.gui.MenagerieScreen());
    }

    private static void pressCuriosKey() {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(null);
        for (net.minecraft.client.KeyMapping mapping : mc.options.keyMappings) {
            if (mapping.getName().equals("key.curios.open.desc")) {
                if (mapping.isUnbound()) {
                    LOGGER.warn("UI capture: Curios' key is unbound, nothing to press");
                    return;
                }
                net.minecraft.client.KeyMapping.click(mapping.getKey());
                LOGGER.info("UI capture: pressed Curios' key ({})", mapping.getKey().getName());
                return;
            }
        }
        LOGGER.warn("UI capture: Curios' key mapping not found");
    }

    /** The career leaflets with one picked. */
    private static void openLeaflet(ProfessionSelectionScreen screen, at.koopro.wizardsandbeasts.career.Profession career) {
        try {
            var picked = ProfessionSelectionScreen.class.getDeclaredField("picked");
            picked.setAccessible(true);
            picked.set(screen, career);
        } catch (ReflectiveOperationException e) {
            LOGGER.error("UI capture: cannot pick the leaflet {}", career, e);
        }
        open(screen);
    }

    /** The heritage gate with the peoples to come unfolded. */
    private static void openHeritageUnfolded() {
        var screen = new at.koopro.wizardsandbeasts.client.heritage.gui.HeritageSelectionScreen();
        open(screen);
        try {
            var m = screen.getClass().getDeclaredMethod("toggleFold");
            m.setAccessible(true);
            m.invoke(screen);
        } catch (ReflectiveOperationException e) {
            LOGGER.error("UI capture: cannot unfold the heritage list", e);
        }
    }

    private static void openHeritageConfirm() {
        var screen = new at.koopro.wizardsandbeasts.client.heritage.gui.HeritageSelectionScreen();
        open(screen);
        try {
            var m = screen.getClass().getDeclaredMethod("openConfirm");
            m.setAccessible(true);
            m.invoke(screen);
        } catch (ReflectiveOperationException e) {
            LOGGER.error("UI capture: cannot open the heritage confirm card", e);
        }
    }

    /**
     * The desk mid-sitting: opens an O.W.L. sitting for the player on the integrated server (no desk needed for a
     * photograph), then the desk screen, which re-lays itself out when the view arrives within the settle time.
     */
    private static void openSitting() {
        Minecraft mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        if (server != null && mc.player != null) {
            java.util.UUID id = mc.player.getUUID();
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player != null) {
                    // The fullest sitting, an O.W.L. (nine papers): the capture save is a disposable copy, so its
                    // resit wait is simply lapsed.
                    var owl = player.getData(at.koopro.wizardsandbeasts.registry.ModAttachments.OWL_DATA.get());
                    player.setData(at.koopro.wizardsandbeasts.registry.ModAttachments.OWL_DATA.get(),
                            new at.koopro.wizardsandbeasts.education.exam.data.PlayerOWLData(owl.grades(), owl.examTaken(),
                                    owl.sittings(), at.koopro.wizardsandbeasts.education.exam.data.PlayerOWLData.NEVER,
                                    owl.newtGrades(), owl.newtSittings(), owl.newtLastSatDay()));
                    at.koopro.wizardsandbeasts.education.ExamSittings.begin(player,
                            at.koopro.wizardsandbeasts.education.exam.Qualification.OWL, false);
                    at.koopro.wizardsandbeasts.education.ExamSittings.onWork(player,
                            at.koopro.wizardsandbeasts.career.CareerWork.Kind.CHARMWORK);
                }
            });
        }
        open(new OWLExamScreen());
    }

    /** Where the bench was placed while the world loaded: the client must have the block before the menu opens. */
    private static BlockPos benchPos;

    private static void placeBench(ServerPlayer player) {
        benchPos = player.blockPosition().relative(player.getDirection(), 2);
        BlockState bench = BuiltInRegistries.BLOCK
                .getValue(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "wandmakers_bench"))
                .defaultBlockState();
        player.level().setBlockAndUpdate(benchPos, bench);
    }

    /** Uses the bench, as a right click does. */
    /**
     * The bench with a blank and a core seated, so the shot shows items sitting in the station frames
     * (an unshaped blank: the status line then explains it). The capture world is a disposable copy.
     */
    private static void openBenchLoaded(ServerPlayer player) {
        if (benchPos != null && player.level().getBlockEntity(benchPos)
                instanceof at.koopro.wizardsandbeasts.wand.bench.WandmakersBenchBlockEntity bench) {
            var inv = bench.getInventory();
            inv.set(0, net.neoforged.neoforge.transfer.item.ItemResource.of(
                    new net.minecraft.world.item.ItemStack(at.koopro.wizardsandbeasts.registry.WandItemRegistry.WAND_BLANK.get())), 1);
            inv.set(1, net.neoforged.neoforge.transfer.item.ItemResource.of(
                    new net.minecraft.world.item.ItemStack(at.koopro.wizardsandbeasts.registry.WandItemRegistry.PHOENIX_FEATHER.get())), 1);
        }
        openBench(player);
    }

    /**
     * Hermione's bag opened from the main hand, as {@code HermionesBagItem.use} opens it, with a few
     * things packed so items show against the lining and the held bag's ringed hotbar slot is in shot.
     * The capture world is a disposable copy: the selected hotbar slot is overwritten.
     */
    private static void openHermionesBag(ServerPlayer player) {
        var inv = player.getInventory();
        inv.setItem(inv.getSelectedSlot(), new net.minecraft.world.item.ItemStack(
                at.koopro.wizardsandbeasts.registry.TrinketItemRegistry.HERMIONES_BEADED_BAG.get()));
        var bag = player.getMainHandItem();
        bag.getItem().use(player.level(), player, net.minecraft.world.InteractionHand.MAIN_HAND);
        if (player.containerMenu instanceof at.koopro.wizardsandbeasts.item.trinket.HermionesBagMenu menu) {
            net.minecraft.world.item.Item[] packed = {net.minecraft.world.item.Items.BOOK,
                    net.minecraft.world.item.Items.WRITABLE_BOOK, net.minecraft.world.item.Items.POTION,
                    net.minecraft.world.item.Items.MAP, net.minecraft.world.item.Items.WHITE_WOOL,
                    net.minecraft.world.item.Items.BREAD, net.minecraft.world.item.Items.LANTERN};
            for (int i = 0; i < packed.length; i++) {
                menu.getSlot(i * 3).set(new net.minecraft.world.item.ItemStack(packed[i], 1 + i));
            }
            menu.broadcastChanges();
        }
    }

    /**
     * A niffler's pouch, opened through its real menu on a niffler spawned beside the player. The bond
     * check of {@code NifflerEntity.mobInteract} is skipped: this photographs the screen, not the taming.
     */
    private static void openNifflerPouch(ServerPlayer player) {
        var level = player.level();
        var niffler = at.koopro.wizardsandbeasts.registry.ModEntities.NIFFLER.get().create(level,
                net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (niffler == null) {
            return;
        }
        niffler.setPos(player.getX() + 2, player.getY(), player.getZ());
        niffler.setNoAi(true);
        level.addFreshEntity(niffler);
        int eid = niffler.getId();
        player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                (id, inv, p) -> new at.koopro.wizardsandbeasts.entity.niffler.NifflerPouchMenu(id, inv, niffler),
                net.minecraft.network.chat.Component.translatable("container.wizards_and_beasts.niffler_pouch")),
                buf -> buf.writeInt(eid));
    }

    /**
     * The counter with something to show: coins in the inventory, a vault holding some of each, a Dragot or
     * two in the purse, opened through the server's own sync (which also sends the Dragot quote when the
     * market is on). The capture world is a disposable copy.
     */
    /** A few days of an ordinary life, so the statement has lines to show. */
    private static void bookStatement(ServerPlayer player) {
        var in = at.koopro.wizardsandbeasts.currency.billing.MoneyFlow.class;
        for (String flow : List.of("SCHOOL_FUND", "COURIER_PAY", "CAREER_WAGE", "CAREER_CONTRACT", "MARKET_SALE", "EXPLORATION_FEE")) {
            at.koopro.wizardsandbeasts.currency.billing.GringottsBilling.credit(player, Enum.valueOf(in, flow), 40L + 37L * flow.length());
        }
        for (String flow : List.of("MARKET_PURCHASE", "WAND_CARE", "LOCATION_SERVICE", "CERTIFICATION")) {
            at.koopro.wizardsandbeasts.currency.billing.GringottsBilling.charge(player, Enum.valueOf(in, flow), 30L + 29L * flow.length());
        }
        at.koopro.wizardsandbeasts.network.currency.GringottsOpenS2CPayload.sendToPlayer(player);
    }

    private static void openGringottsFilled(ServerPlayer player) {
        var inv = player.getInventory();
        inv.add(new net.minecraft.world.item.ItemStack(at.koopro.wizardsandbeasts.registry.CurrencyItemRegistry.GALLEON.get(), 23));
        inv.add(new net.minecraft.world.item.ItemStack(at.koopro.wizardsandbeasts.registry.CurrencyItemRegistry.SICKLE.get(), 41));
        inv.add(new net.minecraft.world.item.ItemStack(at.koopro.wizardsandbeasts.registry.CurrencyItemRegistry.KNUT.get(), 57));
        inv.add(new net.minecraft.world.item.ItemStack(at.koopro.wizardsandbeasts.registry.CurrencyItemRegistry.DRAGOT.get(), 3));
        var vault = player.getData(at.koopro.wizardsandbeasts.registry.ModAttachments.VAULT_DATA.get());
        vault.depositGalleons(1250);
        vault.depositSickles(16);
        vault.depositKnuts(28);
        at.koopro.wizardsandbeasts.network.currency.DragotQuoteS2CPayload.sendToPlayer(player);
        at.koopro.wizardsandbeasts.network.currency.GringottsOpenS2CPayload.sendToPlayer(player);
    }

    /**
     * An Apparition licence at the second endorsement, put in the client's own hand for the photograph only
     * (the screen reads the held stack; the server never learns of it, and the next inventory sync clears it).
     */
    private static void openIssuedLicence() {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        var scroll = new net.minecraft.world.item.ItemStack(
                at.koopro.wizardsandbeasts.registry.TrinketItemRegistry.MINISTRY_LICENSE_SCROLL.get());
        scroll.set(at.koopro.wizardsandbeasts.registry.ModDataComponents.LICENSE_DATA.get(),
                new at.koopro.wizardsandbeasts.ministry.licence.LicenseData(
                        at.koopro.wizardsandbeasts.ministry.licence.LicenseType.APPARITION, 2, player.getUUID(),
                        at.koopro.wizardsandbeasts.ministry.licence.LicenseData.NEVER_EXPIRES, false, false));
        player.getInventory().setItem(player.getInventory().getSelectedSlot(), scroll);
        open(new MinistryLicenceScreen(false));
    }

    /** The bench's refining role, opened as a finished wand's right click opens it (no wand needed for a photograph). */
    private static void openRefine(ServerPlayer player) {
        if (benchPos != null && player.level().getBlockEntity(benchPos)
                instanceof at.koopro.wizardsandbeasts.wand.bench.WandmakersBenchBlockEntity bench) {
            player.openMenu(new net.minecraft.world.SimpleMenuProvider(
                    (id, inventory, p) -> new at.koopro.wizardsandbeasts.wand.refine.WandRefineMenu(id, inventory, bench),
                    net.minecraft.network.chat.Component.translatable("gui.wizards_and_beasts.wand_refine")),
                    buf -> buf.writeBlockPos(benchPos));
        }
    }

    /**
     * The bench's restyling role: empty, with a holly wand in it, or with a new look chosen (the Talon handle,
     * ebony stain, gold fittings, a storm-blue light) so the preview shows the restyled wand beside the old one.
     */
    private static void openRestyle(ServerPlayer player, boolean withWand, boolean styled) {
        if (benchPos == null || !(player.level().getBlockEntity(benchPos)
                instanceof at.koopro.wizardsandbeasts.wand.bench.WandmakersBenchBlockEntity bench)) {
            return;
        }
        at.koopro.wizardsandbeasts.wand.style.WandRestyleMenu.open(player, bench);
        if (!withWand || !(player.containerMenu instanceof at.koopro.wizardsandbeasts.wand.style.WandRestyleMenu menu)) {
            return;
        }
        menu.slots.get(0).set(at.koopro.wizardsandbeasts.item.wand.WandItem.createWand(
                at.koopro.wizardsandbeasts.wand.stat.WandWood.HOLLY,
                at.koopro.wizardsandbeasts.wand.stat.WandCore.PHOENIX_FEATHER,
                at.koopro.wizardsandbeasts.wand.stat.WandLength.values()[2],
                at.koopro.wizardsandbeasts.wand.stat.WandFlexibility.SUPPLE));
        if (styled) {
            int stride = at.koopro.wizardsandbeasts.wand.style.WandRestyleMenu.STRIDE;
            int talon = 2 + at.koopro.wizardsandbeasts.wand.style.WandRestyle.modules(
                    at.koopro.wizardsandbeasts.wand.customization.WandSlot.HANDLE).indexOf(
                    net.minecraft.resources.Identifier.fromNamespaceAndPath("wizards_and_beasts", "talon"));
            menu.clickMenuButton(player, 0 * stride + talon);
            menu.clickMenuButton(player, 3 * stride + 2 + 8);
            menu.clickMenuButton(player, 5 * stride + 2 + 2);
            menu.clickMenuButton(player, 6 * stride + 2 + 4);
        }
    }

    /** A second look: ivory lacquer, a spiral shaft with runes, silver fittings, a rose light. */
    private static void openRestylePale(ServerPlayer player) {
        openRestyle(player, true, false);
        if (!(player.containerMenu instanceof at.koopro.wizardsandbeasts.wand.style.WandRestyleMenu menu)) {
            return;
        }
        int stride = at.koopro.wizardsandbeasts.wand.style.WandRestyleMenu.STRIDE;
        java.util.function.BiFunction<at.koopro.wizardsandbeasts.wand.customization.WandSlot, String, Integer> idx =
                (slot, path) -> 2 + at.koopro.wizardsandbeasts.wand.style.WandRestyle.modules(slot).indexOf(
                        net.minecraft.resources.Identifier.fromNamespaceAndPath("wizards_and_beasts", path));
        menu.clickMenuButton(player, stride + idx.apply(at.koopro.wizardsandbeasts.wand.customization.WandSlot.SHAFT, "spiral"));
        menu.clickMenuButton(player, 2 * stride + idx.apply(at.koopro.wizardsandbeasts.wand.customization.WandSlot.ORNAMENT, "runes"));
        menu.clickMenuButton(player, 3 * stride + 2 + 12);
        menu.clickMenuButton(player, 5 * stride + 2 + 1);
        menu.clickMenuButton(player, 6 * stride + 2 + 7);
    }

    private static void openBench(ServerPlayer player) {
        if (benchPos == null) {
            return;
        }
        ServerLevel level = player.level();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(benchPos), Direction.UP, benchPos, false);
        level.getBlockState(benchPos).useWithoutItem(level, player, hit);
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (OUT == null || opened || !(event.getScreen() instanceof TitleScreen)) {
            return;
        }
        opened = true;
        steps = plan();
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        GLFW.glfwSetWindowSize(mc.getWindow().handle(), WINDOW_W, WINDOW_H);
        LOGGER.info("UI capture: {} screens x {} scales into {}", steps.size(), SCALES.length, OUT);
        mc.createWorldOpenFlows().openWorld(System.getenv().getOrDefault("WB_UI_CAPTURE_WORLD", "wb_ui_capture"),
                () -> LOGGER.warn("UI capture: world did not open"));
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (OUT == null || !opened) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || mc.level == null || server == null) {
            return;
        }
        if (mc.screen instanceof PauseScreen) {
            mc.setScreen(null);
        }
        if (!running) {
            running = true;
            wait = LOAD_TICKS;
            var uuid = mc.player.getUUID();
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayer(uuid);
                if (player != null) {
                    placeBench(player);
                }
            });
            return;
        }
        if (captureThisFrame || --wait > 0) {
            return;
        }
        if (index < 0) {
            index = 0;
            scale = 0;
            present(mc, server);
            return;
        }
        mc.getToastManager().clear();
        mc.gui.getChat().clearMessages(false);
        captureThisFrame = true;
    }

    /**
     * Moves the cursor to the window's top-left corner before a shot. Left where GLFW put it -- the middle
     * of the window -- it hovered whatever sat there, so a character-sheet tab's tooltip covered the page
     * in every shot. MouseHandler only learns of a move through its own callback, so its fields are set too.
     */
    /** Puts the cursor on a GUI-space point of the current screen (the inverse of the GUI scale). */
    private static void pointAt(Minecraft mc, int guiX, int guiY) {
        double scale = mc.getWindow().getGuiScale();
        double x = guiX * scale;
        double y = guiY * scale;
        GLFW.glfwSetCursorPos(mc.getWindow().handle(), x, y);
        try {
            var fx = net.minecraft.client.MouseHandler.class.getDeclaredField("xpos");
            var fy = net.minecraft.client.MouseHandler.class.getDeclaredField("ypos");
            fx.setAccessible(true);
            fy.setAccessible(true);
            fx.setDouble(mc.mouseHandler, x);
            fy.setDouble(mc.mouseHandler, y);
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("UI capture: cannot place the cursor", e);
        }
    }

    private static void parkCursor(Minecraft mc) {
        GLFW.glfwSetCursorPos(mc.getWindow().handle(), 1.0, 1.0);
        try {
            for (String name : new String[]{"xpos", "ypos"}) {
                var f = net.minecraft.client.MouseHandler.class.getDeclaredField(name);
                f.setAccessible(true);
                f.setDouble(mc.mouseHandler, 1.0);
            }
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("UI capture: cannot park the cursor", e);
        }
    }

    /** Sets the scale for this shot and opens the step's screen. */
    private static void present(Minecraft mc, MinecraftServer server) {
        if (mc.options.guiScale().get() != SCALES[scale]) {
            mc.options.guiScale().set(SCALES[scale]);
            mc.resizeDisplay();
        }
        parkCursor(mc);
        Step step = steps.get(index);
        // The sitting step leaves an O.W.L. running, and its HUD line ("O.W.L. sitting · 8:31") then showed in every
        // later shot. Finish it before the first shot after that step.
        if (scale == 0 && index > 0 && steps.get(index - 1).name().equals("owl_sitting") && mc.player != null) {
            java.util.UUID id = mc.player.getUUID();
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player != null && at.koopro.wizardsandbeasts.education.ExamSittings.active(player).isPresent()) {
                    at.koopro.wizardsandbeasts.education.ExamSittings.finish(player);
                }
            });
        }
        // The stats overlay step turns the overlay on; switch it off again for every later shot.
        if (scale == 0 && index > 0 && steps.get(index - 1).name().equals("stat_hud")) {
            try {
                var f = at.koopro.wizardsandbeasts.client.hud.stats.StatHudOverlay.class.getDeclaredField("visible");
                f.setAccessible(true);
                f.setBoolean(null, false);
            } catch (ReflectiveOperationException e) {
                LOGGER.warn("UI capture: cannot hide the stats panel again", e);
            }
        }
        if (step.client() != null) {
            step.client().run();
        } else {
            mc.setScreen(null);
            var uuid = mc.player.getUUID();
            server.execute(() -> {
                ServerPlayer player = server.getPlayerList().getPlayer(uuid);
                if (player != null) {
                    step.server().accept(player);
                }
            });
        }
        wait = SETTLE_TICKS;
    }

    @SubscribeEvent
    public static void onRenderFrame(RenderFrameEvent.Post event) {
        if (!captureThisFrame) {
            return;
        }
        captureThisFrame = false;
        Minecraft mc = Minecraft.getInstance();
        Path file = mc.gameDirectory.toPath().resolve(Screenshot.SCREENSHOT_DIR).resolve(OUT)
                .resolve(steps.get(index).name() + (WINDOW == null ? "" : "__" + WINDOW_W + "x" + WINDOW_H)
                        + "__s" + SCALES[scale] + ".png");
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("UI capture: cannot write {}", file, e);
            }
        }));
        if (++scale >= SCALES.length) {
            scale = 0;
            index++;
        }
        if (index >= steps.size()) {
            LOGGER.info("UI capture: done");
            mc.stop();
            return;
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (server != null && mc.player != null) {
            present(mc, server);
        }
    }

    /** A full Pensieve, with the memory at {@code shown} in the basin. */
    private static at.koopro.wizardsandbeasts.network.trinket.PensieveOpenS2CPayload pensieve(int shown) {
        List<at.koopro.wizardsandbeasts.memory.MemoryEntry> all = List.of(
                memory("HAPPY", 0.8f, "wand_chosen", "map.wizards_and_beasts.landmark.diagon_alley", 2, 12500, "", ""),
                memory("HAPPY", 0.7f, "sorted", "map.wizards_and_beasts.landmark.hogwarts", 4, 13000, "", ""),
                memory("HAPPY", 0.6f, "bestiary:wizards_and_beasts:niffler", "biome.minecraft.forest", 5, 8000, "", ""),
                memory("HAPPY", 0.5f, "skill_unlock", "biome.minecraft.plains", 6, 1000, "", ""),
                memory("HAPPY", 0.4f, "levelup", "biome.minecraft.dripstone_caves", 6, 9000, "", ""),
                memory("HAPPY", 0.3f, "sleep", "biome.minecraft.plains", 7, 0, "", ""),
                memory("HAPPY", 0.6f, "bestiary:wizards_and_beasts:hippogriff", "biome.minecraft.meadow", 9, 3000, "", "Steve"),
                memory("PAINFUL", 0.8f, "companion:0", "biome.minecraft.dark_forest", 10, 17000, "Pip", ""),
                memory("PAINFUL", 0.5f, "dementor", "map.wizards_and_beasts.landmark.azkaban", 11, 18000, "", ""),
                memory("PAINFUL", 0.7f, "cruciatus", "biome.minecraft.taiga", 12, 15000, "", "").withInBasin(true),
                memory("PAINFUL", 0.4f, "near_death", "", -1, 0, "", "").withInBasin(true));
        return new at.koopro.wizardsandbeasts.network.trinket.PensieveOpenS2CPayload(all, all.getFirst().key(), 2,
                all.get(shown).key());
    }

    private static at.koopro.wizardsandbeasts.memory.MemoryEntry memory(String type, float intensity, String source,
                                                                       String place, long day, long time,
                                                                       String subject, String from) {
        return new at.koopro.wizardsandbeasts.memory.MemoryEntry(
                at.koopro.wizardsandbeasts.memory.MemoryType.valueOf(type), intensity, source, day * 24000L + time, place,
                day < 0 ? -1L : day * 24000L + time, day == 2 ? List.of("Alex") : List.of(), subject, false, from);
    }
}
