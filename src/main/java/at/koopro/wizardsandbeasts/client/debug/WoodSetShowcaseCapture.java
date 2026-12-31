package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import at.koopro.wizardsandbeasts.world.tree.TreeDebugUtil;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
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
 * Photographs one wandwood as a finished set: every block of it between two vanilla woods, by day and by night, doors
 * and trapdoors shut and open, a cottage built of it beside its own tree, its boats on water and its items in the
 * inventory. Redrawn textures are judged on these shots, not on a contact sheet.
 *
 * <p>Development only, inert unless {@code WB_WOOD_SHOWCASE} names a wood ({@code holly}). {@code
 * WB_WOOD_SHOWCASE_WORLD} names a disposable save (default {@code wb_wood_capture}); shots go to {@code
 * screenshots/wood_showcase}.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class WoodSetShowcaseCapture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String WOOD = FMLEnvironment.isProduction() ? null : System.getenv("WB_WOOD_SHOWCASE");
    private static final boolean ENABLED = WOOD != null;

    private static final int X = 30_000;
    private static final int GROUND_Y = 150;
    /** Client-only block update, no neighbour reactions: a sign or a lone door half stays where it is put. */
    private static final int QUIET = 2 | 16;
    private static final int PANEL_WIDTH = 9;
    private static final int COTTAGE_X = X + 60;
    private static final List<String> PARTS = List.of("%s_log", "%s_wood", "stripped_%s_log", "stripped_%s_wood",
            "%s_planks", "%s_stairs", "%s_slab", "%s_fence", "%s_fence_gate", "%s_door", "%s_trapdoor",
            "%s_pressure_plate", "%s_button", "%s_sign", "%s_hanging_sign", "%s_boat", "%s_chest_boat", "%s_shelf",
            "%s_leaves", "%s_sapling");

    private record Step(String shot, int ticks, Consumer<ServerPlayer> server) {}

    private static final List<Step> SCRIPT = List.of(
            new Step("", 80, p -> camera(p, X + 0.5, 3.6, -9.0, 0f, 9f)),
            new Step("", 60, WoodSetShowcaseCapture::build),
            new Step("compare_day", 10, p -> {}),
            new Step("", 30, p -> camera(p, X + 0.5, 2.6, -4.2, 0f, 10f)),
            new Step("set_close", 10, p -> {}),
            new Step("", 30, p -> camera(p, X - 5.5, 3.4, -3.0, -40f, 16f)),
            new Step("set_side", 10, p -> {}),
            new Step("", 80, p -> camera(p, COTTAGE_X + 7.5, 4.2, -8.0, 0f, 6f)),
            new Step("cottage_day", 10, p -> {}),
            new Step("", 40, p -> camera(p, COTTAGE_X + 14.8, 3.2, -1.6, 0f, 42f)),
            new Step("boats", 10, p -> {}),
            new Step("", 40, p -> camera(p, COTTAGE_X + 3.5, 2.2, -2.2, 0f, 4f)),
            new Step("door", 10, p -> {}),
            new Step("", 40, p -> camera(p, COTTAGE_X + 12.5, 5.0, 2.0, 0f, -2f)),
            new Step("tree", 10, p -> {}),
            new Step("", 60, p -> {
                p.level().setDayTime(18_000);
                camera(p, COTTAGE_X + 7.5, 4.2, -8.0, 0f, 6f);
            }),
            new Step("cottage_night", 10, p -> {}),
            new Step("", 60, p -> camera(p, X + 0.5, 3.6, -9.0, 0f, 9f)),
            new Step("compare_night", 10, p -> {}),
            new Step("", 40, WoodSetShowcaseCapture::fillInventory),
            new Step("inventory", 30, p -> {}));

    private static boolean opened;
    private static int stage; // 0 idle, 1 loading, 2 running, 3 done
    private static int wait;
    private static int step;
    private static boolean captureThisFrame;

    private WoodSetShowcaseCapture() {}

    private static void camera(ServerPlayer p, double x, double up, double z, float yaw, float pitch) {
        p.setGameMode(GameType.SPECTATOR);
        p.teleportTo(p.level(), x, GROUND_Y + up, z, Set.of(), yaw, pitch, true);
    }

    private static String fill(String part, String wood) {
        return part.formatted(wood);
    }

    /** A part of a wood: this mod's if it has it, else vanilla's; air where neither does. */
    private static BlockState part(String part, String wood) {
        return block(fill(part, wood)).defaultBlockState();
    }

    private static Block block(String path) {
        Identifier ours = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, path);
        return BuiltInRegistries.BLOCK.containsKey(ours) ? BuiltInRegistries.BLOCK.getValue(ours)
                : BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(path));
    }

    private static void set(ServerLevel level, int x, int up, int z, BlockState state) {
        level.setBlock(new BlockPos(x, GROUND_Y + up, z), state, QUIET);
    }

    private static void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.setDayTime(6000);
        level.setWeatherParameters(24_000, 0, false, false);
        for (int x = X - 20; x <= X + 20; x++) {
            ground(level, x, -4, 9);
        }
        for (int x = COTTAGE_X - 8; x <= COTTAGE_X + 24; x++) {
            ground(level, x, -6, 16);
        }
        panel(level, X - PANEL_WIDTH / 2 - PANEL_WIDTH - 1, "birch");
        panel(level, X - PANEL_WIDTH / 2, WOOD);
        panel(level, X + PANEL_WIDTH / 2 + 2, "pale_oak");
        cottage(level, COTTAGE_X);
        pond(level, COTTAGE_X + 12);
        ConfiguredFeature<?, ?> tree = level.registryAccess().lookupOrThrow(Registries.CONFIGURED_FEATURE)
                .getValue(TreeDebugUtil.TREE_KEYS.get(WOOD));
        BlockPos root = new BlockPos(COTTAGE_X + 12, GROUND_Y + 1, 11);
        if (tree == null || !tree.place(level, level.getChunkSource().getGenerator(), RandomSource.create(11L), root)) {
            LOGGER.warn("Wood showcase: no {} tree grew", WOOD);
        }
    }

    private static void ground(ServerLevel level, int x, int fromZ, int toZ) {
        for (int z = fromZ; z <= toZ; z++) {
            set(level, x, 0, z, Blocks.GRASS_BLOCK.defaultBlockState());
            for (int up = 1; up <= 14; up++) {
                set(level, x, up, z, Blocks.AIR.defaultBlockState());
            }
        }
    }

    private static void panel(ServerLevel level, int x0, String w) {
        BlockState planks = part("%s_planks", w);
        BlockState leaves = part("%s_leaves", w).setValue(BlockStateProperties.PERSISTENT, true);
        for (int up = 1; up <= 3; up++) {
            set(level, x0, up, 4, part("%s_log", w));
            set(level, x0 + 1, up, 4, part("stripped_%s_log", w));
            for (int i = 2; i <= 4; i++) {
                set(level, x0 + i, up, 4, planks);
            }
            set(level, x0 + 5, up, 4, part("%s_wood", w));
            set(level, x0 + 6, up, 4, planks);
            set(level, x0 + 7, up, 4, leaves);
            set(level, x0 + 8, up, 4, leaves);
        }
        set(level, x0, 4, 4, part("%s_log", w).setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        set(level, x0 + 1, 4, 4, part("stripped_%s_log", w).setValue(BlockStateProperties.AXIS, Direction.Axis.Z));
        for (int i = 2; i <= 4; i++) {
            set(level, x0 + i, 4, 4, facing(part("%s_stairs", w), Direction.SOUTH));
        }
        set(level, x0 + 5, 4, 4, part("%s_slab", w));
        set(level, x0 + 6, 4, 4, part("%s_slab", w));
        BlockState shelf = part("%s_shelf", w);
        if (!shelf.isAir()) {
            set(level, x0 + 6, 3, 3, facing(shelf, Direction.NORTH));
        }
        set(level, x0 + 3, 2, 3, facing(part("%s_wall_sign", w), Direction.NORTH));
        set(level, x0 + 6, 2, 3, facing(part("%s_button", w), Direction.NORTH));
        set(level, x0 + 4, 4, 3, planks);
        set(level, x0 + 4, 3, 3, part("%s_hanging_sign", w).setValue(BlockStateProperties.ROTATION_16, 8));
        set(level, x0 + 3, 1, 2, part("%s_pressure_plate", w));
        door(level, x0, 1, w, false);
        door(level, x0 + 1, 1, w, true);
        set(level, x0 + 2, 1, 1, facing(part("%s_trapdoor", w), Direction.NORTH));
        set(level, x0 + 3, 1, 1, facing(part("%s_trapdoor", w), Direction.NORTH).setValue(BlockStateProperties.OPEN, true));
        set(level, x0 + 4, 1, 1, part("%s_fence", w).setValue(BlockStateProperties.EAST, true));
        set(level, x0 + 5, 1, 1, facing(part("%s_fence_gate", w), Direction.NORTH));
        set(level, x0 + 6, 1, 1, part("%s_fence", w).setValue(BlockStateProperties.WEST, true));
        set(level, x0 + 7, 1, 1, part("%s_sign", w).setValue(BlockStateProperties.ROTATION_16, 8));
        set(level, x0 + 8, 1, 1, part("%s_sapling", w));
    }

    private static BlockState facing(BlockState state, Direction direction) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, direction);
    }

    private static void door(ServerLevel level, int x, int z, String w, boolean open) {
        BlockState door = facing(part("%s_door", w), Direction.SOUTH).setValue(BlockStateProperties.OPEN, open)
                .setValue(BlockStateProperties.DOOR_HINGE, DoorHingeSide.LEFT);
        set(level, x, 1, z, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
        set(level, x, 2, z, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
    }

    /** Seven by six, log corners, plank walls, a stair roof, shutters of trapdoors and a fenced front. */
    private static void cottage(ServerLevel level, int x0) {
        BlockState planks = part("%s_planks", WOOD);
        for (int x = 0; x <= 6; x++) {
            for (int z = 3; z <= 8; z++) {
                boolean corner = (x == 0 || x == 6) && (z == 3 || z == 8);
                boolean wall = x == 0 || x == 6 || z == 3 || z == 8;
                set(level, x0 + x, 0, z, part("stripped_%s_log", WOOD).setValue(BlockStateProperties.AXIS, Direction.Axis.X));
                for (int up = 1; up <= 4 && wall; up++) {
                    set(level, x0 + x, up, z, corner ? part("%s_log", WOOD) : planks);
                }
            }
        }
        for (int i = 0; i < 4; i++) {
            for (int x = -1; x <= 7; x++) {
                set(level, x0 + x, 4 + i, 2 + i, facing(part("%s_stairs", WOOD), Direction.SOUTH));
                set(level, x0 + x, 4 + i, 9 - i, facing(part("%s_stairs", WOOD), Direction.NORTH));
            }
        }
        for (int end : new int[]{0, 6}) {
            for (int z = 4; z <= 7; z++) {
                set(level, x0 + end, 5, z, planks);
            }
            set(level, x0 + end, 6, 5, planks);
            set(level, x0 + end, 6, 6, planks);
        }
        door(level, x0 + 3, 3, WOOD, false);
        for (int x : new int[]{1, 5}) {
            set(level, x0 + x, 2, 3, Blocks.GLASS.defaultBlockState());
            set(level, x0 + x, 1, 2, facing(part("%s_trapdoor", WOOD), Direction.NORTH)
                    .setValue(BlockStateProperties.HALF, Half.TOP));
            set(level, x0 + x, 2, 2, Blocks.POTTED_FERN.defaultBlockState());
        }
        set(level, x0 + 2, 3, 2, facing(Blocks.WALL_TORCH.defaultBlockState(), Direction.NORTH));
        set(level, x0 + 4, 3, 2, facing(Blocks.WALL_TORCH.defaultBlockState(), Direction.NORTH));
        for (int x = -1; x <= 7; x++) {
            boolean gate = x == 3;
            set(level, x0 + x, 1, -1, gate ? facing(part("%s_fence_gate", WOOD), Direction.NORTH)
                    : part("%s_fence", WOOD).setValue(BlockStateProperties.EAST, x < 7)
                            .setValue(BlockStateProperties.WEST, x > -1));
        }
        set(level, x0 + 7, 2, -1, Blocks.LANTERN.defaultBlockState());
        set(level, x0 - 1, 2, -1, Blocks.LANTERN.defaultBlockState());
        set(level, x0 + 4, 1, -2, part("%s_sign", WOOD).setValue(BlockStateProperties.ROTATION_16, 8));
    }

    private static void pond(ServerLevel level, int x0) {
        for (int x = 0; x <= 5; x++) {
            for (int z = -1; z <= 3; z++) {
                set(level, x0 + x, 0, z, Blocks.WATER.defaultBlockState());
                set(level, x0 + x, -1, z, Blocks.DIRT.defaultBlockState());
            }
        }
        for (int i = 0; i < 2; i++) {
            Identifier id = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, WOOD + (i == 0 ? "_boat" : "_chest_boat"));
            Entity boat = BuiltInRegistries.ENTITY_TYPE.getValue(id).create(level, EntitySpawnReason.COMMAND);
            if (boat != null) {
                boat.snapTo(x0 + 1.4 + i * 2.6, GROUND_Y + 0.9, 1.2, 150f + i * 40f, 0f);
                level.addFreshEntity(boat);
            }
        }
    }

    private static void fillInventory(ServerPlayer p) {
        p.setGameMode(GameType.SURVIVAL);
        p.level().setDayTime(6000);
        p.getInventory().clearContent();
        int slot = 9;
        for (String part : PARTS) {
            Identifier id = Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, fill(part, WOOD));
            if (BuiltInRegistries.ITEM.containsKey(id)) {
                p.getInventory().setItem(slot++, new ItemStack(BuiltInRegistries.ITEM.getValue(id)));
            }
        }
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> mc.setScreen(new InventoryScreen(mc.player)));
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
        String save = System.getenv().getOrDefault("WB_WOOD_SHOWCASE_WORLD", "wb_wood_capture");
        if (mc.getLevelSource().levelExists(save)) {
            mc.createWorldOpenFlows().openWorld(save, () -> stage = 3);
            return;
        }
        LevelSettings settings = new LevelSettings(save, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(save, settings, new WorldOptions(1L, false, false),
                WorldPresets::createFlatWorldDimensions, event.getScreen());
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
        if (ENABLED && stage == 2 && !"inventory".equals(SCRIPT.get(step).shot())) {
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
        Path file = mc.gameDirectory.toPath().resolve(Path.of(Screenshot.SCREENSHOT_DIR, "wood_showcase"))
                .resolve(SCRIPT.get(step).shot() + ".png");
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Wood showcase: cannot write {}", file, e);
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
            LOGGER.info("Wood showcase: done");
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
