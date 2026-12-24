package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.heritage.Heritage;
import at.koopro.wizardsandbeasts.heritage.HeritageAPI;
import at.koopro.wizardsandbeasts.heritage.HeritageVariant;
import at.koopro.wizardsandbeasts.ministry.building.MinistryBuilding;
import at.koopro.wizardsandbeasts.ministry.building.MinistryBuildingData;
import at.koopro.wizardsandbeasts.ministry.building.MinistryLifts;
import at.koopro.wizardsandbeasts.ministry.building.blueprint.MinistryBlueprint;
import at.koopro.wizardsandbeasts.module.Module;
import at.koopro.wizardsandbeasts.module.ModuleManager;
import at.koopro.wizardsandbeasts.settlement.npc.SettlementNpcEntity;
import at.koopro.wizardsandbeasts.ability.PlayerAbilityHelper;
import at.koopro.wizardsandbeasts.client.ministry.gui.BoxDepartureScreen;
import at.koopro.wizardsandbeasts.client.ministry.gui.MinistryDescentScreen;
import at.koopro.wizardsandbeasts.client.ministry.gui.TelephoneScreen;
import at.koopro.wizardsandbeasts.entity.beast.ThestralEntity;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Walks a real client through the Ministry of Magic in a fresh world: the telephone box where the world put it, the
 * number dialled, the Atrium, a ride in the lift, every office from its door, the Department of Mysteries and the
 * courtroom. Shots go to {@code screenshots/ministry_walk}; what is measured goes to the log as "Ministry walk".
 *
 * <p>Development only, inert unless {@code WB_MINISTRY_WALK} is set; {@code WB_MINISTRY_WALK_SEED} picks the world.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class MinistryWalkCapture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean ENABLED = System.getenv("WB_MINISTRY_WALK") != null && !FMLEnvironment.isProduction();

    private record Step(String shot, int ticks, Consumer<ServerPlayer> server) {}

    private static final List<Step> SCRIPT = script();
    private static boolean opened;
    private static int stage;
    private static int wait;
    private static int step;
    private static boolean captureThisFrame;

    private MinistryWalkCapture() {}

    private static List<Step> script() {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("", 160, MinistryWalkCapture::findBox));
        steps.add(new Step("", 60, p -> atBox(p, 8, 3, 2.5)));
        steps.add(new Step("street_corner", 10, p -> {}));
        steps.add(new Step("", 60, p -> atBox(p, 3, 0, 0)));
        steps.add(new Step("street_box", 10, p -> {}));
        steps.add(new Step("", 25, MinistryWalkCapture::liftReceiver));
        steps.add(new Step("dial", 5, p -> {}));
        steps.add(new Step("", 1, p -> Minecraft.getInstance().execute(MinistryWalkCapture::dial)));
        frames(steps, "ride_down", 28, 2);
        steps.add(new Step("", 60, p -> {}));
        steps.add(new Step("", 1, MinistryWalkCapture::logArrival));
        look(steps, "atrium", 9.5, 27, 19.5, -90, -8, 80);
        look(steps, "atrium_above", 14.5, 38, 26, -105, 14, 40);
        look(steps, "fountain", 28.5, 28, 17.5, -80, -4, 40);
        look(steps, "fires", 32.5, 27, 17, 165, -6, 40);
        look(steps, "cafe", 64.5, 27, 16.5, 175, -2, 40);
        look(steps, "gates", 64.5, 27, 19.5, -90, -6, 40);
        look(steps, "security_desk", 74.5, 27, 16.5, 165, 4, 40);
        look(steps, "lift_arch", 79.5, 27, 19.5, -90, -14, 40);
        look(steps, "lift_lobby", 90.8, 27, 21.5, -55, 0, 40);
        look(steps, "looking_back", 86.5, 34, 19.5, 90, 6, 40);
        steps.add(new Step("", 25, MinistryWalkCapture::openLift));
        steps.add(new Step("lift_panel", 5, p -> {}));
        steps.add(new Step("", 80, MinistryWalkCapture::ride));
        steps.add(new Step("", 1, p -> LOGGER.info("Ministry walk: the lift left the rider at {}", p.position())));
        look(steps, "level2_lift", 95.5, 94, 19.5, 90, 0, 40);
        String[] levels = {"level1", "level2", "level3", "level4", "level5", "level6", "level7"};
        for (int level = 1; level <= levels.length; level++) {
            look(steps, levels[level - 1] + "_corridor", 84.5, MinistryBlueprint.floor(level), 24.5, 95, 0, 40);
        }
        room(steps, "l1_minister", 1, 28.5, 19.5, 168);
        room(steps, "l1_secretary", 1, 51.5, 19.5, 172);
        room(steps, "l1_undersecretary", 1, 71.5, 19.5, 172);
        room(steps, "l2_aurors", 2, 19.5, 19.5, -140);
        room(steps, "l2_aurors_captain", 2, 27.5, 17.5, 168);
        room(steps, "l2_improper_use", 2, 64.5, 19.5, 172);
        room(steps, "l2_law_head", 2, 81.5, 19.5, 172);
        room(steps, "l3_obliviators", 3, 34.5, 19.5, 150);
        room(steps, "l3_excuses", 3, 66.5, 19.5, 160);
        room(steps, "l4_beasts", 4, 29.5, 19.5, 180);
        room(steps, "l4_werewolves", 4, 56.5, 19.5, 172);
        room(steps, "l4_disposal", 4, 78.5, 19.5, 190);
        room(steps, "l5_council", 5, 40.5, 19.5, 150);
        room(steps, "l5_trade", 5, 70.5, 19.5, 160);
        room(steps, "l6_floo", 6, 25.5, 19.5, 165);
        room(steps, "l6_brooms", 6, 43.5, 19.5, 165);
        room(steps, "l6_portkeys", 6, 61.5, 19.5, 165);
        room(steps, "l6_apparition", 6, 79.5, 19.5, 180);
        room(steps, "l7_games", 7, 36.5, 19.5, 165);
        room(steps, "l7_patents", 7, 73.5, 19.5, 165);
        look(steps, "l9_corridor", 87.5, 17, 18.5, 90, 0, 40);
        look(steps, "l9_round_room", 65.5, 17, 18.5, 90, -4, 40);
        look(steps, "l9_prophecies", 50.5, 17, 18.5, 90, -8, 40);
        look(steps, "l9_prophecies_row", 48.5, 17, 12.5, 90, -5, 40);
        look(steps, "l9_time", 60.5, 17, 28.0, 0, 0, 40);
        look(steps, "l9_veil", 28.5, 17, 18.5, 90, 14, 40);
        look(steps, "l9_veil_pit", 24.5, 13, 21.5, 118, -8, 40);
        look(steps, "l9_veil_front", 25.8, 14, 18.5, 90, -12, 40);
        look(steps, "l9_veil_side", 21.2, 14, 13.2, 25, -18, 40);
        look(steps, "l9_veil_behind", 13.5, 15, 17.5, -100, -8, 40);
        look(steps, "l9_veil_close", 21.8, 14, 18.5, 90, -14, 40);
        look(steps, "veil_still", 24.6, 14, 19.8, 104, -14, 40);
        frames(steps, "veil_sway", 8, 5);
        steps.add(new Step("", 1, MinistryWalkCapture::throwThroughVeil));
        frames(steps, "veil_flutter", 16, 3);
        steps.add(new Step("", 700, MinistryWalkCapture::listen));
        look(steps, "l9_steps_down", 85.5, 17, 18.5, 0, 22, 40);
        look(steps, "court_passage", 80.5, 3, 35.5, 90, 0, 40);
        look(steps, "court_from_door", 58.5, 3, 27.8, 180, -6, 40);
        look(steps, "court_above", 42.5, 9, 26.5, -140, 14, 40);
        look(steps, "court_bench", 58.5, 9, 10.5, 0, 25, 40);
        look(steps, "court_cells", 24.5, 3, 35.8, 165, 4, 40);
        steps.add(new Step("", 40, p -> board(p, "ministry_portkey_officer")));
        steps.add(new Step("board_portkeys", 5, p -> {}));
        steps.add(new Step("", 40, p -> board(p, "ministry_improper_use")));
        steps.add(new Step("board_improper_use", 5, p -> {}));
        steps.add(new Step("", 20, MinistryWalkCapture::logStaff));
        steps.add(new Step("", 20, MinistryWalkCapture::toTheBox));
        steps.add(new Step("", 1, MinistryWalkCapture::leave));
        frames(steps, "ride_up", 28, 2);
        steps.add(new Step("", 60, p -> {}));
        steps.add(new Step("", 1, p -> LOGGER.info("Ministry walk: the box led up to {} {}, box {}",
                p.level().dimension().identifier(), p.position(), box(p))));
        steps.add(new Step("back_in_the_street", 10, p -> {}));
        return List.copyOf(steps);
    }

    private static void frames(List<Step> steps, String shot, int count, int ticks) {
        for (int i = 0; i < count; i++) {
            steps.add(new Step("%s_%02d".formatted(shot, i), ticks, p -> {}));
        }
    }

    private static void room(List<Step> steps, String shot, int level, double x, double z, float yaw) {
        look(steps, shot, x, MinistryBlueprint.floor(level), z, yaw, 2, 40);
    }

    private static void look(List<Step> steps, String shot, double x, double y, double z, float yaw, float pitch, int ticks) {
        steps.add(new Step("", ticks, p -> {
            ServerLevel pocket = p.level().getServer().getLevel(MinistryBuilding.LEVEL);
            if (pocket != null) {
                hover(p);
                p.teleportTo(pocket, x, y, z, Set.of(), yaw, pitch, false);
            }
        }));
        steps.add(new Step(shot, 5, p -> {}));
    }

    private static void hover(ServerPlayer p) {
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
    }

    private static BlockPos box(ServerPlayer p) {
        var known = MinistryBuildingData.get(p.level().getServer()).box();
        return known == null ? BlockPos.ZERO : known.pos();
    }

    /** Goes where the letters say; loading the chunk makes the Ministry remember the box itself. */
    private static void findBox(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        ServerLevel level = server.overworld();
        p.setGameMode(GameType.CREATIVE);
        if (!HeritageAPI.hasHeritageSelected(p)) {
            // Or the choice of a heritage opens again in every new dimension, over the ride down.
            HeritageAPI.commit(p, Heritage.WIZARDKIND, HeritageVariant.HALF_BLOOD);
        }
        level.setDayTime(6000);
        BlockPos near = MinistryBuilding.locateBox(server);
        LOGGER.info("Ministry walk: letters say {}, module on {}", MinistryBuilding.directions(server).getString(),
                ModuleManager.isEnabled(Module.MINISTRY));
        if (near == null) {
            LOGGER.warn("Ministry walk: no telephone box in this world");
            return;
        }
        level.getChunk(near.getX() >> 4, near.getZ() >> 4);
        LOGGER.info("Ministry walk: box expected near {}, stands at {}, {} blocks from spawn", near, box(p),
                (int) Math.sqrt(near.distSqr(p.blockPosition())));
        hover(p);
        p.teleportTo(level, near.getX() + 0.5, level.getMaxY() - 100, near.getZ() + 0.5, Set.of(), 0f, 60f, false);
    }

    /** In the street, {@code away} blocks before the box, a bit aside and up, looking at it. */
    private static void atBox(ServerPlayer p, double away, double aside, double up) {
        ServerLevel level = p.level().getServer().overworld();
        BlockPos box = box(p);
        Direction front = MinistryBuildingData.get(level.getServer()).boxFacing();
        LOGGER.info("Ministry walk: box {} facing {}: {}", box, front, level.getBlockState(box));
        Vec3 at = Vec3.atBottomCenterOf(box);
        Vec3 feet = at.add(front.getUnitVec3().scale(away)).add(front.getClockWise().getUnitVec3().scale(aside)).add(0, up, 0);
        Vec3 way = at.add(0, 1.2, 0).subtract(feet.add(0, p.getEyeHeight(), 0));
        hover(p);
        p.teleportTo(level, feet.x, feet.y, feet.z, Set.of(), (float) Math.toDegrees(Math.atan2(-way.x, way.z)),
                (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())), false);
    }

    private static void use(ServerPlayer p, BlockPos at) {
        ServerLevel level = p.level();
        LOGGER.info("Ministry walk: using {} at {} -> {}", level.getBlockState(at), at, level.getBlockState(at)
                .useWithoutItem(level, p, new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false)));
    }

    private static void liftReceiver(ServerPlayer p) {
        use(p, box(p));
    }

    /** On the telephone's own keys, as a player would. */
    private static void dial() {
        if (Minecraft.getInstance().screen instanceof TelephoneScreen telephone) {
            MinistryBuilding.NUMBER.chars().forEach(digit -> telephone.keyPressed(new KeyEvent(GLFW.GLFW_KEY_0 + digit - '0', 0, 0)));
        } else {
            LOGGER.warn("Ministry walk: no telephone on the screen but {}", Minecraft.getInstance().screen);
        }
    }

    private static void throwThroughVeil(ServerPlayer p) {
        ItemEntity thrown = new ItemEntity(p.level(), 21.5, 15.6, 18.5, new ItemStack(Items.APPLE), -0.35, 0.1, 0);
        p.level().addFreshEntity(thrown);
    }

    /** From here on the walker has seen death: the log says what the veil whispers. */
    private static void listen(ServerPlayer p) {
        LOGGER.info("Ministry walk: the walker has now seen death");
        PlayerAbilityHelper.addAbilityFlag(p, ThestralEntity.WITNESSED_DEATH_FLAG);
        p.level().getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(19, 15, 18)).inflate(8))
                .forEach(thing -> LOGGER.warn("Ministry walk: {} came out of the veil", thing));
    }

    @SubscribeEvent
    public static void onSound(PlaySoundEvent event) {
        if (ENABLED && event.getName().startsWith("block.death_veil")) {
            LOGGER.info("Ministry walk: heard {}", event.getName());
        }
    }

    private static void logArrival(ServerPlayer p) {
        LOGGER.info("Ministry walk: 62442 led to {} {}, free {}", p.level().dimension().identifier(), p.position(),
                p.level().noCollision(p));
    }

    private static void openLift(ServerPlayer p) {
        ServerLevel pocket = p.level().getServer().getLevel(MinistryBuilding.LEVEL);
        MinistryBlueprint.Cage cage = MinistryBuilding.blueprint().cages().stream()
                .filter(c -> c.level() == 8 && c.lift() == 0).findFirst().orElseThrow();
        BlockPos at = MinistryBuilding.pos(cage.at());
        p.teleportTo(pocket, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.of(), 180f, 0f, false);
        use(p, at.offset(0, 1, -1));
    }

    private static void ride(ServerPlayer p) {
        LOGGER.info("Ministry walk: called the lift to level two: {}", MinistryLifts.call(p, 2));
    }

    private static void board(ServerPlayer p, String role) {
        ServerLevel pocket = p.level().getServer().getLevel(MinistryBuilding.LEVEL);
        MinistryBlueprint.Spot post = MinistryBuilding.blueprint().posts().stream().filter(o -> o.role().equals(role))
                .findFirst().orElseThrow().at();
        p.teleportTo(pocket, post.x() + 0.5, post.y(), post.z() + 3.5, Set.of(), 180f, 0f, false);
        pocket.getEntitiesOfClass(SettlementNpcEntity.class, new AABB(MinistryBuilding.pos(post)).inflate(6)).stream()
                .filter(npc -> npc.roleId().endsWith(":" + role)).findFirst()
                .ifPresentOrElse(npc -> LOGGER.info("Ministry walk: {} answers {}", role, p.interactOn(npc, InteractionHand.MAIN_HAND)),
                        () -> LOGGER.warn("Ministry walk: {} is not at their post", role));
    }

    private static void logStaff(ServerPlayer p) {
        ServerLevel pocket = p.level().getServer().getLevel(MinistryBuilding.LEVEL);
        int people = 0;
        for (var entity : pocket.getAllEntities()) {
            if (entity instanceof SettlementNpcEntity npc) {
                people++;
                LOGGER.info("Ministry walk: {} \"{}\" at {}, in a wall {}", npc.roleId(), npc.getName().getString(),
                        npc.position(), npc.isInWall());
            }
        }
        LOGGER.info("Ministry walk: {} people loaded, {} posts drawn; average tick {} ms", people,
                MinistryBuilding.blueprint().posts().size(),
                p.level().getServer().getAverageTickTimeNanos() / 1_000_000.0);
    }

    private static void toTheBox(ServerPlayer p) {
        ServerLevel pocket = p.level().getServer().getLevel(MinistryBuilding.LEVEL);
        BlockPos arrival = MinistryBuilding.pos(MinistryBuilding.blueprint().spot("arrival"));
        p.teleportTo(pocket, arrival.getX() + 0.5, arrival.getY(), arrival.getZ() + 0.5, Set.of(), 90f, 0f, false);
    }

    private static void leave(ServerPlayer p) {
        use(p, MinistryBuilding.pos(MinistryBuilding.blueprint().spot("box")));
    }

    // ---- the machinery

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!ENABLED || opened || !(event.getScreen() instanceof TitleScreen)) {
            return;
        }
        opened = true;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        GLFW.glfwSetWindowSize(mc.getWindow().handle(), 1280, 720);
        String name = "ministry_walk_" + Long.toHexString(System.currentTimeMillis());
        long seed = Long.parseLong(System.getenv().getOrDefault("WB_MINISTRY_WALK_SEED", "271828182"));
        var rules = new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures());
        stage = 1;
        wait = 200;
        mc.createWorldOpenFlows().createFreshLevel(name, new LevelSettings(name, GameType.CREATIVE, false,
                        Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                new WorldOptions(seed, true, false), WorldPresets::createNormalWorldDimensions, new TitleScreen());
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!ENABLED || stage == 0 || stage == 3) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || server == null) {
            return;
        }
        if (mc.screen instanceof PauseScreen) {
            mc.setScreen(null);
        }
        if (stage == 1 && mc.screen != null) {
            // A new character meets the heritage screen first.
            for (var child : List.copyOf(mc.screen.children())) {
                if (child instanceof Button button && button.getMessage().getString().matches("(?i).*(proceed|continue|yes|open).*")) {
                    button.onPress(new KeyEvent(InputConstants.KEY_RETURN, 0, 0));
                    break;
                }
            }
            mc.setScreen(null);
        }
        if (captureThisFrame || --wait > 0) {
            return;
        }
        if (stage == 1) {
            stage = 2;
            step = 0;
            begin(mc, server);
        } else if (!SCRIPT.get(step).shot().isEmpty()) {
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
        String shot = SCRIPT.get(step).shot();
        Path file = mc.gameDirectory.toPath().resolve(Path.of(Screenshot.SCREENSHOT_DIR, "ministry_walk")).resolve(shot + ".png");
        LOGGER.info("Ministry walk: shot {} in {} (screen {}), {} fps", shot,
                mc.level == null ? "none" : mc.level.dimension().identifier(),
                mc.screen == null ? "none" : mc.screen.getClass().getSimpleName(), mc.getFps());
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Ministry walk: cannot write {}", file, e);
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
            LOGGER.info("Ministry walk: done");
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
        if (mc.screen != null && !(mc.screen instanceof MinistryDescentScreen) && !(mc.screen instanceof BoxDepartureScreen)
                && !(mc.screen instanceof TelephoneScreen)) {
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
}
