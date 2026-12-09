package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.registry.ModBlocks;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * The eight cauldrons as items where a player reads them at icon size, next to the placed pots they stand for: the
 * hotbar under the placed row, the survival inventory at GUI scale 1, 2 and 3 (an icon 16, 32 and 48 pixels across),
 * and JEI's cauldron brewing view, whose catalyst column shows all eight, at scale 2 and 1. The hand, the ground, a
 * frame and a shelf are {@link ItemShowcaseCapture}'s.
 *
 * <p>Development only, inert unless {@code WB_CAULDRON_LOOK=1}; {@code WB_CAULDRON_LOOK_WORLD} names the save (a
 * disposable copy). Shots go to {@code screenshots/<WB_CAULDRON_LOOK_OUT>} (default {@code cauldron_look}); the
 * client quits after the last.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class CauldronLookCapture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean ENABLED = "1".equals(System.getenv("WB_CAULDRON_LOOK")) && !FMLEnvironment.isProduction();

    private record Step(String shot, int ticks, Consumer<ServerPlayer> server, Consumer<Minecraft> client) {}

    private static final List<Step> SCRIPT = new ArrayList<>();
    private static boolean opened;
    private static int stage;
    private static int wait;
    private static int step;
    private static boolean captureThisFrame;

    private CauldronLookCapture() {}

    /** Pewter first: the pot whose item is the P0 pot, beside the ones still on the old model. */
    private static List<Block> pots() {
        return List.of(ModBlocks.PEWTER_CAULDRON.get(), ModBlocks.BRASS_CAULDRON.get(),
                ModBlocks.WIZARDING_COPPER_CAULDRON.get(), ModBlocks.SILVER_CAULDRON.get(), ModBlocks.GOLD_CAULDRON.get(),
                ModBlocks.IMPORTED_CAULDRON.get(), ModBlocks.SELF_STIRRING_CAULDRON.get(),
                ModBlocks.COLLAPSIBLE_CAULDRON.get());
    }

    private static Step server(int ticks, Consumer<ServerPlayer> action) {
        return new Step("", ticks, action, mc -> {});
    }

    private static Step client(int ticks, Consumer<Minecraft> action) {
        return new Step("", ticks, p -> {}, action);
    }

    private static Step shot(String name) {
        return new Step(name, 6, p -> {}, mc -> {});
    }

    private static void scale(Minecraft mc, int scale) {
        mc.options.guiScale().set(scale);
        mc.resizeDisplay();
    }

    private static void script() {
        SCRIPT.add(server(80, CauldronLookCapture::stage));
        SCRIPT.add(client(10, mc -> scale(mc, 2)));
        SCRIPT.add(shot("01_placed_row_hotbar_gui2"));
        for (int scale : new int[] { 1, 2, 3 }) {
            SCRIPT.add(client(10, mc -> scale(mc, scale)));
            SCRIPT.add(client(15, mc -> mc.setScreen(new InventoryScreen(mc.player))));
            SCRIPT.add(shot("02_inventory_gui" + scale));
            SCRIPT.add(client(5, mc -> mc.setScreen(null)));
        }
        if (ModList.get().isLoaded("jei")) {
            for (int scale : new int[] { 2, 1 }) {
                SCRIPT.add(client(10, mc -> scale(mc, scale)));
                SCRIPT.add(client(30, mc -> at.koopro.wizardsandbeasts.integration.jei.WizardsAndBeastsJeiPlugin
                        .showCauldronRecipes()));
                SCRIPT.add(shot("03_jei_gui" + scale));
                SCRIPT.add(client(5, mc -> mc.setScreen(null)));
            }
        }
    }

    /**
     * Survival, the eight items in the hotbar (a vanilla cauldron in the ninth slot as the yardstick) and again in the
     * first inventory row; the eight placed pots in a row three blocks ahead, the player looking down at them.
     */
    private static void stage(ServerPlayer p) {
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        ServerLevel level = p.level();
        level.setDayTime(6000);
        // Clear of anything an earlier capture left in the save (ItemShowcaseCapture's stage is at x 0).
        BlockPos feet = new BlockPos(48, 200, 0);
        for (int x = -6; x <= 6; x++) {
            for (int z = -7; z <= 1; z++) {
                level.setBlockAndUpdate(feet.offset(x, -1, z), Blocks.POLISHED_ANDESITE.defaultBlockState());
                for (int y = 0; y <= 3; y++) level.setBlockAndUpdate(feet.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
        List<Block> pots = pots();
        for (int i = 0; i < pots.size(); i++) {
            ItemStack item = new ItemStack(pots.get(i));
            p.getInventory().setItem(i, item.copy());
            p.getInventory().setItem(9 + i, item.copy());
            level.setBlockAndUpdate(feet.offset(i - 4, 0, -5), pots.get(i).defaultBlockState());
        }
        p.getInventory().setItem(8, new ItemStack(Items.CAULDRON));
        p.getInventory().setItem(17, new ItemStack(Items.CAULDRON));
        p.teleportTo(level, feet.getX() + 0.0, feet.getY(), feet.getZ() + 0.5, Set.<Relative>of(), 180.0F, 25.0F, true);
        LOGGER.info("Cauldron look: staged at {}", feet);
    }

    // -- driving (as BrewRunThroughCapture) --------------------------------------------------------

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!ENABLED || opened || !(event.getScreen() instanceof TitleScreen)) return;
        opened = true;
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        mc.options.bobView().set(false);
        GLFW.glfwSetWindowSize(mc.getWindow().handle(), 1280, 720);
        stage = 1;
        wait = 80;
        mc.createWorldOpenFlows().openWorld(
                System.getenv().getOrDefault("WB_CAULDRON_LOOK_WORLD", "wb_item_showcase"), () -> stage = 3);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!ENABLED || stage == 0 || stage == 3) return;
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || server == null) return;
        if (mc.screen instanceof PauseScreen) mc.setScreen(null);
        if (captureThisFrame || --wait > 0) return;
        if (stage == 1) {
            stage = 2;
            step = 0;
            script();
            begin(mc, server);
            return;
        }
        if (!SCRIPT.get(step).shot().isEmpty()) {
            mc.getToastManager().clear();
            mc.gui.getChat().clearMessages(false);
            parkMouse(mc);
            captureThisFrame = true;
        } else {
            advance(mc, server);
        }
    }

    /**
     * The pointer to the screen's corner, so no slot under it opens a tooltip over the icons. A window on a hidden
     * desktop gets no cursor events, so {@code glfwSetCursorPos} alone does not reach the mouse handler; its position is
     * set as well (dev only, mojmap field names).
     */
    private static void parkMouse(Minecraft mc) {
        GLFW.glfwSetCursorPos(mc.getWindow().handle(), 0.0, 0.0);
        try {
            for (String name : new String[] { "xpos", "ypos" }) {
                var field = net.minecraft.client.MouseHandler.class.getDeclaredField(name);
                field.setAccessible(true);
                field.setDouble(mc.mouseHandler, 0.0);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.warn("Cauldron look: cannot park the mouse: {}", e.toString());
        }
    }

    @SubscribeEvent
    public static void onRenderFrame(RenderFrameEvent.Post event) {
        if (!captureThisFrame) return;
        captureThisFrame = false;
        Minecraft mc = Minecraft.getInstance();
        Path file = mc.gameDirectory.toPath().resolve(Path.of(Screenshot.SCREENSHOT_DIR,
                        System.getenv().getOrDefault("WB_CAULDRON_LOOK_OUT", "cauldron_look")))
                .resolve(SCRIPT.get(step).shot() + ".png");
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Cauldron look: cannot write {}", file, e);
            }
        }));
        MinecraftServer server = mc.getSingleplayerServer();
        if (server != null) advance(mc, server);
    }

    private static void advance(Minecraft mc, MinecraftServer server) {
        step++;
        if (step >= SCRIPT.size()) {
            stage = 3;
            LOGGER.info("Cauldron look: done");
            mc.stop();
            return;
        }
        begin(mc, server);
    }

    private static void begin(Minecraft mc, MinecraftServer server) {
        Step current = SCRIPT.get(step);
        wait = current.ticks();
        if (!current.shot().isEmpty()) return;
        current.client().accept(mc);
        var uuid = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player != null) current.server().accept(player);
        });
    }
}
