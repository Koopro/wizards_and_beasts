package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.world.tree.TreeDebugUtil;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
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
 * Photographs every wandwood tree as worldgen grows it: three seeds of each species side by side on a sky
 * platform, noon light, no HUD and no particles, so a silhouette can be judged against the real tree. A second,
 * wider shot per species adds a vanilla oak and fancy oak at either end for scale.
 *
 * <p>Development only, inert unless {@code WB_TREE_SHOWCASE=1}. {@code WB_TREE_SHOWCASE_WORLD} names a
 * disposable save (default {@code wb_tree_capture}); the platforms are built far from spawn at y 150.
 * Shots go to {@code screenshots/tree_showcase} as {@code <species>.png} and {@code <species>_scale.png}.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class TreeShowcaseCapture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean ENABLED =
            System.getenv("WB_TREE_SHOWCASE") != null && !FMLEnvironment.isProduction();

    private static final int BASE_X = 20_000;
    private static final int SPACING = 112;
    private static final int TREE_GAP = 14;
    private static final int OAK_OFFSET = 36;
    private static final int PLOT_HALF_WIDTH = 44;
    private static final int GROUND_Y = 150;
    private static final long[] SEEDS = {11L, 2026L, 90210L};

    private record Step(String shot, int ticks, Consumer<ServerPlayer> server) {}

    private static final List<Step> SCRIPT = buildScript();

    private static boolean opened;
    private static int stage; // 0 idle, 1 loading, 2 running, 3 done
    private static int wait;
    private static int step;
    private static boolean captureThisFrame;

    private TreeShowcaseCapture() {}

    private static List<Step> buildScript() {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step("", 20, TreeShowcaseCapture::stageLight));
        String[] types = TreeDebugUtil.TREE_TYPES;
        for (int i = 0; i < types.length; i++) {
            int site = BASE_X + i * SPACING;
            String type = types[i];
            steps.add(new Step("", 60, p -> moveCamera(p, site, 22.0)));    // let the chunks load first
            steps.add(new Step("", 30, p -> grow(p, site, type)));
            steps.add(new Step(type, 10, p -> {}));
            steps.add(new Step("", 30, p -> plantOaks(p, site)));
            steps.add(new Step("", 30, p -> moveCamera(p, site, 40.0)));
            steps.add(new Step(type + "_scale", 10, p -> {}));
        }
        return steps;
    }

    private static void stageLight(ServerPlayer p) {
        ServerLevel level = p.level();
        level.setDayTime(6000);
        level.setWeatherParameters(24_000, 0, false, false);
        p.setGameMode(GameType.SPECTATOR);
    }

    /** Stands {@code distance} back from the plot, centred on the middle tree, eye a little below crown height. */
    private static void moveCamera(ServerPlayer p, int site, double distance) {
        p.teleportTo(p.level(), site + 0.5, GROUND_Y + 8.0, -distance, Set.of(), 0.0F, 4.0F, true);
    }

    /** A vanilla oak left and a fancy oak right of the three wandwoods, the yardstick every player knows. */
    private static void plantOaks(ServerPlayer p, int site) {
        ServerLevel level = p.level();
        var features = level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE);
        place(level, features.getValue(TreeFeatures.OAK), new BlockPos(site - OAK_OFFSET, GROUND_Y + 1, 0), 7L);
        place(level, features.getValue(TreeFeatures.FANCY_OAK), new BlockPos(site + OAK_OFFSET, GROUND_Y + 1, 0), 7L);
    }

    private static void place(ServerLevel level, ConfiguredFeature<?, ?> feature, BlockPos origin, long seed) {
        if (feature == null || !feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), origin)) {
            LOGGER.warn("Tree showcase: nothing grew at {}", origin);
        }
    }

    private static void grow(ServerPlayer p, int site, String type) {
        ServerLevel level = p.level();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = site - PLOT_HALF_WIDTH; x <= site + PLOT_HALF_WIDTH; x++) {
            for (int z = -12; z <= 12; z++) {
                cursor.set(x, GROUND_Y, z);
                level.setBlock(cursor, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
                for (int y = GROUND_Y + 1; y <= GROUND_Y + 32; y++) {
                    cursor.set(x, y, z);
                    if (!level.getBlockState(cursor).isAir()) {
                        level.setBlock(cursor, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
        ConfiguredFeature<?, ?> feature = level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE)
                .getValue(TreeDebugUtil.TREE_KEYS.get(type));
        if (feature == null) {
            LOGGER.error("Tree showcase: no configured feature for {}", type);
            return;
        }
        for (int i = 0; i < SEEDS.length; i++) {
            place(level, feature, new BlockPos(site + (i - 1) * TREE_GAP, GROUND_Y + 1, 0), SEEDS[i]);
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
        mc.options.hideGui = true;
        mc.options.particles().set(ParticleStatus.MINIMAL);
        GLFW.glfwSetWindowSize(mc.getWindow().handle(), 1280, 720);
        stage = 1;
        wait = 80;
        mc.createWorldOpenFlows().openWorld(
                System.getenv().getOrDefault("WB_TREE_SHOWCASE_WORLD", "wb_tree_capture"), () -> stage = 3);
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
        mc.particleEngine.clearParticles();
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
            mc.getToastManager().clear();
            mc.particleEngine.clearParticles();
            captureThisFrame = true;
        } else {
            advance(mc, server);
        }
    }

    /**
     * hideGui does not reach every layer: the mod's own overlays (the heritage blood meter among them)
     * draw regardless, so the whole GUI pass is skipped while the script runs.
     */
    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Pre event) {
        if (ENABLED && stage == 2) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderFrame(RenderFrameEvent.Post event) {
        if (!captureThisFrame) {
            return;
        }
        captureThisFrame = false;
        Minecraft mc = Minecraft.getInstance();
        Path file = mc.gameDirectory.toPath().resolve(Path.of(Screenshot.SCREENSHOT_DIR, "tree_showcase"))
                .resolve(SCRIPT.get(step).shot() + ".png");
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Tree showcase: cannot write {}", file, e);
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
            LOGGER.info("Tree showcase: done");
            mc.stop();
            return;
        }
        begin(mc, server);
    }

    private static void begin(Minecraft mc, MinecraftServer server) {
        Step current = SCRIPT.get(step);
        wait = current.ticks();
        if (!current.shot().isEmpty()) {
            return;
        }
        mc.setScreen(null);
        var uuid = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player != null) {
                current.server().accept(player);
            }
        });
    }
}
