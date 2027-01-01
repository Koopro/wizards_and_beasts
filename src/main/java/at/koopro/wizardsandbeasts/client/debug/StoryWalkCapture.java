package at.koopro.wizardsandbeasts.client.debug;

import at.koopro.wizardsandbeasts.WizardsAndBeastsMod;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import at.koopro.wizardsandbeasts.world.story.StoryMarkBlock;
import at.koopro.wizardsandbeasts.world.story.StoryMarkBlockEntity;
import at.koopro.wizardsandbeasts.world.story.StoryMarks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.level.GameType;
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
 * Takes a real client to the places that tell a story, where the world itself put them, and photographs each from
 * outside and inside, with its ink called up and its old trace running. Points are in the template's own cells,
 * whichever way the place was turned. Shots go to {@code screenshots/story_walk}.
 *
 * <p>Development only, inert unless {@code WB_STORY_WALK=<place>[,<place>]} or {@code all}.
 */
@EventBusSubscriber(modid = WizardsAndBeastsMod.MODID, value = Dist.CLIENT)
public final class StoryWalkCapture {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String MODE = System.getenv().getOrDefault("WB_STORY_WALK", "");
    private static final boolean ENABLED = !MODE.isEmpty() && !FMLEnvironment.isProduction();
    private static final String WORLD = "story_walk";

    private record Step(String shot, int ticks, Consumer<ServerPlayer> server) {}

    private static final List<Step> script = new ArrayList<>();
    private static BlockPos origin = BlockPos.ZERO;
    private static BlockPos near = BlockPos.ZERO;
    private static Rotation turned = Rotation.NONE;
    private static String place = "";
    private static boolean opened;
    private static int stage;
    private static int wait;
    private static int step;
    private static boolean captureThisFrame;

    private StoryWalkCapture() {}

    private static void act(int ticks, Consumer<ServerPlayer> server) {
        script.add(new Step("", ticks, server));
    }

    /** Eyes at a point of the template, looking at another. */
    private static void shot(String name, double x, double y, double z, double tx, double ty, double tz) {
        act(24, p -> look(p, x, y, z, tx, ty, tz));
        script.add(new Step(name, 8, p -> {}));
    }

