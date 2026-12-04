package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.client.education.ClientEducationState;
import at.koopro.wizardsandbeasts.equipment.EquipmentAPI;
import at.koopro.wizardsandbeasts.equipment.wardrobe.Outfit;
import at.koopro.wizardsandbeasts.equipment.wardrobe.Wardrobe;
import at.koopro.wizardsandbeasts.house.House;
import at.koopro.wizardsandbeasts.house.HouseService;
import at.koopro.wizardsandbeasts.house.SortingChoiceC2SPayload;
import at.koopro.wizardsandbeasts.item.armor.WizardArmorItem;
import at.koopro.wizardsandbeasts.network.education.EducationActionC2SPayload;
import at.koopro.wizardsandbeasts.network.heritage.HeritageSelectC2SPayload;
import at.koopro.wizardsandbeasts.network.skill.VocationCommitC2SPayload;
import at.koopro.wizardsandbeasts.network.spell.SpellAssignC2SPayload;
import at.koopro.wizardsandbeasts.network.spell.SpellBookChapterC2SPayload;
import at.koopro.wizardsandbeasts.network.spell.SpellSelectC2SPayload;
import at.koopro.wizardsandbeasts.network.spell.SpellTraceOpenS2CPayload;
import at.koopro.wizardsandbeasts.network.spell.SpellTraceSubmitC2SPayload;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import static at.koopro.wizardsandbeasts.client.debug.NovemberSmokeProbe.*;

/**
 * The steps {@link NovemberSmokeProbe} plays, per role. Player A ("NovA") drives; B ("NovB") is the second player for
 * steps 4, 9 (the Kneazle, in parallel), 11 and 15. Shortcuts that skip a step's setup rather than its subject are
 * logged as {@code SHORTCUT} so the record says what was not played by hand.
 */
final class NovemberSmokeScript {

    private static final String NS = "wizards_and_beasts:";
    private static final String UUID_A = "0efcb358-9d98-36fe-a8e3-b4866b96b39c";

    private NovemberSmokeScript() {}

    private static final java.util.Set<String> ONLY = java.util.Set.of(
            System.getenv().getOrDefault("WB_NOV_SMOKE_ONLY", "").split(","));

    /** Whether this run plays step {@code id}: every step unless {@code WB_NOV_SMOKE_ONLY} lists some. */
    private static boolean want(String id) {
        return ONLY.equals(java.util.Set.of("")) || ONLY.contains(id) || ONLY.contains(id.replaceAll("[ab]$", ""));
    }

    static void build(boolean a) {
        if (a) {
            buildA();
        } else {
            buildB();
        }
    }

    // ================================================================================================================
    // Player A
    // ================================================================================================================

