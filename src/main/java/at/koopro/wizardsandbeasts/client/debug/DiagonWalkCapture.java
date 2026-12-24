package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.diagon.DiagonAlley;
import at.koopro.wizardsandbeasts.effect.ModEffects;
import at.koopro.wizardsandbeasts.skill.SkillSystemAPI;
import com.mojang.logging.LogUtils;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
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
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Walks a real client into Diagon Alley and out again: the bar of a Leaky Cauldron placed from its own template, the
 * back door used the way a player uses it (the block's own use), the passage between the two worlds, the yard and its
 * wall, the alley, and back through the yard's door to the bar. Shots go to {@code screenshots/diagon_walk}.
 *
 * <p>Development only, inert unless {@code WB_DIAGON_WALK} is set; {@code WB_DIAGON_WALK_WORLD} names a save that must
 * exist (default {@code wb_entity_showcase}). {@code keepers} photographs every shop whose post came with layout 13 and
 * uses its keepers in Survival; with {@code WB_DIAGON_WALK_WORLD} it opens that save instead of a fresh world.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class DiagonWalkCapture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean ENABLED = System.getenv("WB_DIAGON_WALK") != null && !FMLEnvironment.isProduction();
    private static final Identifier PUB = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID,
            "diagon_alley/leaky_cauldron/a");
    /** The pub's back door, lower half, in its template; it faces into the bar (south). */
    private static final BlockPos PUB_DOOR = new BlockPos(2, 1, 0);

    private record Step(String shot, int ticks, Consumer<ServerPlayer> server) {}

    /** {@code WB_DIAGON_WALK=find}: the naturally generated pub, found the way the world finds it, and its Floo entry. */
    private static final List<Step> FIND = List.of(
            new Step("", 40, DiagonWalkCapture::findPub),
            new Step("", 60, p -> lookPub(p, 4, 1, 22, 180f)),
            new Step("natural_front", 10, p -> {}),
            new Step("", 30, p -> lookPub(p, -6, 3, 24, -150f)),
            new Step("natural_quarter", 10, p -> {}),
            new Step("", 30, DiagonWalkCapture::checkHearth),
            new Step("natural_from_hearth", 10, p -> {}));
    private static final List<Step> WALK = List.of(
            new Step("", 60, DiagonWalkCapture::stage),
            new Step("", 30, p -> lookPub(p, 4, 1, 11, 180f)),
            new Step("pub_bar", 10, p -> {}),
            new Step("", 30, p -> lookPub(p, 2, 1, 1, 180f)),
            new Step("", 3, DiagonWalkCapture::useBackDoor),
            new Step("passage", 6, p -> {}),
            new Step("", 40, p -> {}),
            new Step("yard", 10, p -> {}),
            new Step("", 20, p -> lookPocket(p, 5.5, 7, 17.5, -90f, -5f)),
            new Step("wall", 10, p -> {}),
            new Step("", 2, DiagonWalkCapture::tapKey),
            new Step("arch_a", 4, p -> {}),
            new Step("arch_b", 5, p -> {}),
            new Step("arch_c", 5, p -> {}),
            new Step("arch_d", 6, p -> {}),
            new Step("arch_e", 8, p -> {}),
            new Step("arch_open", 14, p -> {}),
            new Step("", 10, p -> lookPocket(p, 15.5, 7, 17.5, 90f, -3f)),
            new Step("arch_from_street", 10, p -> {}),
            new Step("", 5, p -> lookPocket(p, 5.5, 7, 17.5, -90f, -5f)),
            new Step("", 105, p -> {}),
            new Step("close_a", 5, p -> {}),
            new Step("close_b", 5, p -> {}),
            new Step("close_c", 5, p -> {}),
            new Step("close_d", 5, p -> {}),
            new Step("close_e", 8, p -> {}),
            new Step("closed", 20, p -> {}),
            new Step("", 30, p -> lookPocket(p, 13.0, 7, 18.0, -90f, -6f)),
            new Step("alley", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 17.5, 7, 20.5, 180f, -14f)),
            new Step("ollivanders", 10, p -> {}),
            // Wardrobe 2.0 W8: Madam Malkin's is staffed; inside, facing her counter, and who keeps which post.
            new Step("", 30, p -> lookPocket(p, 59.5, 7, 13.0, 180f, 4f)),
            new Step("malkins_counter", 10, DiagonWalkCapture::logKeepers),
            new Step("", 30, p -> lookPocket(p, 24.0, 7, 19.0, -88f, -6f)),
            new Step("street_1", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 38.0, 7, 19.0, -80f, -8f)),
            new Step("street_bend", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 49.5, 7, 18.5, 0f, -6f)),
            new Step("knockturn_mouth", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 49.5, 7, 30.5, 0f, -10f)),
            new Step("knockturn_lane", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 49.5, 7, 55.5, 0f, -65f)),
            new Step("knockturn_sky", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 49.5, 7, 64.5, 0f, -15f)),
            new Step("borgin_front", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 49.5, 7, 71.5, 0f, -8f)),
            new Step("borgin_inside", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 47.5, 7, 74.5, -90f, -5f)),
            new Step("borgin_cabinet", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 49.5, 7, 62.5, 180f, -6f)),
            new Step("knockturn_back", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 66.0, 7, 24.0, -85f, -8f)),
            new Step("gringotts", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 76.0, 7, 25.5, -90f, -22f)),
            new Step("gringotts_steps", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 98.5, 9, 26.0, -90f, -5f)),
            new Step("gringotts_hall", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 104.5, 9, 25.5, 180f, -10f)),
            new Step("gringotts_counter", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 110.5, 9, 26.0, -90f, 0f)),
            new Step("gringotts_vaults", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 53.5, 7, 22.5, 150f, -14f)),
            new Step("shops_north", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 50.0, 7, 20.0, -45f, -15f)),
            new Step("shops_south", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 17.5, 7, 11.0, 180f, 5f)),
            new Step("in_ollivanders", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 27.5, 7, 12.0, 180f, 5f)),
            new Step("in_slug_and_jiggers", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 59.5, 7, 9.5, 0f, 5f)),
            new Step("in_malkins", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 49.5, 7, 12.0, 180f, 5f)),
            new Step("in_quidditch", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 33.5, 7, 26.0, 0f, 5f)),
            new Step("in_potages", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 36.5, 7, 10.5, 180f, 5f)),
            new Step("in_flourish", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 68.0, 7, 15.5, 180f, 5f)),
            new Step("in_eeylops", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 58.5, 7, 30.0, 0f, -10f)),
            new Step("in_weasleys", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 58.5, 12, 28.5, 0f, 10f)),
            new Step("in_weasleys_gallery", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 24.5, 7, 27.0, 0f, 5f)),
            new Step("in_fortescues", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 42.0, 7, 27.0, 0f, 5f)),
            new Step("in_menagerie", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 78.5, 7, 33.0, 0f, 5f)),
            new Step("in_gambol", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 77.5, 7, 16.5, 180f, 5f)),
            new Step("in_daily_prophet", 10, p -> {}),
            new Step("", 30, p -> lookPocket(p, 80.5, 7, 25.0, 90f, -8f)),
            new Step("looking_back", 10, p -> {}),
            new Step("", 40, p -> {}),
            new Step("", 30, p -> lookPocket(p, 38.0, 7, 19.0, -80f, -14f)),
            new Step("", 20, p -> p.level().getServer().overworld().setDayTime(18000)),
            new Step("street_night", 10, p -> {}),
            new Step("", 5, p -> p.level().getServer().overworld().setDayTime(6000)),
            new Step("", 30, p -> lookPocket(p, 1.5, 7, 17.5, 90f, 0f)),
            new Step("yard_door", 10, p -> {}),
            new Step("", 3, DiagonWalkCapture::useYardDoor),
            new Step("", 45, p -> {}),
            new Step("back_in_bar", 10, p -> {}));

    /** A fresh world, natural pub and real round trip. Never teleport into the pocket to fake a failed crossing. */
    private static final List<Step> VERIFY = List.of(
            new Step("", 100, DiagonWalkCapture::findPub),
            new Step("", 60, p -> lookPub(p, 4, 1, 21, 180f)),
            new Step("pub_exterior", 10, p -> {}),
            new Step("", 40, p -> lookPub(p, -8, 4, 32, -148f)),
            new Step("pub_quarter", 10, p -> {}),
            new Step("", 30, DiagonWalkCapture::checkHearth),
            new Step("", 50, p -> lookPub(p, 4, 1, 11, 180f)),
            new Step("pub_bar", 10, p -> {}),
            new Step("", 30, p -> aimPub(p, 6, 10, 2, 6)),
            new Step("pub_landlord_door", 100, DiagonWalkCapture::logLandlord),
            new Step("", 100, DiagonWalkCapture::logLandlord),
            new Step("", 100, DiagonWalkCapture::logLandlord),
            new Step("", 100, DiagonWalkCapture::logLandlord),
            new Step("", 30, p -> aimPub(p, 4, 2, 2, 6)),
            new Step("pub_landlord_side", 10, p -> {}),
            new Step("", 20, DiagonWalkCapture::askAcrossTheBar),
            new Step("", 100, DiagonWalkCapture::logLandlord),
            new Step("", 25, p -> lookPub(p, 2, 1, 1, 180f)),
            new Step("", 110, DiagonWalkCapture::useBackDoor),
            new Step("", 1, p -> logStanding("through the back door", p)),
            new Step("yard", 10, p -> {}),
            new Step("", 35, p -> lookPocket(p, 5.5, 7, 17.5, -90f, -5f)),
            new Step("wall", 10, p -> {}),
            new Step("", 1, p -> logArch("before the tap", p)),
            new Step("", 48, DiagonWalkCapture::tapKey),
            new Step("", 1, p -> logArch("after the tap", p)),
            new Step("arch_open", 10, p -> {}),
            new Step("", 45, p -> lookPocket(p, 24.0, 7, 19.0, -88f, -6f)),
            new Step("street", 10, p -> {}),
            new Step("", 45, p -> lookPocket(p, 59.5, 7, 13.0, 180f, 4f)),
            new Step("", 5, DiagonWalkCapture::logKeepers),
            new Step("shop", 10, p -> {}),
            new Step("", 100, p -> {}),
            new Step("", 1, p -> logArch("ten seconds later", p)),
            new Step("", 40, p -> {
                lookPocket(p, 24.0, 7, 19.0, -88f, 16f);
                p.level().getServer().overworld().setDayTime(18000);
            }),
            new Step("before_lumos", 10, p -> {}),
            new Step("", 60, p -> {
                SkillSystemAPI.forceUnlock(p, "lumos_steady");
                SkillSystemAPI.forceUnlock(p, "lumos_corridor");
                p.addEffect(new MobEffectInstance(ModEffects.LUMOS_FIELD, 400));
            }),
            new Step("lumos", 10, p -> {}),
            new Step("", 10, p -> {
                BlockPos eye = BlockPos.containing(p.getEyePosition());
                long lights = BlockPos.betweenClosedStream(eye.offset(-4, -4, -4), eye.offset(4, 4, 4))
                        .filter(pos -> p.level().getBlockState(pos).is(Blocks.LIGHT)).count();
                LOGGER.info("Diagon walk: {} light blocks after holding Lumos still", lights);
                p.removeEffect(ModEffects.LUMOS_FIELD);
                p.level().getServer().overworld().setDayTime(6000);
            }),
            new Step("", 24, p -> lookPocket(p, 1.5, 7, 17.5, 90f, 0f)),
            new Step("", 90, DiagonWalkCapture::useYardDoor),
            new Step("", 1, p -> logStanding("through the yard door", p)),
            new Step("returned", 20, p -> {}));

    /** A shop as seen from its counter: its role, how many keep it, its first post in the template, and the customers' side. */
    private record Shop(String role, int keepers, BlockPos post, int front) {}

    private static final List<Shop> NEW_SHOPS = List.of(
            new Shop("quidditch_supplies", 1, new BlockPos(49, 6, 5), 1),
            new Shop("owl_emporium", 1, new BlockPos(67, 6, 9), 1),
            new Shop("prophet_office", 1, new BlockPos(77, 6, 10), 1),
            new Shop("twilfitt", 1, new BlockPos(15, 6, 32), -1),
            new Shop("fortescue", 1, new BlockPos(24, 6, 33), -1),
            new Shop("cauldron_shop", 1, new BlockPos(33, 6, 32), -1),
            new Shop("menagerie", 1, new BlockPos(42, 6, 33), -1),
            new Shop("weasleys", 2, new BlockPos(61, 6, 35), -1),
            new Shop("obscurus", 1, new BlockPos(69, 6, 37), -1),
            new Shop("jokeshop", 2, new BlockPos(77, 6, 39), -1));

    private static List<Step> keepers() {
        List<Step> steps = new java.util.ArrayList<>(List.of(
                new Step("", 100, DiagonWalkCapture::findPub),
                new Step("", 25, p -> lookPub(p, 2, 1, 1, 180f)),
                new Step("", 110, DiagonWalkCapture::useBackDoor),
                new Step("", 1, p -> logStanding("through the back door", p)),
                new Step("", 160, p -> lookPocket(p, 55.5, 7, 19.0, -90f, 0f)),
                new Step("", 5, DiagonWalkCapture::logStaff)));
        for (Shop shop : NEW_SHOPS) {
            steps.add(new Step("", 60, p -> lookOverCounter(p, shop)));
            steps.add(new Step("keepers_" + shop.role(), 10, p -> {}));
            for (int i = 0; i < shop.keepers(); i++) {
                int which = i;
                steps.add(new Step("", 20, p -> useKeeper(p, shop, which)));
                steps.add(new Step("keepers_" + shop.role() + "_board" + (which == 0 ? "" : "_" + (which + 1)), 5, p -> {}));
            }
        }
        steps.add(new Step("", 1200, p -> lookPocket(p, 55.5, 7, 19.0, -90f, 0f)));
        steps.add(new Step("", 5, DiagonWalkCapture::logStaff));
        steps.add(new Step("", 24, p -> lookPocket(p, 1.5, 7, 17.5, 90f, 0f)));
        steps.add(new Step("", 90, DiagonWalkCapture::useYardDoor));
        return List.copyOf(steps);
    }

    private static final List<Step> KEEPERS = keepers();

    /** The day or night, from now on, on which everybody of {@code roles} stands in Knockturn Alley: the clock is set to it. */
    private static void knockturnShift(ServerPlayer p, boolean night, String... roles) {
        ServerLevel overworld = p.level().getServer().overworld();
        for (long day = 0; day < 4000; day++) {
            long time = day * 24000L + (night ? 18000 : 6000);
            var shift = at.koopro.wizardsandbeasts.knockturn.KnockturnShifts.at(overworld.getSeed(), time);
            if (java.util.stream.Stream.of(roles).allMatch(shift::has)) {
                overworld.setDayTime(time);
                LOGGER.info("Diagon walk: Knockturn Alley on day {}: {}", day, shift);
                return;
            }
        }
        LOGGER.warn("Diagon walk: never a shift with {}", List.of(roles));
    }

    private static List<at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity>
            knockturnPeople(ServerPlayer p) {
        return p.level().getEntitiesOfClass(at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity.class,
                new net.minecraft.world.phys.AABB(DiagonAlley.ORIGIN.offset(46, 5, 24)).expandTowards(6, 6, 46),
                at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity::isVisitor);
    }

    private static void logKnockturn(ServerPlayer p) {
        LOGGER.info("Diagon walk: Knockturn Alley at {}: {}", p.level().getServer().overworld().getDayTime(),
                knockturnPeople(p).stream().map(npc -> npc.roleId() + " " + npc.blockPosition().subtract(DiagonAlley.ORIGIN)
                        .toShortString()).toList());
    }

    /** Before one of the lane's traders, three blocks off, or close enough to talk to them. */
    private static void beforeTrader(ServerPlayer p, String role, boolean talk) {
        var npc = knockturnPeople(p).stream().filter(one -> one.roleId().endsWith(role)).findFirst().orElse(null);
        if (npc == null) {
            LOGGER.warn("Diagon walk: no {} in the lane", role);
            return;
        }
        Vec3 out = Vec3.directionFromRotation(0f, npc.facing()).scale(2.0);
        turn(p, npc.position().add(out), npc.getEyePosition().subtract(0, 0.4, 0));
        if (talk) {
            LOGGER.info("Diagon walk: {} answers {}", role, p.interactOn(npc, net.minecraft.world.InteractionHand.MAIN_HAND));
        }
    }

    /** Knockturn Alley's people by day and by night, their boards, and the warlock's duel. */
    private static List<Step> knockturn() {
        List<Step> steps = new java.util.ArrayList<>(List.of(
                new Step("", 100, DiagonWalkCapture::findPub),
                new Step("", 25, p -> lookPub(p, 2, 1, 1, 180f)),
                new Step("", 5, p -> knockturnShift(p, false, "knockturn_warlock", "knockturn_hag", "knockturn_heads_man")),
                new Step("", 110, DiagonWalkCapture::useBackDoor),
                new Step("", 80, p -> lookPocket(p, 49.5, 7, 30.5, 0f, 0f)),
                new Step("", 5, DiagonWalkCapture::logKnockturn),
                new Step("", 40, p -> lookPocket(p, 49.5, 7, 41.5, 0f, 2f)),
                new Step("knockturn_day_north", 10, p -> {}),
                new Step("", 40, p -> lookPocket(p, 49.5, 7, 68.5, 180f, 2f)),
                new Step("knockturn_day_south", 10, p -> {})));
        for (String role : List.of("knockturn_hag", "knockturn_heads_man")) {
            steps.add(new Step("", 40, p -> beforeTrader(p, role, false)));
            steps.add(new Step(role, 5, p -> {}));
            steps.add(new Step("", 30, p -> beforeTrader(p, role, true)));
            steps.add(new Step(role + "_board", 5, p -> {}));
        }
        steps.addAll(List.of(
                // The duel, as a player asks for it.
                new Step("", 20, p -> {
                    p.level().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
                    p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                    p.getData(at.koopro.wizardsandbeasts.registry.ModAttachments.VAULT_DATA.get()).depositGalleons(5);
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.core.registries.BuiltInRegistries
                            .ITEM.stream().filter(item -> item instanceof at.koopro.wizardsandbeasts.item.wand.WandItem)
                            .findFirst().map(net.minecraft.world.item.ItemStack::new).orElseThrow());
                    beforeTrader(p, "knockturn_warlock", true);
                }),
                new Step("knockturn_warlock_board", 5, p -> {}),
                new Step("", 70, p -> LOGGER.info("Diagon walk: duel {}", at.koopro.wizardsandbeasts.location.LocationProgression
                        .useService(p, at.koopro.wizardsandbeasts.knockturn.KnockturnAlley.LOCATION,
                                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "wager_duel")))),
                new Step("knockturn_duel_a", 8, p -> {}),
                new Step("knockturn_duel_b", 8, p -> {}),
                new Step("knockturn_duel_c", 8, p -> {}),
                new Step("knockturn_duel_d", 8, p -> {}),
                new Step("knockturn_duel_e", 8, p -> {}),
                // Off, the shift changes unseen, and back by night.
                new Step("", 80, p -> lookPocket(p, 80.5, 7, 25.0, 90f, 0f)),
                new Step("", 100, p -> knockturnShift(p, true, "knockturn_vampire", "knockturn_stranger", "knockturn_seer")),
                new Step("", 40, p -> {
                    p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
                    lookPocket(p, 49.5, 7, 41.5, 0f, 2f);
                }),
                new Step("", 5, DiagonWalkCapture::logKnockturn),
                new Step("knockturn_night_north", 10, p -> {}),
                new Step("", 40, p -> lookPocket(p, 49.5, 7, 68.5, 180f, 2f)),
                new Step("knockturn_night_south", 10, p -> {}),
                new Step("", 40, p -> beforeTrader(p, "knockturn_vampire", false)),
                new Step("knockturn_vampire", 5, p -> {}),
                new Step("", 30, p -> beforeTrader(p, "knockturn_stranger", true)),
                new Step("knockturn_stranger_board", 5, p -> {}),
                new Step("", 30, p -> beforeTrader(p, "knockturn_seer", true)),
                new Step("knockturn_seer_board", 5, p -> {})));
        return List.copyOf(steps);
    }

    private static final List<Step> KNOCKTURN = knockturn();

    /** The street somebody is photographed in, as it lies in this world. */
    private static at.koopro.wizardsandbeasts.settlement.street.@org.jspecify.annotations.Nullable StreetPlan street;

    /** The clock goes to the next day or night on which everybody of {@code roles} is in {@link #street}. */
    private static void streetShift(ServerPlayer p, boolean night, String... roles) {
        ServerLevel overworld = p.level().getServer().overworld();
        overworld.setWeatherParameters(24000, 0, false, false);
        if (street == null) {
            street = new at.koopro.wizardsandbeasts.settlement.street.StreetPlan(
                    at.koopro.wizardsandbeasts.settlement.street.Street.DIAGON_ALLEY, DiagonAlley.ORIGIN,
                    net.minecraft.world.level.block.Rotation.NONE, overworld.getSeed());
        }
        for (long day = 0; day < 4000; day++) {
            long time = day * 24000L + (night ? 18000 : 6000);
            var visitors = street.visitors(overworld.getSeed(),
                    at.koopro.wizardsandbeasts.settlement.street.Shifts.indexAt(time));
            if (java.util.stream.Stream.of(roles).allMatch(role -> visitors.stream().anyMatch(one -> one.role().equals(role)))) {
                overworld.setDayTime(time);
                LOGGER.info("Diagon walk: the street on day {}: {}", day, visitors);
                return;
            }
        }
        LOGGER.warn("Diagon walk: never a shift with {}", List.of(roles));
    }

    private static List<at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity> streetPeople(ServerPlayer p) {
        return p.level().getEntitiesOfClass(at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity.class,
                p.getBoundingBox().inflate(90.0), npc -> npc.isVisitor() && npc.roleId().contains(":street_"));
    }

    private static void logStreet(ServerPlayer p) {
        LOGGER.info("Diagon walk: in the street at {}: {}", p.level().getServer().overworld().getDayTime(),
                streetPeople(p).stream().map(npc -> npc.roleId() + " " + npc.blockPosition().subtract(
                        street == null ? BlockPos.ZERO : street.origin()).toShortString()).toList());
    }

    /** Before somebody in the street, or close enough to talk to them. */
    private static void beforePasser(ServerPlayer p, String role, boolean talk) {
        var npc = streetPeople(p).stream().filter(one -> one.roleId().endsWith(role)).findFirst().orElse(null);
        if (npc == null) {
            LOGGER.warn("Diagon walk: no {} in the street", role);
            return;
        }
        Vec3 out = Vec3.directionFromRotation(0f, npc.facing() + (role.endsWith("little_brother") ? 130f : 25f)).scale(2.4);
        turn(p, npc.position().add(out), npc.getEyePosition().subtract(0, 0.4, 0));
        if (talk) {
            LOGGER.info("Diagon walk: {} answers {}", role, p.interactOn(npc, net.minecraft.world.InteractionHand.MAIN_HAND));
        }
    }

    /** Finds the nearest Hogsmeade, puts the player over its high street and reads how it lies. */
    private static void findVillage(ServerPlayer p) {
        ServerLevel level = p.level().getServer().overworld();
        var structures = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        var village = structures.getOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries
                .STRUCTURE, Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "hogsmeade")));
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                net.minecraft.core.HolderSet.direct(village), pub, 100, false);
        if (found == null) {
            LOGGER.warn("Diagon walk: no Hogsmeade in this world");
            return;
        }
        BlockPos near = found.getFirst();
        var start = level.getChunk(near.getX() >> 4, near.getZ() >> 4).getStartForStructure(village.value());
        if (start == null || !(start.getPieces().getFirst()
                instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece piece)) {
            LOGGER.warn("Diagon walk: no start at {}", near);
            return;
        }
        street = new at.koopro.wizardsandbeasts.settlement.street.StreetPlan(
                at.koopro.wizardsandbeasts.settlement.street.Street.HOGSMEADE, piece.getPosition(), piece.getRotation(),
                level.getSeed() ^ piece.getPosition().asLong());
        LOGGER.info("Diagon walk: Hogsmeade at {} turned {}", piece.getPosition(), piece.getRotation());
    }

    private static void lookVillage(ServerPlayer p, int x, double up, int z, int toX, int toZ) {
        if (street != null) {
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            Vec3 feet = Vec3.atBottomCenterOf(street.at(new BlockPos(x, 2, z))).add(0, up, 0);
            Vec3 at = Vec3.atBottomCenterOf(street.at(new BlockPos(toX, 3, toZ)));
            Vec3 way = at.subtract(feet.add(0, p.getEyeHeight(), 0));
            p.teleportTo(p.level().getServer().overworld(), feet.x, feet.y, feet.z, Set.of(),
                    (float) Math.toDegrees(Math.atan2(-way.x, way.z)),
                    (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), false);
        }
    }

    /** The people in Diagon Alley by day and by night, a few of their boards, and Hogsmeade by day. */
    private static List<Step> street() {
        List<Step> steps = new java.util.ArrayList<>(List.of(
                new Step("", 100, DiagonWalkCapture::findPub),
                new Step("", 25, p -> lookPub(p, 2, 1, 1, 180f)),
                new Step("", 5, p -> {
                    p.getData(at.koopro.wizardsandbeasts.registry.ModAttachments.VAULT_DATA.get()).depositGalleons(5);
                    streetShift(p, false, "street_little_brother", "street_reporter");
                }),
                new Step("", 110, DiagonWalkCapture::useBackDoor),
                new Step("", 100, p -> lookPocket(p, 22.5, 7, 18.5, -90f, 2f)),
                new Step("", 5, DiagonWalkCapture::logStreet),
                new Step("street_day_west", 10, p -> {}),
                new Step("", 40, p -> lookPocket(p, 44.5, 9, 20.5, 75f, 14f)),
                new Step("street_day_east", 10, p -> {}),
                new Step("", 60, p -> lookPocket(p, 64.5, 8, 23.5, -90f, 8f)),
                new Step("street_day_square", 10, p -> {}),
                new Step("", 40, p -> beforePasser(p, "street_little_brother", false)),
                new Step("street_little_brother", 5, p -> {}),
                new Step("", 40, p -> beforePasser(p, "street_reporter", false)),
                new Step("street_reporter", 5, p -> {}),
                new Step("", 30, p -> beforePasser(p, "street_reporter", true)),
                new Step("street_reporter_board", 5, p -> {}),
                // Out of sight behind Gringotts' doors while the shift changes.
                new Step("", 60, p -> lookPocket(p, 110.5, 9, 26.0, 90f, 0f)),
                new Step("", 60, p -> streetShift(p, false, "street_amulet_seller", "street_first_year", "street_muggle")),
                new Step("", 50, p -> beforePasser(p, "street_amulet_seller", false)),
                new Step("", 5, DiagonWalkCapture::logStreet),
                new Step("street_amulet_seller", 5, p -> {}),
                new Step("", 30, p -> beforePasser(p, "street_amulet_seller", true)),
                new Step("street_amulet_seller_board", 5, p -> {}),
                new Step("", 40, p -> beforePasser(p, "street_first_year", false)),
                new Step("street_first_year", 5, p -> {}),
                new Step("", 30, p -> beforePasser(p, "street_first_year", true)),
                new Step("street_first_year_board", 5, p -> {}),
                new Step("", 40, p -> beforePasser(p, "street_muggle", false)),
                new Step("street_muggle", 5, p -> {}),
                new Step("", 60, p -> lookPocket(p, 110.5, 9, 26.0, 90f, 0f)),
                new Step("", 60, p -> streetShift(p, true, "street_busker")),
                new Step("", 60, p -> lookPocket(p, 22.5, 7, 18.5, -90f, 2f)),
                new Step("", 5, DiagonWalkCapture::logStreet),
                new Step("street_night", 10, p -> {}),
                new Step("", 40, p -> beforePasser(p, "street_busker", true)),
                new Step("street_busker_board", 5, p -> {}),
                new Step("", 30, p -> {
                    LOGGER.info("Diagon walk: tune {}", at.koopro.wizardsandbeasts.location.LocationProgression.useService(p,
                            at.koopro.wizardsandbeasts.settlement.street.Streets.LOCATION,
                            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "busker_tune")));
                    p.closeContainer();
                }),
                new Step("street_busker", 5, p -> {})));
        steps.addAll(List.of(
                new Step("", 100, DiagonWalkCapture::findVillage),
                new Step("", 5, p -> streetShift(p, false, "street_grandmother")),
                new Step("", 300, p -> lookVillage(p, 48, 2.0, 18, 10, 17)),
                new Step("", 5, DiagonWalkCapture::logStreet),
                new Step("hogsmeade_day_a", 10, p -> {}),
                new Step("", 60, p -> lookVillage(p, 2, 2.0, 17, 40, 17)),
                new Step("hogsmeade_day_b", 10, p -> {}),
                new Step("", 40, p -> beforePasser(p, "street_grandmother", false)),
                new Step("hogsmeade_grandmother", 5, p -> {}),
                new Step("", 30, p -> beforePasser(p, "street_grandmother", true)),
                new Step("hogsmeade_grandmother_board", 5, p -> {}),
                new Step("", 5, DiagonWalkCapture::logStreet)));
        return List.copyOf(steps);
    }

    private static final List<Step> STREET = street();

    private static final List<Step> ROAD = road(at.koopro.wizardsandbeasts.settlement.road.Road.EVERYBODY);
    /** Only the man in a stolen cloak: the others are known. */
    private static final List<Step> ESCAPEE = road(List.of(at.koopro.wizardsandbeasts.settlement.road.Road.ESCAPEE));

    /** Everybody on the road, met where they really come out: found by square, waited for, walked up to. */
    private static List<Step> road(List<String> roles) {
        List<Step> steps = new java.util.ArrayList<>();
        steps.add(new Step("", 60, p -> {
            p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            // What the man in a stolen cloak asks for, so that his board has something to offer.
            p.getInventory().setItem(3, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD));
            p.getInventory().setItem(4, new net.minecraft.world.item.ItemStack(
                    at.koopro.wizardsandbeasts.registry.ArmorItemRegistry.TRAVEL_CLOAK.get()));
        }));
        for (String role : roles) {
            steps.addAll(List.of(
                    new Step("", 900, p -> toSquareOf(p, role)),
                    new Step("", 60, p -> beforeTraveller(p, role, 7.0, false)),
                    new Step(role + "_country", 5, p -> {}),
                    new Step("", 40, p -> beforeTraveller(p, role, 2.6, false)),
                    new Step(role, 5, p -> {}),
                    new Step("", 40, p -> beforeTraveller(p, role, 2.6, true)),
                    new Step(role + "_board", 5, p -> {})));
        }
        return List.copyOf(steps);
    }

    private static void toSquareOf(ServerPlayer p, String role) {
        ServerLevel level = p.level().getServer().overworld();
        level.setWeatherParameters(24000, 0, false, false);
        level.setDayTime(4000);
        long shift = at.koopro.wizardsandbeasts.settlement.street.Shifts.now(level.getServer());
        for (int ring = 0; ring < 12; ring++) {
            for (int x = -ring; x <= ring; x++) {
                for (int z = -ring; z <= ring; z++) {
                    var cell = new at.koopro.wizardsandbeasts.settlement.road.Road.Cell(x, z);
                    if (Math.max(Math.abs(x), Math.abs(z)) == ring
                            && role.equals(at.koopro.wizardsandbeasts.settlement.road.Travellers.due(level, cell, shift))) {
                        BlockPos middle = cell.middle();
                        if (level.getBiome(middle.atY(120)).is(net.neoforged.neoforge.common.Tags.Biomes.IS_SWAMP)) {
                            continue;
                        }
                        level.getChunk(middle);
                        BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, middle);
                        LOGGER.info("Diagon walk: {} is due in {}, waiting at {}", role, cell, top);
                        look(p, top.above(), 0f, 0f);
                        return;
                    }
                }
            }
        }
        LOGGER.warn("Diagon walk: no {} due anywhere near", role);
    }

    private static void beforeTraveller(ServerPlayer p, String role, double away, boolean talk) {
        var npc = at.koopro.wizardsandbeasts.settlement.road.Travellers.people().stream()
                .filter(one -> one.roleId().endsWith(role)).findFirst().orElse(null);
        if (npc == null) {
            LOGGER.warn("Diagon walk: no {} on the road; there are {}", role,
                    at.koopro.wizardsandbeasts.settlement.road.Travellers.people());
            return;
        }
        LOGGER.info("Diagon walk: {} is at {}", role, npc.blockPosition());
        // Held still for the picture, and seen from the first side nothing stands in the way of.
        npc.setNoAi(true);
        npc.setYBodyRot(npc.getYRot());
        npc.setYHeadRot(npc.getYRot());
        Vec3 look = npc.getEyePosition().subtract(0, 0.4, 0);
        Vec3 from = npc.position();
        for (float side : new float[]{20f, -25f, 60f, -65f, 110f, -110f, 160f, -160f}) {
            Vec3 out = npc.position().add(Vec3.directionFromRotation(0f, npc.getYRot() + side).scale(away));
            double y = p.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    net.minecraft.util.Mth.floor(out.x), net.minecraft.util.Mth.floor(out.z));
            from = new Vec3(out.x, y, out.z);
            if (Math.abs(y - npc.getY()) < 3 && p.level().clip(new net.minecraft.world.level.ClipContext(from.add(0, 1.6, 0), look,
                    net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p))
                    .getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
                break;
            }
        }
        turn(p, from, look);
        if (talk) {
            LOGGER.info("Diagon walk: {} answers {}", role, p.interactOn(npc, net.minecraft.world.InteractionHand.MAIN_HAND));
        }
    }

    private static final List<Step> BUS = bus();
    private static final String BUS_STOP = "spawn";

    /** The Knight Bus: hailed, arriving, from all sides by day and by night, its board, the ride and the other end. */
    private static List<Step> bus() {
        return List.of(
                new Step("", 300, DiagonWalkCapture::toThePlains),
                new Step("", 160, DiagonWalkCapture::toTheKerb),
                new Step("", 24, p -> {
                    // It ships off: on for this walk only, nothing is stored.
                    at.koopro.wizardsandbeasts.module.ModuleManager.overrideCached(at.koopro.wizardsandbeasts.module.Module.KNIGHT_BUS,
                            at.koopro.wizardsandbeasts.module.ModuleState.ENABLED);
                    camera(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                    LOGGER.info("Diagon walk: why not: {}", at.koopro.wizardsandbeasts.travel.knightbus.KnightBus.notHere(p));
                    at.koopro.wizardsandbeasts.travel.knightbus.KnightBus.hail(p, true);
                }),
                new Step("bus_hail", 3, p -> {}),
                new Step("", 18, p -> camera(net.minecraft.client.CameraType.FIRST_PERSON)),
                new Step("", 8, p -> busView(p, 26, 7, 2.5, 2.5)),
                new Step("bus_arriving", 2, p -> {}),
                new Step("", 60, p -> busView(p, 14, 1, 2.6, 3.2)),
                new Step("bus_front", 5, p -> {}),
                new Step("", 30, p -> busView(p, -1, 11, 2.6, 3.2)),
                new Step("bus_left", 5, p -> {}),
                new Step("", 30, p -> busView(p, -11, 1, 2.6, 3.2)),
                new Step("bus_back", 5, p -> {}),
                new Step("", 30, p -> busView(p, 1, -11, 2.6, 3.2)),
                new Step("bus_right", 5, p -> {}),
                new Step("", 30, p -> busView(p, -5.5, 4, 1.7, 1.6)),
                new Step("bus_platform", 5, p -> {}),
                new Step("", 20, p -> {
                    level(p).setDayTime(18000);
                    busView(p, 9, 7, 3, 3);
                }),
                new Step("bus_night_front", 5, p -> {}),
                new Step("", 30, p -> busView(p, -8, 8, 3, 3)),
                new Step("bus_night_back", 5, p -> {}),
                new Step("", 30, p -> {
                    busView(p, -4, 4, 1, 1.6);
                    var bus = theBus(p);
                    p.getData(at.koopro.wizardsandbeasts.registry.ModAttachments.VAULT_DATA.get()).depositGalleons(5);
                    if (bus != null) {
                        p.setData(at.koopro.wizardsandbeasts.registry.ModAttachments.BUS_PASS.get(),
                                at.koopro.wizardsandbeasts.travel.knightbus.BusPass.EMPTY.been(
                                        at.koopro.wizardsandbeasts.travel.knightbus.BusStop.HOGSMEADE,
                                        p.blockPosition().offset(500, 0, 300)));
                        LOGGER.info("Diagon walk: the bus answers {}", p.interactOn(bus, net.minecraft.world.InteractionHand.MAIN_HAND));
                    }
                }),
                new Step("bus_board", 5, p -> {}),
                new Step("", 24, p -> {
                    camera(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                    LOGGER.info("Diagon walk: a ticket: {}", at.koopro.wizardsandbeasts.location.LocationProgression.useService(p,
                            at.koopro.wizardsandbeasts.travel.knightbus.KnightBus.LOCATION,
                            Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "bus_" + BUS_STOP)));
                }),
                new Step("bus_aboard", 4, p -> {}),
                new Step("", 62, p -> camera(net.minecraft.client.CameraType.FIRST_PERSON)),
                new Step("bus_ride", 3, p -> {}),
                new Step("", 95, p -> level(p).setDayTime(23600)),
                new Step("", 10, DiagonWalkCapture::busInTheOpen),
                new Step("bus_stop", 5, p -> LOGGER.info("Diagon walk: off at {}", p.blockPosition())));
    }

    private static ServerLevel level(ServerPlayer p) {
        return p.level().getServer().overworld();
    }

    /** The bus from the first side from which it is seen whole. */
    private static void busInTheOpen(ServerPlayer p) {
        for (double[] at : new double[][]{{9, 8, 3}, {-9, 8, 3}, {9, 8, 6}, {-9, 8, 6}, {-4, 6, 2}, {9, -8, 6}, {0, 11, 9}, {-12, 3, 9}}) {
            busView(p, at[0], at[1], at[2], 3);
            var bus = theBus(p);
            if (bus != null && p.level().clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(), bus.position().add(0, 1.5, 0),
                    net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p))
                    .getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
                return;
            }
        }
    }

    private static void camera(net.minecraft.client.CameraType type) {
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.setCameraType(type));
    }

    private static void toTheKerb(ServerPlayer p) {
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        level(p).setWeatherParameters(24000, 0, false, false);
        level(p).setDayTime(4000);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.item.ItemStack(at.koopro.wizardsandbeasts.registry.WandItemRegistry.WAND.get()));
        // A meadow big enough for the run-up, so that nothing stands before the camera.
        BlockPos middle = level(p).getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.blockPosition()).below();
        BlockPos.betweenClosed(middle.offset(-32, 0, -32), middle.offset(32, 20, 32)).forEach(pos -> level(p).setBlock(pos,
                pos.getY() == middle.getY() ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState()
                        : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16));
        var stand = at.koopro.wizardsandbeasts.travel.knightbus.BusGround.near(level(p), middle);
        LOGGER.info("Diagon walk: a stand for the bus: {}", stand);
        if (stand != null) {
            Vec3 at = stand.kerb();
            p.teleportTo(level(p), at.x, at.y, at.z, Set.of(), stand.yaw() - 90f, 0f, false);
        }
    }

    private static void toThePlains(ServerPlayer p) {
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        var found = level(p).findClosestBiome3d(biome -> biome.is(net.minecraft.world.level.biome.Biomes.PLAINS), p.blockPosition(), 3200, 32, 64);
        BlockPos at = found == null ? p.blockPosition() : found.getFirst();
        level(p).getChunk(at);
        BlockPos top = level(p).getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
        LOGGER.info("Diagon walk: the plains are at {}", top);
        p.teleportTo(level(p), top.getX() + 0.5, top.getY(), top.getZ() + 0.5, Set.of(), 0f, 0f, false);
    }

    private static at.koopro.wizardsandbeasts.travel.knightbus.@org.jspecify.annotations.Nullable KnightBusEntity theBus(ServerPlayer p) {
        return p.level().getEntitiesOfClass(at.koopro.wizardsandbeasts.travel.knightbus.KnightBusEntity.class,
                p.getBoundingBox().inflate(48)).stream().findFirst().orElse(null);
    }

    /** From {@code along} blocks before the bus, {@code across} to its left and {@code up}, looking at its middle. */
    private static void busView(ServerPlayer p, double along, double across, double up, double at) {
        var bus = theBus(p);
        if (bus == null) {
            LOGGER.warn("Diagon walk: no bus");
            return;
        }
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        Vec3 from = bus.position().add(Vec3.directionFromRotation(0f, bus.getYRot()).scale(along))
                .add(Vec3.directionFromRotation(0f, bus.getYRot() - 90f).scale(across)).add(0, up - p.getEyeHeight(), 0);
        turn(p, from, bus.position().add(0, at, 0));
    }

    private static final List<Step> SCRIPT = switch (System.getenv().getOrDefault("WB_DIAGON_WALK", "")) {
        case "find" -> FIND;
        case "verify" -> VERIFY;
        case "keepers" -> KEEPERS;
        case "knockturn" -> KNOCKTURN;
        case "street" -> STREET;
        case "road" -> ROAD;
        case "escapee" -> ESCAPEE;
        case "bus" -> BUS;
        default -> WALK;
    };
    private static net.minecraft.world.level.block.Rotation rotation = net.minecraft.world.level.block.Rotation.NONE;
    private static BlockPos pub = BlockPos.ZERO;
    private static BlockPos hearth = BlockPos.ZERO;
    private static boolean opened;
    private static int stage;
    private static int wait;
    private static int step;
    private static boolean captureThisFrame;

    private DiagonWalkCapture() {}

    /** A Leaky Cauldron a little way off, on the save's ground; noon. */
    private static void stage(ServerPlayer p) {
        ServerLevel level = p.level().getServer().overworld();
        pub = BlockPos.containing(p.position()).offset(40, -1, 0);
        level.getStructureManager().get(PUB).ifPresent(template -> template.placeInWorld(level, pub, pub,
                new StructurePlaceSettings(), level.getRandom(), 2));
        level.setDayTime(6000);
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
    }

    /** Logs the hearth's Floo entry and stands where a Floo traveller arrives, on the hearth. */
    private static void checkHearth(ServerPlayer p) {
        ServerLevel level = p.level().getServer().overworld();
        var entry = at.koopro.wizardsandbeasts.floo.FlooNetworkManager.get(level)
                .findByPos(net.minecraft.world.level.Level.OVERWORLD.identifier(), hearth);
        LOGGER.info("Diagon walk: Floo entry at the hearth {}: {}", hearth, entry);
        p.teleportTo(level, hearth.getX() + 0.5, hearth.getY() + 1, hearth.getZ() + 0.5, Set.of(), 0f, 0f, false);
    }

    /** Finds the one Leaky Cauldron, loads its chunk (which puts its hearth on the Floo Network), stands by it. */
    private static void findPub(ServerPlayer p) {
        ServerLevel level = p.level().getServer().overworld();
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        level.setDayTime(6000);
        var structures = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        var holder = structures.getOrThrow(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.STRUCTURE,
                Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, "leaky_cauldron")));
        BlockPos found = DiagonAlley.locatePub(level);
        if (found == null) {
            LOGGER.warn("Diagon walk: no Leaky Cauldron in this world");
            return;
        }
        BlockPos near = found;
        var start = level.getChunk(near.getX() >> 4, near.getZ() >> 4).getStartForStructure(holder.value());
        if (start == null) {
            LOGGER.warn("Diagon walk: the Leaky Cauldron's chunk {} holds no start (biome?)", near);
            return;
        }
        LOGGER.info("Diagon walk: Leaky Cauldron located at {} ({} blocks from spawn), start valid {}", near,
                (int) Math.sqrt(near.distSqr(p.blockPosition())), start.isValid());
        for (var piece : start.getPieces()) {
            if (piece instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece element) {
                pub = element.getPosition();
                rotation = element.getRotation();
                hearth = pub.offset(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(
                        new BlockPos(5, 1, 1), net.minecraft.world.level.block.Mirror.NONE, element.getRotation(),
                        BlockPos.ZERO));
                LOGGER.info("Diagon walk: pub piece at {} turned {}", pub, element.getRotation());
            }
        }
        p.teleportTo(level, near.getX() + 0.5, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types
                .MOTION_BLOCKING, near.getX(), near.getZ()) + 2, near.getZ() + 0.5, Set.of(), 0f, 0f, false);
    }

    private static void lookPub(ServerPlayer p, int x, int y, int z, float yaw) {
        look(p, pub.offset(new BlockPos(x, y, z).rotate(rotation)), yaw + rotation.ordinal() * 90f, 0f);
    }

    /** Stands at one spot of the pub's floor and looks at the head of somebody at another. */
    private static void aimPub(ServerPlayer p, int x, int z, int atX, int atZ) {
        Vec3 from = Vec3.atBottomCenterOf(pub.offset(new BlockPos(x, 1, z).rotate(rotation)));
        Vec3 to = Vec3.atBottomCenterOf(pub.offset(new BlockPos(atX, 1, atZ).rotate(rotation))).subtract(from);
        p.teleportTo(p.level().getServer().overworld(), from.x, from.y, from.z, Set.of(),
                (float) Math.toDegrees(Math.atan2(-to.x, to.z)), 8f, false);
    }

    private static at.koopro.wizardsandbeasts.settlement.npc.@org.jspecify.annotations.Nullable SettlementNpcEntity landlord(
            ServerPlayer p) {
        return p.level().getServer().overworld().getEntitiesOfClass(
                at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity.class,
                new net.minecraft.world.phys.AABB(pub).inflate(24)).stream().findFirst().orElse(null);
    }

    private static void logLandlord(ServerPlayer p) {
        var landlord = landlord(p);
        if (landlord == null) {
            LOGGER.warn("Diagon walk: no landlord");
            return;
        }
        var back = switch (rotation) {
            case CLOCKWISE_90 -> net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90;
            case COUNTERCLOCKWISE_90 -> net.minecraft.world.level.block.Rotation.CLOCKWISE_90;
            default -> rotation;
        };
        LOGGER.info("Diagon walk: landlord {} stands at {} of the pub (behind the bar is x 2, z 4 to 8)",
                landlord.roleId(), landlord.blockPosition().subtract(pub).rotate(back));
    }

    /** From every place before the bar, with a Survival player's reach: is the landlord in sight, and does he answer? */
    private static void askAcrossTheBar(ServerPlayer p) {
        var landlord = landlord(p);
        if (landlord == null) {
            return;
        }
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        for (int z = 3; z <= 9; z++) {
            aimPub(p, 4, z, 2, 6);
            Vec3 eye = p.getEyePosition();
            Vec3 head = landlord.getEyePosition();
            var hit = p.level().clip(new net.minecraft.world.level.ClipContext(eye, head,
                    net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            boolean seen = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS;
            boolean near = p.isWithinEntityInteractionRange(landlord, 0.0);
            LOGGER.info("Diagon walk: before the bar at z {}: in reach {}, in sight {}, answers {}", z, near, seen,
                    near && seen ? p.interactOn(landlord, net.minecraft.world.InteractionHand.MAIN_HAND) : "-");
            p.closeContainer();
        }
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
    }

    private static List<at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity> keepersOf(ServerPlayer p, Shop shop) {
        return p.level().getEntitiesOfClass(at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity.class,
                        new net.minecraft.world.phys.AABB(DiagonAlley.ORIGIN.offset(shop.post())).inflate(12)).stream()
                .filter(npc -> npc.roleId().equals(WizardsAndBeastsMod.MODID + ":" + shop.role()))
                .sorted(java.util.Comparator.comparingDouble(net.minecraft.world.entity.Entity::getX)).toList();
    }

    /** From a free place some steps before the counter, with every keeper of the shop in sight if there is one. */
    private static void lookOverCounter(ServerPlayer p, Shop shop) {
        var keepers = keepersOf(p, shop);
        BlockPos post = DiagonAlley.ORIGIN.offset(shop.post()).above();
        Vec3 at = keepers.stream().map(net.minecraft.world.entity.Entity::getEyePosition).reduce(Vec3::add)
                .map(sum -> sum.scale(1.0 / keepers.size())).orElse(Vec3.atBottomCenterOf(post).add(0, 1.6, 0));
        Vec3 best = null;
        int bestSeen = -1;
        for (int away : new int[] {6, 7, 5, 4}) {
            for (int aside : new int[] {0, 1, -1, 2, -2, 3, -3}) {
                Vec3 feet = Vec3.atBottomCenterOf(post.offset(aside, 0, away * shop.front()));
                int seen = free(p, feet) ? (int) keepers.stream().filter(npc -> sees(p, feet, npc)).count() : -1;
                if (seen > bestSeen) {
                    best = feet;
                    bestSeen = seen;
                }
            }
        }
        if (best == null) {
            LOGGER.warn("Diagon walk: {}: nowhere to stand before the counter", shop.role());
            return;
        }
        LOGGER.info("Diagon walk: {}: {} keepers, {} of them in sight from {} of the post", shop.role(), keepers.size(), bestSeen,
                best.subtract(Vec3.atBottomCenterOf(post)));
        turn(p, best, at);
    }

    /** One keeper, used from the customers' side with a Survival player's reach and nothing between. */
    private static void useKeeper(ServerPlayer p, Shop shop, int which) {
        var keepers = keepersOf(p, shop);
        if (which >= keepers.size()) {
            LOGGER.warn("Diagon walk: {}: keeper {} is not there", shop.role(), which + 1);
            return;
        }
        var npc = keepers.get(which);
        BlockPos post = DiagonAlley.ORIGIN.offset(shop.post()).above();
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        int places = 0;
        Vec3 best = null;
        for (int aside = -5; aside <= 5; aside++) {
            Vec3 feet = Vec3.atBottomCenterOf(post.offset(aside, 0, 3 * shop.front()));
            p.setPos(feet);
            if (free(p, feet) && p.isWithinEntityInteractionRange(npc, 0.0) && sees(p, feet, npc)) {
                places++;
                if (best == null || feet.distanceToSqr(npc.position()) < best.distanceToSqr(npc.position())) {
                    best = feet;
                }
            }
        }
        if (best == null) {
            LOGGER.warn("Diagon walk: {}: {} at {} of the post is out of reach from before the counter", shop.role(),
                    npc.getName().getString(), npc.position().subtract(Vec3.atBottomCenterOf(post)));
        } else {
            turn(p, best, npc.getEyePosition());
            LOGGER.info("Diagon walk: {}: {} at {} of the post, reached from {} places, answers {}, keeps {}", shop.role(),
                    npc.getName().getString(), npc.position().subtract(Vec3.atBottomCenterOf(post)), places,
                    p.interactOn(npc, net.minecraft.world.InteractionHand.MAIN_HAND),
                    at.koopro.wizardsandbeasts.location.LocationPresence.hostedBy(npc));
        }
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
    }

    private static boolean free(ServerPlayer p, Vec3 feet) {
        BlockPos below = BlockPos.containing(feet).below();
        return p.level().noCollision(p, p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(feet))
                && p.level().getBlockState(below).isFaceSturdy(p.level(), below, Direction.UP);
    }

    private static boolean sees(ServerPlayer p, Vec3 feet, net.minecraft.world.entity.Entity npc) {
        return p.level().clip(new net.minecraft.world.level.ClipContext(feet.add(0, p.getEyeHeight(), 0), npc.getEyePosition(),
                net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p))
                .getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    private static void turn(ServerPlayer p, Vec3 feet, Vec3 at) {
        Vec3 way = at.subtract(feet.add(0, p.getEyeHeight(), 0));
        p.teleportTo(p.level(), feet.x, feet.y, feet.z, Set.of(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)),
                (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), false);
    }

    /** Everybody in the pocket who belongs to a post, so that a doubled or missing one shows. */
    private static void logStaff(ServerPlayer p) {
        ServerLevel pocket = p.level().getServer().getLevel(DiagonAlley.LEVEL);
        if (pocket == null) {
            return;
        }
        java.util.Map<String, Integer> roles = new java.util.TreeMap<>();
        int all = 0;
        for (var entity : pocket.getAllEntities()) {
            if (entity.hasData(at.koopro.wizardsandbeasts.registry.ModAttachments.SETTLEMENT_POST.get())) {
                BlockPos post = BlockPos.of(entity.getData(at.koopro.wizardsandbeasts.registry.ModAttachments.SETTLEMENT_POST.get())
                        .post());
                String role = pocket.getBlockEntity(post)
                        instanceof at.koopro.wizardsandbeasts.settlement.post.SettlementPostBlockEntity block ? block.role() : "?";
                LOGGER.info("Diagon walk: staff {} \"{}\" at {} of its post", role, entity.getName().getString(),
                        entity.position().subtract(Vec3.atBottomCenterOf(post.above())));
                roles.merge(role, 1, Integer::sum);
                all++;
            }
        }
        LOGGER.info("Diagon walk: {} people keep {}", all, roles);
    }

    private static void logStanding(String when, ServerPlayer p) {
        LOGGER.info("Diagon walk: {}: in {} at {}, free {}, on {}, in a wall {}", when, p.level().dimension().identifier(),
                p.position(), p.level().noCollision(p), p.level().getBlockState(p.getOnPos()), p.isInWall());
    }

    /** How much of the yard's wall around the key stands. */
    private static void logArch(String when, ServerPlayer p) {
        ServerLevel pocket = p.level().getServer().getLevel(DiagonAlley.LEVEL);
        if (pocket != null) {
            LOGGER.info("Diagon walk: wall {}: {} of 25 blocks stand", when, BlockPos.betweenClosedStream(
                    DiagonAlley.ORIGIN.offset(11, 7, 15), DiagonAlley.ORIGIN.offset(11, 11, 19))
                    .filter(pos -> !pocket.getBlockState(pos).getCollisionShape(pocket, pos).isEmpty()).count());
        }
    }

    private static void look(ServerPlayer p, BlockPos feet, float yaw, float pitch) {
        ServerLevel overworld = p.level().getServer().overworld();
        p.teleportTo(overworld, feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, Set.of(), yaw, pitch, false);
    }

    private static void lookPocket(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
        ServerLevel pocket = p.level().getServer().getLevel(DiagonAlley.LEVEL);
        if (pocket == null || ((SCRIPT == VERIFY || SCRIPT == KEEPERS) && p.level() != pocket)) {
            LOGGER.warn("Diagon walk: player did not arrive in the pocket");
            return;
        }
        p.teleportTo(pocket, DiagonAlley.ORIGIN.getX() + x, DiagonAlley.ORIGIN.getY() + y, DiagonAlley.ORIGIN.getZ() + z,
                Set.of(), yaw, pitch, false);
    }

    private static void use(ServerPlayer p, ServerLevel level, BlockPos door) {
        BlockState state = level.getBlockState(door);
        LOGGER.info("Diagon walk: using {} at {}", state, door);
        state.useWithoutItem(level, p, new BlockHitResult(Vec3.atCenterOf(door), Direction.NORTH, door, false));
    }

    /** A wand in hand, used on the key brick the way a player's right-click uses it. */
    private static void tapKey(ServerPlayer p) {
        ServerLevel pocket = p.level().getServer().getLevel(DiagonAlley.LEVEL);
        if (pocket == null || p.level() != pocket) {
            return;
        }
        net.minecraft.world.item.ItemStack wand = net.minecraft.core.registries.BuiltInRegistries.ITEM.stream()
                .filter(item -> item instanceof at.koopro.wizardsandbeasts.item.wand.WandItem).findFirst()
                .map(net.minecraft.world.item.ItemStack::new).orElse(net.minecraft.world.item.ItemStack.EMPTY);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, wand);
        BlockPos key = DiagonAlley.ORIGIN.offset(11, 9, 17);
        BlockState state = pocket.getBlockState(key);
        LOGGER.info("Diagon walk: tapping {} at {} with {}", state, key, wand);
        var result = state.useItemOn(wand, pocket, p, net.minecraft.world.InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(key), Direction.WEST, key, false));
        LOGGER.info("Diagon walk: tap -> {}", result);
    }

    private static void useBackDoor(ServerPlayer p) {
        use(p, p.level().getServer().overworld(), pub.offset(PUB_DOOR.rotate(rotation)));
    }

    private static void useYardDoor(ServerPlayer p) {
        ServerLevel pocket = p.level().getServer().getLevel(DiagonAlley.LEVEL);
        if (pocket != null) {
            use(p, pocket, DiagonAlley.ORIGIN.offset(0, 7, 17));
        }
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!ENABLED || opened || !(event.getScreen() instanceof TitleScreen)) {
            return;
        }
        opened = true;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        GLFW.glfwSetWindowSize(mc.getWindow().handle(), 1280, 720);
        stage = 1;
        wait = 80;
        if (SCRIPT != WALK && !(SCRIPT == KEEPERS && System.getenv("WB_DIAGON_WALK_WORLD") != null)) {
            // A fresh, normally generated world, so the pub generates the way it does for a player.
            String name = "diagon_find_" + Long.toHexString(System.currentTimeMillis());
            long seed = Long.parseLong(System.getenv().getOrDefault("WB_DIAGON_WALK_SEED", "271828182"));
            var rules = new net.minecraft.world.level.gamerules.GameRules(
                    net.minecraft.world.level.WorldDataConfiguration.DEFAULT.enabledFeatures());
            mc.createWorldOpenFlows().createFreshLevel(name, new net.minecraft.world.level.LevelSettings(name,
                            net.minecraft.world.level.GameType.CREATIVE, false, net.minecraft.world.Difficulty.PEACEFUL,
                            true, rules, net.minecraft.world.level.WorldDataConfiguration.DEFAULT),
                    new net.minecraft.world.level.levelgen.WorldOptions(seed, true, false),
                    net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions, new TitleScreen());
            wait = 200;
            return;
        }
        mc.createWorldOpenFlows().openWorld(
                System.getenv().getOrDefault("WB_DIAGON_WALK_WORLD", "wb_entity_showcase"), () -> stage = 3);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!ENABLED || stage == 0 || stage == 3) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || server == null) {
            // A saved world of this mod's asks before it opens.
            if (SCRIPT == KEEPERS && mc.screen != null && !(mc.screen instanceof TitleScreen)) {
                for (var child : List.copyOf(mc.screen.children())) {
                    if (child instanceof net.minecraft.client.gui.components.Button button
                            && button.getMessage().getString().matches("(?i).*(proceed|continue|yes|know what).*")) {
                        LOGGER.info("Diagon walk: pressing {}", button.getMessage().getString());
                        button.onPress(new net.minecraft.client.input.KeyEvent(
                                com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
                        break;
                    }
                }
            }
            return;
        }
        if (mc.screen instanceof PauseScreen) {
            mc.setScreen(null);
        }
        // A new character meets the heritage screen, and a world may ask before it opens: press on through either.
        if (SCRIPT != WALK && mc.screen != null
                && !(mc.screen instanceof at.koopro.wizardsandbeasts.client.diagon.DiagonPassageScreen)
                && !(mc.screen instanceof at.koopro.wizardsandbeasts.client.travel.KnightBusScreen)
                && !(mc.screen instanceof at.koopro.wizardsandbeasts.client.location.LocationScreen)) {
            for (var child : mc.screen.children()) {
                if (child instanceof net.minecraft.client.gui.components.Button button
                        && button.getMessage().getString().matches("(?i).*(proceed|continue|yes|open).*")) {
                    button.onPress(new net.minecraft.client.input.KeyEvent(
                            com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
                    break;
                }
            }
            if (mc.player != null) {
                mc.setScreen(null);
            }
        }
        if (captureThisFrame || --wait > 0) {
            return;
        }
        if (stage == 1) {
            stage = 2;
            step = 0;
            begin(mc, server);
            return;
        }
        if (!SCRIPT.get(step).shot().isEmpty()) {
            captureThisFrame = true;
        } else {
            advance(mc, server);
        }
    }

    @SubscribeEvent
    public static void onRenderFrame(RenderFrameEvent.Post event) {
        if (!captureThisFrame) {
            return;
        }
        captureThisFrame = false;
        Minecraft mc = Minecraft.getInstance();
        Path file = mc.gameDirectory.toPath().resolve(Path.of(Screenshot.SCREENSHOT_DIR, "diagon_walk"))
                .resolve(SCRIPT.get(step).shot() + ".png");
        LOGGER.info("Diagon walk: shot {} in {} (screen {})", SCRIPT.get(step).shot(),
                mc.level == null ? "none" : mc.level.dimension().identifier(),
                mc.screen == null ? "none" : mc.screen.getClass().getSimpleName() + " \"" + mc.screen.getTitle().getString() + "\"");
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Diagon walk: cannot write {}", file, e);
            }
        }));
        MinecraftServer server = mc.getSingleplayerServer();
        if (server != null) {
            advance(mc, server);
        }
    }

    private static void advance(Minecraft mc, MinecraftServer server) {
        step++;
        if (step >= SCRIPT.size()) {
            stage = 3;
            LOGGER.info("Diagon walk: done");
            mc.stop();
            return;
        }
        begin(mc, server);
    }

    private static void begin(Minecraft mc, MinecraftServer server) {
        Step current = SCRIPT.get(step);
        wait = current.ticks();
        mc.options.hideGui = true;   // the places are the subject, not the HUD and the hand
        if (!current.shot().isEmpty()) {
            return;
        }
        if (!(mc.screen instanceof at.koopro.wizardsandbeasts.client.diagon.DiagonPassageScreen)) {
            mc.setScreen(null);
        }
        var uuid = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player != null) {
                current.server().accept(player);
            }
        });
    }

    /** Logs every settlement keeper in the pocket with the role they keep (Wardrobe 2.0 W8: the robemaker). */
    private static void logKeepers(ServerPlayer p) {
        ServerLevel pocket = p.level().getServer().getLevel(DiagonAlley.LEVEL);
        if (pocket == null) {
            return;
        }
        for (var npc : pocket.getEntitiesOfClass(at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity.class,
                p.getBoundingBox().inflate(160))) {
            LOGGER.info("Diagon walk: keeper {} role {} at {}", npc.getName().getString(), npc.roleId(),
                    npc.blockPosition());
        }
    }
}