    private static void start(ServerPlayer p) {
        p.setGameMode(GameType.SPECTATOR);
        ServerLevel level = p.level().getServer().overworld();
        level.setWeatherParameters(100000, 0, false, false);
        for (String one : "all".equals(MODE) ? List.of("full_moon_cottage", "shut_up_house", "hidden_room_farm",
                "zoologist_camp", "potter_cottage") : List.of(MODE.split(","))) {
            act(5, q -> level.setDayTime(2500));
            act(60, q -> find(q, one));
            act(160, StoryWalkCapture::arrive);
            switch (one) {
                case "full_moon_cottage" -> {
                    shot("cottage_front", 13, 8.5, 20, 8, 7, 8);
                    shot("cottage_back", -4, 12, -5, 8, 7, 7);
                    shot("cottage_room", 11.4, 8.4, 9.4, 6, 6.6, 5);
                    shot("cottage_hearth", 11, 8, 5.6, 4.5, 6.5, 8.5);
                    shot("cottage_tally", 8.6, 7.6, 8.5, 12, 7.5, 8.5);
                    shot("cellar_stairs", 6.3, 3, 5.5, 5.8, 1.6, 9.5);
                    shot("cellar_cell", 8.3, 3, 9.4, 11, 1.7, 5);
                    act(20, q -> ink(q, 9.5, 1, 7.5));
                    shot("cellar_ink", 10.5, 2.5, 7.0, 10.5, 2.2, 10);
                    act(40, StoryWalkCapture::trace);
                    script.add(new Step("cottage_trace_room", 1, q -> {}));
                    act(1, q -> look(q, 11.3, 8.3, 5.6, 7.5, 6.3, 8.8));
                    script.add(new Step("cottage_trace_walk", 40, q -> {}));
                    act(1, q -> look(q, 11.4, 2.9, 9.4, 8.2, 2.0, 6.6));
                    script.add(new Step("cottage_trace_door", 75, q -> {}));
                    script.add(new Step("cottage_trace_wolf", 105, q -> {}));
                    script.add(new Step("cottage_trace_morning", 90, q -> {}));
                }
                case "shut_up_house" -> {
                    shot("house_front", 14, 4, 19, 9, 4, 8);
                    shot("house_back", -4, 8, -6, 9, 4, 7);
                    shot("house_kitchen", 12.4, 3.3, 9.3, 6, 1.5, 6);
                    shot("house_table", 9.2, 2.9, 9.2, 5.8, 1.6, 6.6);
                    shot("house_landing", 12.5, 7.3, 5.4, 9.5, 5.5, 8.5);
                    shot("house_child", 8.5, 7.3, 9.3, 5, 5.9, 5.6);
                    shot("house_drawing", 7.3, 6.6, 7.4, 8.0, 6.3, 10);
                    act(40, StoryWalkCapture::trace);
                    act(1, q -> look(q, 12.4, 3.1, 5.6, 6.0, 1.3, 7.8));
                    script.add(new Step("house_trace_table", 20, q -> {}));
                    act(1, q -> look(q, 12.6, 7.4, 9.4, 10.3, 5.7, 6.2));
                    script.add(new Step("house_trace_landing", 90, q -> {}));
                    act(1, q -> look(q, 6.5, 3.5, 18.5, 9, 0.8, 11.5));
                    script.add(new Step("house_trace_leaving", 165, q -> {}));
                }
                case "hidden_room_farm" -> {
                    shot("farm_front", 12, 6, 24, 10, 2.5, 8);
                    shot("farm_back", 20, 8, -6, 10, 2.5, 7);
                    shot("farm_hall", 4.6, 2.9, 5.6, 13, 1.8, 7.3);
                    shot("farm_kitchen", 12.6, 2.9, 5.5, 5, 1.2, 7.5);
                    shot("farm_portrait", 9.5, 2.5, 6.9, 14, 1.9, 6.9);
                    act(20, q -> ink(q, 7.5, 1, 7.5));
                    shot("farm_ink", 6.2, 2.6, 7.9, 5.5, 2.5, 5);
                    shot("farm_room", 15.3, 3.0, 8.6, 17.2, 1.2, 5.5);
                    shot("farm_room_back", 17.6, 3.0, 5.4, 15.3, 1.3, 8.8);
                    act(40, StoryWalkCapture::trace);
                    act(1, q -> look(q, 12.7, 3.0, 5.4, 7.6, 1.5, 8.3));
                    script.add(new Step("farm_trace_search", 20, q -> {}));
                    act(1, q -> look(q, 17.7, 3.0, 8.7, 15.0, 1.3, 6.3));
                    script.add(new Step("farm_trace_hidden", 30, q -> {}));
                }
                case "zoologist_camp" -> {
                    shot("camp_front", 9, 6.5, 17.5, 9, 3, 9);
                    shot("camp_side", 2.5, 7, 7.5, 9, 3, 10);
                    shot("camp_tent", 8.6, 4.8, 12, 9.4, 4, 5);
                    shot("camp_cages", 9.5, 5.3, 8, 3.5, 3, 12);
                    shot("camp_bench", 10.2, 4.8, 8.6, 13, 3.4, 5.5);
                    shot("camp_burrow", 9.6, 4.4, 13.0, 12.8, 1.6, 15.3);
                    shot("camp_burrow_in", 11.2, 2.7, 14.4, 13.2, 1.2, 15.6);
                    act(40, StoryWalkCapture::trace);
                    act(1, q -> look(q, 10.5, 5.2, 7.5, 5.6, 3.4, 11.5));
                    script.add(new Step("camp_trace_first", 10, q -> {}));
                    script.add(new Step("camp_trace_last", 200, q -> {}));
                }
                default -> {
                    shot("potter_gate", 11.5, 3.2, 29, 11, 4, 12);
                    shot("potter_corner", 24, 9, 23, 13, 5, 10);
                    shot("potter_west", -6, 8, 18, 9, 4, 9);
                    shot("potter_back", 18, 9, -7, 10, 5, 8);
                    shot("potter_garden", 7.5, 2.6, 20.5, 12, 4.2, 12);
                    shot("potter_hall", 13.5, 2.9, 11.2, 6, 1.5, 7.5);
                    shot("potter_nursery", 11.6, 7.2, 7.2, 13.2, 5.0, 10.2);
                    act(20, q -> {
                        look(q, 12.9, 2.6, 27, 13.5, 1.6, 23.5);
                        q.setGameMode(GameType.CREATIVE);
                    });
                    script.add(new Step("potter_memorial_rising", 2, q -> {}));
                    act(40, q -> look(q, 13.4, 2.4, 26.1, 13.5, 1.9, 23.5));
                    act(10, StoryWalkCapture::names);
                    script.add(new Step("potter_memorial", 20, q -> {}));
                    act(1, q -> q.setGameMode(GameType.SPECTATOR));
                    act(40, StoryWalkCapture::trace);
                    act(1, q -> look(q, 10.5, 3.4, 20.5, 10.5, 2.4, 14.2));
                    script.add(new Step("potter_trace_carried", 30, q -> {}));
                    act(1, q -> look(q, 14.5, 3.2, 28.5, 9.6, 1.5, 23.5));
                    script.add(new Step("potter_trace_gate", 190, q -> {}));
                }
            }
        }
    }

