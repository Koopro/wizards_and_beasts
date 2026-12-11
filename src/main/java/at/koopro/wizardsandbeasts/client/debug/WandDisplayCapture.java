package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.registry.WandDisplayBlocks;
import at.koopro.wizardsandbeasts.wand.display.WandBoxBlock;
import at.koopro.wizardsandbeasts.wand.display.WandBoxes;
import at.koopro.wizardsandbeasts.wand.display.WandDisplayBlockEntity;
import com.mojang.brigadier.StringReader;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Photographs the wand boxes and wand stands with real wands in them, on a shop counter: an open box close up, a
 * closed box, a row of velvet colours, stands from two facings, the Ollivanders shelf piles, and the box item in hand
 * and in the inventory with its tooltip. Development only, inert unless {@code WB_WAND_DISPLAY=1};
 * {@code WB_WAND_DISPLAY_WORLD} names a disposable save. Shots go to {@code screenshots/wand_display}.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class WandDisplayCapture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean ENABLED = System.getenv("WB_WAND_DISPLAY") != null && !FMLEnvironment.isProduction();

    private static final String HARRY = "wizards_and_beasts:wand[wizards_and_beasts:wand_wood=\"wizards_and_beasts:holly\",wizards_and_beasts:wand_configuration={handle:\"wizards_and_beasts:gnarled\",shaft:\"wizards_and_beasts:straight\"}]";
    private static final String HERMIONE = "wizards_and_beasts:wand[wizards_and_beasts:wand_wood=\"wizards_and_beasts:vine\",wizards_and_beasts:wand_configuration={handle:\"wizards_and_beasts:vine\",shaft:\"wizards_and_beasts:twining\"}]";
    private static final String ELDER = "wizards_and_beasts:wand[wizards_and_beasts:wand_wood=\"wizards_and_beasts:elder\",wizards_and_beasts:wand_configuration={handle:\"wizards_and_beasts:bulbous\",shaft:\"wizards_and_beasts:nodular\",ornament:\"wizards_and_beasts:runes\"}]";
    private static final String VOLDEMORT = "wizards_and_beasts:wand[wizards_and_beasts:wand_wood=\"wizards_and_beasts:yew\",wizards_and_beasts:wand_configuration={handle:\"wizards_and_beasts:bone\",shaft:\"wizards_and_beasts:bowed\"}]";
    private static final String LUNA = "wizards_and_beasts:wand[wizards_and_beasts:wand_wood=\"wizards_and_beasts:rowan\",wizards_and_beasts:wand_configuration={handle:\"wizards_and_beasts:bulbous\",shaft:\"wizards_and_beasts:barked\",ornament:\"wizards_and_beasts:moon_inlay\"}]";
    private static final String SNAPE = "wizards_and_beasts:wand[wizards_and_beasts:wand_wood=\"wizards_and_beasts:blackthorn\",wizards_and_beasts:wand_configuration={handle:\"wizards_and_beasts:fluted\",shaft:\"wizards_and_beasts:tapered\"}]";

    /** Counter top: every display stands one block up, so the camera can look at it from a shopper's height. */
    private static final int TOP = 1;
    private static final BlockPos OPEN_SOUTH = new BlockPos(0, TOP, -4);
    private static final BlockPos OPEN_EAST = new BlockPos(3, TOP, -4);
    private static final BlockPos CLOSED = new BlockPos(-3, TOP, -4);
    private static final BlockPos STAND_SOUTH = new BlockPos(6, TOP, -4);
    private static final BlockPos STAND_EAST = new BlockPos(9, TOP, -4);
    private static final int ROW_Z = -8;
    private static final BlockPos PILES = new BlockPos(-7, TOP, -4);

    private record Step(String shot, int ticks, Consumer<ServerPlayer> server) {}

    private static final List<Step> SCRIPT = new ArrayList<>();
    private static BlockPos origin = BlockPos.ZERO;
    private static boolean opened;
    private static int stage; // 0 idle, 1 loading, 2 running, 3 done
    private static int wait;
    private static int step;
    private static boolean captureThisFrame;
    private static boolean hoverSlot;

    private WandDisplayCapture() {}

    private static void build() {
        SCRIPT.add(new Step("", 80, WandDisplayCapture::stage));
        // The open box, red velvet, front three-quarter and head-on, close.
        shot("open_box_quarter", p -> aim(p, OPEN_SOUTH, 35f, 1.05, 0.55));
        shot("open_box_front", p -> aim(p, OPEN_SOUTH, 0f, 0.95, 0.75));
        shot("open_box_side", p -> aim(p, OPEN_SOUTH, 90f, 1.1, 0.35));
        shot("open_box_top", p -> aim(p, OPEN_SOUTH, 10f, 0.35, 1.15));
        // The same box turned east: the wand must turn with it.
        shot("open_box_east_quarter", p -> aim(p, OPEN_EAST, 125f, 1.05, 0.55));
        shot("open_box_east_top", p -> aim(p, OPEN_EAST, 100f, 0.35, 1.15));
        shot("closed_box_quarter", p -> aim(p, CLOSED, 35f, 1.05, 0.55));
        // The velvet row: blue, green, purple, black, each with another wand.
        shot("velvet_row", p -> aim(p, new BlockPos(1, TOP, ROW_Z), 0f, 2.2, 1.3));
        shot("velvet_row_close", p -> aim(p, new BlockPos(-1, TOP, ROW_Z), 20f, 1.3, 0.8));
        // The stand, south and east.
        shot("stand_quarter", p -> aim(p, STAND_SOUTH, 35f, 1.2, 0.45));
        shot("stand_front", p -> aim(p, STAND_SOUTH, 0f, 1.1, 0.25));
        shot("stand_east_quarter", p -> aim(p, STAND_EAST, 125f, 1.2, 0.45));
        shot("stand_east_side", p -> aim(p, STAND_EAST, 180f, 1.1, 0.25));
        // The Ollivanders shelf piles, with their light fibres and inked labels.
        shot("shelf_piles", p -> aim(p, PILES, 20f, 1.6, 0.6));
        shot("shelf_piles_close", p -> aim(p, PILES.offset(2, 0, 0), 0f, 1.0, 0.25));
        // In hand, first person: the boxed wand.
        SCRIPT.add(new Step("", 30, WandDisplayCapture::holdBox));
        SCRIPT.add(new Step("box_in_hand", 10, p -> {}));
        // The inventory, the boxed wand hovered: its tooltip.
        SCRIPT.add(new Step("", 20, p -> {}));
        SCRIPT.add(new Step("box_tooltip", 15, p -> {}));
    }

    private static void shot(String name, Consumer<ServerPlayer> aim) {
        SCRIPT.add(new Step("", 20, aim));
        SCRIPT.add(new Step(name, 15, p -> {}));
    }

    private static ItemStack wand(ServerPlayer p, String spec) {
        try {
            var parsed = new ItemParser(p.level().registryAccess()).parse(new StringReader(spec));
            ItemStack stack = new ItemStack(parsed.item(), 1);
            stack.applyComponents(parsed.components());
            return stack;
        } catch (Exception e) {
            LOGGER.error("Wand display: cannot parse {}", spec, e);
            return ItemStack.EMPTY;
        }
    }

    private static void stage(ServerPlayer p) {
        ServerLevel level = p.level();
        origin = p.blockPosition();
        // A reused save may still hold another capture's item frames and drops.
        level.getEntities(p, p.getBoundingBox().inflate(24), e -> !(e instanceof net.minecraft.world.entity.player.Player))
                .forEach(net.minecraft.world.entity.Entity::discard);
        level.setDayTime(6000);
        level.setWeatherParameters(6000, 0, false, false);
        p.setGameMode(GameType.SPECTATOR);
        for (int x = -10; x <= 12; x++) {
            for (int z = -11; z <= 3; z++) {
                level.setBlock(origin.offset(x, -1, z), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3);
                for (int y = 0; y <= 6; y++) {
                    level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
            for (int y = 0; y <= 5; y++) {
                level.setBlock(origin.offset(x, y, -11), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
            }
            // The counter the displays stand on.
            level.setBlock(origin.offset(x, 0, -4), Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()
                    .setValue(BlockStateProperties.AXIS, Direction.Axis.X), 3);
            level.setBlock(origin.offset(x, 0, ROW_Z), Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()
                    .setValue(BlockStateProperties.AXIS, Direction.Axis.X), 3);
        }
        box(level, OPEN_SOUTH, Direction.SOUTH, true, DyeColor.RED, wand(p, HARRY));
        box(level, OPEN_EAST, Direction.EAST, true, DyeColor.RED, wand(p, SNAPE));
        box(level, CLOSED, Direction.SOUTH, false, DyeColor.RED, wand(p, HARRY));
        DyeColor[] velvets = {DyeColor.BLUE, DyeColor.GREEN, DyeColor.PURPLE, DyeColor.BLACK};
        String[] wands = {HERMIONE, ELDER, LUNA, VOLDEMORT};
        for (int i = 0; i < velvets.length; i++) {
            box(level, new BlockPos(-2 + i * 2, TOP, ROW_Z), Direction.SOUTH, true, velvets[i], wand(p, wands[i]));
        }
        stand(level, STAND_SOUTH, Direction.SOUTH, wand(p, ELDER));
        stand(level, STAND_EAST, Direction.EAST, wand(p, HERMIONE));
        pile(level, PILES, "wand_boxes", 4);
        pile(level, PILES.offset(1, 0, 0), "wand_boxes_pale", 3);
        pile(level, PILES.offset(2, 0, 0), "wand_boxes", 2);
        pile(level, PILES.offset(3, 0, 0), "wand_boxes_pale", 4);
        p.getInventory().clearContent();
        p.getInventory().setItem(0, WandBoxes.fromOllivander(wand(p, HARRY)));
        p.getInventory().setItem(1, new ItemStack(WandDisplayBlocks.WAND_BOX_ITEM.get()));
        p.getInventory().setItem(2, new ItemStack(WandDisplayBlocks.WAND_STAND_ITEM.get()));
        p.getInventory().setSelectedSlot(0);
    }

    private static void box(ServerLevel level, BlockPos rel, Direction facing, boolean open, DyeColor velvet, ItemStack wand) {
        BlockPos at = origin.offset(rel);
        level.setBlock(at, WandDisplayBlocks.WAND_BOX.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing).setValue(WandBoxBlock.OPEN, open)
                .setValue(WandBoxBlock.VELVET, velvet), 3);
        if (level.getBlockEntity(at) instanceof WandDisplayBlockEntity display) {
            display.hold(wand);
        }
    }

    private static void stand(ServerLevel level, BlockPos rel, Direction facing, ItemStack wand) {
        BlockPos at = origin.offset(rel);
        level.setBlock(at, WandDisplayBlocks.WAND_STAND.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing), 3);
        if (level.getBlockEntity(at) instanceof WandDisplayBlockEntity display) {
            display.hold(wand);
        }
    }

    private static void pile(ServerLevel level, BlockPos rel, String id, int count) {
        Block block = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, id));
        BlockState state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        }
        if (state.hasProperty(at.koopro.wizardsandbeasts.block.deco.DecoPileBlock.COUNT)) {
            state = state.setValue(at.koopro.wizardsandbeasts.block.deco.DecoPileBlock.COUNT, count);
        }
        level.setBlock(origin.offset(rel), state, 3);
    }

    /**
     * Puts the eye {@code distance} blocks away from the middle of the block at {@code rel} (relative to the
     * origin), {@code height} above its floor, at compass bearing {@code bearing} (0 = from the south, 90 = from
     * the east), looking at a point a little above the block's floor.
     */
    private static void aim(ServerPlayer p, BlockPos rel, float bearing, double distance, double height) {
        Vec3 target = Vec3.atBottomCenterOf(origin.offset(rel)).add(0, 0.12, 0);
        double rad = Math.toRadians(bearing);
        Vec3 eye = target.add(Math.sin(rad) * distance, height, Math.cos(rad) * distance);
        Vec3 look = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(look.y, Math.hypot(look.x, look.z)));
        p.teleportTo(p.level(), eye.x, eye.y - p.getEyeHeight(), eye.z, Set.of(), yaw, pitch, false);
    }

    private static void holdBox(ServerPlayer p) {
        p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(p.level(), origin.getX() + 0.5, origin.getY(), origin.getZ() + 1.5, Set.of(), 180f, 25f, false);
        p.getInventory().setSelectedSlot(0);
        Minecraft.getInstance().options.hideGui = false;
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event) {
        if (!ENABLED || opened || !(event.getScreen() instanceof TitleScreen)) {
            return;
        }
        opened = true;
        build();
        Minecraft mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        GLFW.glfwSetWindowSize(mc.getWindow().handle(), 1280, 720);
        stage = 1;
        wait = 80;
        mc.createWorldOpenFlows().openWorld(
                System.getenv().getOrDefault("WB_WAND_DISPLAY_WORLD", "wb_wand_display"), () -> stage = 3);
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
        if (hoverSlot && mc.screen instanceof InventoryScreen screen) {
            hoverHotbarSlot(mc, screen);
        }
        if (captureThisFrame || --wait > 0) {
            return;
        }
        if (stage == 1) {
            stage = 2;
            step = 0;
            mc.options.hideGui = true;
            begin(mc, server);
            return;
        }
        if (!SCRIPT.get(step).shot().isEmpty()) {
            mc.getToastManager().clear();
            captureThisFrame = true;
        } else {
            advance(mc, server);
        }
    }

    /** Moves the pointer over hotbar slot 0 of the open inventory, so vanilla draws that stack's tooltip. */
    private static void hoverHotbarSlot(Minecraft mc, InventoryScreen screen) {
        Slot slot = null;
        for (Slot s : screen.getMenu().slots) {
            if (s.container == mc.player.getInventory() && s.getContainerSlot() == 0) {
                slot = s;
            }
        }
        if (slot == null) {
            return;
        }
        double scale = mc.getWindow().getGuiScale();
        double x = (screen.getGuiLeft() + slot.x + 8) * scale;
        double y = (screen.getGuiTop() + slot.y + 8) * scale;
        GLFW.glfwSetCursorPos(mc.getWindow().handle(), x, y);
        for (String[] field : new String[][]{{"xpos", Double.toString(x)}, {"ypos", Double.toString(y)}}) {
            try {
                var f = mc.mouseHandler.getClass().getDeclaredField(field[0]);
                f.setAccessible(true);
                f.setDouble(mc.mouseHandler, Double.parseDouble(field[1]));
            } catch (ReflectiveOperationException e) {
                LOGGER.warn("Wand display: cannot move the pointer ({})", field[0], e);
            }
        }
    }

    @SubscribeEvent
    public static void onRenderFrame(RenderFrameEvent.Post event) {
        if (!captureThisFrame) {
            return;
        }
        captureThisFrame = false;
        Minecraft mc = Minecraft.getInstance();
        Path file = mc.gameDirectory.toPath().resolve(Path.of(Screenshot.SCREENSHOT_DIR, "wand_display"))
                .resolve(SCRIPT.get(step).shot() + ".png");
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Wand display: cannot write {}", file, e);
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
            LOGGER.info("Wand display: done");
            mc.stop();
            return;
        }
        begin(mc, server);
    }

    private static void begin(Minecraft mc, MinecraftServer server) {
        Step current = SCRIPT.get(step);
        wait = current.ticks();
        if ("box_tooltip".equals(current.shot())) {
            hoverSlot = true;
            mc.setScreen(new InventoryScreen(mc.player));
            return;
        }
        if (!current.shot().isEmpty()) {
            return;
        }
        if (!(mc.screen instanceof InventoryScreen)) {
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