    private static void buildA() {
        // ---- 1. First join -------------------------------------------------------------------------------------
        if (want("1")) {
        step("1-first-join");
        waitUntil("heritage ceremony screen opens on first join", 60_000,
                mc -> mc.screen != null && mc.screen.getClass().getSimpleName().equals("HeritageSelectionScreen"));
        shot("01_heritage_screen");
        pickWizardkind();
        cmd("gamerule keep_inventory true");
        cmd("gamerule spawn_monsters false");
        cmd("gamerule spawn_mobs false");
        cmd("kill @e[type=minecraft:zombie]");
        cmd("time set 6000");
        waitMs(3000);
        run("journey hint", mc -> log("NOTE first-days path: see chat/toasts above for the path's own hints"));
        run("SHORTCUT", mc -> log("SHORTCUT wand by command (not Ollivander's/path); bond forced"));
        arena(0);
        cmd("clear @s");
        cmd("wandb item wand give holly phoenix_feather");
        waitMs(1500);
        hold(0);
        cmd("wandb debug wand force");
        waitMs(1500);
        cmd("wandb magic spell textbook the_dark_forces");
        waitMs(1500);
        waitUntil("no spell known on day one (Lumos not castable before a book)", 3000,
                mc -> !hasEffect(mc.player, "lumos_field"));
        holdItem("standard_book_of_spells");
        holdUse(75);
        waitUntil("holding the book open shows the chapter screen", 10_000,
                mc -> screenIs(mc, "SpellBookScreen"));
        shot("01_book_chapters");
        run("study lumos", mc -> ClientPacketDistributor.sendToServer(
                new SpellBookChapterC2SPayload(InteractionHand.MAIN_HAND.ordinal(), NS + "lumos")));
        waitUntil("chapter pick opens the trace", 10_000, mc -> screenIs(mc, "SpellTraceScreen"));
        shot("01_trace");
        traceFromScreen();
        waitMs(3000);
        run("close", mc -> mc.setScreen(null));
        hold(0);
        waitMs(500);
        cast(0, 10);
        waitUntil("Lumos cast from the wand after learning it from The Dark Forces", 8000,
                mc -> hasEffect(mc.player, "lumos_field"));
        third();
        shot("01_lumos");
        first();

        }
        // ---- 3 (before 2). Plain scarf is grey ----------------------------------------------------------------
        if (want("3")) {
        step("3a-scarf-unsorted");
        equipNecklace("wizards_and_beasts:scarf");
        waitMs(2000);
        logScarf("A own scarf, unsorted", true);
        third();
        shot("03_scarf_unsorted");
        first();

        }
        // ---- 2. Sorting ----------------------------------------------------------------------------------------
        if (want("2")) {
        step("2-sorting");
        cmd("item replace entity @s armor.head with wizards_and_beasts:sorting_hat");
        waitUntil("Sorting screen opens within a few seconds of wearing the Hat", 15_000,
                mc -> screenIs(mc, "SortingScreen"));
        shot("02_sorting_screen");
        run("take the Hat's choice", mc -> ClientPacketDistributor.sendToServer(new SortingChoiceC2SPayload(false)));
        waitChat("Hat announces the house", "Sorting Hat considers", 10_000);
        waitUntil("A has a house on the client", 5000, mc -> HouseService.houseOf(mc.player) != null);
        run("house", mc -> log("A sorted into {}", HouseService.houseOf(mc.player)));
        run("sheet", mc -> mc.setScreen(new at.koopro.wizardsandbeasts.client.gui.character.CharacterSheetScreen()));
        waitMs(1500);
        shot("02_sheet_house");
        run("close sheet", mc -> mc.setScreen(null));
        cmd("item replace entity @s armor.head with air");

        }
        // ---- 3. Scarf follows the house --------------------------------------------------------------------------
        if (want("3")) {
        step("3b-scarf-sorted");
        waitMs(1000);
        logScarf("A own scarf after sorting shows house colours", false);
        third();
        shot("03_scarf_sorted");
        first();
        run("other-house scarf", mc -> {
            House own = HouseService.houseOf(mc.player);
            House other = own == House.values()[0] ? House.values()[1] : House.values()[0];
            log("SHORTCUT crafted scarf given with the recipe's result component (other house {})", other);
            mc.player.connection.sendCommand("item replace entity @s hotbar.5 with wizards_and_beasts:scarf"
                    + "[wizards_and_beasts:outfit={livery:\"" + other.livery() + "\",rank:0}]");
        });
        waitMs(1500);
        unequipNecklace();
        waitUntil("the other-house scarf reached the hotbar", 5000,
                mc -> !mc.player.getInventory().getItem(5).isEmpty());
        equipNecklaceFromHotbar(5);
        waitMs(1500);
        logScarfOtherHouse();
        third();
        shot("03_scarf_other_house");
        first();

        }
        // ---- 4. Seen by others -----------------------------------------------------------------------------------
        if (want("4")) {
        step("4-seen-by-others");
        signal("step4");
        awaitPeer("scarfon", 60_000);
        waitMs(2000);
        logPeerScarf("A sees B's plain scarf grey while B is unsorted", true);
        lookAtPeer();
        shot("04_peer_unsorted");
        signal("sawgrey");
        awaitPeer("sorted", 60_000);
        waitMs(2000);
        logPeerScarf("A sees B's scarf change to B's house without relog", false);
        lookAtPeer();
        shot("04_peer_sorted");

        }
        // ---- 6 (before 5's settle). Exam week --------------------------------------------------------------------
        if (want("6")) {
        step("6-exam-week");
        arena(200);
        cmd("setblock 202 150 0 wizards_and_beasts:examination_desk");
        cmd("time set 30000");
        waitMs(2000);
        run("begin closed", mc -> ClientPacketDistributor.sendToServer(
                new EducationActionC2SPayload(EducationActionC2SPayload.Action.BEGIN_OWL, List.of())));
        waitChat("desk refuses outside exam week (toast/chat)", "(?i)exam|examiner", 5000);
        cmd("time set 54000");
        readProphet("Prophet on day 2 (notice window)");
        cmd("time set 78000");
        waitMs(6000);
        readProphet("Prophet on day 3 (window open)");
        run("begin open", mc -> ClientPacketDistributor.sendToServer(
                new EducationActionC2SPayload(EducationActionC2SPayload.Action.BEGIN_OWL, List.of())));
        waitMs(3000);
        run("answer", mc -> {
            var view = ClientEducationState.get();
            int n = view == null || view.sitting() == null ? 0 : view.sitting().questions().size();
            log("sitting has {} written questions; answering option 0 each (answer key is server-only)", n);
            List<Integer> answers = new ArrayList<>(Collections.nCopies(Math.min(n, 8), 0));
            ClientPacketDistributor.sendToServer(
                    new EducationActionC2SPayload(EducationActionC2SPayload.Action.ANSWER, answers));
        });
        waitMs(2000);
        run("hand in", mc -> ClientPacketDistributor.sendToServer(
                new EducationActionC2SPayload(EducationActionC2SPayload.Action.HAND_IN, List.of())));
        waitMs(3000);
        cmd("wandb player owls results NovA");
        waitMs(2000);

        }
        // ---- 5. House Cup ----------------------------------------------------------------------------------------
        if (want("5")) {
        step("5-house-cup");
        readProphet("standings before the cycle ends");
        run("SHORTCUT", mc -> log("SHORTCUT points come only from the O.W.L. sitting above (no points command; "
                + "losing points is checked at step 13: Unforgivable -50)"));
        cmd("time set 174000");
        waitMs(10_000);
        run("cup", mc -> log("NOTE Cup settles when day 7 starts: a toast, chat, the feast sound and a Prophet story "
                + "if one house leads; nothing on a tie"));
        readProphet("Prophet after the cycle (Cup story + standings)");

        }
        // ---- 7. Vocation -----------------------------------------------------------------------------------------
        if (want("7")) {
        step("7-vocation");
        run("commit duelist without OWL", mc -> ClientPacketDistributor.sendToServer(
                new VocationCommitC2SPayload(NS + "duelist")));
        waitChat("duelist refused without DADA O.W.L.", "(?i)O\\.W\\.L|cannot declare|needs", 5000);
        cmd("wandb player owls set_grade NovA DEFENCE_AGAINST_DARK_ARTS A");
        waitMs(1500);
        run("commit duelist with OWL", mc -> ClientPacketDistributor.sendToServer(
                new VocationCommitC2SPayload(NS + "duelist")));
        waitChat("duelist accepted with the grade", "(?i)declared|duelist", 5000);
        run("not run", mc -> log("NOT RUN step 7 vocation mechanics (Wandmaker mend, Healer at range, Curse-Breaker "
                + "tomb chest, Magizoologist half curve): need their own setups; A is a duelist for step 11"));

        }
        // ---- 8. Hogsmeade ----------------------------------------------------------------------------------------
        if (want("8")) {
        step("8-hogsmeade");
        cmd("locate structure wizards_and_beasts:hogsmeade");
        waitChat("a Hogsmeade exists in this world", "(?i)nearest .*hogsmeade is at", 120_000);
        run("go", mc -> {
            String line = lastChatMatching("(?i)hogsmeade is at");
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\[(-?\\d+), [~\\d-]+, (-?\\d+)\\]")
                    .matcher(line == null ? "" : line);
            if (m.find()) {
                log("tp to Hogsmeade {} {}", m.group(1), m.group(2));
                mc.player.connection.sendCommand("gamemode spectator");
                mc.player.connection.sendCommand("tp @s " + m.group(1) + " 110 " + m.group(2));
            } else {
                log("FAIL could not parse /locate output: {}", line);
            }
        });
        waitMs(25_000);
        run("look down", mc -> mc.player.setXRot(60));
        shot("08_hogsmeade_above");
        run("keepers", mc -> {
            Map<String, Integer> roles = new TreeMap<>();
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e instanceof SettlementNpcEntity npc && e.distanceTo(mc.player) < 160) {
                    roles.merge(npc.roleId(), 1, Integer::sum);
                }
            }
            log("Hogsmeade keepers seen (role=count): {}", roles);
            for (String want : List.of("honeydukes", "three_broomsticks", "hogs_head", "zonkos", "scrivenshafts")) {
                boolean found = roles.keySet().stream().anyMatch(r -> r.contains(want));
                check(found, "keeper present: " + want);
            }
        });
        cmd("gamemode survival");

        }
        // ---- 9. Owl (A) -- B feeds the Kneazle in parallel ---------------------------------------------------------
        if (want("9")) {
        step("9-owl");
        signal("kneazle");
        arena(400);
        cmd("summon wizards_and_beasts:owl 404 150 0");
        cmd("item replace entity @s hotbar.1 with minecraft:rabbit 16");
        waitMs(2000);
        hold(1);
        feed("owl", 1);
        waitMs(2000);
        feed("owl (again, inside the cooldown: expect refusal)", 1);
        for (int i = 2; i <= 6; i++) {
            waitMs(61_000);
            cmd("tp @e[type=wizards_and_beasts:owl,sort=nearest,limit=1] ~2 ~ ~");
            waitMs(1500);
            feed("owl #" + i, 1);
        }
        followTest("owl");
        }
        // ---- 5b.
        if (want("5")) {
        step("5b-house-cup-with-points");
        readProphet("standings after bonding work (points earned in play)");
        cmd("time add 168000");
        waitChat("the Cup is settled with a winner (toast/chat)", "(?i)house cup|wins the", 20_000);
        readProphet("Prophet after the second cycle (Cup story)");
        }
        // ---- 10. Brooms ------------------------------------------------------------------------------------------
        if (want("10")) {
        step("10-brooms");
        broomRun("wizards_and_beasts:broom", 600);
        cmd("give @s wizards_and_beasts:ministry_license_scroll[wizards_and_beasts:license_data={type:\"broom\","
                + "issued_to:\"" + UUID_A + "\"}]");
        broomRun("wizards_and_beasts:firebolt", 800);
        run("gusts", mc -> log("NOTE gust blend vs stutter not judgeable: hidden client is muted; judge from the "
                + "broom_wind_* event cadence logged above"));

        }
        // ---- w. Wand model poses (not a checklist step): in hand, on a shelf, on the ground --------------------------
        if (want("w")) {
        step("w-wand-look");
        arena(1200);
        cmd("clear @s");
        cmd("wandb item wand give holly phoenix_feather");
        waitMs(1000);
        hold(0);
        first();
        run("look ahead", mc -> mc.player.setXRot(10));
        waitMs(1000);
        shot("w_wand_first_person");
        cmd("setblock 1202 150 0 minecraft:oak_shelf[facing=west]");
        cmd("data modify block 1202 150 0 Items set value [{Slot:1b,id:\"wizards_and_beasts:wand\",count:1}]");
        cmd("summon minecraft:item 1202 150 -2 {Item:{id:\"wizards_and_beasts:wand\",count:1},PickupDelay:32767s,Age:-32768s}");
        hold(8);
        cmd("tp @s 1200.5 150 -0.5");
        run("hide gui", mc -> mc.options.hideGui = true);
        run("look at shelf", mc -> mc.player.lookAt(EntityAnchorArgument.Anchor.EYES,
                new net.minecraft.world.phys.Vec3(1202.3, 150.5, -1.0)));
        waitMs(1500);
        shot("w_wand_shelf_ground");
        run("show gui", mc -> mc.options.hideGui = false);
        }
        // ---- 12. Wand tooltip ------------------------------------------------------------------------------------
        if (want("12")) {
        step("12-wand-tooltip");
        arena(1000);
        cmd("wandb magic spell learn diffindo");
        waitMs(1000);
        assign(1, "diffindo");
        cmd("summon minecraft:iron_golem 1004 150 0 {NoAI:1b}");
        waitMs(2000);
        hold(0);
        tooltip("intact wand");
        aimAt("iron_golem");
        healthBefore("iron_golem");
        cast(1, 10);
        waitMs(3000);
        healthAfter("iron_golem", "intact wand diffindo");
        cmd("item modify entity @s weapon.mainhand {function:\"minecraft:set_components\",components:"
                + "{\"wizards_and_beasts:wand_integrity\":0.5f}}");
        waitMs(1500);
        tooltip("cracked wand (integrity 0.5)");
        waitMs(6000);
        aimAt("iron_golem");
        healthBefore("iron_golem");
        cast(1, 10);
        waitMs(3000);
        healthAfter("iron_golem", "cracked wand diffindo");
        cmd("item modify entity @s weapon.mainhand {function:\"minecraft:set_components\",components:"
                + "{\"wizards_and_beasts:wand_integrity\":1.0f}}");
        cmd("kill @e[type=minecraft:iron_golem]");

        }
        // ---- 11. Formal duel -------------------------------------------------------------------------------------
        if (want("11")) {
        step("11-formal-duel");
        awaitPeer("kneazledone", 25 * 60_000);
        arena(1200);
        signal("duel");
        awaitPeer("induel", 60_000);
        waitMs(2000);
        cmd("wandb magic duel challenge NovB");
        waitChat("duel opens with the bow / 3-2-1", "(?i)bow|3", 30_000);
        waitMs(8000);
        shot("11_duel");
        cmd("wandb magic duel yield");
        waitChat("yield ends the duel", "(?i)yield", 10_000);
        waitMs(2000);
        cmd("wandb ministry record NovA");
        waitMs(2000);
        signal("dueldone");

        }
        // ---- 13. Killing Curse -----------------------------------------------------------------------------------
        if (want("13")) {
        step("13-killing-curse");
        cmd("wandb admin module set dark_arts enabled");
        cmd("wandb admin module set ministry enabled");
        cmd("wandb admin module set azkaban enabled");
        run("modules", mc -> log("NOTE Ministry and Azkaban modules ship DISABLED; enabled here for steps 13, 16, 17"));
        // Switching modules on is heavy on the server; let it settle before timing anything.
        waitChat("Azkaban module enabled", "(?i)Azkaban .*enabled", 60_000);
        waitMs(10_000);
        waitMs(1500);
        cmd("wandb magic spell learn avada_kedavra");
        waitMs(1000);
        assign(2, "avada_kedavra");
        arena(1400);
        cmd("summon minecraft:sheep 1410 150 0 {NoAI:1b}");
        cmd("summon minecraft:cow 1405 150 0 {NoAI:1b}");
        waitMs(2000);
        hold(0);
        aimAt("sheep");
        cast(2, 30);
        waitMs(3000);
        waitUntil("the mob in the path (cow) took the curse", 2000, mc -> nearest(mc, "cow") == null);
        waitUntil("the target behind it (sheep) lived", 2000, mc -> nearest(mc, "sheep") != null);
        cmd("kill @e[type=minecraft:sheep]");
        cmd("fill 1405 150 -2 1405 154 2 minecraft:stone");
        cmd("summon minecraft:sheep 1410 150 0 {NoAI:1b}");
        waitMs(62_000);
        aimAt("sheep");
        cast(2, 30);
        waitMs(3000);
        waitUntil("a wall still stops the curse (sheep behind the wall lives)", 2000,
                mc -> nearest(mc, "sheep") != null);
        readProphet("standings after the Unforgivable (house should have lost points)");
        cmd("kill @e[type=minecraft:sheep]");

        }
        // ---- 14. Fiendfyre ---------------------------------------------------------------------------------------
        if (want("14")) {
        step("14-fiendfyre");
        cmd("wandb magic spell learn fiendfyre");
        waitMs(1000);
        assign(2, "fiendfyre");
        arena(1600);
        cmd("effect give @s minecraft:fire_resistance 300 0 true");
        cmd("summon minecraft:item 1606 150 0 {Item:{id:\"wizards_and_beasts:slytherins_locket\",count:1},"
                + "PickupDelay:32767}");
        waitMs(2000);
        hold(0);
        run("aim", mc -> mc.player.lookAt(EntityAnchorArgument.Anchor.EYES,
                new net.minecraft.world.phys.Vec3(1606, 150.2, 0)));
        cast(2, 20);
        waitMs(1500);
        cmd("tp @s 1594 150 0 -90 10");
        waitMs(2000);
        third();
        shot("14_fiendfyre");
        first();
        waitMs(20_000);
        run("fiendfyre", mc -> log("fiendfyre entities near: {}", countNear(mc, "fiendfyre", 64)));
        run("locket", mc -> log("locket item still lying there: {}", countNear(mc, "item", 64)));
        cmd("kill @e[type=wizards_and_beasts:fiendfyre]");

        }
        // ---- 15. Amortentia --------------------------------------------------------------------------------------
        if (want("15")) {
        step("15-amortentia");
        arena(1800);
        signal("amort");
        awaitPeer("inamort", 60_000);
        cmd("item replace entity @s hotbar.4 with wizards_and_beasts:brew"
                + "[wizards_and_beasts:brew_id=\"wizards_and_beasts:amortentia\"]");
        waitMs(1500);
        hold(4);
        run("sneak", mc -> mc.options.keyShift.setDown(true));
        waitMs(500);
        run("sniff", mc -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
        waitMs(500);
        run("unsneak", mc -> mc.options.keyShift.setDown(false));
        waitMs(2500);
        run("scents", mc -> log("NOTE three scents expected above, one naming A's house ({})",
                HouseService.houseOf(mc.player)));
        run("aim at B", mc -> {
            Player b = peer(mc);
            if (b == null) {
                log("FAIL B not in view for the hair");
                return;
            }
            mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, b.getEyePosition());
            mc.gameMode.interact(mc.player, b, InteractionHand.MAIN_HAND);
        });
        waitMs(2000);
        tooltipHeld("Amortentia after B's hair");
        holdUse(45);
        waitMs(1500);
        signal("drank");
        lookAtPeer();
        shot("15_drinker_view");
        waitMs(8000);
        awaitPeer("amortdone", 60_000);

        }
        // ---- 16. Obliviator --------------------------------------------------------------------------------------
        if (want("16")) {
        step("16-obliviator");
        arena(2000);
        cmd("wandb admin module set ministry enabled");
        waitMs(5000);
        cmd("wandb magic spell learn diffindo");
        waitMs(1000);
        assign(1, "diffindo");
        cmd("summon minecraft:villager 2006 150 0 {NoAI:1b}");
        waitMs(2000);
        hold(0);
        aimAt("villager");
        cast(1, 10);
        waitMs(2000);
        run("wait", mc -> log("waiting ~75 s for the Muggle report"));
        waitUntil("an Obliviator arrives", 100_000, mc -> nearest(mc, "obliviator") != null);
        waitMs(10_000);
        shot("16_obliviator");
        cmd("wandb ministry record NovA");
        waitMs(3000);

        }
        // ---- 17. Painful memories --------------------------------------------------------------------------------
        if (want("17")) {
        step("17-painful-memories");
        arena(2200);
        cmd("wandb admin module set ministry enabled");
        cmd("wandb admin module set azkaban enabled");
        waitMs(5000);
        cmd("effect give @s minecraft:health_boost 300 4 true");
        cmd("effect give @s minecraft:regeneration 300 1 true");
        cmd("summon wizards_and_beasts:dementor 2203 151 0");
        waitChat("a painful memory is recorded (Dementor)", "(?i)memory you would rather not keep", 60_000);
        cmd("kill @e[type=wizards_and_beasts:dementor]");
        waitMs(3000);
        // Near death is the other route: a blow of two hearts or more that leaves two hearts or less.
        cmd("effect clear @s minecraft:health_boost");
        cmd("effect clear @s minecraft:regeneration");
        cmd("effect give @s minecraft:instant_health 1 10 true");
        waitMs(2000);
        cmd("damage @s 17 minecraft:generic");
        waitChat("a painful memory is recorded (near death)", "(?i)memory you would rather not keep", 5000);
        cmd("effect give @s minecraft:instant_health 1 10 true");
        cmd("effect give @s minecraft:health_boost 300 4 true");
        cmd("effect give @s minecraft:regeneration 300 1 true");
        waitMs(2000);
        cmd("summon wizards_and_beasts:swooping_evil 2203 151 0");
        waitChat("a Swooping Evil's sting removes the newest one", "(?i)sting draws a bad memory", 90_000);
        cmd("kill @e[type=wizards_and_beasts:swooping_evil]");
        run("patronus", mc -> log("NOT CHECKED Patronus is harder with a painful memory: the penalty is server-only "
                + "(MemoryService.patronusMemoryPenalty), no command or client signal reads it"));

        }
        signal("end");
        waitMs(3000);
    }

    // ================================================================================================================
    // Player B
    // ================================================================================================================

    private static void buildB() {
        step("1-first-join");
        waitUntil("B: heritage ceremony screen opens on first join", 60_000,
                mc -> screenIs(mc, "HeritageSelectionScreen"));
        pickWizardkind();

        // ---- 4.
        if (want("4")) {
        step("4-seen-by-others");
        awaitPeer("step4", 30 * 60_000);
        cmd("tp @s NovA");
        waitMs(1500);
        cmd("tp @s ~3 ~ ~");
        equipNecklace("wizards_and_beasts:scarf");
        waitMs(2000);
        logScarf("B own scarf, unsorted", true);
        signal("scarfon");
        awaitPeer("sawgrey", 60_000);
        cmd("item replace entity @s armor.head with wizards_and_beasts:sorting_hat");
        waitUntil("B: Sorting screen opens", 15_000, mc -> screenIs(mc, "SortingScreen"));
        run("take the Hat's choice", mc -> ClientPacketDistributor.sendToServer(new SortingChoiceC2SPayload(false)));
        waitUntil("B has a house", 10_000, mc -> HouseService.houseOf(mc.player) != null);
        cmd("item replace entity @s armor.head with air");
        signal("sorted");

        }
        // ---- 9.
        if (want("9")) {
        step("9-kneazle");
        awaitPeer("kneazle", 30 * 60_000);
        arena(3000);
        cmd("summon wizards_and_beasts:kneazle 3004 150 0");
        cmd("item replace entity @s hotbar.1 with minecraft:cod 32");
        waitMs(2000);
        hold(1);
        feed("kneazle", 1);
        waitMs(2000);
        feed("kneazle (again, inside the cooldown: expect hiss)", 1);
        for (int i = 2; i <= 10; i++) {
            waitMs(91_000);
            cmd("tp @e[type=wizards_and_beasts:kneazle,sort=nearest,limit=1] ~2 ~ ~");
            waitMs(1500);
            feed("kneazle #" + i, 1);
        }
        followTest("kneazle");
        signal("kneazledone");

        }
        // ---- 11.
        if (want("11")) {
        step("11-formal-duel");
        awaitPeer("duel", 30 * 60_000);
        cmd("tp @s NovA");
        waitMs(1000);
        cmd("tp @s ~6 ~ ~");
        signal("induel");
        waitChat("B: challenge received", "(?i)challeng", 60_000);
        cmd("wandb magic duel accept");
        waitChat("B: bow / countdown", "(?i)bow|3", 30_000);
        lookAtPeer();
        shot("11_duel_b");
        awaitPeer("dueldone", 120_000);

        }
        // ---- 15.
        if (want("15")) {
        step("15-amortentia");
        awaitPeer("amort", 30 * 60_000);
        cmd("tp @s NovA");
        waitMs(1000);
        cmd("tp @s ~3 ~ ~");
        signal("inamort");
        awaitPeer("drank", 120_000);
        waitMs(1500);
        lookAtPeer();
        shot("15_target_view");
        run("note", mc -> log("NOTE B must see no hearts (compare 15_target_view with A's 15_drinker_view)"));
        waitMs(3000);
        signal("amortdone");
        }

        step("wait-end");
        awaitPeer("end", 60 * 60_000);
    }

    // ================================================================================================================
    // Helpers
    // ================================================================================================================

    private static void pickWizardkind() {
        run("pick wizardkind", mc -> ClientPacketDistributor.sendToServer(
                new HeritageSelectC2SPayload("wizardkind", "half_blood", "")));
        waitMs(2500);
        run("close ceremony", mc -> {
            log("screen after pick: {}", mc.screen == null ? "none" : mc.screen.getClass().getSimpleName());
            mc.setScreen(null);
        });
    }

    /** A clean stone floor at y 149 and open air above, A standing at (x, 150, 0) facing east. */
    private static void arena(int x) {
        // Stand there first: a fill only reaches loaded chunks.
        cmd("effect give @s minecraft:slow_falling 6 0 true");
        cmd("tp @s " + x + " 150 0 -90 0");
        waitMs(3000);
        cmd("fill " + (x - 8) + " 149 -8 " + (x + 30) + " 149 8 minecraft:stone");
        cmd("fill " + (x - 8) + " 150 -8 " + (x + 30) + " 158 8 minecraft:air");
        cmd("tp @s " + x + " 150 0 -90 0");
        waitMs(1500);
    }

    private static void hold(int slot) {
        run("hold " + slot, mc -> mc.player.getInventory().setSelectedSlot(slot));
        waitMs(300);
    }

    private static void holdItem(String path) {
        run("hold " + path, mc -> {
            for (int i = 0; i < 9; i++) {
                if (idOf(mc.player.getInventory().getItem(i).getItem()).endsWith(path)) {
                    mc.player.getInventory().setSelectedSlot(i);
                    log("holding {} in slot {}", path, i);
                    return;
                }
            }
            log("FAIL {} not in hotbar", path);
        });
        waitMs(300);
    }

    /** Starts using the held item and keeps the use key down for {@code ticks}, then lets go. */
    private static void holdUse(int ticks) {
        run("use", mc -> {
            mc.options.keyUse.setDown(true);
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        });
        waitMs(ticks * 50L);
        run("let go", mc -> mc.options.keyUse.setDown(false));
        waitMs(300);
    }

    private static void assign(int slot, String spell) {
        run("assign " + spell, mc -> ClientPacketDistributor.sendToServer(new SpellAssignC2SPayload(slot, spell)));
        waitMs(500);
    }

    /** Selects the wheel slot and casts it with the wand in slot 0, holding for {@code ticks}. */
    private static void cast(int slot, int ticks) {
        run("select " + slot, mc -> ClientPacketDistributor.sendToServer(new SpellSelectC2SPayload(slot)));
        waitMs(400);
        hold(0);
        run("wand state", mc -> log("casting slot {} holding {} (using={})", slot,
                idOf(mc.player.getMainHandItem().getItem()), mc.player.isUsingItem()));
        holdUse(ticks);
    }

    /** Submits the server's own path back on the open trace screen, after most of the time allowed. */
    private static void traceFromScreen() {
        long[] waitTicks = {0};
        SpellTraceOpenS2CPayload[] held = {null};
        run("read challenge", mc -> {
            try {
                var f = mc.screen.getClass().getDeclaredField("challenge");
                f.setAccessible(true);
                held[0] = (SpellTraceOpenS2CPayload) f.get(mc.screen);
                waitTicks[0] = Math.max(20, held[0].timeLimitTicks() / 2);
                log("challenge {} spell {} difficulty {} limit {} ticks, {} points; SHORTCUT the probe traces the "
                        + "server's own path after {} ticks", held[0].challengeId(), held[0].spellId(),
                        held[0].difficulty(), held[0].timeLimitTicks(), held[0].points().length / 2, waitTicks[0]);
            } catch (ReflectiveOperationException | ClassCastException e) {
                log("FAIL could not read the trace challenge: {}", e.toString());
            }
        });
        waitDynamic(waitTicks);
        run("submit", mc -> {
            if (held[0] != null) {
                ClientPacketDistributor.sendToServer(new SpellTraceSubmitC2SPayload(held[0].challengeId(),
                        held[0].points()));
            }
        });
    }

    /** Waits a duration only known once an earlier action has run. */
    private static void waitDynamic(long[] ticks) {
        long[] until = {-1};
        waitUntil("trace pace", 120_000, mc -> {
            long now = System.currentTimeMillis();
            if (until[0] < 0) {
                until[0] = now + ticks[0] * 50L;
            }
            return now >= until[0];
        });
    }

    private static void equipNecklace(String item) {
        cmd("item replace entity @s hotbar.6 with " + item);
        waitMs(1000);
        equipNecklaceFromHotbar(6);
    }

    /** Takes the worn necklace off through the wardrobe: a shift-click on its worn slot. */
    private static void unequipNecklace() {
        run("open wardrobe", mc -> ClientPacketDistributor.sendToServer(
                at.koopro.wizardsandbeasts.network.equipment.OpenWardrobeC2SPayload.INSTANCE));
        waitMs(2000);
        run("take scarf off", mc -> {
            if (!(mc.player.containerMenu instanceof at.koopro.wizardsandbeasts.equipment.curios.WardrobeMenu menu)) {
                log("FAIL wardrobe did not open ({})", mc.player.containerMenu);
                return;
            }
            for (int i = 0; i < at.koopro.wizardsandbeasts.equipment.WardrobeLayout.WARDROBE_SLOTS; i++) {
                if (idOf(menu.slots.get(i).getItem().getItem()).endsWith(":scarf")) {
                    mc.gameMode.handleInventoryMouseClick(menu.containerId, i, 0,
                            net.minecraft.world.inventory.ClickType.QUICK_MOVE, mc.player);
                    log("took the worn scarf off (wardrobe slot {})", i);
                    return;
                }
            }
            log("FAIL no worn scarf found in the wardrobe");
        });
        waitMs(1500);
        run("close wardrobe", mc -> mc.player.closeContainer());
        waitMs(1000);
    }

    /**
     * Puts the hotbar stack in its wardrobe (Curios) slot the way a player does: opens the wardrobe with the real
     * packet and shift-clicks the stack, so the menu's server-side quick move picks the slot (as WardrobeMpProbe).
     */
    private static void equipNecklaceFromHotbar(int slot) {
        run("open wardrobe", mc -> ClientPacketDistributor.sendToServer(
                at.koopro.wizardsandbeasts.network.equipment.OpenWardrobeC2SPayload.INSTANCE));
        waitMs(2000);
        run("shift-click scarf", mc -> {
            if (!(mc.player.containerMenu instanceof at.koopro.wizardsandbeasts.equipment.curios.WardrobeMenu menu)) {
                log("FAIL wardrobe did not open ({})", mc.player.containerMenu);
                return;
            }
            ItemStack want = mc.player.getInventory().getItem(slot);
            if (want.isEmpty()) {
                log("FAIL hotbar slot {} is empty, nothing to wear", slot);
                return;
            }
            for (int i = at.koopro.wizardsandbeasts.equipment.WardrobeLayout.WARDROBE_SLOTS; i < menu.slots.size(); i++) {
                if (ItemStack.isSameItemSameComponents(menu.slots.get(i).getItem(), want)) {
                    mc.gameMode.handleInventoryMouseClick(menu.containerId, i, 0,
                            net.minecraft.world.inventory.ClickType.QUICK_MOVE, mc.player);
                    log("shift-clicked {} from menu slot {}", idOf(want.getItem()), i);
                    return;
                }
            }
            log("FAIL scarf not found in the wardrobe's inventory rows");
        });
        waitMs(1500);
        run("close wardrobe", mc -> mc.player.closeContainer());
        waitMs(1000);
    }

    private static Optional<?> livery(Player who) {
        ItemStack scarf = EquipmentAPI.getEquippedNecklace(who);
        if (scarf.isEmpty() || !(scarf.getItem() instanceof WizardArmorItem item)) {
            return Optional.empty();
        }
        return Wardrobe.wornLivery("scarf", item.defaultLivery(), Outfit.of(scarf).livery(), HouseService.houseOf(who));
    }

    private static void logScarf(String what, boolean expectPlain) {
        run("scarf", mc -> logLivery(what, mc.player, expectPlain));
    }

    private static void logPeerScarf(String what, boolean expectPlain) {
        run("peer scarf", mc -> {
            Player b = peer(mc);
            if (b == null) {
                log("FAIL {}: peer not in view", what);
                return;
            }
            logLivery(what, b, expectPlain);
        });
    }

    private static void logLivery(String what, Player who, boolean expectPlain) {
        ItemStack scarf = EquipmentAPI.getEquippedNecklace(who);
        Optional<?> l = livery(who);
        House house = HouseService.houseOf(who);
        log("{}: necklace={} house={} livery={}", what, idOf(scarf.getItem()), house, l);
        if (scarf.isEmpty()) {
            check(false, what + " (no scarf worn)");
        } else if (expectPlain) {
            check(l.isEmpty() || !l.get().toString().contains("house_"), what);
        } else {
            check(house != null && l.isPresent() && l.get().equals(house.livery()), what);
        }
    }

    private static void logScarfOtherHouse() {
        run("other-house scarf", mc -> {
            House own = HouseService.houseOf(mc.player);
            Optional<?> l = livery(mc.player);
            log("crafted other-house scarf on A: livery={} own house livery={}", l, own == null ? "-" : own.livery());
            check(l.isPresent() && own != null && !l.get().equals(own.livery()),
                    "a scarf crafted in another house's colours keeps them");
        });
    }

    private static @Nullable Player peer(Minecraft mc) {
        for (Player p : mc.level.players()) {
            if (p != mc.player && (PEER.isEmpty() || p.getName().getString().equals(PEER))) {
                return p;
            }
        }
        return null;
    }

    private static void lookAtPeer() {
        run("look at peer", mc -> {
            Player b = peer(mc);
            if (b != null) {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, b.getEyePosition());
            }
        });
        waitMs(500);
    }

    private static void third() {
        run("third person", mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        waitMs(1200);
    }

    private static void first() {
        run("first person", mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
    }

    private static boolean screenIs(Minecraft mc, String simpleName) {
        return mc.screen != null && mc.screen.getClass().getSimpleName().equals(simpleName);
    }

    private static boolean hasEffect(LivingEntity e, String path) {
        return e.getActiveEffects().stream().anyMatch(i -> i.getEffect().getRegisteredName().endsWith(":" + path));
    }

    private static String idOf(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    private static @Nullable Entity nearest(Minecraft mc, String typePath) {
        Entity best = null;
        double bestD = Double.MAX_VALUE;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().equals(typePath) && e.isAlive()) {
                double d = e.distanceToSqr(mc.player);
                if (d < bestD) {
                    bestD = d;
                    best = e;
                }
            }
        }
        return best;
    }

    private static int countNear(Minecraft mc, String typePath, double r) {
        int n = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().equals(typePath)
                    && e.distanceTo(mc.player) < r) {
                n++;
            }
        }
        return n;
    }

    private static void aimAt(String typePath) {
        run("aim at " + typePath, mc -> {
            Entity t = nearest(mc, typePath);
            if (t == null) {
                log("FAIL nothing to aim at ({})", typePath);
                return;
            }
            mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, t.position().add(0, t.getBbHeight() * 0.6, 0));
        });
        waitMs(300);
    }

    private static final float[] HEALTH = {0};

    private static void healthBefore(String typePath) {
        run("health before", mc -> {
            Entity t = nearest(mc, typePath);
            HEALTH[0] = t instanceof LivingEntity l ? l.getHealth() : -1;
        });
    }

    private static void healthAfter(String typePath, String what) {
        run("health after", mc -> {
            Entity t = nearest(mc, typePath);
            float now = t instanceof LivingEntity l ? l.getHealth() : -1;
            log("{}: target health {} -> {} (lost {})", what, HEALTH[0], now, HEALTH[0] - now);
        });
    }

    private static void tooltip(String what) {
        run("tooltip", mc -> {
            ItemStack s = mc.player.getMainHandItem();
            List<Component> lines = s.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player,
                    TooltipFlag.Default.NORMAL);
            StringBuilder b = new StringBuilder();
            for (Component c : lines) {
                b.append(" | ").append(c.getString());
            }
            log("tooltip {}:{}", what, b);
            // The figures (Stability among them) show only with Shift held and the Wandlore figures node; the
            // probe cannot hold a real key, so it writes the lines that view would add.
            StringBuilder fig = new StringBuilder();
            var regs = mc.level.registryAccess();
            at.koopro.wizardsandbeasts.wand.WandCastLines.append(
                    at.koopro.wizardsandbeasts.wand.cast.WandStatsResolver.resolve(s, regs),
                    at.koopro.wizardsandbeasts.wand.cast.WandCastContribution.stability(s, regs),
                    c -> fig.append(" | ").append(c.getString()));
            log("tooltip {} figures view (Shift + Wandlore):{}", what, fig);
        });
    }

    private static void tooltipHeld(String what) {
        tooltip(what);
    }

    private static void readProphet(String what) {
        cmd("item replace entity @s hotbar.8 with wizards_and_beasts:daily_prophet");
        waitMs(1000);
        hold(8);
        run("read prophet", mc -> {
            log("reading the Prophet: {}", what);
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
        });
        waitMs(3000);
        run("close", mc -> {
            if (mc.screen != null) {
                log("prophet screen {}", mc.screen.getClass().getSimpleName());
                shot("prophet_" + System.currentTimeMillis() % 100000);
                mc.setScreen(null);
            }
        });
        hold(0);
    }

    private static void feed(String what, int slot) {
        run("feed " + what, mc -> {
            String type = what.split(" ")[0];
            Entity t = nearest(mc, type);
            if (t == null) {
                log("FAIL no {} to feed", type);
                return;
            }
            mc.player.getInventory().setSelectedSlot(slot);
            mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, t.position().add(0, t.getBbHeight() * 0.5, 0));
            var r = mc.gameMode.interact(mc.player, t, InteractionHand.MAIN_HAND);
            log("fed {} at {} blocks: {}", what, String.format("%.1f", t.distanceTo(mc.player)), r);
        });
        waitMs(1500);
    }

    /** Walks away from the pet and logs whether it closes the gap over 20 seconds. */
    private static void followTest(String typePath) {
        double[] start = {-1};
        run("walk away", mc -> {
            mc.player.connection.sendCommand("tp @s ~12 ~ ~");
        });
        waitMs(2000);
        run("gap0", mc -> {
            Entity t = nearest(mc, typePath);
            start[0] = t == null ? -1 : t.distanceTo(mc.player);
            log("{} gap right after walking away: {}", typePath, String.format("%.1f", start[0]));
        });
        waitMs(20_000);
        run("gap1", mc -> {
            Entity t = nearest(mc, typePath);
            double gap = t == null ? -1 : t.distanceTo(mc.player);
            log("{} gap after 20 s: {}", typePath, String.format("%.1f", gap));
            check(t != null && gap < 6 && gap < start[0], typePath + " follows after the feeds");
        });
        third();
        shot("09_" + typePath + "_follow");
        first();
    }

    private static void broomRun(String broomId, int x) {
        arena(x);
        // A wide floor and a long slow fall: a broom drifts, and a dismount must not end in the void.
        cmd("fill " + (x - 40) + " 149 -30 " + (x + 40) + " 149 30 minecraft:stone");
        cmd("fill " + (x + 14) + " 150 -10 " + (x + 14) + " 160 10 minecraft:stone");
        cmd("effect give @s minecraft:slow_falling 120 0 true");
        cmd("wandb item broom give NovA \"" + broomId + "\"");
        cmd("item replace entity @s hotbar.7 with wizards_and_beasts:broom_polish");
        waitMs(1500);
        holdItem("wizards_and_beasts:broom");
        run("mount", mc -> mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND));
        waitMs(2000);
        run("mounted?", mc -> log("{} mounted: {} vehicle={}", broomId, mc.player.isPassenger(),
                mc.player.getVehicle() == null ? "-" : BuiltInRegistries.ENTITY_TYPE.getKey(mc.player.getVehicle().getType())));
        // low speed into the wall
        run("forward", mc -> mc.options.keyUp.setDown(true));
        waitMs(6000);
        run("stop", mc -> mc.options.keyUp.setDown(false));
        waitMs(2000);
        third();
        shot("10_" + broomId.substring(NS.length()) + "_low");
        first();
        // back off, then boost into it
        run("back", mc -> mc.options.keyDown.setDown(true));
        waitMs(5000);
        run("stop back", mc -> mc.options.keyDown.setDown(false));
        run("boost", mc -> {
            mc.options.keyUp.setDown(true);
            mc.options.keySprint.setDown(true);
        });
        waitMs(5000);
        run("stop boost", mc -> {
            mc.options.keyUp.setDown(false);
            mc.options.keySprint.setDown(false);
        });
        waitMs(2000);
        run("dismount", mc -> mc.options.keyShift.setDown(true));
        waitMs(600);
        run("undismount", mc -> mc.options.keyShift.setDown(false));
        waitMs(2000);
        holdItem("broom_polish");
        run("polish", mc -> {
            Entity broom = null;
            for (Entity e : mc.level.entitiesForRendering()) {
                String p = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
                if (p.contains("broom") && e.distanceTo(mc.player) < 12) {
                    broom = e;
                }
            }
            if (broom == null) {
                log("FAIL no broom entity near to polish");
                return;
            }
            mc.player.lookAt(EntityAnchorArgument.Anchor.EYES, broom.position());
            log("polish: {}", mc.gameMode.interact(mc.player, broom, InteractionHand.MAIN_HAND));
        });
        waitMs(2000);
        run("tidy", mc -> mc.player.connection.sendCommand("kill @e[type=!minecraft:player,distance=..40]"));
        cmd("clear @s wizards_and_beasts:broom_polish");
        hold(0);
    }

    private static @Nullable String lastChatMatching(String regex) {
        return NovemberSmokeProbe.lastChat(regex);
    }

}