    private static ResourceKey<Structure> key(String of) {
        return ResourceKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(WizardsAndBeastsMod.MODID, of));
    }

    private static void find(ServerPlayer p, String of) {
        place = of;
        ServerLevel level = p.level().getServer().overworld();
        long began = System.nanoTime();
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(key(of));
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(structure),
                new BlockPos(0, 70, 0), 60, false);
        LOGGER.info("Story walk: {} is at {} after {} ms", of, found == null ? null : found.getFirst(),
                (System.nanoTime() - began) / 1_000_000);
        if (found != null) {
            near = found.getFirst();
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    level.getChunk((near.getX() >> 4) + dx, (near.getZ() >> 4) + dz);
                }
            }
        }
    }

    private static void arrive(ServerPlayer p) {
        ServerLevel level = p.level().getServer().overworld();
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(key(place)).value();
        var start = level.structureManager().getStartForStructure(SectionPos.of(near), structure, level.getChunk(near));
        if (start == null || !start.isValid() || !(start.getPieces().getFirst() instanceof PoolElementStructurePiece piece)) {
            LOGGER.error("Story walk: nothing stands at {}", near);
            return;
        }
        origin = piece.getPosition();
        turned = piece.getRotation();
        StringBuilder marks = new StringBuilder();
        for (BlockPos pos : BlockPos.betweenClosed(piece.getBoundingBox().minX(), piece.getBoundingBox().minY(), piece.getBoundingBox().minZ(),
                piece.getBoundingBox().maxX(), piece.getBoundingBox().maxY(), piece.getBoundingBox().maxZ())) {
            if (level.getBlockEntity(pos) instanceof StoryMarkBlockEntity mark) {
                marks.append(' ').append(mark.kind().getSerializedName()).append(':').append(mark.story());
            }
        }
        LOGGER.info("Story walk: {} at {} turned {} in {}, marks{}", place, origin, turned, level.getBiome(near).getRegisteredName(), marks);
        look(p, 8, 14, 24, 9, 3, 8);
    }

    private static void ink(ServerPlayer p, double x, double y, double z) {
        ServerLevel level = p.level().getServer().overworld();
        BlockPos at = BlockPos.containing(at(x, y, z));
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-8, -3, -8), at.offset(8, 3, 8))) {
            if (level.getBlockEntity(pos) instanceof StoryMarkBlockEntity mark && mark.kind() == StoryMarkBlockEntity.Kind.WRITING) {
                level.setBlock(pos, mark.getBlockState().setValue(StoryMarkBlock.SHOWN, true), 2);
            }
        }
    }

    private static void trace(ServerPlayer p) {
        look(p, 9, 8, 9, 9, 1, 8);
        LOGGER.info("Story walk: traces shown {}", StoryMarks.showTraces(p.level().getServer().overworld(), p));
    }

    private static void names(ServerPlayer p) {
        ServerLevel level = p.level().getServer().overworld();
        for (BlockEntity one : level.getChunkAt(BlockPos.containing(at(13.5, 1, 23.5))).getBlockEntities().values()) {
            if (one instanceof StoryMarkBlockEntity mark && mark.kind() == StoryMarkBlockEntity.Kind.MEMORIAL) {
                for (String name : List.of("E. Diggle", "Hestia J.", "Koopro", "good luck, Harry")) {
                    mark.addName(name);
                }
                LOGGER.info("Story walk: memorial up {}", mark.getBlockState().getValue(StoryMarkBlock.SHOWN));
            }
        }
    }

    private static Vec3 at(double x, double y, double z) {
        return StructureTemplate.transform(new Vec3(x, y, z), Mirror.NONE, turned, BlockPos.ZERO).add(Vec3.atLowerCornerOf(origin));
    }

    private static void look(ServerPlayer p, double x, double y, double z, double tx, double ty, double tz) {
        Vec3 eye = at(x, y, z);
        Vec3 to = at(tx, ty, tz).subtract(eye);
        float yaw = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90f;
        float pitch = (float) -(Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG);
        p.teleportTo(p.level().getServer().overworld(), eye.x, eye.y - 1.62, eye.z, Set.of(), yaw, pitch, false);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
    }

    // ── the client's side ────────────────────────────────────────────────────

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
        wait = 200;
        act(5, StoryWalkCapture::start);
        long seed = Long.parseLong(System.getenv().getOrDefault("WB_STORY_WALK_SEED", "271828182"));
        var rules = new net.minecraft.world.level.gamerules.GameRules(
                net.minecraft.world.level.WorldDataConfiguration.DEFAULT.enabledFeatures());
        mc.createWorldOpenFlows().createFreshLevel(WORLD, new net.minecraft.world.level.LevelSettings(WORLD,
                        GameType.CREATIVE, false, net.minecraft.world.Difficulty.NORMAL, true, rules,
                        net.minecraft.world.level.WorldDataConfiguration.DEFAULT),
                new net.minecraft.world.level.levelgen.WorldOptions(seed, true, false),
                net.minecraft.world.level.levelgen.presets.WorldPresets::createNormalWorldDimensions, new TitleScreen());
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!ENABLED || stage == 0 || stage == 3) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        // A saved world may ask before it opens, and a new character meets the heritage choice.
        if (mc.screen != null && !(mc.screen instanceof PauseScreen) && !(mc.screen instanceof TitleScreen)) {
            for (var child : mc.screen.children()) {
                if (child instanceof net.minecraft.client.gui.components.Button button
                        && button.getMessage().getString().matches("(?i).*(proceed|continue|yes|open|know what).*")) {
                    LOGGER.info("Story walk: pressing {}", button.getMessage().getString());
                    button.onPress(new net.minecraft.client.input.KeyEvent(
                            com.mojang.blaze3d.platform.InputConstants.KEY_RETURN, 0, 0));
                    break;
                }
            }
        }
        MinecraftServer server = mc.getSingleplayerServer();
        if (mc.player == null || server == null) {
            return;
        }
        if (mc.screen != null) {
            mc.setScreen(null);
        }
        if (captureThisFrame || --wait > 0) {
            return;
        }
        if (stage == 1) {
            stage = 2;
            begin(mc, server);
        } else if (!script.get(step).shot().isEmpty()) {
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
        String name = script.get(step).shot();
        Path file = mc.gameDirectory.toPath().resolve(Path.of(Screenshot.SCREENSHOT_DIR, "story_walk", name + ".png"));
        LOGGER.info("Story walk: shot {} at light {}", name,
                mc.level == null ? -1 : mc.level.getMaxLocalRawBrightness(mc.player.blockPosition()));
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), image -> Util.ioPool().execute(() -> {
            try (image) {
                Files.createDirectories(file.getParent());
                image.writeToFile(file);
            } catch (IOException e) {
                LOGGER.error("Story walk: cannot write {}", file, e);
            }
        }));
        MinecraftServer server = mc.getSingleplayerServer();
        if (server != null) {
            advance(mc, server);
        }
    }

    private static void advance(Minecraft mc, MinecraftServer server) {
        step++;
        if (step >= script.size()) {
            stage = 3;
            LOGGER.info("Story walk: done");
            mc.stop();
            return;
        }
        begin(mc, server);
    }

    /** Runs a step on the server and counts its ticks from when it is done: a step may add further ones. */
    private static void begin(Minecraft mc, MinecraftServer server) {
        Step current = script.get(step);
        mc.options.hideGui = !current.shot().startsWith("hud_");
        if (!current.shot().isEmpty()) {
            wait = current.ticks();
            return;
        }
        wait = Integer.MAX_VALUE;
        var uuid = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            try {
                if (player != null) {
                    current.server().accept(player);
                }
            } catch (RuntimeException e) {
                LOGGER.error("Story walk: step {} failed", step, e);
            }
            mc.execute(() -> wait = current.ticks());
        });
    }
}
